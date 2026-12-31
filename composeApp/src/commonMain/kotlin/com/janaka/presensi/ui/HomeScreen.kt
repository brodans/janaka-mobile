package com.janaka.presensi.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.PunchState
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Ring
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.LocalStatusColors
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(app: AppViewModel, bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: HomeViewModel = koinViewModel()
    val info: InfoViewModel = koinViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val infos by vm.infos.collectAsStateWithLifecycle()
    val notices by info.notices.collectAsStateWithLifecycle()
    val queue by app.queue.collectAsStateWithLifecycle()
    val update by app.update.collectAsStateWithLifecycle()
    val notify = rememberPermissions(AppPermission.NOTIFICATIONS)
    LaunchedEffect(Unit) { if (!notify.granted && !notify.permanentlyDenied) notify.launch() }

    Scaffold(
        bottomBar = bottom, containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { pad ->
        val s = state ?: return@Scaffold LoadingBox(Modifier.padding(pad))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 12.dp)) {
            item { Hero(s, vm, notices.count { !it.read }, go) }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Spacer(Modifier.height(4.dp))
                    if (s.settings.maintenanceMode) {
                        Banner("Pemeliharaan sistem", s.settings.maintenanceMessage.ifBlank { "Aplikasi sedang dalam pemeliharaan." }, Tone.WARNING, Icons.Rounded.Build)
                    }
                    if (s.settings.mustUpdate(app.config.versionName)) {
                        Banner("Pembaruan wajib", "Presensi membutuhkan versi ${s.settings.minVersion}.", Tone.ERROR, Icons.Rounded.SystemUpdate, "Perbarui sekarang") { app.checkUpdate() }
                    } else (update as? UpdateState.Available)?.let {
                        Banner("Versi ${it.release.version} tersedia", "Perbarui langsung dari aplikasi.", Tone.INFO, Icons.Rounded.SystemUpdate, "Lihat pembaruan") { app.updateDismissed.value = false }
                    }
                    val failed = queue.count { it.rejection != null }
                    if (queue.isNotEmpty()) {
                        Banner(
                            if (failed > 0) "$failed kiriman ditolak" else "${queue.size} kiriman menunggu jaringan",
                            if (failed > 0) "Buka Pengaturan untuk melihat alasannya." else "Data tersimpan di HP dan terkirim otomatis saat online.",
                            if (failed > 0) Tone.ERROR else Tone.WARNING, Icons.Rounded.CloudUpload, "Lihat antrean",
                        ) { go(Routes.SETTINGS) }
                    }
                    s.greeting?.let { Banner("Ucapan hari ini", it, Tone.INFO, Icons.Rounded.Campaign) }
                }
            }
            item { Menu(s, go) }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    SectionTitle("Bulan ini", "Lihat rekap") { go(Routes.RECAP) }
                    Panel(onClick = { go(Routes.RECAP) }) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Ring(s.recap.percent, Modifier.size(88.dp))
                            Spacer(Modifier.width(20.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row {
                                    Metric("${s.recap.present}", "Hadir", Modifier.weight(1f))
                                    Metric("${s.recap.leave}", "Izin", Modifier.weight(1f))
                                }
                                Row {
                                    Metric("${s.recap.lateDays}", "Terlambat", Modifier.weight(1f), LocalStatusColors.current.warning)
                                    Metric("${s.recap.absent}", "Alpa", Modifier.weight(1f), MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            if (infos.isNotEmpty()) item {
                Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle("Informasi", "Semua") { go(Routes.INFO) }
                    infos.take(2).forEach { i ->
                        Panel(onClick = { go(Routes.INFO) }) {
                            Text(i.judul, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(plainText(i.isi), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            item { Column(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) { SectionTitle("5 hari terakhir", "Riwayat") { go(Routes.HISTORY) } } }
            items(s.recent, key = { it.day }) { DayRow(it, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }
        }
    }
}

private fun greetingFor(hour: Int) = when (hour) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

@Composable
private fun Hero(s: HomeState, vm: HomeViewModel, unread: Int, go: (String) -> Unit) {
    val now by vm.now.collectAsStateWithLifecycle()
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Brush.linearGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep))).clipToBounds(),
    ) {
        Image(painterResource(Res.drawable.logo_janaka), null, Modifier.align(Alignment.TopEnd).offset(x = 46.dp, y = 34.dp).size(230.dp).alpha(0.10f))
        Column(Modifier.statusBarsPadding().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(s.profile.displayName, s.profile.photoUrl, 46.dp, Modifier.clickable { go(Routes.PROFILE) })
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(greetingFor(Clock.local(now).hour), color = Brand.GoldSoft, style = MaterialTheme.typography.bodySmall)
                    Text(s.profile.displayName, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton({ go(Routes.NOTICES) }) {
                    BadgedBox({ if (unread > 0) Badge { Text("$unread") } }) { Icon(Icons.Rounded.Notifications, "Notifikasi", tint = Color.White) }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text(Clock.hhmmss(now), color = Color.White, style = MaterialTheme.typography.displayMedium.merge(TextStyle(fontFeatureSettings = "tnum")))
            Text(Clock.longDate(s.today), color = Brand.Cream, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(12.dp))
            HeroLine(
                Icons.Rounded.CalendarMonth,
                s.schedule.shift?.let { "${it.name} · ${it.startTime}–${it.endTime}" } ?: s.schedule.note.ifBlank { "Tidak ada jadwal" },
            )
            HeroLine(Icons.Rounded.LocationOn, s.zone?.name ?: "Lokasi kerja belum diatur")
            Spacer(Modifier.height(16.dp))
            val shown = (s.punch as? PunchState.CanCheckOut)?.attendance ?: s.attendance
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeBox(Icons.AutoMirrored.Rounded.Login, "Masuk", shown?.checkInTime.orEmpty(), Modifier.weight(1f))
                TimeBox(Icons.AutoMirrored.Rounded.Logout, "Pulang", shown?.checkOutTime.orEmpty(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Box(Modifier.padding(end = 8.dp)) {
                when (s.punch) {
                    is PunchState.CanCheckIn -> PrimaryButton("Presensi masuk", { go(Routes.PUNCH) }, icon = Icons.Rounded.CameraAlt, gold = true)
                    is PunchState.CanCheckOut -> PrimaryButton("Presensi pulang", { go(Routes.PUNCH) }, icon = Icons.Rounded.CameraAlt, gold = true)
                    is PunchState.Done -> Row(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).background(Color(0x3323C58A)).padding(15.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.CheckCircle, null, Modifier.size(20.dp), tint = Color(0xFF7FE0B4))
                        Spacer(Modifier.width(8.dp))
                        Text("Presensi hari ini lengkap", color = Color.White, style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroLine(icon: ImageVector, text: String) = Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, Modifier.size(17.dp), tint = Brand.Gold)
    Spacer(Modifier.width(8.dp))
    Text(text, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun TimeBox(icon: ImageVector, label: String, time: String, modifier: Modifier) = Row(
    modifier.clip(MaterialTheme.shapes.medium).background(Color(0x1AFFFFFF)).border(1.dp, Color(0x26FFFFFF), MaterialTheme.shapes.medium).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Icon(icon, null, Modifier.size(20.dp), tint = Brand.Gold)
    Spacer(Modifier.width(10.dp))
    Column {
        Text(label, color = Brand.Cream, style = MaterialTheme.typography.labelSmall)
        Text(time.ifBlank { "--:--" }, color = Color.White, style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun Menu(s: HomeState, go: (String) -> Unit) {
    val entries = buildList {
        if (s.settings.activity.enabled) add(Triple(Icons.Rounded.Work, "Aktivitas", Routes.ACTIVITY))
        add(Triple(Icons.Rounded.CalendarMonth, "Jadwal", Routes.SCHEDULE))
        add(Triple(Icons.Rounded.Assessment, "Rekap", Routes.RECAP))
        add(Triple(Icons.Rounded.Map, "Lokasi", Routes.ZONE))
        add(Triple(Icons.Rounded.Campaign, "Informasi", Routes.INFO))
        add(Triple(Icons.Rounded.Settings, "Pengaturan", Routes.SETTINGS))
        add(Triple(Icons.AutoMirrored.Rounded.HelpOutline, "Bantuan", Routes.HELP))
    }
    Column(Modifier.padding(horizontal = 12.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (icon, label, route) ->
                    Column(
                        Modifier.weight(1f).clip(MaterialTheme.shapes.medium).clickable { go(route) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                            Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        Text(label, Modifier.padding(top = 6.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, fontWeight = FontWeight.Medium)
                    }
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
