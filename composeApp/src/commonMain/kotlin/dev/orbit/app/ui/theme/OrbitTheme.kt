package dev.orbit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Aerospace Observatory color palette for Orbit across Android and WebAssembly.
 */
object OrbitColors {
    val Void = Color(0xFF060913)
    val SpaceSlate = Color(0xFF0B1120)
    val GlassPanel = Color(0xE00E1526)
    val GlassElevated = Color(0xF0151F38)
    val SurfaceCard = Color(0xFF111A2E)
    val BorderSubtle = Color(0xFF1F2D4D)
    val BorderActive = Color(0xFF38BDF8)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val CyanSignal = Color(0xFF22D3EE)
    val SkyAccent = Color(0xFF38BDF8)
    val StarGold = Color(0xFFFBBF24)
    val EmeraldSafe = Color(0xFF34D399)
    val CoralAlert = Color(0xFFFB7185)
    val VioletAi = Color(0xFFA78BFA)
}

private val OrbitDarkColorScheme = darkColorScheme(
    primary = OrbitColors.CyanSignal,
    onPrimary = OrbitColors.Void,
    primaryContainer = Color(0xFF0E3A4D),
    onPrimaryContainer = Color(0xFFCFFAFE),
    secondary = OrbitColors.VioletAi,
    onSecondary = OrbitColors.Void,
    secondaryContainer = Color(0xFF2B2152),
    onSecondaryContainer = Color(0xFFEDE9FE),
    tertiary = OrbitColors.StarGold,
    onTertiary = OrbitColors.Void,
    background = OrbitColors.Void,
    onBackground = OrbitColors.TextPrimary,
    surface = OrbitColors.SpaceSlate,
    onSurface = OrbitColors.TextPrimary,
    surfaceVariant = OrbitColors.SurfaceCard,
    onSurfaceVariant = OrbitColors.TextSecondary,
    outline = OrbitColors.BorderSubtle,
    error = OrbitColors.CoralAlert,
    onError = OrbitColors.Void,
)

object OrbitTextStyles {
    val telemetryValue = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
        color = OrbitColors.TextPrimary,
    )

    val telemetryLabel = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        letterSpacing = 0.8.sp,
        lineHeight = 14.sp,
        color = OrbitColors.TextMuted,
    )

    val badge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        letterSpacing = 0.6.sp,
        fontFeatureSettings = "tnum",
    )
}

private val OrbitTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun OrbitTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = OrbitDarkColorScheme,
        typography = OrbitTypography,
        content = content,
    )
}
