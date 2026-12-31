package com.janaka.presensi.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarViewMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.AppSettings
import com.janaka.presensi.domain.Profile
import com.janaka.presensi.ui.Routes
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.GroupHeader
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SearchField
import com.janaka.presensi.ui.components.SkeletonList
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.components.pressable
import com.janaka.presensi.ui.components.reveal
import org.koin.compose.viewmodel.koinViewModel

data class Service(
    val icon: ImageVector,
    val label: String,
    val route: String,
    val group: String,
    val words: String = "",
    val quick: Boolean = false,
)

internal val ALL_SERVICES = Service(Icons.Rounded.GridView, "Semua", Routes.SERVICES, "")

/** Satu daftar menu untuk Beranda dan halaman Semua menu, disaring menurut peran. */
fun services(p: Profile, settings: AppSettings): List<Service> = buildList {
    add(
        Service(
            Icons.Rounded.CameraAlt,
            "Presensi",
            Routes.PUNCH,
            "Presensi",
            "absen masuk pulang foto",
        )
    )
    if (settings.activity.enabled)
        add(
            Service(
                Icons.Rounded.Work,
                "Aktivitas",
                Routes.ACTIVITY,
                "Presensi",
                "lapor kerja foto",
                true,
            )
        )
    add(
        Service(
            Icons.Rounded.CalendarMonth,
            "Jadwal",
            Routes.SCHEDULE,
            "Presensi",
            "shift roster libur",
            true,
        )
    )
    add(Service(Icons.Rounded.History, "Riwayat", Routes.HISTORY, "Presensi", "masuk pulang"))
    add(Service(Icons.Rounded.Map, "Lokasi", Routes.ZONE, "Presensi", "peta radius kantor", true))
    add(
        Service(
            Icons.Rounded.Verified,
            "Cek kesiapan",
            Routes.READINESS,
            "Presensi",
            "gps izin kamera masalah",
        )
    )
    add(
        Service(
            Icons.Rounded.WorkspacePremium,
            "Kinerja",
            Routes.PERFORMANCE,
            "Kinerja",
            "tpp tunjangan skp disiplin",
            true,
        )
    )
    add(
        Service(
            Icons.Rounded.TaskAlt,
            "Kegiatan",
            Routes.TASKS,
            "Kinerja",
            "tupoksi tukin produktivitas",
            true,
        )
    )
    add(
        Service(Icons.Rounded.Assessment, "Rekap", Routes.RECAP, "Kinerja", "bulanan pdf csv", true)
    )
    add(
        Service(
            Icons.Rounded.CalendarViewMonth,
            "Tahunan",
            Routes.YEAR,
            "Kinerja",
            "rekap setahun kalender",
        )
    )
    add(
        Service(
            Icons.Rounded.Insights,
            "Statistik",
            Routes.STATISTICS,
            "Kinerja",
            "grafik rata-rata tepat waktu",
            true,
        )
    )
    add(
        Service(
            Icons.AutoMirrored.Rounded.EventNote,
            "Izin dan cuti",
            Routes.LEAVE,
            "Kepegawaian",
            "sakit dinas",
        )
    )
    add(
        Service(
            Icons.Rounded.Badge,
            "Kartu pegawai",
            Routes.ID_CARD,
            "Kepegawaian",
            "qr nip identitas",
        )
    )
    add(
        Service(
            Icons.Rounded.AccountTree,
            "Riwayat kepegawaian",
            Routes.CAREER,
            "Kepegawaian",
            "unit plt mutasi",
        )
    )
    if (p.isStaff) {
        add(
            Service(
                Icons.Rounded.Groups,
                "Kehadiran pegawai",
                Routes.TEAM,
                "Admin instansi",
                "tim dashboard",
            )
        )
        add(
            Service(
                Icons.Rounded.FactCheck,
                "Persetujuan",
                Routes.APPROVAL,
                "Admin instansi",
                "setujui tolak izin aktivitas foto",
            )
        )
        add(
            Service(
                Icons.Rounded.ManageAccounts,
                "Daftar pegawai",
                Routes.MEMBERS,
                "Admin instansi",
                "reset perangkat dispensasi",
            )
        )
    }
    add(Service(Icons.Rounded.Campaign, "Informasi", Routes.INFO, "Lainnya", "pengumuman panduan"))
    add(Service(Icons.Rounded.Notifications, "Notifikasi", Routes.NOTICES, "Lainnya", "pengingat"))
    add(
        Service(
            Icons.Rounded.CloudUpload,
            "Antrean kiriman",
            Routes.OUTBOX,
            "Lainnya",
            "offline gagal kirim",
        )
    )
    add(
        Service(
            Icons.Rounded.Settings,
            "Pengaturan",
            Routes.SETTINGS,
            "Lainnya",
            "tema pin pembaruan",
        )
    )
    add(
        Service(
            Icons.AutoMirrored.Rounded.HelpOutline,
            "Bantuan",
            Routes.HELP,
            "Lainnya",
            "pertanyaan",
        )
    )
}

@Composable
fun ServiceIcon(s: Service, modifier: Modifier = Modifier, onClick: () -> Unit) =
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .pressable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(50.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                s.icon,
                null,
                Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        Text(
            s.label,
            Modifier.padding(top = 6.dp, start = 2.dp, end = 2.dp),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }

@Composable
fun ServicesScreen(onBack: () -> Unit, go: (String) -> Unit) {
    val vm: HomeViewModel = koinViewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    Page("Semua menu", onBack) { pad ->
        val s = state ?: return@Page SkeletonList(Modifier.padding(pad))
        val all = remember(s.profile, s.settings) { services(s.profile, s.settings) }
        val rows = all.filter {
            query.isBlank() || it.label.contains(query, true) || it.words.contains(query, true)
        }
        Column(
            Modifier.fillMaxSize()
                .padding(pad)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            SearchField(query, { query = it }, "Cari menu, misalnya cuti atau TPP")
            if (rows.isEmpty())
                EmptyState(Icons.Rounded.SearchOff, "Menu tidak ditemukan", "Coba kata lain.")
            rows
                .groupBy { it.group }
                .entries
                .forEachIndexed { i, (group, list) ->
                    Column(Modifier.reveal(i)) {
                        GroupHeader(group, Modifier.padding(top = 8.dp))
                        Panel(Modifier.padding(top = 6.dp), padding = 8.dp) {
                            list.chunked(4).forEach { row ->
                                Row(Modifier.fillMaxWidth()) {
                                    row.forEach {
                                        ServiceIcon(it, Modifier.weight(1f)) { go(it.route) }
                                    }
                                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
        }
    }
}
