@file:OptIn(ExperimentalCoroutinesApi::class)

package com.janaka.presensi.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.AuthRepository
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DeviceGuard
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.LocationSource
import com.janaka.presensi.domain.NetworkKind
import com.janaka.presensi.domain.NetworkMonitor
import com.janaka.presensi.domain.PunchRules
import com.janaka.presensi.domain.Schedule
import com.janaka.presensi.domain.TrustedClock
import com.janaka.presensi.domain.WorkRepository
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.AppPermission
import com.janaka.presensi.ui.PermissionRequest
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.components.Banner
import com.janaka.presensi.ui.components.MutedText
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Panel
import com.janaka.presensi.ui.components.SectionTitle
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.label
import com.janaka.presensi.ui.displayMillis
import com.janaka.presensi.ui.profiles
import com.janaka.presensi.ui.rememberPermissions
import com.janaka.presensi.ui.share
import kotlin.math.min
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

data class ReadinessState(
    val zone: Zone?,
    val hasZone: Boolean,
    val shift: String?,
    val fix: Fix?,
    val gpsOn: Boolean,
    val synced: Boolean,
    val codes: List<String>,
    val bound: Boolean,
)

class ReadinessViewModel(
    auth: AuthRepository,
    work: WorkRepository,
    private val location: LocationSource,
    private val clock: TrustedClock,
    private val guard: DeviceGuard,
    monitor: NetworkMonitor,
) : ViewModel() {
    val network = monitor.state
    private val refresh = MutableStateFlow(0)

    val state: StateFlow<ReadinessState?> =
        share(
            refresh.flatMapLatest {
                clock.sync()
                val report = guard.inspect()
                combine(
                    auth.profiles(),
                    work.zone(),
                    work.schedule(),
                    flow<Fix?> {
                        emit(null)
                        location.fixes().collect { emit(it) }
                    },
                ) { profile, zone, schedule, fix ->
                    val plan = Schedule.of(Clock.dayKey(clock.displayMillis()), schedule)
                    ReadinessState(
                        zone,
                        zone != null,
                        plan.shift?.let { "${it.name}, ${it.startTime}–${it.endTime}" }
                            ?: plan.note,
                        fix,
                        location.isEnabled(),
                        clock.nowMillis() != null,
                        report.codes,
                        profile.boundDeviceId == guard.deviceId,
                    )
                }
            },
            null,
        )

    fun again() {
        refresh.value++
    }
}

private class Check(
    val title: String,
    val body: String,
    val ok: Boolean?,
    val action: String? = null,
    val onAction: () -> Unit = {},
)

@Composable
fun ReadinessScreen(onBack: () -> Unit) {
    val vm: ReadinessViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val camera = rememberPermissions(AppPermission.CAMERA)
    val place = rememberPermissions(AppPermission.LOCATION)
    val state by vm.state.collectAsStateWithLifecycle()
    val network by vm.network.collectAsStateWithLifecycle()
    var device by remember { mutableStateOf(platform.deviceStatus()) }
    // Pengguna sering kembali dari setelan sistem; hasilnya langsung diperiksa ulang.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        device = platform.deviceStatus()
        vm.again()
    }
    fun ask(p: PermissionRequest) =
        if (p.permanentlyDenied) platform.openAppSettings() else p.launch()

    Page(
        "Cek kesiapan",
        onBack,
        actions = {
            IconButton({
                device = platform.deviceStatus()
                vm.again()
            }) {
                Icon(Icons.Rounded.Refresh, "Periksa ulang")
            }
        },
    ) { pad ->
        val s = state
        val fix = s?.fix
        val zone = s?.zone
        val required =
            listOf(
                Check(
                    "Izin kamera",
                    if (camera.granted) "Diizinkan" else "Dibutuhkan untuk foto wajah",
                    camera.granted,
                    "Izinkan",
                ) {
                    ask(camera)
                },
                Check(
                    "Izin lokasi presisi",
                    if (place.granted) "Diizinkan" else "Dibutuhkan untuk memeriksa lokasi kerja",
                    place.granted,
                    "Izinkan",
                ) {
                    ask(place)
                },
                Check(
                    "Lokasi HP",
                    if (s?.gpsOn == false) "Mati" else "Menyala",
                    s?.gpsOn,
                    "Nyalakan",
                    platform::openLocationSettings,
                ),
                Check(
                    "Akurasi GPS",
                    when {
                        fix == null -> "Mencari satelit"
                        fix.accuracyMeters <= PunchRules.MAX_ACCURACY ->
                            "± ${fix.accuracyMeters.toInt()} m"
                        else -> "± ${fix.accuracyMeters.toInt()} m, pindah ke area terbuka"
                    },
                    fix?.let { it.accuracyMeters <= PunchRules.MAX_ACCURACY },
                ),
                Check(
                    "Lokasi asli",
                    if (fix?.isMock == true) "Lokasi palsu terdeteksi. Matikan aplikasi fake GPS."
                    else if (fix == null) "Menunggu lokasi" else "Tidak ada lokasi palsu",
                    fix?.let { !it.isMock },
                ),
                Check(
                    "Lokasi kerja",
                    if (s == null) "Memuat"
                    else if (zone == null) "Belum diatur admin"
                    else
                        zone.name +
                            (fix?.let { ", jarak ${Geo.formatDistance(Geo.distanceTo(zone, it))}" }
                                ?: ""),
                    s?.hasZone,
                ),
                Check("Jadwal hari ini", s?.shift ?: "Memuat", s?.let { true }),
                Check(
                    "Jam server",
                    if (s?.synced == true) "Tersinkron"
                    else "Belum tersinkron. Sambungkan internet sebentar.",
                    s?.synced,
                ),
                Check(
                    "Perangkat terikat",
                    if (s?.bound == false) "Akun terikat ke HP lain" else "HP ini",
                    s?.bound,
                ),
            )
        val advised =
            listOf(
                Check(
                    "Internet",
                    if (network.online)
                        "Terhubung lewat ${network.kind.label}" +
                            if (network.metered && network.kind == NetworkKind.WIFI)
                                ", kuota terbatas"
                            else ""
                    else "Tidak terhubung. Presensi tetap bisa dan dikirim nanti.",
                    network.online,
                ),
                Check(
                    "Tanggal dan jam otomatis",
                    if (device.automaticTime) "Aktif" else "Mati",
                    device.automaticTime,
                    "Atur",
                    platform::openDateSettings,
                ),
                Check(
                    "Notifikasi",
                    if (device.notifications) "Diizinkan" else "Pengingat tidak akan muncul",
                    device.notifications,
                    "Atur",
                    platform::openNotificationSettings,
                ),
                Check(
                    "Penghemat baterai",
                    if (device.batteryUnrestricted) "Tidak membatasi aplikasi"
                    else "Pengingat bisa terlambat",
                    device.batteryUnrestricted,
                    "Atur",
                    platform::openBatterySettings,
                ),
                Check(
                    "Ruang penyimpanan",
                    "${device.freeMegabytes / 1024},${device.freeMegabytes % 1024 * 10 / 1024} GB tersisa",
                    device.freeMegabytes > 200,
                ),
            )
        val broken = required.count { it.ok == false }
        val waiting = required.any { it.ok == null }
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                when {
                    broken > 0 ->
                        Banner(
                            "$broken hal perlu diperbaiki",
                            "Presensi belum bisa dilakukan sebelum semuanya hijau.",
                            Tone.ERROR,
                            Icons.Rounded.ErrorOutline,
                        )
                    waiting ->
                        Banner(
                            "Sedang memeriksa",
                            "Tunggu GPS menemukan lokasi Anda.",
                            Tone.INFO,
                            Icons.Rounded.HourglassTop,
                        )
                    else ->
                        Banner(
                            "HP siap untuk presensi",
                            "Semua syarat terpenuhi.",
                            Tone.SUCCESS,
                            Icons.Rounded.CheckCircle,
                        )
                }
            }
            item { SectionTitle("Wajib") }
            item { Checks(required) }
            if (!s?.codes.isNullOrEmpty())
                item {
                    Banner(
                        "Catatan keamanan perangkat",
                        "HP ini terdeteksi ${s.codes.joinToString()}. Presensi tetap dicatat dan ditandai untuk admin.",
                        Tone.WARNING,
                        Icons.Rounded.Security,
                    )
                }
            item { SectionTitle("Disarankan") }
            item { Checks(advised) }
            item { MutedText("${device.model} · ${device.system}") }
        }
    }
}

@Composable
private fun Checks(list: List<Check>) =
    Panel(padding = 0.dp) {
        list.forEachIndexed { i, c ->
            if (i > 0)
                HorizontalDivider(
                    Modifier.padding(start = 52.dp),
                    color = MaterialTheme.colorScheme.outlineVariant,
                )
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                when (c.ok) {
                    true ->
                        Icon(
                            Icons.Rounded.CheckCircle,
                            "Siap",
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.tertiary,
                        )
                    false ->
                        Icon(
                            Icons.Rounded.Cancel,
                            "Bermasalah",
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.error,
                        )
                    null -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                Column(Modifier.weight(1f).padding(start = 14.dp)) {
                    Text(c.title, style = MaterialTheme.typography.titleSmall)
                    MutedText(c.body)
                }
                if (c.ok == false && c.action != null) TextButton(c.onAction) { Text(c.action) }
            }
        }
    }
