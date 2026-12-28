package com.acemusic.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Analog Obsidian Studio — Teenage Engineering / Ableton Note inspired palette
// True matte carbon background, machined graphite surfaces, hairline borders,
// and iconic hardware Signal Coral + VU Gold accents (no cliché purple/cyan gradients).
val StudioBg = Color(0xFF09090B)           // Deep matte carbon obsidian
val StudioSurface = Color(0xFF111115)      // Elevated hardware panel
val StudioSurfaceHigh = Color(0xFF19191F)  // Recessed control well / active surface
val StudioBorder = Color(0xFF26262E)       // Crisp 1dp hairline aluminum edge
val StudioBorderStrong = Color(0xFF34343F) // Focused / emphasized hairline

// Semantic hardware accents (variable names preserved for full compatibility across screens)
val AccentViolet = Color(0xFFFF5A36)       // Primary: Studio Signal Coral-Orange
val AccentIndigo = Color(0xFFD94426)       // Deep Signal Coral (pressed / secondary gradient)
val AccentCyan = Color(0xFFA1A1B0)         // Neutral Steel Telemetry (replaces neon cyan)
val AccentAmber = Color(0xFFF5B731)        // VU Meter Warm Gold
val AccentEmerald = Color(0xFF22C55E)      // Signal Live Green
val AccentRose = Color(0xFFEF4444)         // Peak Clip Red

val TextPrimary = Color(0xFFF5F5F7)        // Crisp Studio Chalk
val TextSecondary = Color(0xFF8E8E9B)      // Muted Brushed Steel
val TextTertiary = Color(0xFF5F5F6B)       // Subtle metadata / hints

private val DarkStudioColors = darkColorScheme(
    primary = AccentViolet,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF35160E),
    onPrimaryContainer = Color(0xFFFFDAD0),
    secondary = AccentAmber,
    onSecondary = Color(0xFF1C1400),
    secondaryContainer = Color(0xFF332606),
    onSecondaryContainer = Color(0xFFFFE59E),
    tertiary = AccentEmerald,
    onTertiary = Color(0xFF03210E),
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioBorderStrong,
    error = AccentRose,
    onError = Color.White
)

private val StudioTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.1.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
        fontFeatureSettings = "tnum"
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
        fontFeatureSettings = "tnum"
    )
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun AceMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkStudioColors,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
