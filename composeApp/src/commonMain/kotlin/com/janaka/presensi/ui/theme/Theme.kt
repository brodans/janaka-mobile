package com.janaka.presensi.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janaka.presensi.resources.Res
import com.janaka.presensi.resources.plus_jakarta_sans
import kotlinx.coroutines.flow.map
import org.jetbrains.compose.resources.Font

/** Warna dari logo JANAKA. */
object Brand {
    /** Jalur meter di atas panel biru tua. */
    val Track = Color(0x33FFFFFF)
    val Navy = Color(0xFF0B1A39)
    val NavyDeep = Color(0xFF071126)
    val NavySoft = Color(0xFF1B3566)
    val Gold = Color(0xFFD9B23E)
    val GoldSoft = Color(0xFFF1D98A)
    val Cream = Color(0xFFF6E7CD)
}

private val Light =
    lightColorScheme(
        primary = Color(0xFF17346B),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDDE6F8),
        onPrimaryContainer = Color(0xFF0B1A39),
        secondary = Color(0xFF8A6A10),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFFBEFCB),
        onSecondaryContainer = Color(0xFF463500),
        tertiary = Color(0xFF137A55),
        onTertiary = Color.White,
        background = Color(0xFFF4F6FA),
        onBackground = Color(0xFF101828),
        surface = Color.White,
        onSurface = Color(0xFF101828),
        surfaceVariant = Color(0xFFEAEEF5),
        onSurfaceVariant = Color(0xFF55607A),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF8F9FC),
        surfaceContainer = Color(0xFFF0F3F8),
        surfaceContainerHigh = Color(0xFFE9EDF4),
        surfaceContainerHighest = Color(0xFFE1E6EF),
        outline = Color(0xFF98A2B8),
        outlineVariant = Color(0xFFDFE4EE),
        error = Color(0xFFB3261E),
        onError = Color.White,
        errorContainer = Color(0xFFFCE4E1),
        onErrorContainer = Color(0xFF6B120D),
    )

private val Dark =
    darkColorScheme(
        primary = Color(0xFFA9C2F5),
        onPrimary = Color(0xFF0B1A39),
        primaryContainer = Color(0xFF21407A),
        onPrimaryContainer = Color(0xFFDDE6F8),
        secondary = Color(0xFFE6C766),
        onSecondary = Color(0xFF3A2C00),
        secondaryContainer = Color(0xFF4A3B0D),
        onSecondaryContainer = Color(0xFFFBEFCB),
        tertiary = Color(0xFF6FD6A9),
        onTertiary = Color(0xFF003823),
        background = Color(0xFF070E1D),
        onBackground = Color(0xFFE6EAF3),
        surface = Color(0xFF0F1930),
        onSurface = Color(0xFFE6EAF3),
        surfaceVariant = Color(0xFF1B2744),
        onSurfaceVariant = Color(0xFFA5B0C9),
        surfaceContainerLowest = Color(0xFF0A1325),
        surfaceContainerLow = Color(0xFF0F1930),
        surfaceContainer = Color(0xFF14203B),
        surfaceContainerHigh = Color(0xFF1A2745),
        surfaceContainerHighest = Color(0xFF22304F),
        outline = Color(0xFF6E7B99),
        outlineVariant = Color(0xFF253250),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF5C1A16),
        onErrorContainer = Color(0xFFFFDAD6),
    )

/** Warna makna yang tidak dimiliki Material. */
@Immutable
data class StatusColors(
    val success: Color,
    val successBg: Color,
    val warning: Color,
    val warningBg: Color,
    val info: Color,
    val infoBg: Color,
    /** Dua warna seri grafik, lolos uji kontras dan buta warna pada latar terang maupun gelap. */
    val series: Color,
    val seriesAlt: Color,
)

private val LightStatus =
    StatusColors(
        Color(0xFF11694A),
        Color(0xFFDDF4E9),
        Color(0xFF8A5200),
        Color(0xFFFEEFD3),
        Color(0xFF1D4F9E),
        Color(0xFFE0EBFB),
        Color(0xFF2F6FE0),
        Color(0xFFC77F0A),
    )
private val DarkStatus =
    StatusColors(
        Color(0xFF7FE0B4),
        Color(0xFF103B2B),
        Color(0xFFF7C878),
        Color(0xFF43300C),
        Color(0xFFA9C8FF),
        Color(0xFF173260),
        Color(0xFF4F86EA),
        Color(0xFFC98A1E),
    )
val LocalStatusColors = staticCompositionLocalOf { LightStatus }

@Composable
private fun jakarta(): FontFamily {
    val weights =
        listOf(
            FontWeight.Normal,
            FontWeight.Medium,
            FontWeight.SemiBold,
            FontWeight.Bold,
            FontWeight.ExtraBold,
        )
    return FontFamily(
        weights.map {
            Font(
                Res.font.plus_jakarta_sans,
                it,
                variationSettings = FontVariation.Settings(FontVariation.weight(it.weight)),
            )
        }
    )
}

@Composable
private fun typography(): Typography {
    val f = jakarta()
    fun s(size: Int, line: Int, w: FontWeight, track: Double = 0.0) =
        TextStyle(
            fontFamily = f,
            fontSize = size.sp,
            lineHeight = line.sp,
            fontWeight = w,
            letterSpacing = track.sp,
        )
    return Typography(
        displayLarge = s(52, 60, FontWeight.Bold, -1.0),
        displayMedium = s(44, 52, FontWeight.Bold, -0.8),
        displaySmall = s(36, 44, FontWeight.Bold, -0.5),
        headlineLarge = s(30, 38, FontWeight.Bold, -0.4),
        headlineMedium = s(26, 34, FontWeight.Bold, -0.3),
        headlineSmall = s(22, 30, FontWeight.Bold, -0.2),
        titleLarge = s(19, 26, FontWeight.Bold),
        titleMedium = s(16, 22, FontWeight.SemiBold),
        titleSmall = s(14, 20, FontWeight.SemiBold),
        bodyLarge = s(16, 24, FontWeight.Normal),
        bodyMedium = s(14, 21, FontWeight.Normal),
        bodySmall = s(12, 18, FontWeight.Normal),
        labelLarge = s(14, 20, FontWeight.SemiBold),
        labelMedium = s(12, 16, FontWeight.SemiBold),
        labelSmall = s(11, 15, FontWeight.Medium),
    )
}

@Composable
fun isDark(theme: String): Boolean =
    when (theme) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

@Composable
fun JanakaTheme(dark: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalStatusColors provides if (dark) DarkStatus else LightStatus) {
        MaterialTheme(
            colorScheme = if (dark) Dark else Light,
            typography = typography(),
            shapes =
                Shapes(
                    extraSmall = RoundedCornerShape(8.dp),
                    small = RoundedCornerShape(12.dp),
                    medium = RoundedCornerShape(16.dp),
                    large = RoundedCornerShape(20.dp),
                    extraLarge = RoundedCornerShape(28.dp),
                ),
            content = content,
        )
    }
}
