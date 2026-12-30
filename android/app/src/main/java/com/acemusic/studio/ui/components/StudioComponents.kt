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
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonElevation
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentCoralDeep
import com.acemusic.studio.ui.theme.AccentCoralSoft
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
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.986f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.78f),
        label = "panelScale"
    )
    val animatedTopHighlight by animateColorAsState(
        targetValue = if (onClick != null && pressed) (glowColor ?: AccentCoral).copy(alpha = 0.62f)
        else (glowColor?.copy(alpha = 0.48f) ?: topHighlight),
        animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing),
        label = "panelTopHighlight"
    )

    val gradientBg = remember(containerColor, glowColor) {
        if (glowColor != null) {
            Brush.verticalGradient(
                colors = listOf(
                    glowColor.copy(alpha = 0.13f),
                    containerColor,
                    containerColor
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.04f),
                    Color.Transparent
                )
            )
        }
    }

    val borderBrush = remember(animatedTopHighlight, borderColor) {
        Brush.verticalGradient(
            colors = listOf(
                animatedTopHighlight,
                borderColor,
                borderColor.copy(alpha = 0.78f)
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
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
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
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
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

// ── Shared Obsidian Hardware Text Input Styling Tokens & Helpers ─────────────

val StudioInputShape: Shape = RoundedCornerShape(14.dp)
val StudioTextAreaShape: Shape = RoundedCornerShape(16.dp)
val StudioSearchFieldShape: Shape = RoundedCornerShape(15.dp)

/**
 * Unified Material 3 OutlinedTextField color palette for the obsidian hardware aesthetic,
 * with distinct focused, hovered, filled, unfocused, error, and disabled states plus
 * theme-matched text selection handles.
 */
@Composable
fun studioTextFieldColors(
    focusedBorder: Color = AccentCoral,
    container: Color = StudioSurfaceLow,
    isFilled: Boolean = false,
    interactionSource: MutableInteractionSource? = null
): TextFieldColors {
    val hovered = interactionSource?.collectIsHoveredAsState()?.value ?: false
    val pressed = interactionSource?.collectIsPressedAsState()?.value ?: false

    val unfocusedBorderTarget = when {
        pressed -> focusedBorder.copy(alpha = 0.65f)
        hovered -> StudioBorderStrong
        isFilled -> StudioBorderLight.copy(alpha = 0.62f)
        else -> StudioBorder
    }
    val unfocusedBorder by animateColorAsState(
        targetValue = unfocusedBorderTarget,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "fieldUnfocusedBorder"
    )

    val unfocusedContainerTarget = when {
        hovered || pressed -> lerp(container, StudioSurfaceHigh, 0.30f)
        isFilled -> lerp(container, StudioSurfaceHigh, 0.14f)
        else -> container
    }
    val unfocusedContainer by animateColorAsState(
        targetValue = unfocusedContainerTarget,
        animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing),
        label = "fieldUnfocusedContainer"
    )

    val focusedContainer = lerp(container, StudioSurfaceHigh, 0.42f)

    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = focusedBorder,
        unfocusedBorderColor = unfocusedBorder,
        disabledBorderColor = StudioBorder.copy(alpha = 0.38f),
        errorBorderColor = AccentRose,
        focusedContainerColor = focusedContainer,
        unfocusedContainerColor = unfocusedContainer,
        disabledContainerColor = StudioBg.copy(alpha = 0.55f),
        errorContainerColor = AccentRose.copy(alpha = 0.06f),
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        disabledTextColor = TextTertiary.copy(alpha = 0.72f),
        errorTextColor = TextPrimary,
        focusedLabelColor = focusedBorder,
        unfocusedLabelColor = if (isFilled) TextPrimary.copy(alpha = 0.76f) else TextSecondary,
        disabledLabelColor = TextTertiary.copy(alpha = 0.52f),
        errorLabelColor = AccentRose,
        cursorColor = focusedBorder,
        errorCursorColor = AccentRose,
        focusedPlaceholderColor = TextTertiary.copy(alpha = 0.75f),
        unfocusedPlaceholderColor = TextTertiary,
        disabledPlaceholderColor = TextTertiary.copy(alpha = 0.45f),
        focusedLeadingIconColor = focusedBorder,
        unfocusedLeadingIconColor = if (isFilled) TextPrimary.copy(alpha = 0.78f) else TextSecondary,
        disabledLeadingIconColor = TextTertiary.copy(alpha = 0.45f),
        errorLeadingIconColor = AccentRose,
        focusedTrailingIconColor = TextPrimary,
        unfocusedTrailingIconColor = TextSecondary,
        disabledTrailingIconColor = TextTertiary.copy(alpha = 0.45f),
        selectionColors = TextSelectionColors(
            handleColor = focusedBorder,
            backgroundColor = focusedBorder.copy(alpha = 0.28f)
        )
    )
}

/**
 * Subtle outer ambient halo aligned to Material 3 OutlinedTextField's outline bounds
 * (automatically accounting for the 8.dp floating label inset when [hasLabel] is true).
 */
@Composable
fun Modifier.studioInputFocusRing(
    interactionSource: MutableInteractionSource,
    accent: Color = AccentCoral,
    cornerRadius: Dp = 14.dp,
    hasLabel: Boolean = false,
    enabled: Boolean = true
): Modifier {
    val focused by interactionSource.collectIsFocusedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()

    val haloAlpha by animateFloatAsState(
        targetValue = when {
            !enabled -> 0f
            focused -> 0.22f
            hovered -> 0.10f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "inputHaloAlpha"
    )
    val haloColor = if (focused) accent else StudioBorderLight

    return this.drawBehind {
        if (haloAlpha > 0.005f) {
            val topInset = if (hasLabel) 8.dp.toPx() else 0f
            val strokePx = 3.5.dp.toPx()
            val expand = 1.dp.toPx()
            val radius = (cornerRadius.toPx() + expand).coerceAtLeast(0f)
            drawRoundRect(
                color = haloColor.copy(alpha = haloAlpha),
                topLeft = Offset(-expand, topInset - expand),
                size = Size(size.width + expand * 2f, (size.height - topInset) + expand * 2f),
                cornerRadius = CornerRadius(radius, radius),
                style = Stroke(width = strokePx)
            )
        }
    }
}

// ── Shared Obsidian Hardware Button Styling Tokens & Helpers ─────────────────

val StudioButtonShape: Shape = RoundedCornerShape(12.dp)
val StudioButtonCompactShape: Shape = RoundedCornerShape(10.dp)
val StudioCtaShape: Shape = RoundedCornerShape(18.dp)

val StudioButtonContentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
val StudioTextButtonContentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)

@Composable
fun studioButtonElevation(
    defaultElevation: Dp = 4.dp,
    pressedElevation: Dp = 1.dp,
    focusedElevation: Dp = 6.dp,
    hoveredElevation: Dp = 6.dp
): ButtonElevation = ButtonDefaults.buttonElevation(
    defaultElevation = defaultElevation,
    pressedElevation = pressedElevation,
    focusedElevation = focusedElevation,
    hoveredElevation = hoveredElevation,
    disabledElevation = 0.dp
)

@Composable
fun studioPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = AccentCoral,
    contentColor = Color.White,
    disabledContainerColor = StudioSurfaceHighest.copy(alpha = 0.55f),
    disabledContentColor = TextTertiary
)

@Composable
fun studioSuccessButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = AccentEmerald,
    contentColor = Color(0xFF032111),
    disabledContainerColor = StudioSurfaceHighest.copy(alpha = 0.55f),
    disabledContentColor = TextTertiary
)

@Composable
fun studioDangerButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = AccentRose,
    contentColor = Color.White,
    disabledContainerColor = StudioSurfaceHighest.copy(alpha = 0.55f),
    disabledContentColor = TextTertiary
)

@Composable
fun studioOutlinedButtonColors(
    contentColor: Color = TextPrimary,
    containerColor: Color = StudioSurfaceHigh.copy(alpha = 0.50f)
): ButtonColors = ButtonDefaults.outlinedButtonColors(
    containerColor = containerColor,
    contentColor = contentColor,
    disabledContainerColor = StudioSurfaceLow.copy(alpha = 0.40f),
    disabledContentColor = TextTertiary.copy(alpha = 0.72f)
)

@Composable
fun studioTextButtonColors(
    contentColor: Color = AccentCoral
): ButtonColors = ButtonDefaults.textButtonColors(
    containerColor = Color.Transparent,
    contentColor = contentColor,
    disabledContainerColor = Color.Transparent,
    disabledContentColor = TextTertiary.copy(alpha = 0.55f)
)

@Composable
fun studioIconButtonColors(
    contentColor: Color = TextPrimary,
    containerColor: Color = Color.Transparent,
    disabledContentColor: Color = TextTertiary.copy(alpha = 0.42f),
    disabledContainerColor: Color = if (containerColor == Color.Transparent) Color.Transparent else StudioSurfaceLow.copy(alpha = 0.40f)
): IconButtonColors = IconButtonDefaults.iconButtonColors(
    containerColor = containerColor,
    contentColor = contentColor,
    disabledContainerColor = disabledContainerColor,
    disabledContentColor = disabledContentColor
)

/**
 * Reactive button border reflecting enabled, pressed, hovered, focused, and disabled states.
 */
@Composable
fun studioInteractiveBorder(
    enabled: Boolean = true,
    accent: Color? = null,
    interactionSource: MutableInteractionSource? = null,
    defaultAlpha: Float = 0.46f
): BorderStroke {
    val pressed = interactionSource?.collectIsPressedAsState()?.value ?: false
    val hovered = interactionSource?.collectIsHoveredAsState()?.value ?: false
    val focused = interactionSource?.collectIsFocusedAsState()?.value ?: false

    val targetColor = when {
        !enabled -> StudioBorder.copy(alpha = 0.45f)
        pressed || focused -> (accent ?: AccentCoral).copy(alpha = 0.90f)
        hovered -> (accent ?: StudioBorderStrong).copy(alpha = 0.80f)
        accent != null -> accent.copy(alpha = defaultAlpha)
        else -> StudioBorderLight.copy(alpha = 0.65f)
    }
    val borderColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "buttonBorderColor"
    )
    val width = if (enabled && (pressed || focused)) 1.25.dp else 1.dp
    return BorderStroke(width, borderColor)
}

/**
 * Raised circular studio icon button modifier with reactive border & soft depth shadow.
 */
@Composable
fun Modifier.studioCircularIconButtonSurface(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true,
    accent: Color? = null,
    containerColor: Color = StudioSurfaceHigh,
    shadowElevation: Dp = 4.dp
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()

    val borderStroke = studioInteractiveBorder(
        enabled = enabled,
        accent = accent,
        interactionSource = interactionSource,
        defaultAlpha = 0.50f
    )
    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> StudioSurfaceLow.copy(alpha = 0.55f)
            pressed -> (accent ?: AccentCoral).copy(alpha = 0.22f)
            hovered || focused -> StudioSurfaceHighest
            else -> containerColor
        },
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "iconBtnBg"
    )
    val elev = if (enabled && !pressed) shadowElevation else 0.dp
    return this
        .shadow(
            elevation = elev,
            shape = CircleShape,
            ambientColor = Color.Black,
            spotColor = if (enabled && (hovered || focused) && accent != null) accent.copy(alpha = 0.35f) else Color.Black
        )
        .clip(CircleShape)
        .background(bg)
        .border(borderStroke, CircleShape)
}

/**
 * Subtle solid-gradient fill helper for primary filled buttons using interaction feedback.
 */
@Composable
fun studioPrimaryGradientColors(
    interactionSource: MutableInteractionSource,
    enabled: Boolean = true
): List<Color> {
    val pressed by interactionSource.collectIsPressedAsState()
    val hovered by interactionSource.collectIsHoveredAsState()
    return when {
        !enabled -> listOf(StudioSurfaceHighest.copy(alpha = 0.55f), StudioSurfaceHigh.copy(alpha = 0.55f))
        pressed -> listOf(AccentCoralDeep, AccentCoralDeep)
        hovered -> listOf(AccentCoralSoft, AccentCoral, AccentAmber.copy(alpha = 0.92f))
        else -> listOf(AccentCoral, AccentCoralDeep, AccentAmber.copy(alpha = 0.88f))
    }
}

/**
 * Subtle interactive border for filled primary buttons (adds crisp top-edge gleam on hover/focus/press).
 */
@Composable
fun studioFilledButtonBorder(
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource? = null
): BorderStroke {
    val pressed = interactionSource?.collectIsPressedAsState()?.value ?: false
    val hovered = interactionSource?.collectIsHoveredAsState()?.value ?: false
    val focused = interactionSource?.collectIsFocusedAsState()?.value ?: false

    val targetColor = when {
        !enabled -> StudioBorder.copy(alpha = 0.40f)
        focused -> Color.White.copy(alpha = 0.65f)
        pressed -> Color.White.copy(alpha = 0.16f)
        hovered -> Color.White.copy(alpha = 0.42f)
        else -> Color.White.copy(alpha = 0.24f)
    }
    val color by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "filledBtnBorder"
    )
    return BorderStroke(if (enabled && focused) 1.5.dp else 1.dp, color)
}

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
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 10.dp else 0.dp)
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
            initialValue = 0.48f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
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
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                                Color.White.copy(alpha = 0.22f),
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
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (key, label) ->
            val selected = selectedKey == key
            val bg by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.20f) else Color.Transparent,
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                label = "segBg"
            )
            val borderCol by animateColorAsState(
                targetValue = if (selected) accentColor.copy(alpha = 0.48f) else Color.Transparent,
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                label = "segBorder"
            )
            val textCol by animateColorAsState(
                targetValue = if (selected) TextPrimary else TextSecondary,
                animationSpec = tween(240, easing = FastOutSlowInEasing),
                label = "segText"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(bg)
                    .border(0.8.dp, borderCol, RoundedCornerShape(11.dp))
                    .clickable(enabled = enabled) { onSelect(key) }
                    .padding(vertical = 10.dp, horizontal = 10.dp),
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
        contentPadding = 16.dp,
        onClick = onOpenSettings
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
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
                verticalArrangement = Arrangement.spacedBy(6.dp)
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

            val refreshInteraction = remember { MutableInteractionSource() }
            IconButton(
                onClick = onRefresh,
                interactionSource = refreshInteraction,
                colors = studioIconButtonColors(contentColor = TextPrimary),
                modifier = Modifier
                    .size(34.dp)
                    .studioCircularIconButtonSurface(
                        interactionSource = refreshInteraction,
                        accent = qColor,
                        shadowElevation = 3.dp
                    )
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Refresh quota",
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
