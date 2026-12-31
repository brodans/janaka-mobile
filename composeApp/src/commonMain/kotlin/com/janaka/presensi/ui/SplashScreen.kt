package com.janaka.presensi.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.logo_janaka
import com.janaka.presensi.ui.theme.Brand
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource

/** Ukuran dan posisi logo sama dengan splash sistem, sehingga perpindahannya tidak terlihat. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    SystemBars(darkIcons = false)
    val ring = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val spin by
        rememberInfiniteTransition()
            .animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing)))

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { scale.animateTo(1.08f, tween(1_300, easing = FastOutSlowInEasing)) }
            launch { ring.animateTo(1f, tween(1_000, easing = FastOutSlowInEasing)) }
            launch {
                text.animateTo(1f, tween(700, delayMillis = 350, easing = FastOutSlowInEasing))
            }
        }
        kotlinx.coroutines.delay(250)
        onDone()
    }

    Box(Modifier.fillMaxSize().background(Brand.Navy), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(330.dp)) {
            drawCircle(
                Brush.radialGradient(
                    listOf(Brand.Gold.copy(alpha = 0.20f * ring.value), Brand.Navy.copy(alpha = 0f))
                )
            )
            rotate(spin) {
                drawCircle(
                    Brand.Gold.copy(alpha = 0.55f * ring.value),
                    size.minDimension / 2 * (0.62f + 0.16f * ring.value),
                    style =
                        Stroke(
                            1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 18f)),
                        ),
                )
            }
            drawCircle(
                Brand.Gold.copy(alpha = 0.30f * ring.value),
                size.minDimension / 2 * (0.68f + 0.18f * ring.value),
                style = Stroke(1.dp.toPx()),
            )
        }
        Image(
            painterResource(Res.drawable.logo_janaka),
            "Logo JANAKA",
            Modifier.size(144.dp).scale(scale.value),
        )
        Column(
            Modifier.align(Alignment.BottomCenter)
                .padding(bottom = 72.dp)
                .offset(y = ((1 - text.value) * 18).dp)
                .alpha(text.value),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "JANAKA",
                color = Brand.Cream,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 6.sp,
            )
            Text(
                "Jaringan Navigasi Absensi Kehadiran",
                Modifier.padding(top = 6.dp),
                color = Brand.Gold,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
