package com.acemusic.studio.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Analog Obsidian Studio v2 — Premium Material 3 tonal surface architecture
// Deep carbon obsidian canvas, layered brushed-graphite surfaces, crisp directional
// bevel edges, and iconic hardware Signal Coral + VU Gold semantic accents.

val StudioBg = Color(0xFF07070A)              // Deepest matte carbon canvas
val StudioSurfaceLow = Color(0xFF0D0E13)      // Navigation dock & recessed base
val StudioSurface = Color(0xFF13141C)         // Primary elevated hardware panel
val StudioSurfaceHigh = Color(0xFF1B1D27)     // Interactive card / raised control well
val StudioSurfaceHighest = Color(0xFF252836)  // Highlighted / pressed / dialog surface

val StudioBorder = Color(0xFF242634)          // Crisp 1dp hairline aluminum seam
val StudioBorderLight = Color(0xFF3A3D52)     // Directional top-edge 3D highlight rim
val StudioBorderStrong = Color(0xFF474B63)    // Focused / active container border

// Primary brand & semantic tokens (aliases preserved for compatibility)
val AccentCoral = Color(0xFFFF5E3A)           // Signal Coral-Orange primary
val AccentCoralDeep = Color(0xFFD93F22)       // Deep Signal Coral pressed state
val AccentCoralSoft = Color(0xFFFF8568)       // Soft highlight coral
val AccentViolet = AccentCoral                // Compatibility alias
val AccentIndigo = AccentCoralDeep            // Compatibility alias
val AccentCyan = Color(0xFF9EA5B8)            // Brushed steel telemetry
val AccentAmber = Color(0xFFF5B83D)           // VU Meter Warm Gold
val AccentGold = AccentAmber
val AccentEmerald = Color(0xFF24C97E)         // Signal Live Emerald
val AccentTeal = Color(0xFF22B8A6)            // Secondary studio accent
val AccentRose = Color(0xFFEF4A58)            // Peak Clip Crimson

// Typography hierarchy
val TextPrimary = Color(0xFFF6F6F9)           // Crisp Studio Chalk
val TextSecondary = Color(0xFF9496A8)         // Muted Brushed Steel
val TextTertiary = Color(0xFF626578)          // Subtle metadata / hints

// Subtle glass/highlight overlay helpers
val GlassHighlightTop = Color(0x1FFFFFFF)
val GlassHighlightClear = Color(0x00FFFFFF)
val CardShadowTint = Color(0xFF000000)

private val DarkStudioColors = darkColorScheme(
    primary = AccentCoral,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF3A160D),
    onPrimaryContainer = Color(0xFFFFDAD0),
    secondary = AccentAmber,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = Color(0xFF332506),
    onSecondaryContainer = Color(0xFFFFE7A3),
    tertiary = AccentEmerald,
    onTertiary = Color(0xFF032111),
    tertiaryContainer = Color(0xFF09311F),
    onTertiaryContainer = Color(0xFFBDF5D7),
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = StudioBg,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = StudioBorder,
    outlineVariant = StudioBorderStrong,
    error = AccentRose,
    onError = Color.White,
    errorContainer = Color(0xFF3B1218),
    onErrorContainer = Color(0xFFFFD5DA)
)

private val StudioTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.7).sp
    ),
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
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp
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
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
