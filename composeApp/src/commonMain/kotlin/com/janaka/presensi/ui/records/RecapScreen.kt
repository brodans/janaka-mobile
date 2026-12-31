package com.janaka.presensi.ui.records

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TableView
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Bar
import com.janaka.presensi.ui.components.BarChart
import com.janaka.presensi.ui.components.DayRow
import com.janaka.presensi.ui.components.Legend
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PercentLine
import com.janaka.presensi.ui.components.Point
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Ring
import com.janaka.presensi.ui.components.SkeletonBox
import com.janaka.presensi.ui.components.SplitBar
import com.janaka.presensi.ui.components.StatTile
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.YearHeatMap
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun RecapScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    Messages(vm.messages)
    Page(
        "Rekap bulanan",
        onBack,
        actions = {
            IconButton({ go(Routes.YEAR) }) {
                Icon(Icons.Rounded.CalendarViewMonth, "Rekap tahunan")
            }
            IconButton({ go(Routes.STATISTICS) }) { Icon(Icons.Rounded.Insights, "Statistik") }
        },
    ) { pad ->
        Column(
            Modifier.padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val s = state?.takeIf { it.month == month }
            MonthPicker(month, s == null || month < s.today.take(7), vm::move)
            if (s == null) {
                repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(130.dp)) }
                return@Column
            }
            val r = s.recap
            val c = LocalStatusColors.current
            Panel(Modifier.reveal(0)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Ring(r.percent, Modifier.size(104.dp))
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text("Kehadiran", style = MaterialTheme.typography.titleMedium)
                        MutedText(
                            "${r.workDays - r.absent} dari ${r.workDays} hari kerja yang sudah berjalan",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                SplitBar(
                    listOf(
                        r.present to c.success,
                        r.leave + r.exempt to c.info,
                        r.absent to MaterialTheme.colorScheme.error,
                    )
                )
                Legend(
                    "Hadir ${r.present}" to c.success,
                    "Izin ${r.leave + r.exempt}" to c.info,
                    "Alpa ${r.absent}" to MaterialTheme.colorScheme.error,
                )
            }
            Panel(Modifier.reveal(1)) {
                val rows =
                    listOf(
                        "Izin dan cuti" to "${r.leave}",
                        "Kendala atau kegiatan" to "${r.exempt}",
                        "Hari terlambat" to "${r.lateDays}",
                        "Pulang cepat" to "${r.earlyDays}",
                        "Total terlambat" to Clock.duration(r.lateMinutes),
                        "Total jam kerja" to Clock.duration(r.workMinutes),
                    )
                rows.chunked(2).forEachIndexed { i, pair ->
                    if (i > 0)
                        HorizontalDivider(
                            Modifier.padding(vertical = 12.dp),
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    Row {
                        pair.forEach { (label, value) -> Metric(value, label, Modifier.weight(1f)) }
                    }
                }
            }
            Panel(Modifier.reveal(2)) {
                Text("Lama kerja per hari", style = MaterialTheme.typography.titleMedium)
                val bars =
                    remember(r) {
                        r.days
                            .filter { it.day <= s.today }
                            .map { d ->
                                Bar(
                                    d.day.takeLast(2).trimStart('0'),
                                    d.workMinutes / 60f,
                                    detail =
                                        "${Clock.shortDate(d.day)}: ${if (d.workMinutes > 0) Clock.duration(d.workMinutes) else d.label()}",
                                )
                            }
                    }
                BarChart(
                    bars,
                    Modifier.padding(top = 4.dp),
                    hint = "Dalam jam. Sentuh batang untuk rinciannya",
                )
            }
            PrimaryButton(
                "Bagikan rekap PDF",
                vm::sharePdf,
                busy = busy,
                icon = Icons.Rounded.PictureAsPdf,
            )
            OutlinedButton(
                vm::export,
                Modifier.fillMaxWidth().height(50.dp),
                enabled = !busy,
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(Icons.Rounded.TableView, null, Modifier.size(18.dp))
                Text("Bagikan data CSV", Modifier.padding(start = 8.dp))
            }
            MutedText(
                "Dihitung dengan aturan yang sama seperti laporan admin. Laporan resmi tetap dari dashboard."
            )
        }
    }
}

@Composable
fun YearScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: YearViewModel = koinViewModel()
    val year by vm.year.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var picked by remember { mutableStateOf<DayRecap?>(null) }
    Page("Rekap tahunan", onBack) { pad ->
        val s = state?.takeIf { it.year == year }
        Column(
            Modifier.padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({
                    picked = null
                    vm.move(-1)
                }) {
                    Icon(Icons.Rounded.ChevronLeft, "Tahun sebelumnya")
                }
                Text(
                    "$year",
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge,
                )
                IconButton(
                    {
                        picked = null
                        vm.move(1)
                    },
                    enabled = s != null && year < Clock.year(s.today),
                ) {
                    Icon(Icons.Rounded.ChevronRight, "Tahun berikutnya")
                }
            }
            if (s == null) {
                repeat(3) { SkeletonBox(Modifier.fillMaxWidth().height(150.dp)) }
                return@Column
            }
            val c = LocalStatusColors.current
            TileRow {
                StatTile(
                    Icons.Rounded.CheckCircle,
                    "${s.total.percent}%",
                    "Kehadiran",
                    Modifier.weight(1f),
                    Tone.SUCCESS,
                )
                StatTile(
                    Icons.Rounded.Schedule,
                    "${s.total.lateDays}",
                    "Hari terlambat",
                    Modifier.weight(1f),
                    Tone.WARNING,
                )
                StatTile(
                    Icons.Rounded.EventBusy,
                    "${s.total.absent}",
                    "Alpa",
                    Modifier.weight(1f),
                    Tone.ERROR,
                )
            }
            Panel {
                Text("Kalender kehadiran", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                val scroll = rememberScrollState()
                // Tahun berjalan dibuka dengan pekan ini utuh di tepi kanan, bukan dari Januari.
                LaunchedEffect(s.year, scroll.maxValue) {
                    val at = s.days.indexOfFirst { it.day == s.today }
                    if (at >= 0 && scroll.maxValue in 1 until Int.MAX_VALUE) {
                        val lead = Clock.isoWeekday(s.days.first().day) - 1
                        val weeks = (lead + s.days.size + 6) / 7
                        val width = scroll.maxValue + scroll.viewportSize
                        scroll.scrollTo(width * ((lead + at) / 7 + 1) / weeks - scroll.viewportSize)
                    }
                }
                Box(Modifier.horizontalScroll(scroll)) {
                    YearHeatMap(s.days, picked?.day, { picked = it })
                }
                FlowLegend()
                val p = picked
                if (p == null)
                    MutedText("Sentuh kotak untuk melihat harinya.", Modifier.padding(top = 10.dp))
                else DayRow(p, Modifier.padding(top = 10.dp)) { go(Routes.day(p.day)) }
            }
            Panel {
                Text("Per bulan", style = MaterialTheme.typography.titleMedium)
                val points =
                    remember(s) {
                        s.months.map { m ->
                            val has = m.recap.workDays > 0
                            Point(
                                Clock.monthName(m.month).take(1),
                                if (has) m.recap.percent.toFloat() else null,
                                "${Clock.monthName(m.month)}: " +
                                    if (has)
                                        "${m.recap.percent}%, terlambat ${m.recap.lateDays} hari"
                                    else "belum ada data",
                            )
                        }
                    }
                PercentLine(points)
            }
            Panel(padding = 0.dp) {
                s.months
                    .filter { it.recap.workDays > 0 }
                    .forEachIndexed { i, m ->
                        if (i > 0)
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Row {
                                Text(
                                    Clock.monthName(m.month),
                                    Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Text(
                                    "${m.recap.percent}%",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                            }
                            SplitBar(
                                listOf(
                                    m.recap.present - m.recap.lateDays to c.success,
                                    m.recap.lateDays to c.warning,
                                    m.recap.leave + m.recap.exempt to c.info,
                                    m.recap.absent to MaterialTheme.colorScheme.error,
                                ),
                                Modifier.padding(vertical = 8.dp),
                            )
                            MutedText(
                                "Hadir ${m.recap.present} · Terlambat ${m.recap.lateDays} · Izin ${m.recap.leave + m.recap.exempt} · Alpa ${m.recap.absent}"
                            )
                        }
                    }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowLegend() {
    val c = LocalStatusColors.current
    val items =
        listOf(
            "Tepat waktu" to c.success,
            "Terlambat atau tidak lengkap" to c.warning,
            "Izin" to c.info,
            "Alpa" to MaterialTheme.colorScheme.onErrorContainer,
            "Libur" to MaterialTheme.colorScheme.surfaceVariant,
        )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items.forEach { Legend(it) } }
}
