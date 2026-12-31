package com.janaka.presensi.ui.records

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.colors
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.recap
import org.koin.compose.viewmodel.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(onBack: () -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var picked by rememberSaveable { mutableStateOf<String?>(null) }
    Page("Jadwal kerja", onBack) { pad ->
        val s = state?.takeIf { it.month == month } ?: return@Page LoadingBox(Modifier.padding(pad))
        val selected =
            picked?.takeIf { it.startsWith(month) }
                ?: s.today.takeIf { it.startsWith(month) }
                ?: "$month-01"
        Column(
            Modifier.padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            MonthPicker(month, true, vm::move)
            Panel(padding = 12.dp) {
                Row {
                    listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min").forEach {
                        Text(
                            it,
                            Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                val cells = List(Clock.isoWeekday("$month-01") - 1) { null } + s.recap.days
                cells.chunked(7).forEach { week ->
                    Row {
                        week.forEach { d ->
                            Box(
                                Modifier.weight(1f).aspectRatio(0.86f),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (d != null)
                                    Cell(d, d.day == selected, d.day == s.today) { picked = d.day }
                            }
                        }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            val plan = Schedule.of(selected, s.schedule)
            Panel {
                Text(Clock.longDate(selected), style = MaterialTheme.typography.titleMedium)
                val shift = plan.shift
                if (shift == null)
                    Text(
                        plan.note,
                        Modifier.padding(top = 4.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                else {
                    InfoRow(
                        "Jam kerja",
                        listOf(shift.name, plan.note)
                            .filter { it.isNotBlank() }
                            .distinct()
                            .joinToString(" · "),
                    )
                    InfoRow(
                        "Masuk",
                        window(shift.startTime, shift.checkInOpensBefore, shift.checkInClosesAfter),
                    )
                    InfoRow(
                        "Pulang",
                        window(shift.endTime, shift.checkOutOpensBefore, shift.checkOutClosesAfter),
                    )
                    InfoRow("Toleransi terlambat", "${shift.lateThresholdMinutes} menit")
                }
            }
        }
    }
}

private fun window(time: String, before: Int?, after: Int?): String {
    val m = Clock.toMinutes(time) ?: return time
    return if (before == null || after == null) time
    else "$time (dibuka ${Clock.fromMinutes(m - before)}–${Clock.fromMinutes(m + after)})"
}

@Composable
private fun Cell(d: DayRecap, selected: Boolean, today: Boolean, onClick: () -> Unit) {
    val (fg, _) = d.tone().colors()
    Column(
        Modifier.fillMaxSize()
            .padding(2.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
            )
            .then(
                if (today)
                    Modifier.border(
                        1.5.dp,
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.shapes.small,
                    )
                else Modifier
            )
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            d.day.takeLast(2).trimStart('0'),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (today) FontWeight.Bold else FontWeight.Medium,
            color =
                if (d.shift == null) MaterialTheme.colorScheme.outline
                else MaterialTheme.colorScheme.onSurface,
        )
        Box(
            Modifier.padding(top = 4.dp)
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (d.shift == null || d.status == DayStatus.BELUM) Color.Transparent else fg
                )
        )
    }
}
