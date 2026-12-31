package com.janaka.presensi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.janaka.presensi.domain.Fix
import com.janaka.presensi.domain.Geo
import com.janaka.presensi.domain.Zone
import com.janaka.presensi.ui.theme.Brand
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.roundToInt

/** Peta ubin OpenStreetMap dengan lingkaran zona dan posisi pegawai. */
@Composable
fun ZoneMap(
    zone: Zone,
    fix: Fix?,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    drawZone: Boolean = true,
) {
    BoxWithConstraints(modifier.clipToBounds().background(Color(0xFFE5E9EF))) {
        val density = LocalDensity.current
        val tile = with(density) { 192.dp.toPx() }
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val fit =
            remember(zone, w, h) {
                val want = zone.radiusMeters * 2.8
                floor(log2(Geo.metersPerTile(zone.latitude, 0) * minOf(w, h) / tile / want))
                    .toInt()
                    .coerceIn(12, 18)
            }
        var zoom by remember(zone, fit) { mutableIntStateOf(fit) }
        var pinch by remember { mutableFloatStateOf(1f) }
        var lat by remember(zone) { mutableDoubleStateOf(zone.latitude) }
        var lng by remember(zone) { mutableDoubleStateOf(zone.longitude) }
        val cx = Geo.tileX(lng, zoom)
        val cy = Geo.tileY(lat, zoom)
        fun screen(la: Double, ln: Double) =
            Offset(
                ((Geo.tileX(ln, zoom) - cx) * tile + w / 2).toFloat(),
                ((Geo.tileY(la, zoom) - cy) * tile + h / 2).toFloat(),
            )

        val gestures =
            if (!interactive) Modifier
            else
                Modifier.pointerInput(zone) {
                    detectTransformGestures { _, pan, scale, _ ->
                        pinch *= scale
                        if (pinch > 1.6f && zoom < 19) {
                            zoom++
                            pinch = 1f
                        }
                        if (pinch < 0.62f && zoom > 5) {
                            zoom--
                            pinch = 1f
                        }
                        lng = Geo.lngOf(Geo.tileX(lng, zoom) - pan.x / tile, zoom)
                        lat = Geo.latOf(Geo.tileY(lat, zoom) - pan.y / tile, zoom)
                    }
                }
        Box(Modifier.fillMaxSize().then(gestures)) {
            val halfX = w / tile / 2
            val halfY = h / tile / 2
            val size = with(density) { ceil(tile).toDp() }
            for (x in floor(cx - halfX).toInt()..floor(cx + halfX).toInt()) for (y in
                floor(cy - halfY).toInt()..floor(cy + halfY).toInt()) {
                if (y !in 0 until (1 shl zoom)) continue
                key(zoom, x, y) {
                    AsyncImage(
                        "https://tile.openstreetmap.org/$zoom/${x.mod(1 shl zoom)}/$y.png",
                        null,
                        Modifier.offset {
                                IntOffset(
                                    ((x - cx) * tile + w / 2).roundToInt(),
                                    ((y - cy) * tile + h / 2).roundToInt(),
                                )
                            }
                            .size(size),
                        contentScale = ContentScale.FillBounds,
                    )
                }
            }
            Canvas(Modifier.fillMaxSize()) {
                val perMeter = tile / Geo.metersPerTile(lat, zoom)
                val c = screen(zone.latitude, zone.longitude)
                val r = (zone.radiusMeters * perMeter).toFloat()
                if (drawZone) {
                    drawCircle(Brand.NavySoft.copy(alpha = 0.18f), r, c)
                    drawCircle(Brand.NavySoft, r, c, style = Stroke(2.dp.toPx()))
                    drawCircle(Color.White, 9.dp.toPx(), c)
                    drawCircle(Brand.Gold, 6.dp.toPx(), c)
                }
                if (fix != null) {
                    val p = screen(fix.latitude, fix.longitude)
                    drawCircle(Color(0x332F7BF6), (fix.accuracyMeters * perMeter).toFloat(), p)
                    drawCircle(Color.White, 10.dp.toPx(), p)
                    drawCircle(Color(0xFF2F7BF6), 7.dp.toPx(), p)
                }
            }
        }
        Text(
            "© OpenStreetMap",
            Modifier.align(Alignment.BottomEnd)
                .background(Color(0xCCFFFFFF))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF333A48),
        )
    }
}
