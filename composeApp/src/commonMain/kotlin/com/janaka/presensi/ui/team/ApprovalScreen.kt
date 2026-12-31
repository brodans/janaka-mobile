package com.janaka.presensi.ui.team

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.ReviewStatus
import com.janaka.presensi.domain.WorkTask
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.components.AttachmentView
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.LocalHaptics
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Photo
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.Sheet
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.StatusPill
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.icon
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.periodText
import com.janaka.presensi.ui.components.reviewStatus
import com.janaka.presensi.ui.performance.TaskDetail
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.number
import org.koin.compose.viewmodel.koinViewModel

private val STATES =
    listOf("PENDING" to "Menunggu", "APPROVED" to "Disetujui", "REJECTED" to "Ditolak")

private fun matches(status: String, wanted: String) =
    reviewStatus(status).label == STATES.first { it.first == wanted }.second

@Composable
fun ApprovalScreen(me: Profile?, onBack: () -> Unit) {
    val vm: ApprovalViewModel = koinViewModel()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var state by rememberSaveable { mutableStateOf("PENDING") }
    val allowed = me?.canApprove == true
    Messages(vm.messages)
    Page("Persetujuan", onBack) { pad ->
        Column(Modifier.padding(top = pad.calculateTopPadding())) {
            val counts = listOf(pending.leave, pending.activities, pending.tasks, pending.photos)
            FilterRow(
                listOf(0, 1, 2, 3),
                tab,
                { tab = it },
                Modifier.padding(horizontal = 16.dp),
                { counts[it].takeIf { n -> n > 0 } },
            ) {
                listOf("Izin", "Aktivitas", "Kegiatan", "Foto profil")[it]
            }
            if (tab != 3)
                FilterRow(
                    STATES.map { it.first },
                    state,
                    { state = it },
                    Modifier.padding(horizontal = 16.dp),
                ) { s ->
                    STATES.first { it.first == s }.second
                }
            if (!allowed)
                Box(Modifier.padding(16.dp)) {
                    Banner(
                        "Hanya melihat",
                        "Peran Anda tidak dapat memberi keputusan.",
                        Tone.INFO,
                        Icons.Rounded.Lock,
                    )
                }
            val inset = PaddingValues(16.dp, 8.dp, 16.dp, pad.calculateBottomPadding() + 24.dp)
            when (tab) {
                0 -> LeaveTab(vm, state, allowed, busy, inset)
                1 -> ActivityTab(vm, state, allowed, busy, inset)
                2 -> TaskTab(vm, state, allowed, busy, inset)
                else -> PhotoTab(vm, allowed, busy, inset)
            }
        }
    }
}

@Composable
private fun <T : Any> ReviewList(
    all: List<T>?,
    rows: List<T>,
    key: (T) -> Any,
    inset: PaddingValues,
    head: (@Composable () -> Unit)? = null,
    row: @Composable (T, Modifier) -> Unit,
) {
    if (all == null) return SkeletonList(Modifier.padding(top = 8.dp))
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = inset,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (head != null && rows.isNotEmpty()) item(key = "kepala") { head() }
        if (rows.isEmpty())
            item(key = "kosong") {
                EmptyState(
                    Icons.Rounded.TaskAlt,
                    "Tidak ada data",
                    "Semua yang masuk sudah ditangani atau belum ada pengajuan.",
                )
            }
        items(rows, key = key) { row(it, Modifier.animateItem()) }
    }
}

@Composable
private fun Person(name: String, number: String, trailing: @Composable () -> Unit) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Avatar(name, "", 38.dp)
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                name.ifBlank { "Tanpa nama" },
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            MutedText(number, maxLines = 1)
        }
        trailing()
    }

/** Dari menunggu: setujui atau tolak. Dari keputusan: kembalikan. */
@Composable
private fun Decision(status: String, busy: Boolean, onReview: (ReviewStatus) -> Unit) =
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val haptics = LocalHaptics.current
        if (reviewStatus(status).label == "Menunggu") {
            OutlinedButton(
                {
                    haptics?.tick()
                    onReview(ReviewStatus.REJECTED)
                },
                Modifier.weight(1f),
                enabled = !busy,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text("Tolak", color = MaterialTheme.colorScheme.error)
            }
            Button(
                {
                    haptics?.confirm()
                    onReview(ReviewStatus.APPROVED)
                },
                Modifier.weight(1f),
                enabled = !busy,
                shape = MaterialTheme.shapes.medium,
            ) {
                Text("Setujui")
            }
        } else
            TextButton({ onReview(ReviewStatus.PENDING) }, enabled = !busy) {
                Text("Kembalikan ke menunggu")
            }
    }

@Composable
private fun LeaveTab(
    vm: ApprovalViewModel,
    state: String,
    allowed: Boolean,
    busy: Boolean,
    inset: PaddingValues,
) {
    val all by vm.leave.collectAsStateWithLifecycle()
    val rows = all.orEmpty().filter { matches(it.status, state) }
    ReviewList(all, rows, { it.id }, inset) { p, modifier ->
        Panel(modifier) {
            Person(p.userName, p.employeeNumber) { StatusPill(p.status) }
            Text(
                p.typeName,
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            MutedText(periodText(p.startDate, p.endDate, p.dayCount))
            Text(
                p.reason,
                Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
            AttachmentView(
                p.attachmentUrl,
                "Lampiran ${p.userName}",
                Modifier.padding(top = 10.dp),
                16f / 9f,
            )
            if (allowed) Decision(p.status, busy) { vm.review(p, it) }
        }
    }
}

@Composable
private fun ApproveAll(count: Int, busy: Boolean, onConfirm: () -> Unit) {
    var asking by remember { mutableStateOf(false) }
    PrimaryButton(
        "Setujui semua ($count)",
        { asking = true },
        busy = busy,
        icon = Icons.Rounded.DoneAll,
    )
    if (asking)
        ConfirmDialog(
            "Setujui $count data?",
            "Semua yang tampil di daftar ini akan dihitung sebagai produktivitas pegawai.",
            "Setujui semua",
            onClose = { asking = false },
            onConfirm = onConfirm,
        )
}

@Composable
private fun ActivityTab(
    vm: ApprovalViewModel,
    state: String,
    allowed: Boolean,
    busy: Boolean,
    inset: PaddingValues,
) {
    val all by vm.activities.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val rows =
        all.orEmpty().filter {
            matches(it.status, state) &&
                (query.isBlank() ||
                    it.userName.contains(query, true) ||
                    it.note.contains(query, true))
        }
    Column {
        SearchField(
            query,
            { query = it },
            "Cari pegawai atau uraian",
            Modifier.padding(horizontal = 16.dp),
        )
        ReviewList(
            all,
            rows,
            { it.id },
            inset,
            if (allowed && state == "PENDING")
                ({ ApproveAll(rows.size, busy) { vm.reviewAll(rows, ReviewStatus.APPROVED) } })
            else null,
        ) { a, modifier ->
            Panel(modifier) {
                Person(a.userName, a.employeeNumber) { StatusPill(a.status) }
                MutedText(
                    "${Clock.longDate(a.recordDate)}, ${a.time}",
                    Modifier.padding(top = 10.dp),
                )
                Text(
                    a.note,
                    Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (a.address.isNotBlank())
                    MutedText(a.address, Modifier.padding(top = 4.dp), maxLines = 2)
                Photo(
                    a.photoUrl,
                    "Aktivitas ${a.userName}",
                    Modifier.padding(top = 10.dp),
                    16f / 9f,
                )
                if (allowed) Decision(a.status, busy) { vm.review(a, it) }
            }
        }
    }
}

@Composable
private fun TaskTab(
    vm: ApprovalViewModel,
    state: String,
    allowed: Boolean,
    busy: Boolean,
    inset: PaddingValues,
) {
    val all by vm.tasks.collectAsStateWithLifecycle()
    var open by remember { mutableStateOf<WorkTask?>(null) }
    val rows = all.orEmpty().filter { matches(it.status, state) }
    ReviewList(
        all,
        rows,
        { it.id },
        inset,
        if (allowed && state == "PENDING")
            ({ ApproveAll(rows.size, busy) { vm.reviewTasks(rows, ReviewStatus.APPROVED) } })
        else null,
    ) { t, modifier ->
        Panel(modifier, { open = t }) {
            Person(t.userName, t.employeeNumber) { StatusPill(t.status) }
            Text(
                t.title,
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            MutedText("${Clock.longDate(t.recordDate)} · ${t.kind}")
            if (t.note.isNotBlank())
                MutedText(
                    t.note,
                    Modifier.padding(top = 4.dp),
                    MaterialTheme.typography.bodyMedium,
                    3,
                )
            if (allowed) Decision(t.status, busy) { vm.review(t, it) }
        }
    }
    open?.let { t -> Sheet({ open = null }) { TaskDetail(t) } }
}

@Composable
private fun PhotoTab(vm: ApprovalViewModel, allowed: Boolean, busy: Boolean, inset: PaddingValues) {
    val all by vm.photos.collectAsStateWithLifecycle()
    ReviewList(all, all.orEmpty(), { it.userId }, inset) { p, modifier ->
        Panel(modifier) {
            Person(p.name, p.employeeNumber) { Pill("Menunggu", Tone.INFO) }
            TileRow {
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    MutedText("Sekarang", Modifier.padding(bottom = 4.dp))
                    if (p.currentUrl.isBlank())
                        Box(
                            Modifier.fillMaxWidth()
                                .aspectRatio(3f / 4f)
                                .clip(MaterialTheme.shapes.large)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            MutedText("Belum ada")
                        }
                    else Photo(p.currentUrl, "Foto ${p.name} sekarang", scale = ContentScale.Crop)
                }
                Column(Modifier.weight(1f).padding(top = 10.dp)) {
                    MutedText("Diajukan", Modifier.padding(bottom = 4.dp))
                    Photo(p.url, "Foto baru ${p.name}", scale = ContentScale.Crop)
                }
            }
            if (allowed) Decision("PENDING", busy) { vm.review(p, it == ReviewStatus.APPROVED) }
        }
    }
}
