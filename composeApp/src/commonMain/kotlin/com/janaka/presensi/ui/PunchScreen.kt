package com.janaka.presensi.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LocationSearching
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.colors
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.theme.Brand
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private val Good = Color(0xFF36D399)
private val Bad = Color(0xFFFF7A6B)

@Composable
fun PunchScreen(onClose: () -> Unit, onActivity: () -> Unit) {
    val vm: PunchViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val permissions = rememberPermissions(AppPermission.CAMERA, AppPermission.LOCATION)
    val haptic = LocalHapticFeedback.current
    Messages(vm.messages)
    LaunchedEffect(permissions.granted) {
        if (permissions.granted) vm.start() else permissions.launch()
    }

    Box(Modifier.fillMaxSize().background(Brand.NavyDeep)) {
        if (!permissions.granted) {
            Notice(
                Icons.Rounded.LocationOff,
                "Izin kamera dan lokasi dibutuhkan",
                "Presensi memakai foto wajah dan lokasi presisi untuk memastikan Anda berada di lokasi kerja.",
                if (permissions.permanentlyDenied) "Buka pengaturan aplikasi" else "Berikan izin",
                {
                    if (permissions.permanentlyDenied) platform.openAppSettings()
                    else permissions.launch()
                },
                onClose,
            )
        } else
            when (val phase = ui.phase) {
                PunchPhase.Preparing ->
                    Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator(color = Brand.Gold)
                        Text(
                            "Memeriksa jadwal dan waktu server",
                            Modifier.padding(top = 16.dp),
                            color = Color.White,
                        )
                    }
                is PunchPhase.Blocked ->
                    Notice(
                        Icons.Rounded.Block,
                        "Presensi belum bisa dilakukan",
                        phase.message,
                        if (phase.needsActivity) "Catat aktivitas" else "Kembali",
                        if (phase.needsActivity) onActivity else onClose,
                        onClose,
                    )
                PunchPhase.Camera -> CameraStage(ui, busy, vm)
                is PunchPhase.Review ->
                    Column(
                        Modifier.fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(16.dp)
                    ) {
                        AsyncImage(
                            phase.photo,
                            "Foto presensi dengan watermark",
                            Modifier.weight(1f).fillMaxWidth().clip(MaterialTheme.shapes.large),
                            contentScale = ContentScale.Fit,
                        )
                        Spacer(Modifier.height(16.dp))
                        PrimaryButton(
                            if (ui.mode == PunchMode.IN) "Kirim presensi masuk"
                            else "Kirim presensi pulang",
                            {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.submit()
                            },
                            busy = busy,
                            gold = true,
                            icon = Icons.Rounded.Check,
                        )
                        OutlinedButton(
                            vm::retake,
                            Modifier.fillMaxWidth().padding(top = 10.dp).height(50.dp),
                            enabled = !busy,
                            shape = MaterialTheme.shapes.medium,
                            colors =
                                ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        ) {
                            Text("Ambil ulang")
                        }
                    }
                is PunchPhase.Finished -> {
                    LaunchedEffect(Unit) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    Finished(ui.mode, phase, onClose)
                }
            }
        if (
            ui.phase !is PunchPhase.Finished &&
                permissions.granted &&
                ui.phase !is PunchPhase.Blocked
        ) {
            IconButton(
                onClose,
                Modifier.statusBarsPadding()
                    .padding(8.dp)
                    .clip(CircleShape)
                    .background(Color(0x66000000)),
            ) {
                Icon(Icons.Rounded.Close, "Tutup", tint = Color.White)
            }
        }
        SnackbarHost(
            LocalSnackbar.current,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }
}

@Composable
private fun CameraStage(ui: PunchUi, busy: Boolean, vm: PunchViewModel) {
    var hint by remember { mutableStateOf(FaceHint.NONE) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val color by
        animateColorAsState(
            when {
                !ui.ready -> Bad
                hint.step != null -> Good
                else -> Color.White
            }
        )
    Box(Modifier.fillMaxSize()) {
        CameraPane(
            true,
            ui.ready && !busy,
            0,
            { hint = it },
            vm::onPhoto,
            { cameraError = it },
            Modifier.fillMaxSize(),
        )
        Canvas(
            Modifier.fillMaxSize().graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
        ) {
            val w = size.width * 0.70f
            val oval = Rect(Offset((size.width - w) / 2, size.height * 0.17f), Size(w, w * 1.28f))
            drawRect(Brand.NavyDeep.copy(alpha = 0.62f))
            drawOval(Color.Black, oval.topLeft, oval.size, blendMode = BlendMode.Clear)
            drawOval(color, oval.topLeft, oval.size, style = Stroke(4.dp.toPx()))
        }
        Column(
            Modifier.fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 16.dp, start = 64.dp, end = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                if (ui.mode == PunchMode.IN) "Presensi masuk" else "Presensi pulang",
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                Clock.hhmmss(ui.now),
                color = Brand.Gold,
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Column(
            Modifier.align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Brand.NavyDeep.copy(alpha = 0.92f),
                            Brand.NavyDeep,
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 40.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            val text =
                cameraError
                    ?: when {
                        ui.gpsOff -> "Lokasi HP mati. Nyalakan GPS untuk melanjutkan."
                        ui.fix == null -> "Mencari lokasi Anda"
                        ui.problem != null -> ui.problem
                        busy -> "Menyiapkan foto"
                        else -> hint.text
                    }
            if (ui.ready && !busy && cameraError == null) LivenessSteps(hint.step ?: 0)
            Text(
                text,
                Modifier.fillMaxWidth(),
                color =
                    if (cameraError != null || ui.problem != null || ui.gpsOff) Bad
                    else Color.White,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
            )
            if (ui.gpsOff) PrimaryButton("Nyalakan lokasi", vm::openLocationSettings, gold = true)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val distance = ui.distance
                val inside = distance != null && ui.zone != null && distance <= ui.zone.radiusMeters
                Chip(
                    Icons.Rounded.LocationOn,
                    "Jarak ke lokasi",
                    distance?.let(Geo::formatDistance) ?: "—",
                    if (distance == null) Color.White else if (inside) Good else Bad,
                    Modifier.weight(1f),
                )
                val acc = ui.fix?.accuracyMeters
                Chip(
                    if (acc == null) Icons.Rounded.LocationSearching else Icons.Rounded.GpsFixed,
                    "Akurasi GPS",
                    acc?.let { "± ${it.toInt()} m" } ?: "—",
                    if (acc == null) Color.White else if (acc <= 100) Good else Bad,
                    Modifier.weight(1f),
                )
            }
            LiveStamp(ui)
        }
    }
}

@Composable
private fun Chip(
    icon: ImageVector,
    label: String,
    value: String,
    color: Color,
    modifier: Modifier,
) =
    Row(
        modifier.clip(MaterialTheme.shapes.medium).background(Color(0x1FFFFFFF)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = color)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, color = Color(0xCCFFFFFF), style = MaterialTheme.typography.labelSmall)
            Text(value, color = color, style = MaterialTheme.typography.titleSmall)
        }
    }

/** Pratinjau isi watermark yang akan dicetak pada foto. */
@Composable
private fun LiveStamp(ui: PunchUi) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(Res.drawable.logo_janaka), null, Modifier.size(44.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                ui.profile?.displayName.orEmpty(),
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                ui.address.ifBlank { ui.zone?.name.orEmpty() },
                color = Color(0xD9FFFFFF),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            ui.fix?.let {
                Text(
                    "${Geo.formatCoord(it.latitude)}, ${Geo.formatCoord(it.longitude)}",
                    color = Brand.GoldSoft,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }

@Composable
private fun Notice(
    icon: ImageVector,
    title: String,
    body: String,
    action: String,
    onAction: () -> Unit,
    onClose: () -> Unit,
) =
    Box(Modifier.fillMaxSize()) {
        IconButton(onClose, Modifier.statusBarsPadding().padding(8.dp)) {
            Icon(Icons.Rounded.Close, "Tutup", tint = Color.White)
        }
        Column(
            Modifier.align(Alignment.Center).padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(Color(0x1FFFFFFF)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, Modifier.size(40.dp), tint = Brand.Gold)
            }
            Text(
                title,
                Modifier.padding(top = 22.dp),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                body,
                Modifier.padding(top = 8.dp, bottom = 26.dp),
                color = Color(0xD9FFFFFF),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            PrimaryButton(action, onAction, gold = true)
        }
    }

@Composable
private fun Finished(mode: PunchMode, done: PunchPhase.Finished, onClose: () -> Unit) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val pop by
        animateFloatAsState(
            if (shown) 1f else 0.4f,
            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        )
    Column(
        Modifier.fillMaxSize().navigationBarsPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(124.dp)
                .scale(pop)
                .clip(CircleShape)
                .background(if (done.queued) Brand.Gold else Good),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (done.queued) Icons.Rounded.CloudUpload else Icons.Rounded.Check,
                null,
                Modifier.size(64.dp),
                tint = Brand.NavyDeep,
            )
        }
        Text(
            done.time,
            Modifier.padding(top = 26.dp),
            color = Color.White,
            style = MaterialTheme.typography.displayMedium,
        )
        Text(
            when (done.status) {
                "LATE" -> "Presensi masuk tercatat terlambat"
                "EARLY_LEAVE" -> "Presensi pulang tercatat lebih awal"
                else ->
                    if (mode == PunchMode.IN) "Presensi masuk tercatat"
                    else "Presensi pulang tercatat"
            },
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            if (done.queued) "Tersimpan di HP. Akan terkirim otomatis saat online."
            else "Data sudah diterima server.",
            Modifier.padding(top = 6.dp),
            color = Color(0xD9FFFFFF),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.weight(1f))
        PrimaryButton("Selesai", onClose, gold = true)
    }
}

/** Dua langkah bukti hidup: gerakan acak, lalu kedipan. */
@Composable
private fun LivenessSteps(step: Int) =
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = if (step == 0) "Atur posisi wajah" else "Langkah $step dari 2"
        },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        repeat(2) { i ->
            val width by animateDpAsState(if (step == i + 1) 36.dp else 18.dp)
            Box(
                Modifier.size(width, 5.dp)
                    .clip(CircleShape)
                    .background(if (i < step) Good else Color(0x55FFFFFF))
            )
        }
    }
