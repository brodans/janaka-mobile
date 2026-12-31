package com.janaka.presensi.ui

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.janaka.presensi.domain.FaceSample
import com.janaka.presensi.domain.LivenessGate
import com.janaka.presensi.domain.LivenessPrompt
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.math.abs

private const val PHOTO_SIDE = 1440

@OptIn(ExperimentalGetImage::class)
private class CameraSession(private val selfie: Boolean, private val main: Executor) {
    var enabled = false
    var onHint: (FaceHint) -> Unit = {}
    var onPhoto: (ByteArray) -> Unit = {}
    var onError: (String) -> Unit = {}

    // Hasil yang datang setelah layar ditutup dibuang; eksekutor biasa akan melempar dan membuat
    // aplikasi mati.
    private val worker =
        ThreadPoolExecutor(
            1,
            1,
            0,
            TimeUnit.SECONDS,
            LinkedBlockingQueue(),
            ThreadPoolExecutor.DiscardPolicy(),
        )
    private val detector =
        if (!selfie) null
        else
            FaceDetection.getClient(
                FaceDetectorOptions.Builder()
                    .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
                    .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
                    .setMinFaceSize(0.2f)
                    .enableTracking()
                    .build()
            )
    private val gate = LivenessGate()
    @Volatile private var capturing = false
    @Volatile private var closed = false
    private var provider: ProcessCameraProvider? = null

    private val ratio =
        AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
    private val capture =
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(
                ResolutionSelector.Builder()
                    .setAspectRatioStrategy(ratio)
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(1920, PHOTO_SIDE),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER,
                        )
                    )
                    .build()
            )
            .build()

    suspend fun bind(view: PreviewView, owner: LifecycleOwner) {
        val cameras = ProcessCameraProvider.awaitInstance(view.context)
        if (closed) return
        provider = cameras
        val wanted =
            if (selfie) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
        val selector =
            when {
                cameras.hasCamera(wanted) -> wanted
                selfie -> return onError("HP ini tidak memiliki kamera depan.")
                else -> CameraSelector.DEFAULT_FRONT_CAMERA
            }
        val preview =
            Preview.Builder()
                .setResolutionSelector(
                    ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build()
                )
                .build()
        preview.surfaceProvider = view.surfaceProvider
        cameras.unbindAll()
        if (selfie) {
            val analysis =
                ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(
                        ResolutionSelector.Builder().setAspectRatioStrategy(ratio).build()
                    )
                    .build()
            analysis.setAnalyzer(worker, ::analyze)
            cameras.bindToLifecycle(owner, selector, preview, capture, analysis)
        } else {
            cameras.bindToLifecycle(owner, selector, preview, capture)
        }
    }

    private fun analyze(proxy: ImageProxy) {
        val image = proxy.image
        if (image == null || capturing || closed) return proxy.close()
        val rotation = proxy.imageInfo.rotationDegrees
        val upright = rotation % 180 == 0
        val w = if (upright) proxy.width else proxy.height
        val h = if (upright) proxy.height else proxy.width
        // Listener berjalan di thread utama, sehingga state kedipan tidak diakses bersamaan.
        detector!!
            .process(InputImage.fromMediaImage(image, rotation))
            .addOnSuccessListener(main) { if (!closed) onFaces(it, w, h) }
            .addOnCompleteListener { proxy.close() }
    }

    private fun onFaces(faces: List<Face>, w: Int, h: Int) {
        if (capturing) return
        val placed = placementOf(faces, w, h)
        if (!enabled || placed == FaceHint.NONE || placed == FaceHint.MANY) gate.reset()
        if (!enabled || placed != null) return onHint(placed ?: FaceHint.STRAIGHT)
        val face = faces.single()
        val sample =
            FaceSample(
                face.trackingId,
                face.headEulerAngleY,
                isStraight(face),
                face.smilingProbability ?: return,
                face.leftEyeOpenProbability ?: return,
                face.rightEyeOpenProbability ?: return,
            )
        when (gate.step(sample, android.os.SystemClock.elapsedRealtime())) {
            LivenessPrompt.SMILE -> onHint(FaceHint.SMILE)
            LivenessPrompt.TURN -> onHint(FaceHint.TURN)
            LivenessPrompt.STRAIGHT -> onHint(FaceHint.STRAIGHT)
            LivenessPrompt.BLINK -> onHint(FaceHint.BLINK)
            LivenessPrompt.DONE -> take()
        }
    }

    /** Null bila tepat satu wajah berada di tengah bingkai dengan ukuran cukup. */
    private fun placementOf(faces: List<Face>, w: Int, h: Int): FaceHint? {
        if (faces.isEmpty()) return FaceHint.NONE
        if (faces.size > 1) return FaceHint.MANY
        val face = faces.single()
        val box = face.boundingBox
        return when {
            box.width() < w * 0.28f -> FaceHint.CLOSER
            abs(box.exactCenterX() / w - 0.5f) > 0.16f ||
                abs(box.exactCenterY() / h - 0.42f) > 0.20f -> FaceHint.CENTER
            else -> null
        }
    }

    private fun isStraight(face: Face) =
        abs(face.headEulerAngleY) <= 16 &&
            abs(face.headEulerAngleZ) <= 16 &&
            abs(face.headEulerAngleX) <= 20

    fun take() {
        if (capturing || closed) return
        capturing = true
        onHint(FaceHint.CAPTURING)
        capture.takePicture(
            worker,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap =
                        runCatching {
                            image.use {
                                it.toBitmap().fitted(PHOTO_SIDE, it.imageInfo.rotationDegrees)
                            }
                        }
                            .getOrNull()
                            ?: return finish { onError("Foto gagal diproses. Coba lagi.") }
                    if (detector == null) return deliver(bitmap)
                    // Foto akhir diperiksa ulang: wajah bisa berpindah di antara kedipan dan
                    // jepretan.
                    detector.process(InputImage.fromBitmap(bitmap, 0)).addOnCompleteListener(
                        worker
                    ) { task ->
                        val hint =
                            if (!task.isSuccessful) FaceHint.NONE
                            else
                                placementOf(task.result, bitmap.width, bitmap.height)
                                    ?: FaceHint.STRAIGHT.takeIf {
                                        !isStraight(task.result.single())
                                    }
                        if (hint == null) deliver(bitmap) else finish { onHint(hint) }
                    }
                }

                override fun onError(exception: ImageCaptureException) = finish {
                    onError("Kamera gagal mengambil foto. Coba lagi.")
                }
            },
        )
    }

    private fun deliver(bitmap: Bitmap) {
        val jpeg = bitmap.toJpeg(92)
        finish { onPhoto(jpeg) }
    }

    private fun finish(then: () -> Unit) = main.execute {
        gate.reset()
        capturing = false
        if (!closed) then()
    }

    fun close() {
        closed = true
        provider?.unbindAll()
        detector?.close()
        worker.shutdown()
    }
}

@Composable
actual fun CameraPane(
    selfie: Boolean,
    enabled: Boolean,
    shutter: Int,
    onHint: (FaceHint) -> Unit,
    onPhoto: (ByteArray) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val session = remember(selfie) { CameraSession(selfie, ContextCompat.getMainExecutor(context)) }
    val view =
        remember(selfie) {
            PreviewView(context).apply {
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
        }
    val firstShutter = remember { shutter }

    SideEffect {
        session.enabled = enabled
        session.onHint = onHint
        session.onPhoto = onPhoto
        session.onError = onError
    }
    LaunchedEffect(session, owner) {
        try {
            session.bind(view, owner)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            session.onError("Kamera tidak dapat dibuka. Tutup aplikasi lain yang memakai kamera.")
        }
    }
    LaunchedEffect(shutter) { if (shutter != firstShutter && enabled) session.take() }
    DisposableEffect(session) { onDispose { session.close() } }
    AndroidView({ view }, modifier)
}
