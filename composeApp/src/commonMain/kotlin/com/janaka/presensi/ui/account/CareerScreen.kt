package com.janaka.presensi.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Apartment
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SupervisorAccount
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.CareerEntry
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.PerformanceRepository
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.colors
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.share
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

private val KINDS =
    listOf("SEMUA" to "Semua", "UNIT" to "Unit kerja", "PLT" to "PLT", "JAM" to "Jam kerja")

class CareerViewModel(performance: PerformanceRepository, clock: TrustedClock) : ViewModel() {
    val today = Clock.dayKey(clock.displayMillis())
    val entries: StateFlow<List<CareerEntry>?> = share(performance.careers(), null)
}

@Composable
fun CareerScreen(onBack: () -> Unit) {
    val vm: CareerViewModel = koinViewModel()
    val entries by vm.entries.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf("SEMUA") }
    Page("Riwayat kepegawaian", onBack) { pad ->
        val all = entries ?: return@Page SkeletonList(Modifier.padding(pad))
        val rows = all.filter { kind == "SEMUA" || it.kind == kind }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
        ) {
            item {
                FilterRow(
                    KINDS.map { it.first },
                    kind,
                    { kind = it },
                    Modifier.padding(bottom = 14.dp),
                ) { k ->
                    KINDS.first { it.first == k }.second
                }
            }
            if (rows.isEmpty())
                item {
                    EmptyState(
                        Icons.Rounded.AccountTree,
                        "Belum ada riwayat",
                        "Perubahan unit kerja, PLT, dan jam kerja dari admin tampil di sini.",
                    )
                }
            itemsIndexed(rows, key = { _, e -> "${e.kind}${e.id}" }) { i, e ->
                TimelineRow(e, i < rows.lastIndex, vm.today, Modifier.reveal(i))
            }
        }
    }
}

@Composable
private fun TimelineRow(e: CareerEntry, more: Boolean, today: String, modifier: Modifier) =
    Row(modifier.height(IntrinsicSize.Min)) {
        val running = (e.end.isBlank() || e.end >= today) && e.start <= today
        val (fg, bg) = (if (running) Tone.SUCCESS else Tone.NEUTRAL).colors()
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(36.dp).clip(CircleShape).background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (e.kind == "JAM") Icons.Rounded.Schedule
                    else if (e.kind == "PLT") Icons.Rounded.SupervisorAccount
                    else Icons.Rounded.Apartment,
                    null,
                    Modifier.size(18.dp),
                    tint = fg,
                )
            }
            if (more)
                Box(
                    Modifier.width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
        }
        Column(Modifier.weight(1f).padding(start = 14.dp, bottom = 22.dp)) {
            MutedText(
                "${KINDS.first { it.first == e.kind }.second} · mulai ${e.start.takeIf { it.length == 10 }?.let(Clock::longDate) ?: "tidak dicatat"}"
            )
            Text(e.title, Modifier.padding(top = 2.dp), style = MaterialTheme.typography.titleSmall)
            if (e.detail.isNotBlank()) MutedText(e.detail)
            if (e.letter.isNotBlank()) MutedText("SK ${e.letter}")
            if (e.end.length == 10) MutedText("Sampai ${Clock.longDate(e.end)}")
        }
        if (running) Pill("Berlaku", Tone.SUCCESS)
    }
