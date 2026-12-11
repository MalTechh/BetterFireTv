package app.betterfiretv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Typography
import androidx.tv.material3.darkColorScheme

object Ink {
    val primary = Color(0xFFF5F6FA)
    val secondary = Color(0xB3E6E8F0)
    val tertiary = Color(0x80E6E8F0)
    val surface = Color(0x1FFFFFFF)
    val surfaceStrong = Color(0x33FFFFFF)
    val scrim = Color(0xCC05070D)
}

val LocalAccent = staticCompositionLocalOf { Color(0xFF7C9CFF) }

private val sans = FontFamily.SansSerif

private val typography = Typography(
    displayLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Light, fontSize = 44.sp, letterSpacing = (-1).sp),
    displayMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp),
    titleLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, letterSpacing = 0.2.sp),
    bodyLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Normal, fontSize = 14.sp),
    labelLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 1.2.sp),
    labelMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.sp),
)

@Composable
fun BftvTheme(accent: Color, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = accent,
            onPrimary = Color(0xFF0B0D14),
            surface = Color(0xFF12151F),
            onSurface = Ink.primary,
            background = Color(0xFF07090F),
            onBackground = Ink.primary,
        ),
        typography = typography,
    ) {
        CompositionLocalProvider(LocalAccent provides accent, content = content)
    }
}

/** User-selectable accent colours. */
val Accents = listOf(
    0xFF7C9CFF, 0xFF5EE6C9, 0xFFFFB86B, 0xFFFF7A90, 0xFFB792FF, 0xFFE8E8E8,
)
