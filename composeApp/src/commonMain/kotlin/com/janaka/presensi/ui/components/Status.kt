package com.janaka.presensi.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.NetworkKind
import com.janaka.presensi.domain.TeamGroup

fun DayRecap.tone(): Tone =
    when {
        status == DayStatus.ALPA -> Tone.ERROR
        status == DayStatus.HADIR && (late > 0 || early > 0 || missingCheckOut) -> Tone.WARNING
        status == DayStatus.HADIR -> Tone.SUCCESS
        status == DayStatus.LIBUR || status == DayStatus.BELUM -> Tone.NEUTRAL
        else -> Tone.INFO
    }

fun DayRecap.label(): String =
    when {
        status == DayStatus.HADIR && late > 0 -> "Terlambat"
        status == DayStatus.HADIR && early > 0 -> "Pulang cepat"
        status == DayStatus.HADIR && missingCheckOut -> "Tanpa pulang"
        status == DayStatus.ALPA -> "Alpa"
        status == DayStatus.KENDALA -> "Kendala"
        else -> status.label
    }

data class StatusView(val label: String, val tone: Tone, val icon: ImageVector)

/** Satu arti status untuk izin, aktivitas, dan kegiatan kerja. */
fun reviewStatus(status: String): StatusView =
    when (status) {
        "APPROVED",
        "DISETUJUI" -> StatusView("Disetujui", Tone.SUCCESS, Icons.Rounded.CheckCircle)
        "REJECTED",
        "DITOLAK" -> StatusView("Ditolak", Tone.ERROR, Icons.Rounded.Cancel)
        "CANCELLED",
        "BATAL" -> StatusView("Dibatalkan", Tone.NEUTRAL, Icons.Rounded.Block)
        "QUEUED" -> StatusView("Antrean", Tone.WARNING, Icons.Rounded.CloudUpload)
        "FAILED" -> StatusView("Gagal kirim", Tone.ERROR, Icons.Rounded.ErrorOutline)
        else -> StatusView("Menunggu", Tone.INFO, Icons.Rounded.HourglassTop)
    }

@Composable
fun StatusPill(status: String) = reviewStatus(status).let { Pill(it.label, it.tone, it.icon) }

fun TeamGroup.tone(): Tone =
    when (this) {
        TeamGroup.ON_TIME -> Tone.SUCCESS
        TeamGroup.LATE -> Tone.WARNING
        TeamGroup.ABSENT -> Tone.ERROR
        TeamGroup.LEAVE,
        TeamGroup.EXEMPT -> Tone.INFO
        else -> Tone.NEUTRAL
    }

fun periodText(start: String, end: String, days: Int): String =
    if (start == end) "${Clock.shortDate(start)} · 1 hari"
    else "${Clock.shortDate(start)} – ${Clock.shortDate(end)} · $days hari"

@Composable
fun DayRow(d: DayRecap, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) =
    Panel(modifier, onClick, 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val (fg, bg) = d.tone().colors()
            Column(
                Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(bg),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    d.day.takeLast(2).trimStart('0'),
                    color = fg,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    Clock.weekdayShort(d.day),
                    color = fg,
                    style = MaterialTheme.typography.labelSmall,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    if (d.checkIn.isBlank() && d.checkOut.isBlank())
                        d.note.ifBlank { d.status.label }
                    else "${d.checkIn.ifBlank { "--:--" }} – ${d.checkOut.ifBlank { "--:--" }}",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MutedText(
                    d.shift?.let { "${it.name} · ${it.startTime}–${it.endTime}" }
                        ?: "Tidak ada jadwal",
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            Pill(d.label(), d.tone())
        }
    }

@Composable
fun ActivityRow(a: Activity, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Panel(modifier, onClick, 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.WorkOutline,
                    null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (a.photoUrl.isNotBlank())
                    AsyncImage(
                        a.photoUrl,
                        null,
                        Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    a.note.ifBlank { "Tanpa uraian" },
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                MutedText("${Clock.shortDate(a.recordDate)} · ${a.time}", maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            StatusPill(a.status)
        }
    }

fun NetworkKind.icon(): ImageVector =
    when (this) {
        NetworkKind.NONE -> Icons.Rounded.CloudOff
        NetworkKind.WIFI -> Icons.Rounded.Wifi
        NetworkKind.CELLULAR -> Icons.Rounded.SignalCellularAlt
        NetworkKind.OTHER -> Icons.Rounded.Language
    }
