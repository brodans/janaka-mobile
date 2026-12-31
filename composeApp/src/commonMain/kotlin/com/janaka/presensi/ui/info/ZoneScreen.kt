package com.janaka.presensi.ui.info

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.ui.AppPermission
import com.janaka.presensi.ui.Platform
import com.janaka.presensi.ui.components.EmptyState
import com.janaka.presensi.ui.components.InfoRow
import com.janaka.presensi.ui.components.LoadingBox
import com.janaka.presensi.ui.components.Page
import com.janaka.presensi.ui.components.Pill
import com.janaka.presensi.ui.components.PrimaryButton
import com.janaka.presensi.ui.components.Tone
import com.janaka.presensi.ui.components.ZoneMap
import com.janaka.presensi.ui.rememberPermissions
import kotlinx.coroutines.launch
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun ZoneScreen(onBack: () -> Unit) {
    val vm: ZoneViewModel = koinViewModel()
    val platform: Platform = koinInject()
    val permission = rememberPermissions(AppPermission.LOCATION)
    LaunchedEffect(Unit) { if (!permission.granted) permission.launch() }
    val loaded by vm.zone.collectAsStateWithLifecycle()
    Page("Lokasi kerja", onBack) { pad ->
        val data = loaded ?: return@Page LoadingBox(Modifier.padding(pad))
        val zone =
            data.zone
                ?: return@Page EmptyState(
                    Icons.Rounded.LocationOff,
                    "Lokasi kerja belum diatur",
                    "Minta admin mengatur lokasi pada data pegawai Anda.",
                    Modifier.padding(pad),
                )
        val fix = if (permission.granted) vm.fix.collectAsStateWithLifecycle().value else null
        Column(Modifier.fillMaxSize().padding(pad)) {
            ZoneMap(zone, fix, Modifier.weight(1f).fillMaxWidth())
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        zone.name,
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    fix?.let {
                        val inside = Geo.distanceTo(zone, it) <= zone.radiusMeters
                        Pill(
                            if (inside) "Di dalam area" else "Di luar area",
                            if (inside) Tone.SUCCESS else Tone.ERROR,
                        )
                    }
                }
                if (zone.address.isNotBlank())
                    Text(zone.address, color = MaterialTheme.colorScheme.onSurfaceVariant)
                InfoRow("Radius presensi", "${zone.radiusMeters} m")
                InfoRow(
                    "Jarak Anda",
                    fix?.let {
                        "${Geo.formatDistance(Geo.distanceTo(zone, it))} (akurasi ± ${it.accuracyMeters.toInt()} m)"
                    } ?: "Mencari lokasi",
                )
                if (!permission.granted)
                    PrimaryButton(
                        "Izinkan lokasi",
                        {
                            if (permission.permanentlyDenied) platform.openAppSettings()
                            else permission.launch()
                        },
                    )
                else if (!vm.gpsOn())
                    PrimaryButton("Nyalakan lokasi", platform::openLocationSettings)
            }
        }
    }
}
