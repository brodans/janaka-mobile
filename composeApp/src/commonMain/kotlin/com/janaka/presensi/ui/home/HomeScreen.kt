package com.janaka.presensi.ui.home

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.SystemUpdate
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.Info
import com.janaka.presensi.domain.NetworkState
import com.janaka.presensi.domain.PunchState
import com.janaka.presensi.domain.RichText
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.UpdateState
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.DayRow
import com.janaka.presensi.ui.components.LocalSnackbar
import com.janaka.presensi.ui.components.Meter
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Refreshable
import com.janaka.presensi.ui.components.Ring
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.colors
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.team.ApprovalViewModel
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun HomeScreen(
    app: AppViewModel,
    onHeroVisible: (Boolean) -> Unit,
    bottom: @Composable () -> Unit,
    go: (String) -> Unit,
) {
    val vm: HomeViewModel = koinViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val infos by vm.infos.collectAsStateWithLifecycle()
    val unread by vm.unread.collectAsStateWithLifecycle()
    val network by app.network.collectAsStateWithLifecycle()
    val list = rememberLazyListState()
    val barHeight = WindowInsets.statusBars.getTop(LocalDensity.current)
    val heroVisible by
        remember(list, barHeight) {
            derivedStateOf {
                val hero = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "kepala" }
                if (hero == null) list.firstVisibleItemIndex == 0
                else hero.offset + hero.size > barHeight
            }
        }
    LaunchedEffect(heroVisible) { onHeroVisible(heroVisible) }

    Scaffold(
        bottomBar = bottom,
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { pad ->
        val s =
            state
                ?: return@Scaffold Column(Modifier.padding(bottom = pad.calculateBottomPadding())) {
                    Box(Modifier.fillMaxWidth().height(330.dp).clip(HERO).background(Brand.Navy))
                    Spacer(Modifier.height(20.dp))
                    SkeletonList(rows = 4)
                }
        Refreshable(app::refresh, Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                list,
                contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 12.dp),
            ) {
                item(key = "kepala") { Hero(s, vm.now, unread, network, go) }
                item(key = "pesan") { Alerts(s, app, go) }
                item(key = "menu") { QuickMenu(s, Modifier.reveal(0), go) }
                if (s.profile.isStaff) item(key = "tim") { StaffCard(Modifier.reveal(1), go) }
                item(key = "pekan") { WeekStrip(s, Modifier.reveal(2), go) }
                item(key = "bulan") { MonthCard(s, Modifier.reveal(3), go) }
                if (infos.isNotEmpty())
                    item(key = "info") { InfoStrip(infos, Modifier.reveal(4), go) }
                item(key = "judul") {
                    Box(Modifier.padding(horizontal = 16.dp).padding(top = 12.dp)) {
                        SectionTitle("Terakhir", "Riwayat") { go(Routes.HISTORY) }
                    }
                }
                items(s.recent, key = { it.day }) { d ->
                    DayRow(d, Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        go(Routes.day(d.day))
                    }
                }
            }
        }
        // Isi yang digulir tidak boleh bercampur dengan jam dan ikon sistem.
        val cover by animateFloatAsState(if (heroVisible) 0f else 1f)
        Box(
            Modifier.fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .graphicsLayer { alpha = cover }
                .background(MaterialTheme.colorScheme.background)
        )
    }
}

private val HERO = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp)

@Composable
private fun Alerts(s: HomeState, app: AppViewModel, go: (String) -> Unit) =
    Column(
        Modifier.padding(horizontal = 16.dp).padding(top = 14.dp).animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val queue by app.queue.collectAsStateWithLifecycle()
        val update by app.update.collectAsStateWithLifecycle()
        if (s.settings.maintenanceMode)
            Banner(
                "Pemeliharaan sistem",
                s.settings.maintenanceMessage.ifBlank { "Aplikasi sedang dalam pemeliharaan." },
                Tone.WARNING,
                Icons.Rounded.Build,
            )
        if (s.settings.mustUpdate(app.config.versionName)) {
            Banner(
                "Pembaruan wajib",
                "Presensi membutuhkan versi ${s.settings.minVersion}.",
                Tone.ERROR,
                Icons.Rounded.SystemUpdate,
                "Perbarui sekarang",
            ) {
                app.checkUpdate()
            }
        } else
            (update as? UpdateState.Available)?.let {
                Banner(
                    "Versi ${it.release.version} tersedia",
                    "Perbarui langsung dari aplikasi.",
                    Tone.INFO,
                    Icons.Rounded.SystemUpdate,
                    "Lihat pembaruan",
                ) {
                    app.updateDismissed.value = false
                }
            }
        val failed = queue.count { it.rejection != null }
        if (queue.isNotEmpty())
            Banner(
                if (failed > 0) "$failed kiriman ditolak"
                else "${queue.size} kiriman menunggu jaringan",
                if (failed > 0) "Buka antrean untuk melihat alasannya."
                else "Data tersimpan di HP dan terkirim otomatis saat online.",
                if (failed > 0) Tone.ERROR else Tone.WARNING,
                Icons.Rounded.CloudUpload,
                "Lihat antrean",
            ) {
                go(Routes.OUTBOX)
            }
        s.greeting?.let { Banner("Ucapan hari ini", it, Tone.INFO, Icons.Rounded.Campaign) }
    }

/** Hanya teks jam yang disusun ulang setiap detik. */
@Composable
private fun LiveClock(now: StateFlow<Long>) {
    val millis by now.collectAsStateWithLifecycle()
    Text(
        Clock.hhmmss(millis),
        color = Color.White,
        style =
            MaterialTheme.typography.displayMedium.merge(TextStyle(fontFeatureSettings = "tnum")),
    )
}

@Composable
private fun Hero(
    s: HomeState,
    now: StateFlow<Long>,
    unread: Int,
    network: NetworkState,
    go: (String) -> Unit,
) {
    Box(
        Modifier.fillMaxWidth()
            .clip(HERO)
            .background(Brush.linearGradient(listOf(Brand.NavySoft, Brand.Navy, Brand.NavyDeep)))
    ) {
        Image(
            painterResource(Res.drawable.logo_janaka),
            null,
            Modifier.align(Alignment.TopEnd).offset(46.dp, 34.dp).size(230.dp).alpha(0.10f),
        )
        Column(
            Modifier.statusBarsPadding()
                .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(
                    s.profile.displayName,
                    s.profile.photoUrl,
                    46.dp,
                    Modifier.clickable(onClickLabel = "Buka profil") { go(Routes.PROFILE) },
                )
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    val hour by
                        remember(now) { now.map { Clock.local(it).hour }.distinctUntilChanged() }
                            .collectAsStateWithLifecycle(Clock.local(now.value).hour)
                    Text(
                        Clock.greeting(hour),
                        color = Brand.GoldSoft,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        s.profile.displayName,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton({ go(Routes.NOTICES) }) {
                    BadgedBox({ if (unread > 0) Badge { Text("$unread") } }) {
                        Icon(Icons.Rounded.Notifications, "Notifikasi", tint = Color.White)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            LiveClock(now)
            Text(
                Clock.longDate(s.today),
                color = Brand.Cream,
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(12.dp))
            HeroLine(
                Icons.Rounded.CalendarMonth,
                s.schedule.shift?.let { "${it.name} · ${it.startTime}–${it.endTime}" }
                    ?: s.schedule.note.ifBlank { "Tidak ada jadwal" },
            )
            HeroLine(Icons.Rounded.LocationOn, s.zone?.name ?: "Lokasi kerja belum diatur")
            HeroLine(
                network.kind.icon(),
                if (network.online) "Tersambung lewat ${network.kind.label}"
                else "Tanpa internet, data disimpan di HP",
            )
            Spacer(Modifier.height(16.dp))
            val shown = (s.punch as? PunchState.CanCheckOut)?.attendance ?: s.attendance
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeBox(
                    Icons.AutoMirrored.Rounded.Login,
                    "Masuk",
                    shown?.checkInTime.orEmpty(),
                    Modifier.weight(1f),
                )
                TimeBox(
                    Icons.AutoMirrored.Rounded.Logout,
                    "Pulang",
                    shown?.checkOutTime.orEmpty(),
                    Modifier.weight(1f),
                )
            }
            WorkProgress(s, now)
            Spacer(Modifier.height(14.dp))
            Box(Modifier.padding(end = 8.dp)) {
                when (s.punch) {
                    is PunchState.CanCheckIn ->
                        PrimaryButton(
                            "Presensi masuk",
                            { go(Routes.PUNCH) },
                            icon = Icons.Rounded.CameraAlt,
                            gold = true,
                        )
                    is PunchState.CanCheckOut ->
                        PrimaryButton(
                            "Presensi pulang",
                            { go(Routes.PUNCH) },
                            icon = Icons.Rounded.CameraAlt,
                            gold = true,
                        )
                    is PunchState.Done ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .background(Color(0x3323C58A))
                                .padding(15.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                null,
                                Modifier.size(20.dp),
                                tint = Color(0xFF7FE0B4),
                            )
                            Text(
                                "Presensi hari ini lengkap",
                                Modifier.padding(start = 8.dp),
                                color = Color.White,
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                }
            }
        }
    }
}

/** Sisa jam kerja, tampil setelah presensi masuk dan sebelum pulang. */
@Composable
private fun WorkProgress(s: HomeState, now: StateFlow<Long>) {
    val open = (s.punch as? PunchState.CanCheckOut)?.attendance ?: return
    val shift = s.schedule.shift ?: return
    if (open.recordDate != s.today) return
    val minute by
        remember(now) { now.map(Clock::minuteOfDay).distinctUntilChanged() }
            .collectAsStateWithLifecycle(Clock.minuteOfDay(now.value))
    val w = Schedule.window(shift)
    val left = w.end - minute
    Column(Modifier.padding(top = 14.dp, end = 8.dp)) {
        Meter(
            ((minute - w.start).toFloat() / (w.end - w.start)),
            color = Brand.Gold,
            height = 6.dp,
            track = Brand.Track,
        )
        Text(
            if (left > 0) "${Clock.duration(left)} lagi sampai jam pulang"
            else "Jam kerja selesai. Jangan lupa presensi pulang.",
            Modifier.padding(top = 6.dp),
            color = Brand.Cream,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

@Composable
private fun HeroLine(icon: ImageVector, text: String) =
    Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(17.dp), tint = Brand.Gold)
        Text(
            text,
            Modifier.padding(start = 8.dp),
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }

@Composable
private fun TimeBox(icon: ImageVector, label: String, time: String, modifier: Modifier) =
    Row(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(Color(0x1AFFFFFF))
            .border(1.dp, Color(0x26FFFFFF), MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = Brand.Gold)
        Column(Modifier.padding(start = 10.dp)) {
            Text(label, color = Brand.Cream, style = MaterialTheme.typography.labelSmall)
            Text(
                time.ifBlank { "--:--" },
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }

@Composable
private fun QuickMenu(s: HomeState, modifier: Modifier, go: (String) -> Unit) =
    Column(
        modifier.padding(horizontal = 12.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val shown =
            remember(s.profile.isStaff, s.settings.activity.enabled) {
                (services(s.profile, s.settings).filter { it.quick }.take(7) + ALL_SERVICES)
            }
        shown.chunked(4).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { ServiceIcon(it, Modifier.weight(1f)) { go(it.route) } }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }

@Composable
private fun StaffCard(modifier: Modifier, go: (String) -> Unit) {
    val vm: ApprovalViewModel = koinViewModel()
    val pending by vm.pending.collectAsStateWithLifecycle()
    Column(modifier.padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        SectionTitle("Admin instansi", "Kehadiran") { go(Routes.TEAM) }
        Panel(onClick = { go(Routes.APPROVAL) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.FactCheck,
                        null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(
                        if (pending.total == 0) "Tidak ada yang menunggu"
                        else "${pending.total} menunggu keputusan",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    MutedText(
                        "Izin ${pending.leave} · Aktivitas ${pending.activities} · Kegiatan ${pending.tasks} · Foto ${pending.photos}"
                    )
                }
                Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun WeekStrip(s: HomeState, modifier: Modifier, go: (String) -> Unit) =
    Column(modifier.padding(horizontal = 16.dp)) {
        SectionTitle("Pekan ini", "Jadwal") { go(Routes.SCHEDULE) }
        Panel(padding = 10.dp) {
            Row {
                s.week.forEach { d ->
                    val (fg, bg) = d.tone().colors()
                    val today = d.day == s.today
                    Column(
                        Modifier.weight(1f)
                            .clip(MaterialTheme.shapes.small)
                            .background(
                                if (today) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable(
                                enabled = d.day <= s.today,
                                onClickLabel = "Lihat ${Clock.longDate(d.day)}",
                            ) {
                                go(Routes.day(d.day))
                            }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MutedText(
                            Clock.weekdayShort(d.day),
                            style = MaterialTheme.typography.labelSmall,
                        )
                        Text(
                            d.day.takeLast(2).trimStart('0'),
                            Modifier.padding(vertical = 4.dp),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = if (today) FontWeight.ExtraBold else FontWeight.Medium,
                        )
                        Box(
                            Modifier.size(20.dp)
                                .clip(CircleShape)
                                .background(
                                    if (d.status == DayStatus.BELUM || d.status == DayStatus.LIBUR)
                                        MaterialTheme.colorScheme.surfaceVariant
                                    else bg
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            val icon =
                                when (d.tone()) {
                                    Tone.SUCCESS -> Icons.Rounded.Check
                                    Tone.WARNING -> Icons.Rounded.PriorityHigh
                                    Tone.ERROR -> Icons.Rounded.Close
                                    Tone.INFO -> Icons.Rounded.EventNote
                                    Tone.NEUTRAL -> null
                                }
                            if (icon != null) Icon(icon, d.label(), Modifier.size(13.dp), tint = fg)
                        }
                    }
                }
            }
        }
    }

@Composable
private fun MonthCard(s: HomeState, modifier: Modifier, go: (String) -> Unit) =
    Column(modifier.padding(horizontal = 16.dp).padding(top = 8.dp)) {
        SectionTitle("Bulan ini", "Lihat rekap") { go(Routes.RECAP) }
        Panel(onClick = { go(Routes.RECAP) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Ring(s.recap.percent, Modifier.size(88.dp))
                Column(
                    Modifier.padding(start = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row {
                        Metric("${s.recap.present}", "Hadir", Modifier.weight(1f))
                        Metric("${s.recap.leave + s.recap.exempt}", "Izin", Modifier.weight(1f))
                    }
                    Row {
                        Metric(
                            "${s.recap.lateDays}",
                            "Terlambat",
                            Modifier.weight(1f),
                            LocalStatusColors.current.warning,
                        )
                        Metric(
                            "${s.recap.absent}",
                            "Alpa",
                            Modifier.weight(1f),
                            MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }

@Composable
private fun InfoStrip(infos: List<Info>, modifier: Modifier, go: (String) -> Unit) =
    Column(modifier.padding(top = 12.dp)) {
        Box(Modifier.padding(horizontal = 16.dp)) {
            SectionTitle("Informasi", "Semua") { go(Routes.INFO) }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(infos.take(6), key = { it.id }) { i ->
                Panel(Modifier.width(272.dp).height(132.dp), { go(Routes.info(i.id)) }) {
                    Pill(
                        if (i.prioritas == "MENDESAK") "Mendesak"
                        else if (i.jenis == "PANDUAN") "Panduan" else "Pengumuman",
                        if (i.prioritas == "MENDESAK") Tone.ERROR else Tone.NEUTRAL,
                    )
                    Text(
                        i.judul,
                        Modifier.padding(top = 8.dp),
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    MutedText(
                        remember(i.isi) { RichText.plain(i.isi).replace('\n', ' ') },
                        Modifier.padding(top = 2.dp),
                        maxLines = 1,
                    )
                }
            }
        }
    }
