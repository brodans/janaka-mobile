package com.janaka.presensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.domain.PermissionType
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.theme.Brand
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
                EmptyState(Icons.Rounded.CameraAlt, "Izin kamera dan lokasi dibutuhkan", "Foto aktivitas diberi watermark waktu dan lokasi.")
                PrimaryButton(
                    if (permissions.permanentlyDenied) "Buka pengaturan aplikasi" else "Berikan izin",
                    { if (permissions.permanentlyDenied) platform.openAppSettings() else permissions.launch() },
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
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(MaterialTheme.shapes.large).background(Brand.NavyDeep)) {
                val taken = photo
                if (taken != null) AsyncImage(taken, "Foto aktivitas dengan watermark", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                else {
                    CameraPane(false, !busy, shutter, {}, vm::onPhoto, { cameraError = it }, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.TopStart).padding(12.dp)) {
                        Pill(fix?.let { "Akurasi ± ${it.accuracyMeters.toInt()} m" } ?: "Mencari lokasi", if ((fix?.accuracyMeters ?: 999.0) <= 100) Tone.SUCCESS else Tone.WARNING, Icons.Rounded.GpsFixed)
                    }
                    IconButton(
                        { shutter++ }, Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp).size(72.dp).clip(CircleShape).background(Color.White), enabled = !busy,
                    ) { Icon(Icons.Rounded.PhotoCamera, "Ambil foto", Modifier.size(32.dp), tint = Brand.Navy) }
                }
            }
            cameraError?.let { Banner("Kamera bermasalah", it, Tone.ERROR, Icons.Rounded.CameraAlt) }
            if (photo != null) OutlinedButton(vm::retake, Modifier.fillMaxWidth(), enabled = !busy, shape = MaterialTheme.shapes.medium) { Text("Ambil ulang foto") }
            OutlinedTextField(
                note, { if (it.length <= 500) note = it }, Modifier.fillMaxWidth(), label = { Text("Uraian aktivitas") }, minLines = 3,
                shape = MaterialTheme.shapes.medium, supportingText = { Text("${note.length}/500") },
            )
            PrimaryButton(
                "Simpan aktivitas",
                { vm.submit(note, onDone) },
                busy = busy, enabled = note.isNotBlank() && (photo != null || !settings.activity.requirePhoto),
            )
        }
    }
}

private fun leaveStatus(s: String): Pair<String, Tone> = when (s) {
    "APPROVED" -> "Disetujui" to Tone.SUCCESS
    "REJECTED" -> "Ditolak" to Tone.ERROR
    "CANCELLED" -> "Dibatalkan" to Tone.NEUTRAL
    "QUEUED" -> "Antrean" to Tone.WARNING
    "FAILED" -> "Gagal kirim" to Tone.ERROR
    else -> "Menunggu" to Tone.INFO
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(bottom: @Composable () -> Unit, onNew: () -> Unit) {
    val vm: LeaveViewModel = koinViewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<Permission?>(null) }
    Messages(vm.messages)

    Page("Izin dan cuti", bottom = bottom, actions = { IconButton(onNew) { Icon(Icons.Rounded.Add, "Ajukan izin") } }) { pad ->
        val list = items ?: return@Page LoadingBox(Modifier.padding(pad))
        LazyColumn(
            Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, pad.calculateTopPadding() + 4.dp, 16.dp, pad.calculateBottomPadding() + 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { PrimaryButton("Ajukan izin atau cuti", onNew, icon = Icons.Rounded.Add) }
            if (list.isEmpty()) item { EmptyState(Icons.AutoMirrored.Rounded.EventNote, "Belum ada pengajuan", "Pengajuan dan keputusan admin akan tampil di sini.") }
            items(list, key = { it.id }) { p ->
                Panel(onClick = { open = p }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p.typeName, style = MaterialTheme.typography.titleSmall)
                            Text(range(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        leaveStatus(p.status).let { Pill(it.first, it.second) }
                    }
                }
            }
        }
    }
    open?.let { p ->
        ModalBottomSheet({ open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
                Text(p.typeName, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                InfoRow("Status", leaveStatus(p.status).first)
                InfoRow("Tanggal", range(p))
                InfoRow("Alasan", p.reason)
                if (p.reviewedBy.isNotBlank()) InfoRow("Diproses oleh", p.reviewedBy)
                if (p.attachmentUrl.isNotBlank()) AsyncImage(p.attachmentUrl, "Lampiran", Modifier.fillMaxWidth().height(280.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Fit)
                if (p.status in setOf("PENDING", "QUEUED", "FAILED")) {
                    Spacer(Modifier.height(16.dp))
                    OutlinedButton({ open = null; vm.cancel(p) }, Modifier.fillMaxWidth(), enabled = !busy, shape = MaterialTheme.shapes.medium) { Text("Batalkan pengajuan") }
                }
            }
        }
    }
}

private fun range(p: Permission) =
    if (p.startDate == p.endDate) "${Clock.shortDate(p.startDate)} · 1 hari" else "${Clock.shortDate(p.startDate)} – ${Clock.shortDate(p.endDate)} · ${p.dayCount} hari"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaveFormScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    val vm: LeaveViewModel = koinViewModel()
    val types by vm.types.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var type by remember { mutableStateOf<PermissionType?>(null) }
    var start by rememberSaveable { mutableStateOf(vm.today) }
    var end by rememberSaveable { mutableStateOf(vm.today) }
    var reason by rememberSaveable { mutableStateOf("") }
    var attachment by remember { mutableStateOf<ByteArray?>(null) }
    val pick = rememberImagePicker { attachment = it }
    Messages(vm.messages)

    Page("Ajukan izin", onBack) { pad ->
        Column(
            Modifier.fillMaxSize().padding(pad).imePadding().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Jenis", style = MaterialTheme.typography.titleSmall)
            if (types.isEmpty()) Text("Belum ada jenis izin yang aktif. Hubungi admin.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { t -> FilterChip(type?.id == t.id, { type = t }, { Text(t.name) }) }
            }
            type?.let {
                Text(
                    "Maksimal ${it.maxDays} hari." + if (it.requiresAttachment) " Lampiran foto wajib." else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Mulai", start, Modifier.weight(1f)) { start = it; if (end < it) end = it }
                DateField("Selesai", end, Modifier.weight(1f)) { end = it }
            }
            OutlinedTextField(
                reason, { if (it.length <= 1000) reason = it }, Modifier.fillMaxWidth(), label = { Text("Alasan") }, minLines = 3,
                shape = MaterialTheme.shapes.medium,
            )
            attachment?.let { AsyncImage(it, "Lampiran", Modifier.fillMaxWidth().height(220.dp).clip(MaterialTheme.shapes.medium), contentScale = ContentScale.Fit) }
            OutlinedButton(pick, Modifier.fillMaxWidth().height(50.dp), shape = MaterialTheme.shapes.medium) {
                Icon(Icons.Rounded.AttachFile, null, Modifier.size(18.dp))
                Text(if (attachment == null) "Pilih foto lampiran" else "Ganti lampiran", Modifier.padding(start = 8.dp))
            }
            PrimaryButton(
                "Kirim pengajuan",
                { vm.submit(type, start, end, reason, attachment, onDone) },
                busy = busy,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(label: String, day: String, modifier: Modifier, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Panel(modifier, { open = true }, 12.dp) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(Clock.shortDate(day), style = MaterialTheme.typography.titleSmall)
    }
    if (!open) return
    // Pemilih tanggal Material bekerja dalam UTC.
    val picker = rememberDatePickerState(kotlin.time.Instant.parse("${day}T00:00:00Z").toEpochMilliseconds())
    DatePickerDialog(
        { open = false },
        { TextButton({ picker.selectedDateMillis?.let { onPick(kotlin.time.Instant.fromEpochMilliseconds(it).toString().take(10)) }; open = false }) { Text("Pilih") } },
        dismissButton = { TextButton({ open = false }) { Text("Batal") } },
    ) { DatePicker(picker) }
}
