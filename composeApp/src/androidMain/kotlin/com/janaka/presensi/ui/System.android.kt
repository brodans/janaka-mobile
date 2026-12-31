package com.janaka.presensi.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.savedstate.read
import com.janaka.presensi.domain.Files
import com.janaka.presensi.domain.UserError
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.components.Page
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private tailrec fun Context.activity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.activity()
        else -> null
    }

private fun Context.has(name: String) =
    ContextCompat.checkSelfPermission(this, name) == PackageManager.PERMISSION_GRANTED

@Composable
actual fun rememberPermissions(vararg permissions: AppPermission): PermissionRequest {
    val context = LocalContext.current
    val needed = remember {
        permissions.flatMap {
            when (it) {
                AppPermission.CAMERA -> listOf(Manifest.permission.CAMERA)
                AppPermission.LOCATION -> listOf(Manifest.permission.ACCESS_FINE_LOCATION)
                AppPermission.NOTIFICATIONS ->
                    if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS)
                    else emptyList()
            }
        }
    }
    var granted by remember { mutableStateOf(needed.all(context::has)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            granted = needed.all(context::has)
            val activity = context.activity()
            // Android tidak menampilkan dialog lagi setelah penolakan kedua.
            denied =
                !granted &&
                    activity != null &&
                    needed.any {
                        !context.has(it) &&
                            !ActivityCompat.shouldShowRequestPermissionRationale(activity, it)
                    }
        }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = needed.all(context::has) }
    return PermissionRequest(granted, denied) {
        // Lokasi presisi harus diminta bersama lokasi perkiraan.
        val ask =
            if (Manifest.permission.ACCESS_FINE_LOCATION in needed)
                needed + Manifest.permission.ACCESS_COARSE_LOCATION
            else needed
        if (ask.isNotEmpty()) launcher.launch(ask.toTypedArray())
    }
}

private suspend fun Context.readImage(uri: Uri): ByteArray? =
    withContext(Dispatchers.IO) {
        runCatching {
            contentResolver
                .openInputStream(uri)
                ?.use { it.readBytes() }
                ?.let { decodeImage(it, 1800) }
                ?.toCompactJpeg(ATTACHMENT_BYTES)
        }
            .getOrNull()
    }

private fun Context.nameOf(uri: Uri): String? = runCatching {
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }
}
    .getOrNull()

/** Membaca paling banyak satu bita di atas batas, supaya berkas raksasa tidak memenuhi memori. */
private suspend fun Context.readPdf(uri: Uri): Attachment =
    withContext(Dispatchers.IO) {
        val bytes =
            try {
                contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(64 * 1024)
                    while (out.size() <= Files.MAX_PDF) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                    }
                    out.toByteArray()
                }
            } catch (e: IOException) {
                null
            } ?: throw UserError("Berkas tidak dapat dibaca. Pilih berkas lain.")
        if (bytes.size > Files.MAX_PDF)
            throw UserError(
                "PDF maksimal ${Files.size(Files.MAX_PDF.toLong())}. Kecilkan dulu berkasnya."
            )
        if (!Files.isPdf(bytes)) throw UserError("Berkas harus berupa foto atau PDF.")
        val file = File.createTempFile("lampiran", ".pdf", cacheDir)
        try {
            file.writeBytes(bytes)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { pdf ->
                    val cover =
                        pdf.openPage(0).use { page ->
                            val width = 480
                            val height = (width.toLong() * page.height / page.width).toInt()
                            val bitmap =
                                Bitmap.createBitmap(
                                    width,
                                    height.coerceIn(1, 2_000),
                                    Bitmap.Config.ARGB_8888,
                                )
                            bitmap.eraseColor(Color.WHITE)
                            page.render(
                                bitmap,
                                null,
                                null,
                                PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY,
                            )
                            bitmap.toJpeg(80)
                        }
                    Attachment(nameOf(uri) ?: "Dokumen.pdf", bytes, cover, pdf.pageCount)
                }
            }
        } catch (e: SecurityException) {
            throw UserError("PDF memakai kata sandi. Hapus kata sandinya lebih dulu.")
        } catch (e: Exception) {
            throw UserError("PDF rusak atau tidak dapat dibuka.")
        } finally {
            file.delete()
        }
    }

@Composable
actual fun rememberImagePicker(onPicked: (ByteArray) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null)
                scope.launch {
                    val jpeg = context.readImage(uri)
                    if (jpeg != null) onPicked(jpeg)
                    else snackbar.showSnackbar("Gambar tidak dapat dibuka. Pilih foto lain.")
                }
        }
    return {
        launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }
}

@Composable
actual fun rememberAttachmentPicker(onPicked: (Attachment) -> Unit): AttachmentPicker {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    // Namanya tetap, sehingga hasil kamera masih ditemukan bila Android sempat menutup aplikasi.
    val shot = remember {
        File(context.cacheDir, "lampiran").apply { mkdirs() }.let { File(it, "kamera.jpg") }
    }
    val target = remember {
        FileProvider.getUriForFile(context, "${context.packageName}.files", shot)
    }
    fun take(uri: Uri, name: String, pdf: Boolean, taken: Boolean = false) = scope.launch {
        try {
            onPicked(
                if (pdf) context.readPdf(uri)
                else
                    context.readImage(uri)?.let { Attachment(name, it, it, taken = taken) }
                        ?: throw UserError("Gambar tidak dapat dibuka. Pilih foto lain.")
            )
        } catch (e: UserError) {
            snackbar.showSnackbar(e.message.orEmpty())
        }
    }
    val camera =
        rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            if (ok) take(target, "Foto kamera.jpg", false, true)
        }
    val gallery =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) take(uri, context.nameOf(uri) ?: "Foto.jpg", false)
        }
    val document =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null)
                take(
                    uri,
                    context.nameOf(uri) ?: "Lampiran",
                    context.contentResolver.getType(uri)?.startsWith("image/") != true,
                )
        }
    fun launch(block: () -> Unit) {
        try {
            block()
        } catch (e: ActivityNotFoundException) {
            scope.launch {
                snackbar.showSnackbar("HP ini tidak memiliki aplikasi untuk membukanya.")
            }
        }
    }
    // Android menolak aplikasi kamera bila izin kamera tercantum tetapi belum diberikan.
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) launch { camera.launch(target) }
            else scope.launch { snackbar.showSnackbar("Izinkan kamera untuk mengambil foto.") }
        }
    return AttachmentPicker(
        camera = {
            if (context.has(Manifest.permission.CAMERA)) launch { camera.launch(target) }
            else permission.launch(Manifest.permission.CAMERA)
        },
        gallery = {
            launch {
                gallery.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            }
        },
        document = {
            launch { document.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) }
        },
    )
}

@Composable
actual fun SystemBars(darkIcons: Boolean, darkNavigation: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = view.context.activity()?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = darkIcons
            isAppearanceLightNavigationBars = darkNavigation
        }
    }
}
