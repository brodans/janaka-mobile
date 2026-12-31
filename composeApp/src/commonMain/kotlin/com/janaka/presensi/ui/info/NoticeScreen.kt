package com.janaka.presensi.ui.info

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.savedstate.read
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.Notice
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.FilterRow
import com.janaka.presensi.ui.components.GroupHeader
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SwipeToDelete
import com.janaka.presensi.ui.components.label
import kotlinx.coroutines.flow.map
import org.koin.compose.viewmodel.koinViewModel

private enum class NoticeKind(val label: String, val icon: ImageVector) {
    ALL("Semua", Icons.Rounded.Notifications),
    REMINDER("Pengingat", Icons.Rounded.Alarm),
    LEAVE("Izin", Icons.AutoMirrored.Rounded.EventNote),
    INFO("Informasi", Icons.Rounded.Campaign),
    SYSTEM("Aplikasi", Icons.Rounded.PhoneAndroid),
}

/** Jenis dibaca dari awalan id yang dibuat saat notifikasi diterbitkan. */
private fun Notice.kind() =
    when {
        id.startsWith("leave-") -> NoticeKind.LEAVE
        id.startsWith("info-") -> NoticeKind.INFO
        id.startsWith("reject-") || id.startsWith("update-") -> NoticeKind.SYSTEM
        else -> NoticeKind.REMINDER
    }

@Composable
fun NoticeScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: InfoViewModel = koinViewModel()
    val notices by vm.notices.collectAsStateWithLifecycle()
    // Yang belum dibaca saat layar dibuka tetap ditandai selama layar ini tampil.
    val fresh = remember { vm.notices.value.filter { !it.read }.map { it.id }.toSet() }
    var kind by rememberSaveable { mutableStateOf(NoticeKind.ALL) }
    var clearing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.markRead() }
    Page(
        "Notifikasi",
        onBack,
        actions = {
            if (notices.isNotEmpty())
                IconButton({ clearing = true }) { Icon(Icons.Rounded.DeleteSweep, "Hapus semua") }
        },
    ) { pad ->
        if (notices.isEmpty())
            return@Page EmptyState(
                Icons.Rounded.NotificationsNone,
                "Belum ada notifikasi",
                "Pengingat, keputusan izin, dan pengumuman tampil di sini.",
                Modifier.padding(pad),
            )
        val rows =
            notices
                .filter { kind == NoticeKind.ALL || it.kind() == kind }
                .sortedByDescending { it.atMillis }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "saring") { FilterRow(NoticeKind.entries, kind, { kind = it }) { it.label } }
            if (rows.isEmpty())
                item(key = "kosong") {
                    EmptyState(
                        kind.icon,
                        "Tidak ada notifikasi ${kind.label.lowercase()}",
                        "Pilih jenis lain untuk melihat yang tersedia.",
                    )
                }
            rows
                .groupBy { Clock.dayKey(it.atMillis) }
                .forEach { (day, list) ->
                    item(key = day) {
                        GroupHeader(if (day == vm.today) "Hari ini" else Clock.longDate(day))
                    }
                    items(list, key = { it.id }) { n ->
                        SwipeToDelete({ vm.remove(n.id) }, Modifier.animateItem()) {
                            NoticeRow(n, n.id in fresh) {
                                when (n.kind()) {
                                    NoticeKind.LEAVE -> go(Routes.LEAVE)
                                    NoticeKind.INFO -> go(Routes.INFO)
                                    NoticeKind.SYSTEM ->
                                        go(
                                            if (n.id.startsWith("reject-")) Routes.OUTBOX
                                            else Routes.SETTINGS
                                        )
                                    else -> go(Routes.PUNCH)
                                }
                            }
                        }
                    }
                }
        }
    }
    if (clearing)
        ConfirmDialog(
            "Hapus semua notifikasi?",
            "Riwayat notifikasi di HP ini akan dikosongkan.",
            "Hapus",
            true,
            { clearing = false },
        ) {
            vm.clear()
        }
}

@Composable
private fun NoticeRow(n: Notice, fresh: Boolean, onClick: () -> Unit) =
    Panel(onClick = onClick, padding = 14.dp) {
        Row {
            Box(
                Modifier.size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    n.kind().icon,
                    null,
                    Modifier.size(20.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    if (fresh)
                        Box(
                            Modifier.padding(end = 6.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                    MutedText(Clock.hhmm(n.atMillis), style = MaterialTheme.typography.labelSmall)
                }
                MutedText(n.body, Modifier.padding(top = 2.dp), MaterialTheme.typography.bodyMedium)
            }
        }
    }
