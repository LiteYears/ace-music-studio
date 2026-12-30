package com.acemusic.studio.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.acemusic.studio.R
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Classifies whether a library session is an unfinished / incomplete generation
 * so the UI never displays misleading "finished album cover" art for it.
 */
enum class TrackVisualState {
    COMPLETE,
    GENERATING,
    QUEUED,
    PAUSED,
    PARTIAL_STOPPED,
    FAILED
}

fun classifyTrackState(status: String, seconds: Double): TrackVisualState {
    val s = status.lowercase().trim()
    return when {
        s == "complete" -> TrackVisualState.COMPLETE
        s == "running" || s == "pausing" -> TrackVisualState.GENERATING
        s == "queued" || s == "created" -> TrackVisualState.QUEUED
        s == "paused" -> TrackVisualState.PAUSED
        s == "failed" -> TrackVisualState.FAILED
        s == "stopped" && seconds > 0.5 -> TrackVisualState.PARTIAL_STOPPED
        s == "stopped" -> TrackVisualState.FAILED
        seconds > 0.5 -> TrackVisualState.COMPLETE
        else -> TrackVisualState.QUEUED
    }
}

private data class ArtPalette(
    val backdropRes: Int,
    val primary: Color,
    val secondary: Color,
    val motif: Int, // 0=orbital rings, 1=waveform bars, 2=diagonal light slice, 3=vinyl grooves
    val rotationDeg: Float
)

private fun deriveArtPalette(songId: String, title: String, caption: String, seed: Long?): ArtPalette {
    val hash = abs((songId + "|" + (seed ?: 0L)).hashCode())
    val text = (title + " " + caption).lowercase()

    // Genre/mood-aware base texture selection for cohesive musical identity
    val (res, primary, secondary) = when {
        text.containsAny("phonk", "drill", "rage", "industrial", "aggressive", "dark", "horror", "menacing", "crimson") ->
            Triple(R.drawable.cover_backdrop_crimson, AccentRose, AccentCoral)
        text.containsAny("jazz", "boom bap", "boombap", "soul", "gospel", "trumpet", "sax", "orchestral", "cinematic", "epic", "gold") ->
            Triple(R.drawable.cover_backdrop_gold, AccentAmber, Color(0xFFFFE0A0))
        text.containsAny("lofi", "lo-fi", "chill", "afro", "kalimba", "plugg", "dream", "cloud", "emerald", "house", "forest", "acoustic", "folk") ->
            Triple(R.drawable.cover_backdrop_emerald, AccentEmerald, Color(0xFF7CF0C1))
        text.containsAny("synthwave", "midnight", "rain", "melancholic", "ambient", "piano", "night", "blue", "cold") ->
            Triple(R.drawable.cover_backdrop_slate, Color(0xFF8AA8FF), Color(0xFFD6E2FF))
        else -> {
            when (hash % 5) {
                0 -> Triple(R.drawable.cover_backdrop_coral, AccentCoral, AccentAmber)
                1 -> Triple(R.drawable.cover_backdrop_gold, AccentAmber, AccentCoral)
                2 -> Triple(R.drawable.cover_backdrop_emerald, AccentEmerald, Color(0xFF88F5CA))
                3 -> Triple(R.drawable.cover_backdrop_crimson, AccentRose, Color(0xFFFF9A8B))
                else -> Triple(R.drawable.cover_backdrop_slate, Color(0xFF8AA8FF), AccentAmber)
            }
        }
    }

    val motif = (hash ushr 3) % 4
    val rotationDeg = ((hash ushr 6) % 4) * 90f
    return ArtPalette(res, primary, secondary, motif, rotationDeg)
}

private fun String.containsAny(vararg terms: String): Boolean = terms.any { this.contains(it) }

/**
 * Unified AlbumArtwork component:
 * - Completed tracks: renders server coverUrl when present, otherwise automatically generates
 *   rich, deterministic 3D-textured album artwork uniquely keyed to each track's genre, mood, and seed.
 * - Unfinished tracks: renders unmistakable, high-craft status visuals (live orbital ring,
 *   queued radar, paused frame, partial amber stripe, or failed crimson state).
 */
@Composable
fun AlbumArtwork(
    songId: String,
    title: String,
    caption: String = "",
    status: String = "complete",
    seconds: Double = 0.0,
    seed: Long? = null,
    coverUrl: String? = null,
    size: Dp = 56.dp,
    cornerRadius: Dp = 14.dp,
    showOverlayLabel: Boolean = size >= 120.dp,
    modifier: Modifier = Modifier,
    overlayContent: @Composable (() -> Unit)? = null
) {
    val visualState = remember(status, seconds) { classifyTrackState(status, seconds) }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(StudioSurfaceLow),
        contentAlignment = Alignment.Center
    ) {
        when (visualState) {
            TrackVisualState.COMPLETE -> {
                if (!coverUrl.isNullOrBlank()) {
                    SubcomposeAsyncImage(
                        model = coverUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                        loading = {
                            GeneratedAlbumCover(songId, title, caption, seed, showOverlayLabel)
                        },
                        error = {
                            GeneratedAlbumCover(songId, title, caption, seed, showOverlayLabel)
                        }
                    )
                } else {
                    GeneratedAlbumCover(songId, title, caption, seed, showOverlayLabel)
                }
            }

            TrackVisualState.GENERATING -> UnfinishedGeneratingTile(size, cornerRadius, isQueued = false)
            TrackVisualState.QUEUED -> UnfinishedGeneratingTile(size, cornerRadius, isQueued = true)
            TrackVisualState.PAUSED -> UnfinishedStatusTile(
                icon = Icons.Filled.Pause,
                accent = AccentAmber,
                label = if (showOverlayLabel) "PAUSED" else null,
                size = size,
                cornerRadius = cornerRadius
            )
            TrackVisualState.PARTIAL_STOPPED -> {
                // Show subtle muted artwork underneath a distinct amber partial frame
                GeneratedAlbumCover(songId, title, caption, seed, showOverlayLabel = false, dimAlpha = 0.45f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x88141008))
                        .border(1.5.dp, AccentAmber.copy(alpha = 0.65f), shape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.StopCircle,
                            contentDescription = "Partial track",
                            tint = AccentAmber,
                            modifier = Modifier.size((size * 0.34f).coerceIn(18.dp, 46.dp))
                        )
                        if (showOverlayLabel) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "PARTIAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentAmber,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            TrackVisualState.FAILED -> UnfinishedStatusTile(
                icon = Icons.Filled.ErrorOutline,
                accent = AccentRose,
                label = if (showOverlayLabel) "FAILED" else null,
                size = size,
                cornerRadius = cornerRadius
            )
        }

        // Tactile glass top bevel rim for completed tracks
        if (visualState == TrackVisualState.COMPLETE) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 0.9.dp,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.04f),
                                Color.Black.copy(alpha = 0.35f)
                            )
                        ),
                        shape = shape
                    )
            )
        }

        overlayContent?.invoke()
    }
}

@Composable
private fun GeneratedAlbumCover(
    songId: String,
    title: String,
    caption: String,
    seed: Long?,
    showOverlayLabel: Boolean,
    dimAlpha: Float = 1f
) {
    val palette = remember(songId, title, caption, seed) {
        deriveArtPalette(songId, title, caption, seed)
    }
    val hash = remember(songId, seed) { abs((songId + (seed ?: 0L)).hashCode()) }
    val monogram = remember(title) {
        val cleaned = title.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        when {
            cleaned.size >= 2 -> "${cleaned[0].first().uppercaseChar()}${cleaned[1].first().uppercaseChar()}"
            cleaned.size == 1 && cleaned[0].length >= 2 -> cleaned[0].take(2).uppercase()
            cleaned.size == 1 -> cleaned[0].take(1).uppercase()
            else -> "AC"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Original 3D backdrop texture
        Image(
            painter = painterResource(palette.backdropRes),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationZ = palette.rotationDeg
                    scaleX = 1.08f
                    scaleY = 1.08f
                    alpha = dimAlpha
                }
        )

        // Track-deterministic atmospheric color wash + procedural geometric music motif
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * (0.28f + ((hash % 44) / 100f))
            val cy = h * (0.28f + (((hash ushr 5) % 44) / 100f))

            // Radial accent bloom unique to track
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = 0.28f * dimAlpha),
                        Color.Transparent
                    ),
                    center = Offset(cx, cy),
                    radius = w * 0.85f
                )
            )
            // Bottom depth vignette for visual grounding
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color(0x9907070A)
                    )
                )
            )

            when (palette.motif) {
                0 -> {
                    // Delicate orbital acoustic rings
                    for (i in 1..3) {
                        drawCircle(
                            color = palette.secondary.copy(alpha = (0.22f - i * 0.04f) * dimAlpha),
                            radius = w * (0.18f + i * 0.14f),
                            center = Offset(w * 0.5f, h * 0.5f),
                            style = Stroke(width = (1.6f - i * 0.25f).dp.toPx())
                        )
                    }
                }
                1 -> {
                    // Precision waveform bars
                    val count = 7
                    val barW = w / (count * 2.2f)
                    val gap = (w * 0.72f - barW * count) / (count - 1).coerceAtLeast(1)
                    val startX = w * 0.14f
                    for (i in 0 until count) {
                        val hFrac = 0.18f + (abs((hash + i * 37).hashCode()) % 52) / 100f
                        val barH = h * hFrac * 0.65f
                        drawRoundRect(
                            color = Color.White.copy(alpha = (0.26f + (i % 2) * 0.12f) * dimAlpha),
                            topLeft = Offset(startX + i * (barW + gap), (h - barH) / 2f),
                            size = Size(barW, barH),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW, barW)
                        )
                    }
                }
                2 -> {
                    // Subtle diagonal prism sheen lines
                    drawLine(
                        color = palette.secondary.copy(alpha = 0.28f * dimAlpha),
                        start = Offset(w * 0.1f, h * 0.9f),
                        end = Offset(w * 0.9f, h * 0.1f),
                        strokeWidth = 1.4.dp.toPx()
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.18f * dimAlpha),
                        radius = w * 0.12f,
                        center = Offset(w * 0.72f, h * 0.28f),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                }
                else -> {
                    // Vinyl micro-groove arcs
                    for (i in 1..4) {
                        val r = w * (0.22f + i * 0.10f)
                        drawArc(
                            color = Color.White.copy(alpha = 0.14f * dimAlpha),
                            startAngle = -55f + (i * 18f),
                            sweepAngle = 110f,
                            useCenter = false,
                            topLeft = Offset(w / 2f - r, h / 2f - r),
                            size = Size(r * 2f, r * 2f),
                            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    drawCircle(
                        color = palette.primary.copy(alpha = 0.68f * dimAlpha),
                        radius = w * 0.08f,
                        center = Offset(w / 2f, h / 2f)
                    )
                }
            }
        }

        // Refined subtle corner label on large artwork (Song Studio / Now Playing)
        if (showOverlayLabel) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x8A07070A))
                    .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = monogram,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    letterSpacing = 1.5.sp
                )
            }
        }
    }
}

@Composable
private fun UnfinishedGeneratingTile(size: Dp, cornerRadius: Dp, isQueued: Boolean) {
    val accent = if (isQueued) AccentAmber else AccentCoral
    val inf = rememberInfiniteTransition(label = "genArt")
    val angle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(if (isQueued) 3200 else 1600, easing = LinearEasing)),
        label = "genAngle"
    )
    val pulse by inf.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "genPulse"
    )
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.22f * pulse),
                        StudioSurfaceHigh,
                        StudioSurfaceLow
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            drawRoundRect(
                color = accent.copy(alpha = 0.55f),
                style = Stroke(width = 1.5.dp.toPx(), pathEffect = dash),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            )
            val r = minOf(this.size.width, this.size.height) * 0.29f
            drawArc(
                color = accent,
                startAngle = angle,
                sweepAngle = 115f,
                useCenter = false,
                topLeft = Offset(this.size.width / 2f - r, this.size.height / 2f - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Icon(
            imageVector = if (isQueued) Icons.Filled.HourglassTop else Icons.Filled.Pause,
            contentDescription = null,
            tint = if (isQueued) accent else Color.Transparent,
            modifier = Modifier.size((size * 0.28f).coerceIn(14.dp, 30.dp))
        )
        if (!isQueued) {
            Box(
                modifier = Modifier
                    .size((size * 0.14f).coerceIn(7.dp, 14.dp))
                    .clip(CircleShape)
                    .background(accent.copy(alpha = pulse))
            )
        }
    }
}

@Composable
private fun UnfinishedStatusTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    label: String?,
    size: Dp,
    cornerRadius: Dp
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.20f),
                        StudioSurfaceLow
                    )
                )
            )
            .border(1.2.dp, accent.copy(alpha = 0.50f), shape),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size((size * 0.36f).coerceIn(18.dp, 46.dp))
            )
            if (label != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
