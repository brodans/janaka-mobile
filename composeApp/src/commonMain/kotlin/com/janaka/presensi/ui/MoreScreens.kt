package com.janaka.presensi.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.OutboxItem
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.ZoneMap
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private val BREAKS = Regex("(?i)<br\\s*/?>|</(p|div|h2|h3|blockquote|ul|ol)>")
private val ITEMS = Regex("(?i)<li[^>]*>")
private val TAGS = Regex("<[^>]+>")

/** Isi informasi ditulis sebagai HTML sederhana oleh Admin. */
fun plainText(html: String): String = html
    .replace(ITEMS, "\n• ").replace(BREAKS, "\n").replace(TAGS, "")
    .replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&")
    .replace(Regex("\n{3,}"), "\n\n").trim()

@Composable
fun ZoneScreen(onBack: () -> Unit) {
    val vm: ZoneViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val permission = rememberPermissions(AppPermission.LOCATION)
    LaunchedEffect(Unit) { if (!permission.granted) permission.launch() }
    val loaded by vm.zone.collectAsStateWithLifecycle()
    Page("Lokasi kerja", onBack) { pad ->
        val data = loaded ?: return@Page LoadingBox(Modifier.padding(pad))
        val zone = data.zone ?: return@Page EmptyState(Icons.Rounded.LocationOff, "Lokasi kerja belum diatur", "Minta admin mengatur lokasi pada data pegawai Anda.", Modifier.padding(pad))
        val fix = if (permission.granted) vm.fix.collectAsStateWithLifecycle().value else null
        Column(Modifier.fillMaxSize().padding(pad)) {
            ZoneMap(zone, fix, Modifier.weight(1f).fillMaxWidth())
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(zone.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                    fix?.let {
                        val inside = Geo.distanceTo(zone, it) <= zone.radiusMeters
                        Pill(if (inside) "Di dalam area" else "Di luar area", if (inside) Tone.SUCCESS else Tone.ERROR)
                    }
                }
                if (zone.address.isNotBlank()) Text(zone.address, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InfoRow("Radius presensi", "${zone.radiusMeters} m")
                InfoRow("Jarak Anda", fix?.let { "${Geo.formatDistance(Geo.distanceTo(zone, it))} (akurasi ± ${it.accuracyMeters.toInt()} m)" } ?: "Mencari lokasi")
                if (!permission.granted) PrimaryButton("Izinkan lokasi", { if (permission.permanentlyDenied) platform.openAppSettings() else permission.launch() })
                else if (!vm.gpsOn()) PrimaryButton("Nyalakan lokasi", platform::openLocationSettings)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InfoScreen(onBack: () -> Unit) {
    val vm: InfoViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val infos by vm.infos.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf("SEMUA") }
    var open by remember { mutableStateOf<Info?>(null) }
    Page("Informasi", onBack) { pad ->
        val all = infos ?: return@Page LoadingBox(Modifier.padding(pad))
        val list = all.filter { filter == "SEMUA" || it.jenis == filter }
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SEMUA" to "Semua", "PENGUMUMAN" to "Pengumuman", "PANDUAN" to "Panduan").forEach { (k, v) -> FilterChip(filter == k, { filter = k }, { Text(v) }) }
                }
            }
            if (list.isEmpty()) item { EmptyState(Icons.Rounded.Campaign, "Belum ada informasi", "Pengumuman dan panduan dari admin akan tampil di sini.") }
            items(list, key = { it.id }) { i ->
                Panel(onClick = { open = i }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Pill(if (i.jenis == "PANDUAN") "Panduan" else "Pengumuman", Tone.NEUTRAL)
                        if (i.prioritas == "MENDESAK") Pill("Mendesak", Tone.ERROR)
                        if (i.prioritas == "PENTING") Pill("Penting", Tone.WARNING)
                    }
                    Text(i.judul, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                    Text(plainText(i.isi), Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
    open?.let { i ->
        ModalBottomSheet({ open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
                Text(i.judul, style = MaterialTheme.typography.headlineSmall)
                if (i.updatedAtMillis > 0) Text(Clock.longDate(Clock.dayKey(i.updatedAtMillis)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(plainText(i.isi), Modifier.padding(vertical = 16.dp), style = MaterialTheme.typography.bodyLarge)
                i.tautan.forEachIndexed { n, url ->
                    OutlinedButton({ platform.openUrl(url) }, Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = MaterialTheme.shapes.medium) {
                        Text(if (i.tautan.size == 1) "Buka lampiran" else "Buka lampiran ${n + 1}")
                    }
                }
            }
        }
    }
}

@Composable
fun NoticeScreen(onBack: () -> Unit) {
    val vm: InfoViewModel = koinViewModel()
    val notices by vm.notices.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.markRead() }
    Page("Notifikasi", onBack) { pad ->
        if (notices.isEmpty()) return@Page EmptyState(Icons.Rounded.NotificationsNone, "Belum ada notifikasi", "Pengingat, keputusan izin, dan pengumuman akan tampil di sini.", Modifier.padding(pad))
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notices, key = { it.id }) { n ->
                Panel {
                    Text(n.title, style = MaterialTheme.typography.titleSmall)
                    Text(n.body, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${Clock.shortDate(Clock.dayKey(n.atMillis))}, ${Clock.hhmm(n.atMillis)}", Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, body: String = "", onClick: (() -> Unit)? = null, trailing: @Composable () -> Unit = { if (onClick != null) Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline) }) = Row(
    Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (body.isNotBlank()) Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    trailing()
}

@Composable
private fun Line() = HorizontalDivider(Modifier.padding(start = 52.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun ProfileScreen(app: AppViewModel, bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: ProfileViewModel = koinViewModel()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val photoStatus by vm.photoStatus.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val queue by app.queue.collectAsStateWithLifecycle()
    val pick = rememberImagePicker(vm::submitPhoto)
    var dialog by remember { mutableStateOf("") }
    Messages(vm.messages)
    Page("Profil", bottom = bottom) { pad ->
        val p = profile ?: return@Page LoadingBox(Modifier.padding(pad))
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad).padding(horizontal = 16.dp).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Avatar(p.displayName, p.photoUrl, 96.dp)
                    Box(
                        Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).clickable(enabled = !busy, onClick = pick), contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.PhotoCamera, "Ganti foto profil", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                }
                Text(p.displayName, Modifier.padding(top = 12.dp), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(p.employeeNumber, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (photoStatus == "PENDING") Box(Modifier.padding(top = 8.dp)) { Pill("Foto baru menunggu persetujuan", Tone.WARNING, Icons.Rounded.HourglassTop) }
            }
            Panel {
                InfoRow("Jabatan", p.jabatan)
                InfoRow("Unit kerja", p.unitKerja)
                InfoRow("Instansi", p.instansiName)
                InfoRow("Golongan", p.golonganName)
                InfoRow("Status", p.statusPegawaiName)
                InfoRow("Nomor HP", p.phone)
                InfoRow("Email", p.emailKontak)
            }
            Panel(padding = 0.dp) {
                Entry(Icons.Rounded.PhoneAndroid, "Perangkat terikat", p.boundDeviceLabel, trailing = { Icon(Icons.Rounded.CheckCircle, "Terikat", tint = MaterialTheme.colorScheme.tertiary) })
                Line()
                Entry(Icons.Rounded.Email, "Ubah email kontak", onClick = { dialog = "email" })
                Line()
                Entry(Icons.Rounded.Lock, "Ganti kata sandi", onClick = { dialog = "password" })
                Line()
                Entry(Icons.Rounded.Settings, "Pengaturan", onClick = { go(Routes.SETTINGS) })
                Line()
                Entry(Icons.AutoMirrored.Rounded.HelpOutline, "Bantuan", onClick = { go(Routes.HELP) })
            }
            OutlinedButton({ dialog = "logout" }, Modifier.fillMaxWidth().height(50.dp), shape = MaterialTheme.shapes.medium) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                Text("Keluar", Modifier.padding(start = 8.dp))
            }
        }
        when (dialog) {
            "email" -> {
                var email by remember { mutableStateOf(p.emailKontak) }
                FormDialog("Email kontak", busy, { vm.changeEmail(email) { dialog = "" } }, { dialog = "" }) {
                    OutlinedTextField(email, { email = it }, singleLine = true, label = { Text("Alamat email") })
                }
            }
            "password" -> {
                var a by remember { mutableStateOf("") }
                var b by remember { mutableStateOf("") }
                var c by remember { mutableStateOf("") }
                FormDialog("Ganti kata sandi", busy, { vm.changePassword(a, b, c) { dialog = "" } }, { dialog = "" }) {
                    val hidden = PasswordVisualTransformation()
                    OutlinedTextField(a, { a = it }, singleLine = true, label = { Text("Kata sandi saat ini") }, visualTransformation = hidden)
                    OutlinedTextField(b, { b = it }, singleLine = true, label = { Text("Kata sandi baru") }, visualTransformation = hidden, supportingText = { Text("Minimal 8 karakter dengan huruf besar, angka, dan simbol") })
                    OutlinedTextField(c, { c = it }, singleLine = true, label = { Text("Ulangi kata sandi baru") }, visualTransformation = hidden)
                }
            }
            "logout" -> AlertDialog(
                { dialog = "" }, { TextButton({ dialog = ""; app.logout() }) { Text("Keluar") } },
                dismissButton = { TextButton({ dialog = "" }) { Text("Batal") } }, title = { Text("Keluar dari akun?") },
                text = { Text(if (queue.isEmpty()) "HP ini tetap terikat ke akun Anda." else "Ada ${queue.size} kiriman di antrean. Kiriman baru terkirim setelah Anda masuk lagi.") },
            )
        }
    }
}

@Composable
private fun FormDialog(title: String, busy: Boolean, onSave: () -> Unit, onClose: () -> Unit, content: @Composable () -> Unit) = AlertDialog(
    onClose, { TextButton(onSave, enabled = !busy) { Text("Simpan") } },
    dismissButton = { TextButton(onClose, enabled = !busy) { Text("Batal") } }, title = { Text(title) },
    text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { content() } },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(app: AppViewModel, onBack: () -> Unit) {
    val prefs by app.preferences.collectAsStateWithLifecycle()
    val queue by app.queue.collectAsStateWithLifecycle()
    val update by app.update.collectAsStateWithLifecycle()
    val busy by app.busy.collectAsStateWithLifecycle()
    Messages(app.messages)
    Page("Pengaturan", onBack) { pad ->
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (queue.isNotEmpty()) {
                SectionTitle("Antrean kiriman")
                queue.forEach { QueueItem(it, busy, { app.retry(it.id) }, { app.discard(it.id) }) }
            }
            SectionTitle("Tampilan")
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("SYSTEM" to "Sistem", "LIGHT" to "Terang", "DARK" to "Gelap").forEachIndexed { i, (k, v) ->
                    SegmentedButton(prefs.theme == k, { app.setPreferences { it.copy(theme = k) } }, SegmentedButtonDefaults.itemShape(i, 3)) { Text(v) }
                }
            }
            SectionTitle("Pengingat")
            Panel(padding = 0.dp) {
                Entry(Icons.Rounded.NotificationsNone, "Pengingat presensi", "Notifikasi sebelum jam masuk dan saat jam pulang", trailing = {
                    Switch(prefs.reminders, { v -> app.setPreferences { it.copy(reminders = v) } })
                })
                if (prefs.reminders) Row(Modifier.padding(start = 52.dp, end = 16.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 15, 30).forEach { m -> FilterChip(prefs.reminderMinutes == m, { app.setPreferences { it.copy(reminderMinutes = m) } }, { Text("$m menit") }) }
                }
            }
            SectionTitle("Aplikasi")
            Panel(padding = 0.dp) {
                Entry(Icons.Rounded.SystemUpdate, "Periksa pembaruan otomatis", trailing = {
                    Switch(prefs.autoCheckUpdate, { v -> app.setPreferences { it.copy(autoCheckUpdate = v) } })
                })
                Line()
                Entry(
                    Icons.Rounded.SystemUpdate, "Periksa sekarang",
                    when (val u = update) {
                        UpdateState.Checking -> "Memeriksa rilis terbaru"
                        UpdateState.UpToDate -> "Versi ${app.config.versionName} sudah terbaru"
                        is UpdateState.Available -> "Versi ${u.release.version} tersedia"
                        is UpdateState.Downloading -> "Mengunduh ${(u.progress * 100).toInt()}%"
                        is UpdateState.Ready -> "Siap dipasang"
                        is UpdateState.Failed -> u.message
                        UpdateState.Idle -> "Versi ${app.config.versionName}"
                    },
                    { app.checkUpdate() },
                )
            }
        }
    }
}

@Composable
private fun QueueItem(item: OutboxItem, busy: Boolean, onRetry: () -> Unit, onDiscard: () -> Unit) = Panel {
    val (title, at) = when (val p = item.payload) {
        is Payload.Punch -> (if (p.mode == PunchMode.IN) "Presensi masuk" else "Presensi pulang") to "${Clock.shortDate(p.recordDate)}, ${Clock.hhmm(p.atMillis)}"
        is Payload.Report -> "Aktivitas" to "${Clock.shortDate(p.recordDate)}, ${Clock.hhmm(p.atMillis)}"
        is Payload.Task -> p.title to Clock.shortDate(p.recordDate)
        is Payload.Leave -> p.typeName to Clock.shortDate(p.startDate)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(if (item.rejection == null) Icons.Rounded.CloudUpload else Icons.Rounded.ErrorOutline, null, tint = if (item.rejection == null) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(at, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.rejection?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        TextButton(onRetry, enabled = !busy) { Text("Kirim") }
        if (item.rejection != null) TextButton(onDiscard, enabled = !busy) { Text("Hapus") }
    }
}

private val FAQ = listOf(
    "Mengapa presensi saya ditolak karena lokasi?" to "Presensi hanya diterima di dalam radius lokasi kerja dengan akurasi GPS maksimal 100 m. Nyalakan lokasi presisi, pindah ke area terbuka, lalu tunggu beberapa detik.",
    "Lokasi palsu terdeteksi padahal saya tidak memakainya" to "Hapus aplikasi fake GPS dan matikan pilihan aplikasi lokasi palsu di Opsi Pengembang. Tunggu 15 detik, lalu coba lagi.",
    "Foto tidak terambil otomatis" to "Hadapkan wajah lurus di dalam bingkai dengan cahaya cukup, lalu kedipkan mata satu kali. Lepas masker dan kacamata gelap.",
    "Bagaimana kalau tidak ada internet?" to "Presensi tetap bisa dilakukan. Data disimpan di HP dan dikirim otomatis saat online dengan jam pengambilan foto. Setelah HP dinyalakan ulang, aplikasi perlu terhubung internet sekali untuk mencocokkan waktu.",
    "Mengapa tidak bisa presensi pulang?" to "Bila admin mewajibkan laporan aktivitas, catat aktivitas terakhir terlebih dahulu. Periksa juga jam buka presensi pulang di menu Jadwal.",
    "Saya ganti HP" to "Satu akun hanya untuk satu HP. Minta admin mereset perangkat pada data pegawai, lalu masuk dari HP baru.",
    "Lupa kata sandi" to "Hubungi admin instansi untuk mendapatkan kata sandi baru.",
)

@Composable
fun HelpScreen(onBack: () -> Unit) = Page("Bantuan", onBack) { pad ->
    var open by rememberSaveable { mutableStateOf(-1) }
    LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(FAQ.size) { i ->
            Panel(onClick = { open = if (open == i) -1 else i }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(FAQ[i].first, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    Icon(Icons.Rounded.ExpandMore, null, Modifier.rotate(if (open == i) 180f else 0f))
                }
                AnimatedVisibility(open == i) { Text(FAQ[i].second, Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(app: AppViewModel) {
    val state by app.update.collectAsStateWithLifecycle()
    val dismissed by app.updateDismissed.collectAsStateWithLifecycle()
    val release = when (val s = state) {
        is UpdateState.Available -> s.release
        is UpdateState.Downloading -> s.release
        is UpdateState.Ready -> s.release
        is UpdateState.Failed -> s.release
        else -> null
    }
    if (release == null || dismissed) return
    ModalBottomSheet({ app.updateDismissed.value = true }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("JANAKA ${release.version}", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Versi Anda ${app.config.versionName}" + if (release.sizeBytes > 0) " · unduhan ${release.sizeBytes / 1_048_576} MB" else "",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (release.notes.isNotBlank()) Column(Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) { Text(release.notes, style = MaterialTheme.typography.bodyMedium) }
            when (val s = state) {
                is UpdateState.Downloading -> {
                    LinearProgressIndicator({ s.progress }, Modifier.fillMaxWidth())
                    Text("Mengunduh ${(s.progress * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
                }
                is UpdateState.Ready -> PrimaryButton("Pasang sekarang", app::installUpdate, icon = Icons.Rounded.SystemUpdate)
                is UpdateState.Failed -> {
                    Banner("Pembaruan gagal", s.message, Tone.ERROR, Icons.Rounded.ErrorOutline)
                    PrimaryButton("Unduh ulang", app::downloadUpdate)
                }
                else -> PrimaryButton("Unduh dan pasang", app::downloadUpdate, icon = Icons.Rounded.SystemUpdate)
            }
        }
    }
}
