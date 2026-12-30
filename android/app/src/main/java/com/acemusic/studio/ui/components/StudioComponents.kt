package com.acemusic.studio.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentCoralDeep
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.GlassHighlightClear
import com.acemusic.studio.ui.theme.GlassHighlightTop
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioBorderStrong
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceHighest
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import com.acemusic.studio.ui.theme.TextTertiary
import kotlinx.coroutines.delay

/**
 * Tactile 3D layered panel with subtle brushed-metal top gradient,
 * directional highlight bevel border, and soft ambient shadow.
 */
@Composable
fun StudioPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    containerColor: Color = StudioSurface,
    topHighlight: Color = StudioBorderLight.copy(alpha = 0.55f),
    borderColor: Color = StudioBorder,
    shadowElevation: Dp = 6.dp,
    glowColor: Color? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "panelScale"
    )

    val gradientBg = remember(containerColor, glowColor) {
        if (glowColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.14f),
                    containerColor,
                    containerColor
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.035f),
                    Color.Transparent
                )
            )
        }
    }

    val borderBrush = remember(topHighlight, borderColor, glowColor) {
        Brush.verticalGradient(
            colors = listOf(
                glowColor?.copy(alpha = 0.50f) ?: topHighlight,
                borderColor,
                borderColor.copy(alpha = 0.75f)
            )
        )
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = shadowElevation,
                shape = shape,
                ambientColor = glowColor?.copy(alpha = 0.35f) ?: Color.Black,
                spotColor = glowColor?.copy(alpha = 0.30f) ?: Color.Black
            )
            .clip(shape)
            .background(containerColor)
            .background(gradientBg)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = androidx.compose.material3.ripple(color = AccentCoral.copy(alpha = 0.18f)),
                        onClick = onClick
                    )
                } else Modifier
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

/**
 * Press-responsive wrapper with subtle spring scale micro-interaction.
 */
@Composable
fun StudioPressable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    scalePressed: Float = 0.96f,
    modifier: Modifier = Modifier,
    content: @Composable (interactionSource: MutableInteractionSource) -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && pressed) scalePressed else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "pressScale"
    )
    Box(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    ) {
        content(interaction)
    }
}

/**
 * Unified Material 3 OutlinedTextField color palette for the obsidian hardware aesthetic.
 */
@Composable
fun studioTextFieldColors(
    focusedBorder: Color = AccentCoral,
    container: Color = StudioSurfaceLow
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorder,
    unfocusedBorderColor = StudioBorder,
    disabledBorderColor = StudioBorder.copy(alpha = 0.5f),
    focusedContainerColor = container,
    unfocusedContainerColor = container,
    disabledContainerColor = container.copy(alpha = 0.5f),
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = focusedBorder,
    unfocusedLabelColor = TextSecondary,
    cursorColor = focusedBorder,
    focusedPlaceholderColor = TextTertiary,
    unfocusedPlaceholderColor = TextTertiary
)

/**
 * Section header with optional tonal icon badge and trailing control.
 */
@Composable
fun StudioSectionHeader(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = AccentCoral,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconTint.copy(alpha = 0.14f))
                        .border(0.75.dp, iconTint.copy(alpha = 0.28f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        trailing?.invoke()
    }
}

/**
 * Sleek pill status badge with subtle border and optional glowing live dot.
 */
@Composable
fun StatusPillBadge(
    label: String,
    color: Color,
    showDot: Boolean = false,
    pulseDot: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dotAlpha = if (pulseDot) {
        val inf = rememberInfiniteTransition(label = "dotPulse")
        val a by inf.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "dotAlpha"
        )
        a
    } else 1f

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(0.75.dp, color.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showDot) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = dotAlpha))
                )
            }
            Text(
                text = label,
                color = color,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

/**
 * Smoothly animated progress bar with optional shimmer sheen for active states.
 * Pass progress = null for indeterminate sleek sliding bar.
 */
@Composable
fun AnimatedStudioProgressBar(
    progress: Float?,
    color: Color = AccentCoral,
    secondaryColor: Color = AccentAmber,
    trackColor: Color = StudioSurfaceHighest,
    height: Dp = 7.dp,
    shimmer: Boolean = true,
    previewSubtractFraction: Float = 0f,
    modifier: Modifier = Modifier
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
        label = "studioProgress"
    )
    val animatedColor by animateColorAsState(
        targetValue = color,
        animationSpec = tween(350),
        label = "studioProgressColor"
    )

    val sheenOffset = if (shimmer || progress == null) {
        val inf = rememberInfiniteTransition(label = "barSheen")
        val v by inf.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sheenPos"
        )
        v
    } else -1f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        // Recessed track
        drawRoundRect(color = trackColor, size = size, cornerRadius = corner)

        if (progress == null) {
            // Smooth indeterminate roving gradient pill
            val barW = size.width * 0.36f
            val x = (sheenOffset * (size.width + barW)) - barW
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        animatedColor.copy(alpha = 0.0f),
                        animatedColor,
                        secondaryColor,
                        animatedColor.copy(alpha = 0.0f)
                    ),
                    startX = x,
                    endX = x + barW
                ),
                topLeft = Offset(x, 0f),
                size = Size(barW, size.height),
                cornerRadius = corner
            )
        } else {
            val fillW = (size.width * animatedProgress).coerceAtLeast(if (animatedProgress > 0.01f) size.height else 0f)
            if (fillW > 0f) {
                // Main gradient fill
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(animatedColor, animatedColor.copy(alpha = 0.92f), secondaryColor.copy(alpha = 0.85f)),
                        startX = 0f,
                        endX = fillW
                    ),
                    size = Size(fillW, size.height),
                    cornerRadius = corner
                )
                // Optional preview deduction slice (shows estimated quota cost on bar)
                if (previewSubtractFraction > 0f) {
                    val costW = (size.width * previewSubtractFraction.coerceIn(0f, animatedProgress))
                    val startX = (fillW - costW).coerceAtLeast(0f)
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(startX, 0f),
                        size = Size(costW, size.height),
                        cornerRadius = corner
                    )
                }
                // Subtle animated shimmer sweep
                if (shimmer && animatedProgress > 0.03f) {
                    val sweepW = size.width * 0.24f
                    val sx = sheenOffset * size.width
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent
                            ),
                            startX = sx,
                            endX = sx + sweepW
                        ),
                        topLeft = Offset(sx.coerceAtLeast(0f), 0f),
                        size = Size(sweepW.coerceAtMost((fillW - sx).coerceAtLeast(0f)), size.height)
                    )
                }
            }
        }
    }
}

/**
 * Animated 4-bar live equalizer indicator for active audio playback.
 */
@Composable
fun AnimatedEqualizer(
    isPlaying: Boolean,
    color: Color = AccentCoral,
    modifier: Modifier = Modifier
) {
    val inf = rememberInfiniteTransition(label = "eq")
    val b1 by inf.animateFloat(
        initialValue = 0.25f, targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq1"
    )
    val b2 by inf.animateFloat(
        initialValue = 0.85f, targetValue = 0.22f,
        animationSpec = infiniteRepeatable(tween(340, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq2"
    )
    val b3 by inf.animateFloat(
        initialValue = 0.35f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(510, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq3"
    )
    val b4 by inf.animateFloat(
        initialValue = 0.72f, targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(380, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "eq4"
    )

    val levels = if (isPlaying) listOf(b1, b2, b3, b4) else listOf(0.28f, 0.45f, 0.36f, 0.24f)
    Row(
        modifier = modifier.height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        levels.forEach { frac ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(frac)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

/**
 * Tactile segmented control with smooth color & elevation transition.
 */
@Composable
fun StudioSegmentedControl(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
    accentColor: Color = AccentCoral,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(StudioSurfaceLow)
            .border(1.dp, StudioBorder, RoundedCornerShape(14.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (key, label) ->
            val selected = selectedKey == key
            val bg by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
                animationSpec = tween(220),
                label = "segBg"
            )
            val borderCol by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.45f) else Color.Transparent,
                animationSpec = tween(220),
                label = "segBorder"
            )
            val textCol by animateColorAsState(
                targetValue = if (selected) TextPrimary else TextSecondary,
                animationSpec = tween(220),
                label = "segText"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .border(0.8.dp, borderCol, RoundedCornerShape(11.dp))
                    .clickable(enabled = enabled) { onSelect(key) }
                    .padding(vertical = 9.dp, horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = if (enabled) textCol else textCol.copy(alpha = 0.45f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Real-time ZeroGPU Quota Tracker card with radial arc gauge,
 * live ticking reset countdown, cost preview slice, and precision toggle.
 */
@Composable
fun LiveQuotaTrackerCard(
    remainingSec: Int,
    dailyLimitSec: Int,
    resetAtEpochSec: Long?,
    estimatedCostSec: Int? = null,
    spaceMode: String,
    switching: Boolean,
    showModeToggle: Boolean = true,
    onRefresh: () -> Unit,
    onSwitchMode: (String) -> Unit,
    onOpenSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val limit = dailyLimitSec.coerceAtLeast(1)
    val frac = (remainingSec.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
    val costFrac = estimatedCostSec?.let { (it.toFloat() / limit.toFloat()).coerceIn(0f, 1f) } ?: 0f
    val overBudget = estimatedCostSec != null && estimatedCostSec > remainingSec

    val qColor by animateColorAsState(
        targetValue = when {
            frac <= 0.18f || overBudget -> AccentRose
            frac <= 0.48f -> AccentAmber
            else -> AccentEmerald
        },
        animationSpec = tween(400),
        label = "quotaColor"
    )

    // Real-time ticking countdown every second while card is visible
    var nowSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    LaunchedEffect(resetAtEpochSec) {
        if (resetAtEpochSec != null && resetAtEpochSec > 0L) {
            while (true) {
                nowSec = System.currentTimeMillis() / 1000L
                delay(1000L)
            }
        }
    }

    val resetCountdown = remember(resetAtEpochSec, nowSec) {
        if (resetAtEpochSec == null || resetAtEpochSec <= 0L) null
        else {
            val diff = (resetAtEpochSec - nowSec).coerceAtLeast(0L)
            if (diff <= 0L) "Resetting now"
            else {
                val h = diff / 3600L
                val m = (diff % 3600L) / 60L
                val s = diff % 60L
                if (h > 0) String.format("Resets %dh %02dm %02ds", h, m, s)
                else String.format("Resets %dm %02ds", m, s)
            }
        }
    }

    val animatedArc by animateFloatAsState(
        targetValue = frac,
        animationSpec = tween(600, easing = FastOutSlowInEasing),
        label = "quotaArc"
    )

    val pct = (frac * 100).toInt()
    val isInt4 = spaceMode == "int4"

    StudioPanel(
        modifier = modifier,
        containerColor = StudioSurface,
        glowColor = qColor.copy(alpha = 0.5f),
        shadowElevation = 8.dp,
        contentPadding = 14.dp,
        onClick = onOpenSettings
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Radial mini quota gauge
            Box(
                modifier = Modifier.size(52.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(52.dp)) {
                    val strokeW = 5.dp.toPx()
                    val pad = strokeW / 2f
                    val arcSize = Size(size.width - strokeW, size.height - strokeW)
                    drawArc(
                        color = StudioSurfaceHighest,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(qColor, qColor.copy(alpha = 0.78f), AccentAmber)
                        ),
                        startAngle = 135f,
                        sweepAngle = 270f * animatedArc,
                        useCenter = false,
                        topLeft = Offset(pad, pad),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        fontSize = 11.sp
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(Icons.Filled.Bolt, null, tint = qColor, modifier = Modifier.size(14.dp))
                        Text(
                            text = "ZeroGPU Daily Quota",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "${remainingSec}s / ${limit}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = qColor,
                        fontWeight = FontWeight.Bold
                    )
                }

                AnimatedStudioProgressBar(
                    progress = frac,
                    color = qColor,
                    secondaryColor = if (overBudget) AccentRose else AccentAmber,
                    height = 6.dp,
                    shimmer = false,
                    previewSubtractFraction = if (overBudget) 0f else costFrac
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = buildString {
                            if (resetCountdown != null) append(resetCountdown)
                            else append("Live sync active")
                            if (estimatedCostSec != null) {
                                append(if (overBudget) " · needs ~${estimatedCostSec}s" else " · est ~${estimatedCostSec}s")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (overBudget) AccentAmber else TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(StudioSurfaceHigh)
                    .border(0.75.dp, StudioBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh quota",
                    tint = TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (showModeToggle) {
            StudioSegmentedControl(
                options = listOf(
                    "bf16" to "BF16 · Master Quality",
                    "int4" to if (switching) "Switching..." else "INT4 · More Songs/Day"
                ),
                selectedKey = if (isInt4) "int4" else "bf16",
                enabled = !switching,
                accentColor = if (isInt4) AccentEmerald else AccentCoral,
                onSelect = onSwitchMode
            )
        }
    }
}
