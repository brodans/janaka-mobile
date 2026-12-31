package com.janaka.presensi.ui.team

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.PhonelinkErase
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Member
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.domain.TeamBoard
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.Avatar
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.DateField
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.Entry
import com.janaka.presensi.ui.components.EntryLine
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Photo
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.Sheet
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.TileRow
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.tone
import com.janaka.presensi.ui.recap
import kotlin.math.min
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import org.koin.compose.viewmodel.koinViewModel

private val FILTERS = listOf("Semua", "Aktif", "Nonaktif", "Belum terikat HP")

@Composable
fun MembersScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: MembersViewModel = koinViewModel()
    val members by vm.members.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(FILTERS.first()) }
    fun Member.accepts(f: String) =
        when (f) {
            "Aktif" -> profile.isActive
            "Nonaktif" -> !profile.isActive
            "Belum terikat HP" -> profile.isActive && !hasDevice
            else -> true
        }
    Page("Daftar pegawai", onBack) { pad ->
        val all = members ?: return@Page SkeletonList(Modifier.padding(pad))
        val rows =
            remember(all, query, filter) { all.filter { it.accepts(filter) && it.matches(query) } }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "cari") { SearchField(query, { query = it }, "Cari nama, NIP, atau unit") }
            item(key = "saring") {
                FilterRow(
                    FILTERS,
                    filter,
                    { filter = it },
                    count = { f -> all.count { it.accepts(f) } },
                ) {
                    it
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
            items(rows, key = { it.id }) { m ->
                Panel(Modifier.animateItem(), { go(Routes.member(m.id)) }, 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(m.name, m.profile.photoUrl, 44.dp)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                m.name,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MutedText(m.profile.employeeNumber, maxLines = 1)
                            MutedText(m.unit, maxLines = 1)
                        }
                        if (!m.profile.isActive) Pill("Nonaktif", Tone.ERROR)
                        else if (!m.hasDevice) Pill("Tanpa HP", Tone.WARNING)
                    }
                }
            }
        }
    }
}

@Composable
fun MemberScreen(id: String, me: Profile?, onBack: () -> Unit) {
    val vm: MembersViewModel = koinViewModel()
    val members by vm.members.collectAsStateWithLifecycle()
    val board by vm.board.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf("") }
    Messages(vm.messages)
    Page("Pegawai", onBack) { pad ->
        val all = members ?: return@Page SkeletonList(Modifier.padding(pad), header = true)
        val m =
            all.firstOrNull { it.id == id }
                ?: return@Page EmptyState(
                    Icons.Rounded.PersonOff,
                    "Pegawai tidak ditemukan",
                    "Datanya mungkin sudah dipindah ke instansi lain.",
                    Modifier.padding(pad),
                )
        val p = m.profile
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(m.name, p.photoUrl, 88.dp)
                Text(
                    p.fullName,
                    Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                )
                MutedText(p.employeeNumber, style = MaterialTheme.typography.bodyMedium)
            }
            val row = board?.rows?.firstOrNull { it.member.id == id }
            if (row != null)
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Hari ini",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Pill(row.group.label, row.group.tone())
                    }
                    InfoRow(
                        "Jadwal",
                        row.recap.shift?.let { "${it.name}, ${it.startTime}–${it.endTime}" }
                            ?: row.recap.note,
                    )
                    InfoRow("Masuk", row.recap.checkIn)
                    InfoRow("Pulang", row.recap.checkOut)
                    val a = row.attendance
                    if (a != null) {
                        InfoRow("Alamat masuk", a.checkInAddress)
                        if (a.flagged)
                            Banner(
                                "Perangkat ditandai",
                                a.flags,
                                Tone.WARNING,
                                Icons.Rounded.Security,
                            )
                        if (a.checkInPhotoUrl.isNotBlank() || a.checkOutPhotoUrl.isNotBlank())
                            TileRow {
                                if (a.checkInPhotoUrl.isNotBlank())
                                    Photo(
                                        a.checkInPhotoUrl,
                                        "Foto masuk ${m.name}",
                                        Modifier.weight(1f).padding(top = 8.dp),
                                    )
                                if (a.checkOutPhotoUrl.isNotBlank())
                                    Photo(
                                        a.checkOutPhotoUrl,
                                        "Foto pulang ${m.name}",
                                        Modifier.weight(1f).padding(top = 8.dp),
                                    )
                            }
                    }
                }
            Panel {
                InfoRow("Jabatan", p.jabatan)
                InfoRow("Unit kerja", m.unit)
                InfoRow("Instansi", m.agency)
                InfoRow("Nomor HP", p.phone)
                InfoRow(
                    "Perangkat",
                    p.boundDeviceLabel.ifBlank { if (m.hasDevice) "Terikat" else "Belum terikat" },
                )
                InfoRow("Akun", if (p.isActive) "Aktif" else "Nonaktif")
            }
            if (me?.canApprove == true)
                Panel(padding = 0.dp) {
                    Entry(
                        Icons.Rounded.EditCalendar,
                        "Beri dispensasi",
                        "Untuk kendala teknis saat presensi",
                        if (busy) null else ({ dialog = "dispensasi" }),
                    )
                    if (m.hasDevice) {
                        EntryLine()
                        Entry(
                            Icons.Rounded.PhonelinkErase,
                            "Reset perangkat",
                            "Pegawai bisa masuk dari HP lain",
                            if (busy) null else ({ dialog = "reset" }),
                        )
                    }
                    if (p.uid != me.uid) {
                        EntryLine()
                        Entry(
                            if (p.isActive) Icons.Rounded.PersonOff else Icons.Rounded.PersonAdd,
                            if (p.isActive) "Nonaktifkan akun" else "Aktifkan akun",
                            onClick = if (busy) null else ({ dialog = "aktif" }),
                        )
                    }
                }
        }
        when (dialog) {
            "reset" ->
                ConfirmDialog(
                    "Reset perangkat ${m.name}?",
                    "HP yang sekarang dilepas dari akun. HP berikutnya yang dipakai masuk akan terikat.",
                    "Reset",
                    true,
                    { dialog = "" },
                ) {
                    vm.resetDevice(m)
                }
            "aktif" ->
                ConfirmDialog(
                    if (p.isActive) "Nonaktifkan ${m.name}?" else "Aktifkan ${m.name}?",
                    if (p.isActive) "Pegawai tidak bisa masuk atau presensi sampai diaktifkan lagi."
                    else "Pegawai bisa masuk dan presensi kembali.",
                    if (p.isActive) "Nonaktifkan" else "Aktifkan",
                    p.isActive,
                    { dialog = "" },
                ) {
                    vm.setActive(m, !p.isActive)
                }
            "dispensasi" ->
                DispensationSheet(
                    m,
                    vm.today,
                    busy,
                    { day, kind, note -> vm.dispensation(m, day, kind, note) { dialog = "" } },
                ) {
                    dialog = ""
                }
        }
    }
}

@Composable
private fun DispensationSheet(
    m: Member,
    today: String,
    busy: Boolean,
    onSave: (String, Int, String) -> Unit,
    onClose: () -> Unit,
) =
    Sheet(onClose) {
        var day by rememberSaveable { mutableStateOf(today) }
        var kind by rememberSaveable { mutableIntStateOf(1) }
        var note by rememberSaveable { mutableStateOf("") }
        Text("Dispensasi ${m.name}", style = MaterialTheme.typography.titleLarge)
        MutedText(
            "Hari itu dihitung hadir walau tidak ada presensi.",
            Modifier.padding(top = 2.dp, bottom = 12.dp),
            MaterialTheme.typography.bodyMedium,
        )
        DateField("Tanggal", day) { day = it }
        Spacer(Modifier.height(8.dp))
        TeamBoard.DISPENSATIONS.forEach { (code, label) ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(kind == code, role = Role.RadioButton) { kind = code }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(kind == code, null)
                Text(
                    label,
                    Modifier.padding(start = 12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        OutlinedTextField(
            note,
            { if (it.length <= 300) note = it },
            Modifier.fillMaxWidth().padding(vertical = 12.dp),
            label = { Text("Keterangan (opsional)") },
            shape = MaterialTheme.shapes.medium,
        )
        PrimaryButton("Simpan dispensasi", { onSave(day, kind, note) }, busy = busy)
    }
