package com.acemusic.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val StudioBg = Color(0xFF0B0D14)
val StudioSurface = Color(0xFF141824)
val StudioSurfaceHigh = Color(0xFF1D2334)
val StudioBorder = Color(0xFF283048)
val AccentViolet = Color(0xFF8B5CF6)
val AccentIndigo = Color(0xFF6366F1)
val AccentCyan = Color(0xFF06B6D4)
val AccentAmber = Color(0xFFF59E0B)
val AccentEmerald = Color(0xFF10B981)
val AccentRose = Color(0xFFF43F5E)
val TextPrimary = Color(0xFFF3F4F8)
val TextSecondary = Color(0xFF9CA3B8)

private val DarkStudioColors = darkColorScheme(
    primary = AccentViolet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2E1F5E),
    onPrimaryContainer = Color(0xFFE9DFFF),
    secondary = AccentAmber,
    onSecondary = Color(0xFF1F1600),
    secondaryContainer = Color(0xFF3A2906),
    onSecondaryContainer = Color(0xFFFFDF9B),
    background = StudioBg,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    error = AccentRose,
    onError = Color.White
)

@Composable
fun AceMusicTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkStudioColors,
        content = content
    )
}
