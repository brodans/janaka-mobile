package com.janaka.presensi.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** Durasi bersama, supaya semua gerak di aplikasi terasa satu irama. */
object Motion {
    const val FAST = 160
    const val NORMAL = 260
    const val SLOW = 600
}

/** Getaran pendek yang mengikuti pilihan pengguna di Pengaturan. */
class Haptics(private val feedback: HapticFeedback, private val enabled: Boolean) {
    private fun play(type: HapticFeedbackType) {
        if (enabled) feedback.performHapticFeedback(type)
    }

    fun tick() = play(HapticFeedbackType.SegmentTick)

    fun confirm() = play(HapticFeedbackType.Confirm)

    fun reject() = play(HapticFeedbackType.Reject)
}

val LocalHaptics = staticCompositionLocalOf<Haptics?> { null }

@Composable
fun ProvideHaptics(enabled: Boolean, content: @Composable () -> Unit) {
    val feedback = LocalHapticFeedback.current
    CompositionLocalProvider(
        LocalHaptics provides remember(feedback, enabled) { Haptics(feedback, enabled) },
        content = content,
    )
}

/** Mengecil sedikit saat ditekan. Skala dibaca di lapisan gambar, jadi tidak memicu susun ulang. */
@Composable
fun Modifier.pressable(
    enabled: Boolean = true,
    role: Role? = Role.Button,
    onClick: () -> Unit,
): Modifier {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale =
        animateFloatAsState(
            if (pressed) 0.97f else 1f,
            spring(stiffness = Spring.StiffnessMediumLow),
        )
    return graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
        .clickable(source, LocalIndication.current, enabled, role = role, onClick = onClick)
}

/** Muncul bergantian dari bawah, sekali saja untuk setiap layar. */
@Composable
fun Modifier.reveal(index: Int): Modifier {
    var shown by rememberSaveable { mutableStateOf(false) }
    val progress = remember { Animatable(if (shown) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (shown) return@LaunchedEffect
        shown = true
        delay(index.coerceAtMost(8) * 45L)
        progress.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
    }
    val shift = with(LocalDensity.current) { 22.dp.toPx() }
    return graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * shift
    }
}

/** Kilau untuk kerangka pemuatan. */
@Composable
fun Modifier.shimmer(): Modifier {
    val move =
        rememberInfiniteTransition()
            .animateFloat(0f, 1f, infiniteRepeatable(tween(1_200, easing = LinearEasing)))
    val base = MaterialTheme.colorScheme.surfaceVariant
    val light = MaterialTheme.colorScheme.surfaceContainerLow
    return drawBehind {
        val x = size.width * (move.value * 3f - 1f)
        drawRect(
            Brush.linearGradient(
                listOf(base, light, base),
                Offset(x, 0f),
                Offset(x + size.width, size.height),
            )
        )
    }
}

@Composable
fun SkeletonBox(modifier: Modifier) = Box(modifier.clip(MaterialTheme.shapes.medium).shimmer())

@Composable
fun SkeletonList(modifier: Modifier = Modifier, rows: Int = 6, header: Boolean = false) {
    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp).semantics {
            contentDescription = "Memuat data"
        },
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (header) SkeletonBox(Modifier.fillMaxWidth().height(140.dp))
        repeat(rows) { SkeletonBox(Modifier.fillMaxWidth().height(72.dp)) }
    }
}

/** Angka yang menghitung naik ke nilai barunya. */
@Composable
fun CountUp(
    value: Int,
    style: TextStyle,
    modifier: Modifier = Modifier,
    color: Color = LocalContentColor.current,
    suffix: String = "",
) {
    var target by remember { mutableIntStateOf(0) }
    LaunchedEffect(value) { target = value }
    val shown by animateIntAsState(target, tween(Motion.SLOW, easing = FastOutSlowInEasing))
    Text(
        "$shown$suffix",
        modifier.clearAndSetSemantics { contentDescription = "$value$suffix" },
        style = style,
        color = color,
    )
}
