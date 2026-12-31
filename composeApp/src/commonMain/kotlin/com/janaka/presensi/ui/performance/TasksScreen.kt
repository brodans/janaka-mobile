package com.janaka.presensi.ui.performance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.UnfoldMore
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.TaskForm
import com.janaka.presensi.domain.WorkTask
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.components.AttachmentField
import com.janaka.presensi.ui.components.AttachmentView
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.DateField
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.GroupHeader
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.MonthPicker
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.PillTabs
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.Sheet
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.StatTile
import com.janaka.presensi.ui.components.StatusPill
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.TimeField
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.reviewStatus
import com.janaka.presensi.ui.components.tone
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDateTime
import org.koin.compose.viewmodel.koinViewModel

private val STATES = listOf("Semua", "Menunggu", "Disetujui", "Ditolak")

private fun timeText(t: WorkTask): String {
    val start = Clock.parse(t.start)
    val end = Clock.parse(t.end)
    fun hm(d: kotlinx.datetime.LocalDateTime) = Clock.fromMinutes(d.hour * 60 + d.minute)
    return when {
        start == null -> Clock.shortDate(t.recordDate)
        end == null -> "${hm(start)} · belum diakhiri"
        start.date == end.date -> "${hm(start)}–${hm(end)}"
        else ->
            "${Clock.shortDate(start.date.toString())} ${hm(start)} – ${Clock.shortDate(end.date.toString())} ${hm(end)}"
    }
}

@Composable
fun TaskRow(t: WorkTask, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Panel(modifier, onClick, 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MutedText(t.kind, Modifier.weight(1f), MaterialTheme.typography.labelMedium)
            StatusPill(t.status)
        }
        Text(
            t.title.ifBlank { t.note }.ifBlank { "Tanpa judul" },
            Modifier.padding(top = 6.dp),
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Schedule,
                null,
                Modifier.size(14.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            MutedText(timeText(t), Modifier.padding(start = 5.dp), maxLines = 1)
        }
    }

@Composable
fun TaskDetail(t: WorkTask) {
    Text(t.title.ifBlank { "Kegiatan" }, style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    StatusPill(t.status)
    Spacer(Modifier.height(8.dp))
    if (t.userName.isNotBlank()) InfoRow("Pegawai", t.userName)
    InfoRow("Jenis", t.kind)
    InfoRow("Tanggal", Clock.longDate(t.recordDate))
    InfoRow("Waktu", timeText(t))
    InfoRow(if (t.fromActivity) "Lokasi" else "Uraian", t.note)
    if (t.letterNumber.isNotBlank()) InfoRow("Nomor surat", t.letterNumber)
    if (t.reviewedBy.isNotBlank()) InfoRow("Diverifikasi oleh", t.reviewedBy)
    AttachmentView(t.attachmentUrl, "Bukti kegiatan", Modifier.padding(top = 8.dp))
}

@Composable
fun TasksScreen(onBack: () -> Unit, onNew: () -> Unit) {
    val vm: TasksViewModel = koinViewModel()
    val month by vm.month.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(STATES.first()) }
    var query by rememberSaveable { mutableStateOf("") }
    var open by remember { mutableStateOf<WorkTask?>(null) }
    Messages(vm.messages)
    Page(
        "Kegiatan kerja",
        onBack,
        actions = { IconButton(onNew) { Icon(Icons.Rounded.Add, "Catat kegiatan") } },
    ) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            val s = state?.takeIf { it.month == month }
            MonthPicker(month, s == null || month < s.today.take(7), vm::move)
            if (s == null) return@Column SkeletonList()
            val rows =
                remember(s, filter, query) {
                    s.tasks.filter { t ->
                        (filter == STATES.first() || reviewStatus(t.status).label == filter) &&
                            (query.isBlank() || "${t.title} ${t.note}".contains(query, true))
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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "angka") {
                    TileRow {
                        StatTile(
                            Icons.Rounded.CheckCircle,
                            "${s.tasks.count { it.isApproved }}",
                            "Disetujui",
                            Modifier.weight(1f),
                            Tone.SUCCESS,
                        )
                        StatTile(
                            Icons.Rounded.HourglassTop,
                            "${s.tasks.count { it.status == "PENDING" }}",
                            "Menunggu",
                            Modifier.weight(1f),
                            Tone.INFO,
                        )
                        StatTile(
                            Icons.Rounded.Cancel,
                            "${s.tasks.count { reviewStatus(it.status).tone == Tone.ERROR }}",
                            "Ditolak",
                            Modifier.weight(1f),
                            Tone.ERROR,
                        )
                    }
                }
                if (s.locked)
                    item(key = "kunci") {
                        Banner(
                            "Periode sudah dikunci",
                            "Kegiatan bulan ini tidak dapat ditambah lagi.",
                            Tone.INFO,
                            Icons.Rounded.Lock,
                        )
                    }
                else
                    item(key = "baru") {
                        PrimaryButton("Catat kegiatan", onNew, icon = Icons.Rounded.Add)
                    }
                item(key = "cari") { SearchField(query, { query = it }, "Cari kegiatan") }
                item(key = "saring") { FilterRow(STATES, filter, { filter = it }) { it } }
                if (rows.isEmpty())
                    item(key = "kosong") {
                        EmptyState(
                            Icons.Rounded.TaskAlt,
                            "Tidak ada kegiatan",
                            "Kegiatan yang Anda catat dan aktivitas dari kamera tampil di sini.",
                        )
                    }
                rows
                    .groupBy { it.recordDate }
                    .forEach { (day, list) ->
                        item(key = day) { GroupHeader(Clock.longDate(day)) }
                        items(list, key = { it.id }) { t ->
                            TaskRow(t, Modifier.animateItem()) { open = t }
                        }
                    }
            }
        }
    }
    open?.let { t ->
        Sheet({ open = null }) {
            TaskDetail(t)
            if (t.status == "QUEUED" || t.status == "FAILED")
                OutlinedButton(
                    {
                        open = null
                        vm.discard(t)
                    },
                    Modifier.fillMaxWidth().padding(top = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Text("Hapus dari antrean")
                }
        }
    }
}

@Composable
fun TaskFormScreen(onBack: () -> Unit, onDone: (String) -> Unit) {
    val vm: TasksViewModel = koinViewModel()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val duties by vm.duties.collectAsStateWithLifecycle()
    // Dikumpulkan di sini supaya pemeriksaan bulan terkunci memakai data terbaru.
    vm.locked.collectAsStateWithLifecycle()
    var kind by rememberSaveable { mutableStateOf(TaskForm.KINDS.first()) }
    var title by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var letter by rememberSaveable { mutableStateOf("") }
    var startDay by rememberSaveable { mutableStateOf(vm.today) }
    var endDay by rememberSaveable { mutableStateOf(vm.today) }
    var startTime by rememberSaveable { mutableStateOf("08:00") }
    var endTime by rememberSaveable { mutableStateOf("10:00") }
    val attachment by vm.attachment.collectAsStateWithLifecycle()
    var choosing by remember { mutableStateOf(false) }
    val form = TaskForm(kind, title, note, letter, startDay, startTime, endDay, endTime)
    Messages(vm.messages)
    Page("Catat kegiatan", onBack) { pad ->
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PillTabs(
                TaskForm.KINDS,
                TaskForm.KINDS.indexOf(kind),
                {
                    kind = TaskForm.KINDS[it]
                    title = ""
                },
            )
            if (kind == TaskForm.KINDS.first() && duties.isNotEmpty())
                Panel(onClick = { choosing = true }, padding = 14.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            MutedText(
                                "Tugas pokok dan fungsi",
                                style = MaterialTheme.typography.labelSmall,
                            )
                            Text(
                                title.ifBlank { "Pilih tupoksi" },
                                style = MaterialTheme.typography.titleSmall,
                            )
                        }
                        Icon(
                            Icons.Rounded.UnfoldMore,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            else
                OutlinedTextField(
                    title,
                    { if (it.length <= 300) title = it },
                    Modifier.fillMaxWidth(),
                    label = { Text("Nama kegiatan") },
                    shape = MaterialTheme.shapes.medium,
                )
            OutlinedTextField(
                note,
                { if (it.length <= 1000) note = it },
                Modifier.fillMaxWidth(),
                label = { Text("Uraian dan hasil") },
                minLines = 3,
                shape = MaterialTheme.shapes.medium,
                supportingText = { Text("${note.length}/1000") },
            )
            TileRow {
                DateField("Tanggal mulai", startDay, Modifier.weight(1f)) {
                    startDay = it
                    if (endDay < it) endDay = it
                }
                TimeField("Jam mulai", startTime, Modifier.weight(1f)) { startTime = it }
            }
            TileRow {
                DateField("Tanggal selesai", endDay, Modifier.weight(1f)) { endDay = it }
                TimeField("Jam selesai", endTime, Modifier.weight(1f)) { endTime = it }
            }
            MutedText(
                if (form.minutes > 0) "Lama kegiatan ${Clock.duration(form.minutes)}"
                else "Waktu selesai harus setelah waktu mulai."
            )
            OutlinedTextField(
                letter,
                { if (it.length <= 100) letter = it },
                Modifier.fillMaxWidth(),
                label = { Text("Nomor surat tugas (opsional)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
            )
            AttachmentField(attachment, vm::attach) { vm.attachment.value = null }
            PrimaryButton(
                "Kirim kegiatan",
                { vm.submit(form, onDone) },
                busy = busy,
            )
        }
    }
    if (choosing) {
        var query by remember { mutableStateOf("") }
        Sheet({ choosing = false }) {
            Text("Pilih tupoksi", style = MaterialTheme.typography.titleLarge)
            SearchField(query, { query = it }, "Cari tupoksi", Modifier.padding(vertical = 12.dp))
            val rows = duties.filter { it.name.contains(query, true) }
            if (rows.isEmpty()) MutedText("Tidak ditemukan.", Modifier.padding(vertical = 16.dp))
            rows.take(100).forEach { d ->
                Text(
                    d.name,
                    Modifier.fillMaxWidth()
                        .clickable {
                            title = d.name
                            choosing = false
                        }
                        .padding(vertical = 13.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
