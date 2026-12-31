package com.janaka.presensi.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.OutboxItem
import com.janaka.presensi.domain.Payload
import com.janaka.presensi.domain.PunchMode
import com.janaka.presensi.ui.AppViewModel
import com.janaka.presensi.ui.Messages
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.ConfirmDialog
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.Refreshable
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.periodText

private class Summary(val title: String, val body: String, val icon: ImageVector)

private fun Payload.summary() =
    when (this) {
        is Payload.Punch ->
            Summary(
                if (mode == PunchMode.IN) "Presensi masuk" else "Presensi pulang",
                "${Clock.longDate(recordDate)}, ${Clock.hhmm(atMillis)}",
                Icons.Rounded.CameraAlt,
            )
        is Payload.Report ->
            Summary(
                "Aktivitas",
                "${Clock.longDate(recordDate)}, ${Clock.hhmm(atMillis)}\n$note",
                Icons.Rounded.WorkOutline,
            )
        is Payload.Task ->
            Summary(
                "Kegiatan kerja",
                "${Clock.longDate(recordDate)}\n$title",
                Icons.Rounded.TaskAlt,
            )
        is Payload.Leave ->
            Summary(
                typeName,
                periodText(startDate, endDate, dayCount),
                Icons.AutoMirrored.Rounded.EventNote,
            )
    }

@Composable
fun OutboxScreen(app: AppViewModel, onBack: () -> Unit) {
    val queue by app.queue.collectAsStateWithLifecycle()
    val busy by app.busy.collectAsStateWithLifecycle()
    var removing by remember { mutableStateOf<OutboxItem?>(null) }
    Messages(app.messages)
    Page("Antrean kiriman", onBack) { pad ->
        Refreshable(app::refresh, Modifier.fillMaxSize().padding(pad)) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (queue.isEmpty())
                    item(key = "kosong") {
                        EmptyState(
                            Icons.Rounded.CloudDone,
                            "Semua data terkirim",
                            "Presensi, izin, dan kegiatan yang dibuat tanpa internet menunggu di sini.",
                        )
                    }
                else
                    item(key = "ket") {
                        Banner(
                            "Tersimpan aman di HP",
                            "Kiriman dikirim otomatis saat online. Jam presensi tetap memakai jam pengambilan foto.",
                            Tone.INFO,
                            Icons.Rounded.CloudUpload,
                        )
                    }
                items(queue, key = { it.id }) {
                    OutboxRow(
                        it,
                        busy,
                        { app.retry(it.id) },
                        { removing = it },
                        Modifier.animateItem(),
                    )
                }
            }
        }
    }
    removing?.let { item ->
        ConfirmDialog(
            "Hapus kiriman?",
            "${item.payload.summary().title} belum diterima server dan tidak bisa dikembalikan setelah dihapus.",
            "Hapus",
            true,
            { removing = null },
        ) {
            app.discard(item.id)
        }
    }
}

@Composable
private fun OutboxRow(
    item: OutboxItem,
    busy: Boolean,
    onRetry: () -> Unit,
    onDiscard: () -> Unit,
    modifier: Modifier,
) =
    Panel(modifier) {
        val s = item.payload.summary()
        val reason = item.rejection
        Row {
            Icon(
                s.icon,
                null,
                tint =
                    if (reason == null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.error,
            )
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(s.title, style = MaterialTheme.typography.titleSmall)
                MutedText(s.body, maxLines = 3)
            }
            Pill(
                if (reason == null) "Menunggu" else "Ditolak",
                if (reason == null) Tone.WARNING else Tone.ERROR,
            )
        }
        if (reason != null)
            Text(
                reason,
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
            if (reason != null) TextButton(onDiscard, enabled = !busy) { Text("Hapus") }
            TextButton(onRetry, enabled = !busy) {
                Text(if (reason == null) "Kirim sekarang" else "Coba lagi")
            }
        }
    }
