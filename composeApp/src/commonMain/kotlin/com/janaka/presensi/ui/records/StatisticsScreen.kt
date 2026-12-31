package com.janaka.presensi.ui.records

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Statistics
import com.janaka.presensi.ui.components.Bar
import com.janaka.presensi.ui.components.BarChart
import com.janaka.presensi.ui.components.CountUp
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.Legend
import com.janaka.presensi.ui.components.MeterRow
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PercentLine
import com.janaka.presensi.ui.components.Point
import com.janaka.presensi.ui.components.SkeletonBox
import com.janaka.presensi.ui.components.StatTile
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.theme.Brand
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

private val SPANS = listOf(1, 3, 6, 12)
private val WEEKDAYS = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@Composable
fun StatisticsScreen(onBack: () -> Unit) {
    val vm: StatisticsViewModel = koinViewModel()
    val span by vm.span.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    Page("Statistik", onBack) { pad ->
        val s = state?.takeIf { it.months.size == span }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { FilterRow(SPANS, span, { vm.span.value = it }) { "$it bulan" } }
            if (s == null) {
                items(4) { SkeletonBox(Modifier.fillMaxWidth().height(140.dp)) }
                return@LazyColumn
            }
            if (s.averageIn == null) {
                item {
                    EmptyState(
                        Icons.Rounded.Insights,
                        "Belum ada data",
                        "Statistik muncul setelah ada presensi pada rentang ini.",
                    )
                }
                return@LazyColumn
            }
            item { Streak(s, Modifier.reveal(0)) }
            item {
                TileRow {
                    StatTile(
                        Icons.AutoMirrored.Rounded.Login,
                        s.averageIn?.let(Clock::fromMinutes) ?: "—",
                        "Rata-rata masuk",
                        Modifier.weight(1f).reveal(1),
                    )
                    StatTile(
                        Icons.AutoMirrored.Rounded.Logout,
                        s.averageOut?.let { Clock.fromMinutes(it % 1440) } ?: "—",
                        "Rata-rata pulang",
                        Modifier.weight(1f).reveal(1),
                    )
                }
            }
            item {
                TileRow {
                    StatTile(
                        Icons.Rounded.Timelapse,
                        if (s.averageWork > 0) Clock.duration(s.averageWork) else "—",
                        "Rata-rata kerja",
                        Modifier.weight(1f).reveal(2),
                        Tone.SUCCESS,
                    )
                    StatTile(
                        Icons.Rounded.WbSunny,
                        s.earliest?.checkIn ?: "—",
                        "Paling pagi" + (s.earliest?.let { ", ${Clock.shortDate(it.day)}" } ?: ""),
                        Modifier.weight(1f).reveal(2),
                        Tone.WARNING,
                    )
                }
            }
            item {
                Panel(Modifier.reveal(3)) {
                    Text("Sebaran jam masuk", style = MaterialTheme.typography.titleMedium)
                    val c = LocalStatusColors.current
                    BarChart(
                        s.buckets.map {
                            Bar(
                                it.label,
                                it.onTime.toFloat(),
                                it.late.toFloat(),
                                "Pukul ${it.label}: ${it.onTime} tepat waktu, ${it.late} terlambat",
                            )
                        },
                        hint = "Jumlah hari tiap 15 menit",
                    )
                    Legend("Tepat waktu" to c.series, "Terlambat" to c.seriesAlt)
                }
            }
            if (s.months.size > 1)
                item {
                    Panel(Modifier.reveal(4)) {
                        Text("Kehadiran per bulan", style = MaterialTheme.typography.titleMedium)
                        PercentLine(
                            s.months.map { m ->
                                val has = m.recap.workDays > 0
                                Point(
                                    Clock.monthName(m.month).take(3),
                                    if (has) m.recap.percent.toFloat() else null,
                                    "${Clock.monthName(m.month)}: " +
                                        if (has) "${m.recap.percent}%" else "belum ada data",
                                )
                            }
                        )
                    }
                }
            item {
                Panel(Modifier.reveal(5)) {
                    Text("Menurut hari", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    val most = s.weekdays.maxOf { it.present }.coerceAtLeast(1)
                    s.weekdays
                        .filter { it.present > 0 }
                        .forEach { w ->
                            MeterRow(
                                WEEKDAYS[w.weekday - 1] +
                                    (w.averageMinute?.let {
                                        " · rata-rata ${Clock.fromMinutes(it)}"
                                    } ?: ""),
                                "${w.present} hari" + if (w.late > 0) ", ${w.late} telat" else "",
                                w.present / most.toFloat(),
                                LocalStatusColors.current.series,
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun Streak(s: Statistics, modifier: Modifier) =
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(Brush.linearGradient(listOf(Brand.NavySoft, Brand.NavyDeep)))
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.LocalFireDepartment, null, Modifier.size(44.dp), tint = Brand.Gold)
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            CountUp(
                s.currentStreak,
                MaterialTheme.typography.headlineLarge,
                color = Color.White,
                suffix = " hari",
            )
            Text(
                "Tepat waktu berturut-turut",
                color = Brand.Cream,
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                "Terpanjang ${s.longestStreak} hari · ${s.onTimePercent}% tepat waktu",
                color = Brand.GoldSoft,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
