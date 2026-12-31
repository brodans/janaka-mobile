package com.janaka.presensi.ui.records

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.Shift
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.ActivityRow
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Photo
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PositionMap
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.StatusPill
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.performance.TaskRow
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlin.math.max
import kotlin.math.min
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun DayDetailScreen(day: String, onBack: () -> Unit, go: (String) -> Unit) {
    val vm: DayDetailViewModel = koinViewModel(key = day) { parametersOf(day) }
    val state by vm.state.collectAsStateWithLifecycle()
    Page("Detail presensi", onBack) { pad ->
        val s = state ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { Summary(s.recap, Modifier.reveal(0)) }
            val a = s.attendance
            if (a != null && a.checkInTime.isNotBlank())
                item {
                    PunchCard(
                        "Presensi masuk",
                        Icons.AutoMirrored.Rounded.Login,
                        a.checkInTime,
                        a.checkInAddress,
                        a.checkInDistance,
                        a.checkInRadius,
                        a.checkInAccuracy,
                        a.checkInLat,
                        a.checkInLng,
                        a.checkInPhotoUrl,
                        s.zone,
                        Modifier.reveal(1),
                    )
                }
            if (a != null && a.checkOutTime.isNotBlank())
                item {
                    PunchCard(
                        "Presensi pulang",
                        Icons.AutoMirrored.Rounded.Logout,
                        a.checkOutTime,
                        a.checkOutAddress,
                        a.checkOutDistance,
                        a.checkInRadius,
                        a.checkOutAccuracy,
                        a.checkOutLat,
                        a.checkOutLng,
                        a.checkOutPhotoUrl,
                        s.zone,
                        Modifier.reveal(2),
                    )
                }
            if (a == null && s.recap.status == DayStatus.ALPA)
                item {
                    Banner(
                        "Tidak ada presensi",
                        "Bila Anda bertugas atau mengalami kendala teknis, hubungi admin instansi.",
                        Tone.WARNING,
                        Icons.Rounded.ReportProblem,
                    )
                }
            if (s.activities.isNotEmpty() || s.tasks.isNotEmpty())
                item { SectionTitle("Pekerjaan hari ini") }
            items(s.activities, key = { it.id }) { x ->
                ActivityRow(x) { go(Routes.activity(x.recordDate, x.id)) }
            }
            items(s.tasks, key = { it.id }) { TaskRow(it) {} }
        }
    }
}

@Composable
private fun Summary(d: DayRecap, modifier: Modifier) =
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                Clock.longDate(d.day),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
            )
            Pill(d.label(), d.tone())
        }
        MutedText(
            d.shift?.let { "${it.name}, ${it.startTime}–${it.endTime}" } ?: d.note,
            Modifier.padding(top = 4.dp),
            MaterialTheme.typography.bodyMedium,
        )
        val shift = d.shift
        val start = Clock.toMinutes(d.checkIn)
        if (shift != null && start != null) {
            Spacer(Modifier.height(14.dp))
            DayTimeline(
                shift,
                start,
                Clock.toMinutes(d.checkOut)?.let { if (it < start) it + 1440 else it },
            )
        }
        Spacer(Modifier.height(14.dp))
        Row {
            Metric(
                if (d.workMinutes > 0) Clock.duration(d.workMinutes) else "—",
                "Lama kerja",
                Modifier.weight(1f),
            )
            Metric(
                if (d.late > 0) "${d.late} mnt" else "—",
                "Terlambat",
                Modifier.weight(1f),
                if (d.late > 0) LocalStatusColors.current.warning
                else MaterialTheme.colorScheme.onSurface,
            )
            Metric(
                if (d.early > 0) "${d.early} mnt" else "—",
                "Pulang cepat",
                Modifier.weight(1f),
                if (d.early > 0) LocalStatusColors.current.warning
                else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (d.note.isNotBlank() && d.shift != null) MutedText(d.note, Modifier.padding(top = 10.dp))
    }

/** Jam kerja sebagai jalur, kehadiran nyata sebagai batang di atasnya. */
@Composable
private fun DayTimeline(shift: Shift, checkIn: Int, checkOut: Int?) {
    val w = Schedule.window(shift)
    val from = min(w.start, checkIn) - 15
    val to = max(w.end, checkOut ?: w.end) + 15
    val track = MaterialTheme.colorScheme.surfaceVariant
    val color = LocalStatusColors.current.series
    val mark = MaterialTheme.colorScheme.onSurfaceVariant
    val text =
        "Jadwal ${shift.startTime} sampai ${shift.endTime}, masuk ${Clock.fromMinutes(checkIn)}" +
            (checkOut?.let { ", pulang ${Clock.fromMinutes(it)}" } ?: ", belum pulang")
    Canvas(Modifier.fillMaxWidth().height(26.dp).semantics { contentDescription = text }) {
        fun x(m: Int) = size.width * (m - from) / (to - from)
        val r = CornerRadius(7.dp.toPx())
        val y = (size.height - 14.dp.toPx()) / 2
        drawRoundRect(track, Offset(x(w.start), y), Size(x(w.end) - x(w.start), 14.dp.toPx()), r)
        drawRoundRect(
            color,
            Offset(x(checkIn), y),
            Size(
                (x(checkOut ?: (checkIn + 6)) - x(checkIn)).coerceAtLeast(6.dp.toPx()),
                14.dp.toPx(),
            ),
            r,
        )
        listOf(w.start, w.end).forEach {
            drawLine(mark, Offset(x(it), 0f), Offset(x(it), size.height), 1.5.dp.toPx())
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        MutedText(shift.startTime, style = MaterialTheme.typography.labelSmall)
        MutedText(shift.endTime, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun PunchCard(
    title: String,
    icon: ImageVector,
    time: String,
    address: String,
    distance: Double?,
    radius: Int?,
    accuracy: Double?,
    latitude: Double?,
    longitude: Double?,
    photo: String,
    zone: Zone?,
    modifier: Modifier,
) =
    Panel(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
            Text(
                title,
                Modifier.weight(1f).padding(start = 10.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(time, style = MaterialTheme.typography.titleLarge)
        }
        Spacer(Modifier.height(8.dp))
        InfoRow("Alamat", address)
        InfoRow(
            "Jarak",
            listOfNotNull(distance?.let(Geo::formatDistance), radius?.let { "radius $it m" })
                .joinToString(" · "),
        )
        accuracy?.let { InfoRow("Akurasi GPS", "± ${it.toInt()} m") }
        if (latitude != null && longitude != null)
            PositionMap(latitude, longitude, accuracy, zone, Modifier.padding(top = 8.dp))
        Photo(photo, title, Modifier.padding(top = 8.dp))
    }

@Composable
fun ActivityDetailScreen(day: String, id: String, onBack: () -> Unit) {
    val vm: ActivityDetailViewModel = koinViewModel(key = id) { parametersOf(day, id) }
    val state by vm.state.collectAsStateWithLifecycle()
    Page("Detail aktivitas", onBack) { pad ->
        val loaded = state ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        val a =
            loaded.activity
                ?: return@Page EmptyState(
                    Icons.Rounded.WorkOutline,
                    "Aktivitas tidak ditemukan",
                    "Data mungkin sudah dihapus admin.",
                    Modifier.padding(pad),
                )
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Panel(Modifier.reveal(0)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MutedText("${Clock.longDate(a.recordDate)}, ${a.time}", Modifier.weight(1f))
                    StatusPill(a.status)
                }
                SelectionContainer {
                    Text(
                        a.note.ifBlank { "Tanpa uraian" },
                        Modifier.padding(top = 10.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            Photo(a.photoUrl, "Foto aktivitas", Modifier.reveal(1))
            if (a.address.isNotBlank() || a.latitude != null)
                Panel(Modifier.reveal(2)) {
                    InfoRow("Alamat", a.address)
                    val lat = a.latitude
                    val lng = a.longitude
                    if (lat != null && lng != null) PositionMap(lat, lng, null, null)
                }
            if (a.status == "PENDING")
                Banner(
                    "Menunggu verifikasi",
                    "Aktivitas dihitung sebagai produktivitas setelah disetujui atasan atau admin.",
                    Tone.INFO,
                    Icons.Rounded.HourglassTop,
                )
        }
    }
}
