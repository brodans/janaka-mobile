package com.janaka.presensi.ui.leave

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.LeaveUsage
import com.janaka.presensi.domain.Permission
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.AttachmentField
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.DateField
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.MeterRow
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Photo
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Refreshable
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.StatusPill
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.colors
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.periodText
import com.janaka.presensi.ui.components.reveal
import com.janaka.presensi.ui.components.reviewStatus
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.rememberImagePicker
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlinx.coroutines.flow.first
import org.koin.compose.viewmodel.koinViewModel

private val FILTERS = listOf("Semua", "Menunggu", "Disetujui", "Ditolak", "Dibatalkan")

@Composable
fun LeaveScreen(app: AppViewModel, bottom: @Composable () -> Unit, go: (String) -> Unit) {
    val vm: LeaveViewModel = koinViewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(FILTERS.first()) }
    Messages(vm.messages)
    Page(
        "Izin dan cuti",
        bottom = bottom,
        actions = {
            IconButton({ go(Routes.LEAVE_FORM) }) { Icon(Icons.Rounded.Add, "Ajukan izin") }
        },
    ) { pad ->
        val all = items ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        val rows =
            remember(all, filter) {
                all.filter { filter == FILTERS.first() || reviewStatus(it.status).label == filter }
            }
        Refreshable(app::refresh, Modifier.fillMaxSize().padding(top = pad.calculateTopPadding())) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(16.dp, 4.dp, 16.dp, pad.calculateBottomPadding() + 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item(key = "ringkas") {
                    UsageCard(
                        vm.usage(all),
                        LeaveUsage.upcoming(all, vm.today).firstOrNull(),
                        vm.today,
                    )
                }
                item(key = "baru") {
                    PrimaryButton(
                        "Ajukan izin atau cuti",
                        { go(Routes.LEAVE_FORM) },
                        icon = Icons.Rounded.Add,
                    )
                }
                item(key = "saring") { FilterRow(FILTERS, filter, { filter = it }) { it } }
                if (rows.isEmpty())
                    item(key = "kosong") {
                        EmptyState(
                            Icons.AutoMirrored.Rounded.EventNote,
                            if (all.isEmpty()) "Belum ada pengajuan"
                            else
                                "Tidak ada yang $filter".lowercase().replaceFirstChar {
                                    it.uppercase()
                                },
                            "Pengajuan dan keputusan admin tampil di sini.",
                        )
                    }
                items(rows, key = { it.id }) { p ->
                    LeaveRow(p, Modifier.animateItem()) { go(Routes.leave(p.id)) }
                }
            }
        }
    }
}

@Composable
private fun UsageCard(usage: List<Pair<String, Int>>, next: Permission?, today: String) = Panel {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "Terpakai tahun ini",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        Text("${usage.sumOf { it.second }} hari", style = MaterialTheme.typography.titleLarge)
    }
    if (usage.isEmpty())
        MutedText("Belum ada izin yang disetujui tahun ini.", Modifier.padding(top = 4.dp))
    val most = usage.firstOrNull()?.second ?: 1
    usage.take(4).forEach { (name, days) ->
        MeterRow(name, "$days hari", days / most.toFloat(), LocalStatusColors.current.series)
    }
    next?.let {
        HorizontalDivider(
            Modifier.padding(vertical = 10.dp),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.EventAvailable, null, tint = MaterialTheme.colorScheme.tertiary)
            Column(Modifier.padding(start = 12.dp)) {
                Text(
                    if (it.startDate <= today) "Sedang ${it.typeName}" else it.typeName,
                    style = MaterialTheme.typography.titleSmall,
                )
                MutedText(
                    periodText(it.startDate, it.endDate, it.dayCount) +
                        if (it.startDate > today)
                            " · ${Clock.dayCount(today, it.startDate) - 1} hari lagi"
                        else ""
                )
            }
        }
    }
}

@Composable
fun LeaveRow(p: Permission, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Panel(modifier, onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.typeName, style = MaterialTheme.typography.titleSmall)
                MutedText(periodText(p.startDate, p.endDate, p.dayCount))
            }
            StatusPill(p.status)
        }
        if (p.reason.isNotBlank()) MutedText(p.reason, Modifier.padding(top = 6.dp), maxLines = 2)
    }

@Composable
fun LeaveDetailScreen(id: String, onBack: () -> Unit) {
    val vm: LeaveViewModel = koinViewModel()
    val items by vm.items.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var asking by remember { mutableStateOf(false) }
    Messages(vm.messages)
    Page("Detail pengajuan", onBack) { pad ->
        val all = items ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        val p =
            all.firstOrNull { it.id == id }
                ?: return@Page EmptyState(
                    Icons.AutoMirrored.Rounded.EventNote,
                    "Pengajuan tidak ditemukan",
                    "Pengajuan mungkin sudah dihapus.",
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
                    Text(
                        p.typeName,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    StatusPill(p.status)
                }
                Spacer(Modifier.height(8.dp))
                InfoRow("Mulai", Clock.longDate(p.startDate))
                InfoRow("Selesai", Clock.longDate(p.endDate))
                InfoRow("Lama", "${p.dayCount} hari")
                InfoRow("Alasan", p.reason)
            }
            Panel(Modifier.reveal(1)) {
                Text(
                    "Perjalanan pengajuan",
                    Modifier.padding(bottom = 12.dp),
                    style = MaterialTheme.typography.titleMedium,
                )
                val sent = p.status !in setOf("QUEUED", "FAILED")
                Step(
                    "Dibuat",
                    if (p.createdAtMillis > 0)
                        "${Clock.longDate(Clock.dayKey(p.createdAtMillis))}, ${Clock.hhmm(p.createdAtMillis)}"
                    else "Tersimpan di HP",
                    Tone.SUCCESS,
                    true,
                )
                Step(
                    "Terkirim ke admin",
                    if (sent) "Diterima server" else "Menunggu jaringan",
                    if (sent) Tone.SUCCESS else Tone.WARNING,
                    true,
                )
                val decided = reviewStatus(p.status)
                val done = p.status in setOf("APPROVED", "REJECTED", "CANCELLED")
                Step(
                    if (done) decided.label else "Keputusan",
                    if (done)
                        p.reviewedBy.ifBlank {
                            if (p.status == "CANCELLED") "Oleh Anda" else "Admin"
                        }
                    else "Belum diproses",
                    if (done) decided.tone else Tone.NEUTRAL,
                    false,
                )
            }
            Photo(p.attachmentUrl, "Lampiran", Modifier.reveal(2))
            if (p.status in setOf("PENDING", "QUEUED", "FAILED"))
                OutlinedButton(
                    { asking = true },
                    Modifier.fillMaxWidth().height(50.dp),
                    enabled = !busy,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Batalkan pengajuan")
                }
        }
        if (asking)
            ConfirmDialog(
                "Batalkan pengajuan?",
                "${p.typeName}, ${periodText(p.startDate, p.endDate, p.dayCount)}.",
                "Batalkan pengajuan",
                true,
                { asking = false },
            ) {
                vm.cancel(p)
            }
    }
}

@Composable
private fun Step(title: String, body: String, tone: Tone, more: Boolean) =
    Row(Modifier.height(IntrinsicSize.Min)) {
        val (fg, bg) = tone.colors()
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(18.dp).clip(CircleShape).background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(fg))
            }
            if (more)
                Box(
                    Modifier.width(2.dp)
                        .weight(1f)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
        }
        Column(Modifier.padding(start = 12.dp, bottom = if (more) 18.dp else 0.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            MutedText(body)
        }
    }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LeaveFormScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    val vm: LeaveViewModel = koinViewModel()
    val types by vm.types.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var typeId by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf(vm.today) }
    var end by rememberSaveable { mutableStateOf(vm.today) }
    var reason by rememberSaveable { mutableStateOf("") }
    var attachment by remember { mutableStateOf<ByteArray?>(null) }
    val pick = rememberImagePicker { attachment = it }
    val type = types.firstOrNull { it.id == typeId }
    val days = Clock.dayCount(start, end)
    // Dikumpulkan di sini supaya pemeriksaan tanggal bentrok memakai data terbaru.
    vm.items.collectAsStateWithLifecycle()
    Messages(vm.messages)

    Page("Ajukan izin", onBack) { pad ->
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Jenis", style = MaterialTheme.typography.titleSmall)
            if (types.isEmpty())
                MutedText(
                    "Belum ada jenis izin yang aktif. Hubungi admin.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                types.forEach { t ->
                    FilterChip(
                        typeId == t.id,
                        { typeId = t.id },
                        { Text(t.name) },
                        shape = CircleShape,
                    )
                }
            }
            type?.let {
                MutedText(
                    "Maksimal ${it.maxDays} hari." +
                        if (it.requiresAttachment) " Lampiran foto wajib." else ""
                )
            }
            TileRow {
                DateField("Mulai", start, Modifier.weight(1f)) {
                    start = it
                    if (end < it) end = it
                }
                DateField("Selesai", end, Modifier.weight(1f)) { end = it }
            }
            if (days >= 1) {
                val over = type != null && days > type.maxDays
                Pill(
                    "$days hari" + if (over) ", melebihi batas ${type?.maxDays} hari" else "",
                    if (over) Tone.ERROR else Tone.INFO,
                    Icons.Rounded.DateRange,
                )
            }
            OutlinedTextField(
                reason,
                { if (it.length <= 1000) reason = it },
                Modifier.fillMaxWidth(),
                label = { Text("Alasan") },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                supportingText = { Text("${reason.length}/1000") },
            )
            AttachmentField(attachment, "Pilih foto lampiran", pick) { attachment = null }
            PrimaryButton(
                "Kirim pengajuan",
                { vm.submit(type, start, end, reason, attachment, onDone) },
                busy = busy,
            )
        }
    }
}
