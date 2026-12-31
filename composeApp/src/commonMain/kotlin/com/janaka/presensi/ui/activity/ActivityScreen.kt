package com.janaka.presensi.ui.activity

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.janaka.presensi.ui.AppPermission
import com.janaka.presensi.ui.CameraPane
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.rememberPermissions
import com.janaka.presensi.ui.theme.Brand
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ActivityScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    val vm: ActivityViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val permissions = rememberPermissions(AppPermission.CAMERA, AppPermission.LOCATION)
    LaunchedEffect(Unit) { if (!permissions.granted) permissions.launch() }
    Messages(vm.messages)
    if (!permissions.granted) {
        Page("Catat aktivitas", onBack) { pad ->
            Column(Modifier.padding(pad).padding(16.dp)) {
                EmptyState(
                    Icons.Rounded.CameraAlt,
                    "Izin kamera dan lokasi dibutuhkan",
                    "Foto aktivitas diberi watermark waktu dan lokasi.",
                )
                PrimaryButton(
                    if (permissions.permanentlyDenied) "Buka pengaturan aplikasi"
                    else "Berikan izin",
                    {
                        if (permissions.permanentlyDenied) platform.openAppSettings()
                        else permissions.launch()
                    },
                )
            }
        }
        return
    }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val photo by vm.photo.collectAsStateWithLifecycle()
    val fix by vm.fix.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    var note by rememberSaveable { mutableStateOf("") }
    var shutter by remember { mutableIntStateOf(0) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    Page("Catat aktivitas", onBack) { pad ->
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(MaterialTheme.shapes.large)
                    .background(Brand.NavyDeep)
            ) {
                val taken = photo
                if (taken != null)
                    AsyncImage(
                        taken,
                        "Foto aktivitas dengan watermark",
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit,
                    )
                else {
                    CameraPane(
                        false,
                        !busy,
                        shutter,
                        {},
                        vm::onPhoto,
                        { cameraError = it },
                        Modifier.fillMaxSize(),
                    )
                    Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        Pill(
                            fix?.let { "Akurasi ± ${it.accuracyMeters.toInt()} m" }
                                ?: "Mencari lokasi",
                            if ((fix?.accuracyMeters ?: 999.0) <= 100) Tone.SUCCESS
                            else Tone.WARNING,
                            Icons.Rounded.GpsFixed,
                        )
                    }
                    IconButton(
                        { shutter++ },
                        Modifier.align(Alignment.BottomCenter)
                            .padding(bottom = 20.dp)
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White),
                        enabled = !busy,
                    ) {
                        Icon(
                            Icons.Rounded.PhotoCamera,
                            "Ambil foto",
                            Modifier.size(32.dp),
                            tint = Brand.Navy,
                        )
                    }
                }
            }
            cameraError?.let {
                Banner("Kamera bermasalah", it, Tone.ERROR, Icons.Rounded.CameraAlt)
            }
            if (photo != null)
                OutlinedButton(
                    vm::retake,
                    Modifier.fillMaxWidth(),
                    enabled = !busy,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Ambil ulang foto")
                }
            OutlinedTextField(
                note,
                { if (it.length <= 500) note = it },
                Modifier.fillMaxWidth(),
                label = { Text("Uraian aktivitas") },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                supportingText = { Text("${note.length}/500") },
            )
            PrimaryButton(
                "Simpan aktivitas",
                { vm.submit(note, onDone) },
                busy = busy,
                enabled = note.isNotBlank() && (photo != null || !settings.activity.requirePhoto),
            )
        }
    }
}
