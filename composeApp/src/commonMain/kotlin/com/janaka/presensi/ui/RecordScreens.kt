package com.janaka.presensi.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Attendance
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Ring
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.colors
import org.koin.compose.viewmodel.koinViewModel

fun DayRecap.tone(): Tone = when {
    status == DayStatus.ALPA -> Tone.ERROR
    status == DayStatus.HADIR && (late > 0 || early > 0 || missingCheckOut) -> Tone.WARNING
    status == DayStatus.HADIR -> Tone.SUCCESS
    status == DayStatus.LIBUR || status == DayStatus.BELUM -> Tone.NEUTRAL
    else -> Tone.INFO
}

fun DayRecap.label(): String = when {
    status == DayStatus.HADIR && late > 0 -> "Terlambat"
    status == DayStatus.HADIR && early > 0 -> "Pulang cepat"
    status == DayStatus.HADIR && missingCheckOut -> "Tanpa pulang"
    status == DayStatus.ALPA -> "Alpa"
    status == DayStatus.KENDALA -> "Kendala"
    else -> status.label
}

@Composable
fun DayRow(d: DayRecap, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) = Panel(modifier, onClick, 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val (fg, bg) = d.tone().colors()
        Column(
            Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(bg), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Text(d.day.takeLast(2).trimStart('0'), color = fg, style = MaterialTheme.typography.titleMedium)
            Text(Clock.weekdayShort(d.day), color = fg, style = MaterialTheme.typography.labelSmall)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (d.checkIn.isBlank() && d.checkOut.isBlank()) d.note.ifBlank { d.status.label } else "${d.checkIn.ifBlank { "--:--" }} – ${d.checkOut.ifBlank { "--:--" }}",
                style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                d.shift?.let { "${it.name} · ${it.startTime}–${it.endTime}" } ?: "Tidak ada jadwal",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Pill(d.label(), d.tone())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var open by remember { mutableStateOf<DayRecap?>(null) }
    var openActivity by remember { mutableStateOf<Activity?>(null) }

    Page("Riwayat", bottom = bottom, actions = {
        IconButton({ go(Routes.ACTIVITY) }) { Icon(Icons.Rounded.Add, "Catat aktivitas") }
    }) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            PrimaryTabRow(tab, containerColor = MaterialTheme.colorScheme.background) {
                listOf("Presensi", "Aktivitas").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
            }
            val s = state?.takeIf { it.month == month }
            MonthPicker(month, s == null || month < s.today.take(7), vm::move)
            if (s == null) return@Column LoadingBox()
            val list = PaddingValues(start = 16.dp, end = 16.dp, bottom = pad.calculateBottomPadding() + 12.dp)
            if (tab == 0) {
                val days = s.recap.days.filter { it.day <= s.today }.reversed()
                if (days.isEmpty()) EmptyState(Icons.Rounded.EventBusy, "Belum ada data", "Bulan ini belum berjalan.")
                LazyColumn(Modifier.fillMaxSize(), contentPadding = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(days, key = { it.day }) { DayRow(it) { open = it } }
                }
            } else {
                if (s.activities.isEmpty()) EmptyState(Icons.Rounded.WorkOutline, "Belum ada aktivitas", "Tekan tombol tambah untuk mencatat aktivitas kerja.")
                LazyColumn(Modifier.fillMaxSize(), contentPadding = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(s.activities, key = { it.id }) { ActivityRow(it) { openActivity = it } }
                }
            }
        }
    }
    open?.let { d ->
        ModalBottomSheet({ open = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) { DayDetail(d, state?.rows?.get(d.day)) }
    }
    openActivity?.let { a ->
        ModalBottomSheet({ openActivity = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp)) {
                Text(Clock.longDate(a.recordDate), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                Photo(a.photoUrl, "Foto aktivitas")
                Text(a.note, Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                InfoRow("Jam", a.time)
                InfoRow("Alamat", a.address)
                InfoRow("Verifikasi", activityStatus(a.status).first)
            }
        }
    }
}

private fun activityStatus(s: String): Pair<String, Tone> = when (s) {
    "APPROVED", "DISETUJUI" -> "Disetujui" to Tone.SUCCESS
    "REJECTED", "DITOLAK" -> "Ditolak" to Tone.ERROR
    "QUEUED" -> "Antrean" to Tone.WARNING
    "FAILED" -> "Gagal kirim" to Tone.ERROR
    else -> "Menunggu" to Tone.NEUTRAL
}

@Composable
private fun ActivityRow(a: Activity, onClick: () -> Unit) = Panel(onClick = onClick, padding = 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(52.dp).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.WorkOutline, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            if (a.photoUrl.isNotBlank()) AsyncImage(a.photoUrl, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(a.note.ifBlank { "Tanpa uraian" }, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${Clock.shortDate(a.recordDate)} · ${a.time}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        activityStatus(a.status).let { Pill(it.first, it.second) }
    }
}

@Composable
private fun Photo(url: String, label: String) {
    if (url.isBlank()) return
    AsyncImage(
        url, label, Modifier.fillMaxWidth().aspectRatio(3f / 4f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceVariant),
        contentScale = ContentScale.Fit,
    )
}

@Composable
private fun DayDetail(d: DayRecap, a: Attendance?) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 20.dp),
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(Clock.longDate(d.day), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        Pill(d.label(), d.tone())
    }
    Spacer(Modifier.height(12.dp))
    InfoRow("Jadwal", d.shift?.let { "${it.name}, ${it.startTime}–${it.endTime}" } ?: d.note)
    InfoRow("Keterangan", d.note)
    if (d.late > 0) InfoRow("Terlambat", Clock.duration(d.late))
    if (d.early > 0) InfoRow("Pulang cepat", Clock.duration(d.early))
    if (d.workMinutes > 0) InfoRow("Lama kerja", Clock.duration(d.workMinutes))
    if (a != null) {
        InfoRow("Lokasi kerja", a.zoneName)
        PunchDetail("Masuk", a.checkInTime, a.checkInAddress, a.checkInDistance, a.checkInPhotoUrl)
        PunchDetail("Pulang", a.checkOutTime, a.checkOutAddress, a.checkOutDistance, a.checkOutPhotoUrl)
    }
}

@Composable
private fun PunchDetail(title: String, time: String, address: String, distance: Double?, photo: String) {
    if (time.isBlank()) return
    HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
    Text("$title pukul $time", style = MaterialTheme.typography.titleMedium)
    InfoRow("Alamat", address)
    InfoRow("Jarak", distance?.let(Geo::formatDistance).orEmpty())
    Photo(photo, "Foto $title")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Jadwal kerja", onBack) { pad ->
        val s = state?.takeIf { it.month == month } ?: return@Page LoadingBox(Modifier.padding(pad))
        val selected = picked?.takeIf { it.startsWith(month) } ?: s.today.takeIf { it.startsWith(month) } ?: "$month-01"
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
            MonthPicker(month, true, vm::move)
            Panel(padding = 12.dp) {
                Row { listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
                Spacer(Modifier.height(6.dp))
                val cells = List(Clock.isoWeekday("$month-01") - 1) { null } + s.recap.days
                cells.chunked(7).forEach { week ->
                    Row {
                        week.forEach { d -> Box(Modifier.weight(1f).aspectRatio(0.86f), contentAlignment = Alignment.Center) { if (d != null) Cell(d, d.day == selected, d.day == s.today) { picked = d.day } } }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val plan = Schedule.of(selected, s.schedule)
            Panel {
                Text(Clock.longDate(selected), style = MaterialTheme.typography.titleMedium)
                val shift = plan.shift
                if (shift == null) Text(plan.note, Modifier.padding(top = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else {
                    InfoRow("Jam kerja", listOf(shift.name, plan.note).filter { it.isNotBlank() }.distinct().joinToString(" · "))
                    InfoRow("Masuk", window(shift.startTime, shift.checkInOpensBefore, shift.checkInClosesAfter))
                    InfoRow("Pulang", window(shift.endTime, shift.checkOutOpensBefore, shift.checkOutClosesAfter))
                    InfoRow("Toleransi terlambat", "${shift.lateThresholdMinutes} menit")
                }
            }
        }
    }
}

private fun window(time: String, before: Int?, after: Int?): String {
    val m = Clock.toMinutes(time) ?: return time
    return if (before == null || after == null) time else "$time (dibuka ${Clock.fromMinutes(m - before)}–${Clock.fromMinutes(m + after)})"
}

@Composable
private fun Cell(d: DayRecap, selected: Boolean, today: Boolean, onClick: () -> Unit) {
    val (fg, _) = d.tone().colors()
    Column(
        Modifier.fillMaxSize().padding(2.dp).clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .then(if (today) Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small) else Modifier)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Text(
            d.day.takeLast(2).trimStart('0'), style = MaterialTheme.typography.titleSmall, fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
            color = if (d.shift == null) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.onSurface,
        )
        Box(Modifier.padding(top = 4.dp).size(6.dp).clip(CircleShape).background(if (d.shift == null || d.status == DayStatus.BELUM) Color.Transparent else fg))
    }
}

@Composable
fun RecapScreen(onBack: () -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    Messages(vm.messages)
    Page("Rekap bulanan", onBack) { pad ->
        val s = state?.takeIf { it.month == month } ?: return@Page LoadingBox(Modifier.padding(pad))
        val r = s.recap
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            MonthPicker(month, month < s.today.take(7), vm::move)
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(r.percent, Modifier.size(104.dp))
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                        Text("${r.workDays - r.absent} dari ${r.workDays} hari kerja yang sudah berjalan", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            val rows = listOf(
                "Hadir" to "${r.present}", "Izin dan cuti" to "${r.leave}", "Kendala atau kegiatan" to "${r.exempt}", "Alpa" to "${r.absent}",
                "Hari terlambat" to "${r.lateDays}", "Pulang cepat" to "${r.earlyDays}",
                "Total terlambat" to Clock.duration(r.lateMinutes), "Total jam kerja" to Clock.duration(r.workMinutes),
            )
            Panel {
                rows.chunked(2).forEachIndexed { i, pair ->
                    if (i > 0) HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Row { pair.forEach { (label, value) -> Metric(value, label, Modifier.weight(1f)) } }
                }
            }
            PrimaryButton("Bagikan rekap PDF", vm::share, busy = busy, icon = Icons.Rounded.PictureAsPdf)
            Text(
                "Dihitung dengan aturan yang sama seperti laporan admin. Laporan resmi tetap dari dashboard.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
