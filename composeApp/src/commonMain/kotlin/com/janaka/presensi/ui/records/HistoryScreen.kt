package com.janaka.presensi.ui.records

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Activity
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.domain.MonthRecap
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.ActivityRow
import com.janaka.presensi.ui.components.DayRow
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.GroupHeader
import com.janaka.presensi.ui.components.Metric
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.Motion
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PillTabs
import com.janaka.presensi.ui.components.Refreshable
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.SplitBar
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reviewStatus
import com.janaka.presensi.ui.recap
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.first
import org.koin.compose.viewmodel.koinViewModel

private enum class DayFilter(val label: String) {
    ALL("Semua"),
    PRESENT("Hadir"),
    LATE("Terlambat"),
    LEAVE("Izin"),
    ABSENT("Alpa"),
    OFF("Libur");

    fun accepts(d: DayRecap) =
        when (this) {
            ALL -> true
            PRESENT -> d.status == DayStatus.HADIR
            LATE -> d.late > 0
            LEAVE -> d.status in setOf(DayStatus.IZIN, DayStatus.KENDALA, DayStatus.KEGIATAN)
            ABSENT -> d.status == DayStatus.ALPA
            OFF -> d.status == DayStatus.LIBUR
        }
}

private val REVIEW = listOf("Semua", "Menunggu", "Disetujui", "Ditolak")

@Composable
fun HistoryScreen(app: AppViewModel, bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: MonthViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(DayFilter.ALL) }
    var review by rememberSaveable { mutableStateOf(REVIEW.first()) }
    var query by rememberSaveable { mutableStateOf("") }

    Page(
        "Riwayat",
        bottom = bottom,
        actions = {
            IconButton({ go(Routes.STATISTICS) }) { Icon(Icons.Rounded.Insights, "Statistik") }
            IconButton({ go(Routes.ACTIVITY) }) { Icon(Icons.Rounded.Add, "Catat aktivitas") }
        },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            PillTabs(
                listOf("Presensi", "Aktivitas"),
                tab,
                { tab = it },
                Modifier.padding(horizontal = 16.dp),
            )
            val s = state?.takeIf { it.month == month }
            MonthPicker(month, s == null || month < s.today.take(7), vm::move)
            if (s == null) return@Column SkeletonList()
            val inset =
                PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = pad.calculateBottomPadding() + 12.dp,
                )
            Refreshable(app::refresh, Modifier.fillMaxSize()) {
                AnimatedContent(
                    tab,
                    transitionSpec = {
                        fadeIn(tween(Motion.NORMAL)) togetherWith fadeOut(tween(Motion.FAST))
                    },
                ) { shown ->
                    if (shown == 0)
                        DayList(s, filter, { filter = it }, inset) { go(Routes.day(it.day)) }
                    else
                        ActivityList(
                            s.activities,
                            query,
                            { query = it },
                            review,
                            { review = it },
                            inset,
                        ) {
                            go(Routes.activity(it.recordDate, it.id))
                        }
                }
            }
        }
    }
}

@Composable
private fun DayList(
    s: MonthState,
    filter: DayFilter,
    onFilter: (DayFilter) -> Unit,
    inset: PaddingValues,
    onOpen: (DayRecap) -> Unit,
) {
    val past = remember(s) { s.recap.days.filter { it.day <= s.today }.reversed() }
    val days = remember(past, filter) { past.filter(filter::accepts) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = inset,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "ringkasan") { MonthSummary(s.recap) }
        item(key = "saring") {
            FilterRow(
                DayFilter.entries,
                filter,
                onFilter,
                count = { f -> past.count(f::accepts) },
            ) {
                it.label
            }
        }
        if (days.isEmpty())
            item(key = "kosong") {
                EmptyState(
                    Icons.Rounded.EventBusy,
                    "Tidak ada data",
                    if (past.isEmpty()) "Bulan ini belum berjalan."
                    else "Tidak ada hari dengan status ${filter.label.lowercase()}.",
                )
            }
        items(days, key = { it.day }) { DayRow(it, Modifier.animateItem()) { onOpen(it) } }
    }
}

@Composable
private fun MonthSummary(r: MonthRecap) = Panel {
    val c = LocalStatusColors.current
    Row {
        Metric("${r.present}", "Hadir", Modifier.weight(1f), c.success)
        Metric("${r.lateDays}", "Terlambat", Modifier.weight(1f), c.warning)
        Metric("${r.leave + r.exempt}", "Izin", Modifier.weight(1f), c.info)
        Metric("${r.absent}", "Alpa", Modifier.weight(1f), MaterialTheme.colorScheme.error)
    }
    Spacer(Modifier.height(12.dp))
    SplitBar(
        listOf(
            r.present - r.lateDays to c.success,
            r.lateDays to c.warning,
            r.leave + r.exempt to c.info,
            r.absent to MaterialTheme.colorScheme.error,
        )
    )
}

@Composable
private fun ActivityList(
    all: List<Activity>,
    query: String,
    onQuery: (String) -> Unit,
    review: String,
    onReview: (String) -> Unit,
    inset: PaddingValues,
    onOpen: (Activity) -> Unit,
) {
    val rows =
        remember(all, query, review) {
            all.filter { a ->
                (review == REVIEW.first() || reviewStatus(a.status).label == review) &&
                    (query.isBlank() ||
                        a.note.contains(query, true) ||
                        a.address.contains(query, true))
            }
        }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = inset,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "cari") { SearchField(query, onQuery, "Cari uraian atau alamat") }
        item(key = "saring") { FilterRow(REVIEW, review, onReview) { it } }
        if (rows.isEmpty())
            item(key = "kosong") {
                EmptyState(
                    Icons.Rounded.WorkOutline,
                    if (all.isEmpty()) "Belum ada aktivitas" else "Tidak ditemukan",
                    if (all.isEmpty()) "Tekan tombol tambah untuk mencatat aktivitas kerja."
                    else "Ubah kata kunci atau saringan.",
                )
            }
        rows
            .groupBy { it.recordDate }
            .forEach { (day, list) ->
                item(key = day) { GroupHeader(Clock.longDate(day)) }
                items(list, key = { it.id }) { a ->
                    ActivityRow(a, Modifier.animateItem()) { onOpen(a) }
                }
            }
    }
}
