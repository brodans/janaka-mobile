package com.janaka.presensi.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.Platform
import org.koin.compose.koinInject

/** Peta kecil dengan satu titik; ditekan untuk membuka aplikasi peta. */
@Composable
fun PositionMap(
    latitude: Double,
    longitude: Double,
    accuracy: Double?,
    zone: Zone?,
    modifier: Modifier = Modifier,
) {
    val platform: Platform = koinInject()
    val fix = Fix(latitude, longitude, accuracy ?: 0.0)
    // Tanpa zona, titik itu sendiri menjadi pusat peta.
    val center =
        zone
            ?: Zone("titik", "Titik", latitude = latitude, longitude = longitude, radiusMeters = 60)
    Column(modifier) {
        ZoneMap(
            center,
            fix,
            Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.large),
            interactive = false,
            drawZone = zone != null,
        )
        TextButton({ platform.openMap(latitude, longitude) }) {
            Icon(Icons.Rounded.Map, null, Modifier.size(18.dp))
            Text("Buka di aplikasi peta", Modifier.padding(start = 8.dp))
        }
    }
}
