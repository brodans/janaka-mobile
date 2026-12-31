package com.janaka.presensi.ui.team

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.TeamGroup
import com.janaka.presensi.domain.TeamRow
import com.janaka.presensi.domain.TeamSummary
import com.janaka.presensi.domain.UnitSummary
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.Bar
import com.janaka.presensi.ui.components.BarChart
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.Legend
import com.janaka.presensi.ui.components.MeterRow
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.Ring
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.SplitBar
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun TeamScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: TeamViewModel = koinViewModel()
    val day by vm.day.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var group by rememberSaveable { mutableStateOf<TeamGroup?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    Page(
        "Kehadiran pegawai",
        onBack,
        actions = {
            IconButton({ go(Routes.MEMBERS) }) { Icon(Icons.Rounded.Groups, "Daftar pegawai") }
        },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ vm.move(-1) }) { Icon(Icons.Rounded.ChevronLeft, "Hari sebelumnya") }
                Text(
                    if (day == vm.today) "Hari ini, ${Clock.shortDate(day)}"
                    else Clock.longDate(day),
                    Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleMedium,
                )
                IconButton({ vm.move(1) }, enabled = day < vm.today) {
                    Icon(Icons.Rounded.ChevronRight, "Hari berikutnya")
                }
            }
            val s = state?.takeIf { it.day == day } ?: return@Column SkeletonList(header = true)
            val rows =
                remember(s, group, query) {
                    s.rows.filter {
                        (group == null || it.group == group) && it.member.matches(query)
                    }
                }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = pad.calculateBottomPadding() + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "ringkas") { Overview(s) }
                if (s.flagged.isNotEmpty())
                    item(key = "tanda") {
                        Banner(
                            "${s.flagged.size} presensi ditandai",
                            "Perangkatnya terdeteksi tidak wajar: ${s.flagged.take(3).joinToString { it.member.name }}${if (s.flagged.size > 3) ", dan lainnya" else ""}.",
                            Tone.WARNING,
                            Icons.Rounded.Security,
                        )
                    }
                if (s.buckets.isNotEmpty())
                    item(key = "jam") {
                        Panel {
                            val c = LocalStatusColors.current
                            Text("Jam masuk", style = MaterialTheme.typography.titleMedium)
                            BarChart(
                                s.buckets.map {
                                    Bar(
                                        it.label,
                                        it.onTime.toFloat(),
                                        it.late.toFloat(),
                                        "Pukul ${it.label}: ${it.onTime} tepat waktu, ${it.late} terlambat",
                                    )
                                },
                                hint = "Jumlah pegawai tiap 15 menit",
                            )
                            Legend("Tepat waktu" to c.series, "Terlambat" to c.seriesAlt)
                        }
                    }
                if (s.units.size > 1) item(key = "unit") { Units(s.units) }
                item(key = "cari") {
                    SearchField(query, { query = it }, "Cari nama, NIP, atau unit")
                }
                item(key = "saring") {
                    FilterRow(
                        listOf<TeamGroup?>(null) + TeamGroup.entries.filter { s.count(it) > 0 },
                        group,
                        { group = it },
                        count = { g -> if (g == null) s.rows.size else s.count(g) },
                    ) {
                        it?.label ?: "Semua"
                    }
                }
                if (rows.isEmpty())
                    item(key = "kosong") {
                        EmptyState(
                            Icons.Rounded.Groups,
                            "Tidak ada pegawai",
                            "Ubah kata kunci atau saringan.",
                        )
                    }
                items(rows, key = { it.member.id }) { r ->
                    MemberRow(r, Modifier.animateItem()) { go(Routes.member(r.member.id)) }
                }
            }
        }
    }
}

@Composable
private fun Overview(s: TeamSummary) = Panel {
    val c = LocalStatusColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ring(s.percent, Modifier.size(96.dp))
        Column(Modifier.padding(start = 20.dp)) {
            Text(
                "${s.present} dari ${s.scheduled - s.leave} hadir",
                style = MaterialTheme.typography.titleMedium,
            )
            MutedText(
                "${s.scheduled} pegawai terjadwal, ${s.leave} izin atau cuti",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    Spacer(Modifier.height(14.dp))
    SplitBar(
        listOf(
            s.count(TeamGroup.ON_TIME) to c.success,
            s.count(TeamGroup.LATE) to c.warning,
            s.leave + s.count(TeamGroup.EXEMPT) to c.info,
            s.count(TeamGroup.ABSENT) to MaterialTheme.colorScheme.error,
            s.count(TeamGroup.WAITING) to MaterialTheme.colorScheme.outline,
        )
    )
    Spacer(Modifier.height(12.dp))
    Row {
        Metric("${s.count(TeamGroup.ON_TIME)}", "Tepat", Modifier.weight(1f), c.success)
        Metric("${s.count(TeamGroup.LATE)}", "Terlambat", Modifier.weight(1f), c.warning)
        Metric(
            "${s.count(TeamGroup.WAITING) + s.count(TeamGroup.ABSENT)}",
            "Belum",
            Modifier.weight(1f),
            MaterialTheme.colorScheme.error,
        )
        Metric("${s.leave}", "Izin", Modifier.weight(1f), c.info)
    }
}

@Composable
private fun Units(units: List<UnitSummary>) = Panel {
    var all by rememberSaveable { mutableStateOf(false) }
    SectionTitle(
        "Per unit kerja",
        if (units.size > 5) (if (all) "Ringkas" else "Semua") else null,
    ) {
        all = !all
    }
    Column(Modifier.animateContentSize()) {
        (if (all) units else units.take(5)).forEach { u ->
            MeterRow(
                u.name,
                "${u.present}/${u.scheduled - u.leave}",
                u.percent / 100f,
                LocalStatusColors.current.series,
            )
        }
    }
}

@Composable
private fun MemberRow(r: TeamRow, modifier: Modifier, onClick: () -> Unit) =
    Panel(modifier, onClick, 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(r.member.name, r.member.profile.photoUrl, 44.dp)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(
                    r.member.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                MutedText(
                    if (r.recap.checkIn.isNotBlank())
                        "${r.recap.checkIn} – ${r.recap.checkOut.ifBlank { "--:--" }}" +
                            (if (r.recap.late > 0) " · telat ${r.recap.late} mnt" else "")
                    else r.member.unit.ifBlank { r.recap.note },
                    maxLines = 1,
                )
            }
            Pill(if (r.group == TeamGroup.LEAVE) r.recap.note else r.group.label, r.group.tone())
        }
    }
