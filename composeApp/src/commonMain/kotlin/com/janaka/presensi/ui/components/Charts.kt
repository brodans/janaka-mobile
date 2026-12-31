package com.janaka.presensi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.janaka.presensi.domain.Clock
import com.janaka.presensi.domain.DayRecap
import com.janaka.presensi.domain.DayStatus
import com.janaka.presensi.ui.theme.LocalStatusColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.first

/** Satu batang: [first] di dasar, [second] di atasnya. */
data class Bar(
    val label: String,
    val first: Float,
    val second: Float = 0f,
    val detail: String = "",
) {
    val total: Float
        get() = first + second
}

@Composable
fun Legend(vararg items: Pair<String, Color>) =
    Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
                MutedText(label, Modifier.padding(start = 6.dp))
            }
        }
    }

/** Keterangan data yang disentuh. Tingginya tetap supaya grafik tidak bergeser. */
@Composable
private fun Readout(text: String?, hint: String) =
    Text(
        text ?: hint,
        Modifier.fillMaxWidth().heightIn(min = 22.dp).padding(bottom = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color =
            if (text == null) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
    )

/** Batas atas sumbu yang bulat: 1, 2, atau 5 kali pangkat sepuluh. */
internal fun niceMax(value: Float): Float {
    if (value <= 0f) return 1f
    var step = 1f
    while (true) {
        for (m in listOf(1f, 2f, 5f)) if (value <= m * step) return m * step
        step *= 10f
    }
}

@Composable
fun BarChart(
    bars: List<Bar>,
    modifier: Modifier = Modifier,
    max: Float? = null,
    hint: String = "Sentuh batang untuk melihat angkanya",
    target: Float? = null,
) {
    val colors = LocalStatusColors.current
    val grid = MaterialTheme.colorScheme.outlineVariant
    val muted = MaterialTheme.colorScheme.outline
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    val label = MaterialTheme.typography.labelSmall.copy(color = ink)
    val measurer = rememberTextMeasurer()
    var picked by remember(bars) { mutableIntStateOf(-1) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(bars) { grow.animateTo(1f, tween(Motion.SLOW, easing = FastOutSlowInEasing)) }
    val top = max ?: niceMax(maxOf(bars.maxOfOrNull { it.total } ?: 0f, target ?: 0f))
    val summary =
        bars
            .filter { it.total > 0 }
            .joinToString { it.detail.ifBlank { "${it.label}: ${it.total.toInt()}" } }
    Column(modifier) {
        Readout(
            bars.getOrNull(picked)?.let {
                it.detail.ifBlank { "${it.label}: ${it.total.toInt()}" }
            },
            hint,
        )
        Canvas(
            Modifier.fillMaxWidth()
                .height(170.dp)
                .semantics { contentDescription = summary }
                .pointerInput(bars) {
                    detectTapGestures { p ->
                        if (bars.isNotEmpty())
                            picked = (p.x / (size.width / bars.size)).toInt().coerceIn(bars.indices)
                    }
                }
        ) {
            if (bars.isEmpty()) return@Canvas
            val bottom = size.height - 22.dp.toPx()
            val slot = size.width / bars.size
            val width = min(slot * 0.62f, 22.dp.toPx())
            val gap = 2.dp.toPx()
            val r = 4.dp.toPx()
            for (i in 0..2) drawLine(
                grid,
                Offset(0f, bottom * i / 2),
                Offset(size.width, bottom * i / 2),
                1.dp.toPx(),
            )
            // Tulisan sumbu dijarangkan sampai tidak saling menimpa.
            val widest = bars.maxOf { measurer.measure(it.label, label).size.width } + 6.dp.toPx()
            val every = ceil(widest / slot).toInt().coerceAtLeast(1)
            bars.forEachIndexed { i, b ->
                val x = slot * i + (slot - width) / 2
                val dim = if (picked in bars.indices && picked != i) 0.4f else 1f
                val h1 = b.first / top * bottom * grow.value
                val h2 = b.second / top * bottom * grow.value
                if (h1 > 0)
                    topRounded(
                        colors.series.copy(alpha = dim),
                        x,
                        bottom - h1,
                        width,
                        h1,
                        if (h2 > 0) 0f else r,
                    )
                if (h2 > 0)
                    topRounded(
                        colors.seriesAlt.copy(alpha = dim),
                        x,
                        bottom - h1 - h2,
                        width,
                        (h2 - if (h1 > 0) gap else 0f).coerceAtLeast(1f),
                        r,
                    )
                if (i % every == 0) {
                    val t = measurer.measure(b.label, label)
                    drawText(
                        t,
                        topLeft =
                            Offset(
                                (x + width / 2 - t.size.width / 2).coerceIn(
                                    0f,
                                    max(0f, size.width - t.size.width),
                                ),
                                bottom + 5.dp.toPx(),
                            ),
                    )
                }
            }
            if (target != null) {
                val y = bottom - target / top * bottom
                drawLine(
                    muted,
                    Offset(0f, y),
                    Offset(size.width, y),
                    1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                )
            }
        }
    }
}

private fun DrawScope.topRounded(
    color: Color,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    radius: Float,
) {
    val r = CornerRadius(min(radius, h))
    drawPath(
        Path().apply {
            addRoundRect(RoundRect(x, y, x + w, y + h, r, r, CornerRadius.Zero, CornerRadius.Zero))
        },
        color,
    )
}

data class Point(val label: String, val value: Float?, val detail: String)

/** Garis 0–100%. Bulan tanpa data memutus garis, bukan digambar sebagai nol. */
@Composable
fun PercentLine(
    points: List<Point>,
    modifier: Modifier = Modifier,
    hint: String = "Sentuh titik untuk melihat rinciannya",
) {
    val color = LocalStatusColors.current.series
    val surface = MaterialTheme.colorScheme.surface
    val grid = MaterialTheme.colorScheme.outlineVariant
    val label =
        MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var picked by remember(points) { mutableIntStateOf(-1) }
    val grow = remember { Animatable(0f) }
    LaunchedEffect(points) { grow.animateTo(1f, tween(Motion.SLOW, easing = FastOutSlowInEasing)) }
    Column(modifier) {
        Readout(points.getOrNull(picked)?.detail, hint)
        Canvas(
            Modifier.fillMaxWidth()
                .height(170.dp)
                .semantics { contentDescription = points.joinToString { it.detail } }
                .pointerInput(points) {
                    detectTapGestures { p ->
                        if (points.isNotEmpty())
                            picked =
                                (p.x / (size.width / points.size)).toInt().coerceIn(points.indices)
                    }
                }
        ) {
            if (points.isEmpty()) return@Canvas
            val head = 8.dp.toPx()
            val bottom = size.height - 22.dp.toPx()
            val axis = measurer.measure("100%", label).size.width + 6.dp.toPx()
            val slot = (size.width - axis) / points.size
            fun x(i: Int) = axis + slot * i + slot / 2
            fun y(v: Float) = bottom - (bottom - head) * v / 100f * grow.value
            listOf(0, 50, 100).forEach { v ->
                val gy = bottom - (bottom - head) * v / 100f
                drawLine(grid, Offset(axis, gy), Offset(size.width, gy), 1.dp.toPx())
                val t = measurer.measure("$v%", label)
                drawText(t, topLeft = Offset(0f, gy - t.size.height / 2f))
            }
            val line = Path()
            var open = false
            points.forEachIndexed { i, p ->
                if (p.value == null) {
                    open = false
                    return@forEachIndexed
                }
                if (open) line.lineTo(x(i), y(p.value)) else line.moveTo(x(i), y(p.value))
                open = true
            }
            drawPath(
                line,
                color,
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            if (picked in points.indices)
                drawLine(grid, Offset(x(picked), head), Offset(x(picked), bottom), 1.5.dp.toPx())
            points.forEachIndexed { i, p ->
                if (p.value != null) {
                    drawCircle(surface, 6.dp.toPx(), Offset(x(i), y(p.value)))
                    drawCircle(
                        color,
                        (if (picked == i) 5.5f else 4f).dp.toPx(),
                        Offset(x(i), y(p.value)),
                    )
                }
                val t = measurer.measure(p.label, label)
                drawText(t, topLeft = Offset(x(i) - t.size.width / 2f, bottom + 5.dp.toPx()))
            }
        }
    }
}

/** Kalender setahun: kolom adalah minggu, baris adalah hari Senin sampai Minggu. */
@Composable
fun YearHeatMap(
    days: List<DayRecap>,
    selected: String?,
    onPick: (DayRecap) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return
    val palette = Tone.entries.associateWith { it.colors() }
    val empty = MaterialTheme.colorScheme.surfaceVariant
    val ring = MaterialTheme.colorScheme.onSurface
    val label =
        MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    val lead = Clock.isoWeekday(days.first().day) - 1
    val weeks = (lead + days.size + 6) / 7
    val cell = 15.dp
    val gap = 3.dp
    Canvas(
        modifier
            .width((cell + gap) * weeks)
            .height((cell + gap) * 7 + 20.dp)
            .semantics {
                contentDescription =
                    "Kalender kehadiran, ${days.count { it.status == DayStatus.HADIR }} hari hadir"
            }
            .pointerInput(days) {
                detectTapGestures { p ->
                    val step = (cell + gap).toPx()
                    val i = (p.x / step).toInt() * 7 + ((p.y - 20.dp.toPx()) / step).toInt() - lead
                    days.getOrNull(i)?.let(onPick)
                }
            }
    ) {
        val step = (cell + gap).toPx()
        val side = cell.toPx()
        val r = CornerRadius(4.dp.toPx())
        days.forEachIndexed { i, d ->
            val at = i + lead
            val p = Offset(at / 7 * step, at % 7 * step + 20.dp.toPx())
            val color =
                if (d.shift == null || d.status == DayStatus.BELUM) empty
                else palette.getValue(d.tone()).first
            drawRoundRect(color, p, Size(side, side), r)
            if (d.day == selected)
                drawRoundRect(ring, p, Size(side, side), r, style = Stroke(2.dp.toPx()))
            if (d.day.endsWith("-01"))
                drawText(
                    measurer.measure(Clock.monthName(d.day.take(7)).take(3), label),
                    topLeft = Offset(p.x, 0f),
                )
        }
    }
}

/** Sebaran hadir, izin, dan seterusnya dalam satu batang, dengan jarak antarsegmen. */
@Composable
fun SplitBar(parts: List<Pair<Int, Color>>, modifier: Modifier = Modifier) {
    val total = parts.sumOf { it.first }
    val track = MaterialTheme.colorScheme.surfaceVariant
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, tween(Motion.SLOW, easing = FastOutSlowInEasing)) }
    Canvas(modifier.fillMaxWidth().height(12.dp).clip(CircleShape)) {
        drawRect(track)
        if (total == 0) return@Canvas
        var x = 0f
        parts
            .filter { it.first > 0 }
            .forEach { (n, color) ->
                val w = size.width * n / total * grow.value
                drawRect(
                    color,
                    Offset(x, 0f),
                    Size((w - 2.dp.toPx()).coerceAtLeast(1f), size.height),
                )
                x += w
            }
    }
}
