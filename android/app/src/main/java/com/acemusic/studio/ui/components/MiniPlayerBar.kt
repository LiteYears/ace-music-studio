package com.acemusic.studio.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.acemusic.studio.player.PlayerState
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentCoralDeep
import com.acemusic.studio.ui.theme.AccentCoralSoft
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceHighest
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import com.acemusic.studio.ui.theme.TextTertiary

@Composable
fun MiniPlayerBar(
    state: PlayerState,
    onTogglePlay: () -> Unit,
    onSeekStart: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onStreamFallback: () -> Unit = onRetry,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = state.songId != null,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut()
    ) {
        val id = state.songId ?: return@AnimatedVisibility
        val progress = if (state.durationMs > 0L) {
            (state.positionMs.toFloat() / state.durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f

        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black, spotColor = AccentCoral.copy(alpha = 0.25f))
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(StudioSurfaceHighest, StudioSurfaceHigh)
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(StudioBorderLight.copy(alpha = 0.7f), StudioBorder)
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
                .clickable(onClick = onExpand)
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    AlbumArtwork(
                        songId = id,
                        title = state.title,
                        caption = state.caption,
                        status = state.status,
                        seed = state.seed,
                        coverUrl = state.coverUrl,
                        size = 44.dp,
                        cornerRadius = 11.dp,
                        showOverlayLabel = false
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (state.isPlaying) {
                                AnimatedEqualizer(
                                    isPlaying = true,
                                    color = AccentCoral,
                                    modifier = Modifier.height(12.dp)
                                )
                            }
                            Text(
                                text = state.title.ifBlank { "Now Playing" },
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (state.isOffline) {
                                Icon(
                                    imageVector = Icons.Filled.OfflinePin,
                                    contentDescription = "Offline",
                                    tint = AccentEmerald,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        if (state.error != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = state.error,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentRose,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                TextButton(
                                    onClick = if (state.canStreamFallback) onStreamFallback else onRetry,
                                    shape = StudioButtonCompactShape,
                                    colors = studioTextButtonColors(AccentAmber),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        if (state.canStreamFallback) "Stream" else "Retry",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "${formatMs(state.positionMs)} / ${formatMs(state.durationMs)}" +
                                    if (state.isOffline) " · Offline" else " · Streaming",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (state.isBuffering) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(horizontal = 10.dp)
                                .size(20.dp),
                            strokeWidth = 2.dp,
                            color = AccentCoral
                        )
                    } else {
                        StudioPressable(onClick = onTogglePlay) { playInteraction ->
                            val isPressed by playInteraction.collectIsPressedAsState()
                            val isHovered by playInteraction.collectIsHoveredAsState()
                            val isFocused by playInteraction.collectIsFocusedAsState()
                            val ringColor by animateColorAsState(
                                targetValue = when {
                                    isFocused -> Color.White.copy(alpha = 0.72f)
                                    isPressed -> Color.White.copy(alpha = 0.16f)
                                    isHovered -> Color.White.copy(alpha = 0.45f)
                                    else -> Color.White.copy(alpha = 0.24f)
                                },
                                animationSpec = tween(120, easing = FastOutSlowInEasing),
                                label = "miniPlayRing"
                            )
                            val gradColors = when {
                                isPressed -> listOf(AccentCoralDeep, AccentCoralDeep)
                                isHovered -> listOf(AccentCoralSoft, AccentCoral, AccentCoralDeep)
                                else -> listOf(AccentCoral, AccentCoralDeep)
                            }
                            val elev by animateDpAsState(
                                targetValue = if (isPressed) 2.dp else if (isHovered || isFocused) 10.dp else 6.dp,
                                animationSpec = tween(120, easing = FastOutSlowInEasing),
                                label = "miniPlayElev"
                            )
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .shadow(elev, CircleShape, ambientColor = Color.Black, spotColor = AccentCoral.copy(alpha = 0.55f))
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(gradColors))
                                    .border(if (isFocused) 1.5.dp else 1.dp, ringColor, CircleShape)
                                    .clickable(
                                        interactionSource = playInteraction,
                                        indication = ripple(color = Color.White.copy(alpha = 0.30f)),
                                        onClick = onTogglePlay
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                AnimatedContent(
                                    targetState = state.isPlaying,
                                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                                    label = "miniPlayIcon"
                                ) { playing ->
                                    Icon(
                                        imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = "Play/Pause",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(6.dp))
                    val closeInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onClose,
                        interactionSource = closeInteraction,
                        colors = studioIconButtonColors(contentColor = TextSecondary),
                        modifier = Modifier
                            .size(34.dp)
                            .studioCircularIconButtonSurface(
                                interactionSource = closeInteraction,
                                containerColor = StudioSurfaceHighest.copy(alpha = 0.45f),
                                shadowElevation = 0.dp
                            )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close player",
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                // Slim sleek progress bar anchored to bottom edge of mini-player
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(StudioSurfaceLow)
                ) {
                    if (!state.isOffline && state.bufferedFraction > 0.01f && state.bufferedFraction < 0.99f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(state.bufferedFraction.coerceIn(0f, 1f))
                                .height(3.dp)
                                .background(AccentCoral.copy(alpha = 0.28f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(
                                Brush.horizontalGradient(listOf(AccentCoral, AccentAmber))
                            )
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    state: PlayerState,
    rating: Int,
    onDismiss: () -> Unit,
    onTogglePlay: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onSeekStart: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onCycleSpeed: () -> Unit,
    onRetry: () -> Unit,
    onStreamFallback: () -> Unit = onRetry,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val id = state.songId ?: return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = StudioSurface,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 10.dp)
                    .width(42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(StudioBorderLight)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 3D elevated hero album artwork with soft ambient aura
            val glowAlpha by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (state.isPlaying) 0.30f else 0.13f,
                animationSpec = androidx.compose.animation.core.tween(600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "playerGlow"
            )
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(216.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    AccentCoral.copy(alpha = glowAlpha),
                                    Color.Transparent
                                )
                            )
                        )
                )
                AlbumArtwork(
                    songId = id,
                    title = state.title,
                    caption = state.caption,
                    status = state.status,
                    seed = state.seed,
                    coverUrl = state.coverUrl,
                    size = 232.dp,
                    cornerRadius = 26.dp,
                    showOverlayLabel = true,
                    modifier = Modifier.shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(26.dp),
                        ambientColor = Color.Black,
                        spotColor = AccentCoral.copy(alpha = 0.4f)
                    )
                )
            }

            Spacer(Modifier.height(24.dp))
            Text(
                text = state.title.ifBlank { "Untitled" },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (state.caption.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = state.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPillBadge(
                    label = if (state.isOffline) "OFFLINE COPY" else "TUNNEL STREAM",
                    color = if (state.isOffline) AccentEmerald else AccentCoral,
                    showDot = true,
                    pulseDot = state.isPlaying
                )
                if (state.playbackSpeed != 1f) {
                    StatusPillBadge(label = "${state.playbackSpeed}x", color = AccentAmber)
                }
            }

            if (state.error != null) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    color = AccentRose.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, AccentRose.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = state.error,
                            color = AccentRose,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.canStreamFallback) {
                            TextButton(
                                onClick = onStreamFallback,
                                shape = StudioButtonCompactShape,
                                colors = studioTextButtonColors(AccentAmber),
                                contentPadding = StudioTextButtonContentPadding
                            ) {
                                Text("Stream", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            val retryInteraction = remember { MutableInteractionSource() }
                            IconButton(
                                onClick = onRetry,
                                interactionSource = retryInteraction,
                                colors = studioIconButtonColors(contentColor = AccentAmber),
                                modifier = Modifier
                                    .size(36.dp)
                                    .studioCircularIconButtonSurface(
                                        interactionSource = retryInteraction,
                                        accent = AccentAmber,
                                        containerColor = StudioSurfaceHigh.copy(alpha = 0.7f),
                                        shadowElevation = 0.dp
                                    )
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Retry", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Slider(
                value = state.positionMs.toFloat().coerceIn(0f, state.durationMs.coerceAtLeast(1L).toFloat()),
                onValueChange = {
                    onSeekStart()
                    onSeekPreview(it.toLong())
                },
                onValueChangeFinished = {
                    onSeekCommit(state.positionMs)
                },
                valueRange = 0f..state.durationMs.coerceAtLeast(1L).toFloat(),
                enabled = state.durationMs > 0L,
                modifier = Modifier.height(32.dp),
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = AccentCoral,
                    inactiveTrackColor = StudioSurfaceHighest
                )
            )
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(formatMs(state.positionMs), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                Text(formatMs(state.durationMs), color = TextSecondary, style = MaterialTheme.typography.labelSmall)
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onPrev,
                    enabled = state.hasPrev,
                    colors = studioIconButtonColors(
                        contentColor = TextPrimary,
                        disabledContentColor = TextTertiary.copy(alpha = 0.36f)
                    ),
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        Icons.Filled.SkipPrevious,
                        contentDescription = "Previous",
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(
                    onClick = onSkipBack,
                    colors = studioIconButtonColors(contentColor = TextPrimary),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Filled.Replay10, contentDescription = "-10s", modifier = Modifier.size(26.dp))
                }
                StudioPressable(onClick = onTogglePlay, scalePressed = 0.92f) { heroInteraction ->
                    val heroPressed by heroInteraction.collectIsPressedAsState()
                    val heroHovered by heroInteraction.collectIsHoveredAsState()
                    val heroFocused by heroInteraction.collectIsFocusedAsState()
                    val heroElev by animateDpAsState(
                        targetValue = when {
                            heroPressed -> 8.dp
                            heroHovered || heroFocused -> 22.dp
                            else -> 16.dp
                        },
                        animationSpec = tween(140, easing = FastOutSlowInEasing),
                        label = "heroPlayElev"
                    )
                    val heroRing by animateColorAsState(
                        targetValue = when {
                            heroFocused -> Color.White.copy(alpha = 0.78f)
                            heroPressed -> Color.White.copy(alpha = 0.16f)
                            heroHovered -> Color.White.copy(alpha = 0.52f)
                            else -> Color.White.copy(alpha = 0.28f)
                        },
                        animationSpec = tween(140, easing = FastOutSlowInEasing),
                        label = "heroPlayRing"
                    )
                    val heroGrad = when {
                        heroPressed -> listOf(AccentCoral, AccentCoralDeep)
                        heroHovered -> listOf(AccentCoralSoft, AccentCoral, AccentCoralDeep)
                        else -> listOf(AccentCoralSoft.copy(alpha = 0.95f), AccentCoral, AccentCoralDeep)
                    }
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .shadow(
                                elevation = heroElev,
                                shape = CircleShape,
                                ambientColor = Color.Black,
                                spotColor = AccentCoral.copy(alpha = if (heroHovered || heroFocused) 0.78f else 0.60f)
                            )
                            .clip(CircleShape)
                            .background(Brush.linearGradient(heroGrad))
                            .border(if (heroFocused) 2.dp else 1.dp, heroRing, CircleShape)
                            .clickable(
                                interactionSource = heroInteraction,
                                indication = ripple(color = Color.White.copy(alpha = 0.30f)),
                                onClick = onTogglePlay
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isBuffering) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(26.dp)
                            )
                        } else {
                            AnimatedContent(
                                targetState = state.isPlaying,
                                transitionSpec = { fadeIn() togetherWith fadeOut() },
                                label = "sheetPlayIcon"
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onSkipForward,
                    colors = studioIconButtonColors(contentColor = TextPrimary),
                    modifier = Modifier.size(44.dp)
                ) {
                    Icon(Icons.Filled.Forward10, contentDescription = "+10s", modifier = Modifier.size(26.dp))
                }
                IconButton(
                    onClick = onNext,
                    enabled = state.hasNext,
                    colors = studioIconButtonColors(
                        contentColor = TextPrimary,
                        disabledContentColor = TextTertiary.copy(alpha = 0.36f)
                    ),
                    modifier = Modifier.size(46.dp)
                ) {
                    Icon(
                        Icons.Filled.SkipNext,
                        contentDescription = "Next",
                        modifier = Modifier.size(32.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = StudioSurfaceLow,
                border = BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val repeatActive = state.repeatMode != Player.REPEAT_MODE_OFF
                    IconButton(
                        onClick = onCycleRepeat,
                        colors = studioIconButtonColors(
                            contentColor = if (repeatActive) AccentCoral else TextSecondary,
                            containerColor = if (repeatActive) AccentCoral.copy(alpha = 0.14f) else Color.Transparent
                        )
                    ) {
                        val icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat
                        Icon(icon, contentDescription = "Repeat")
                    }
                    AssistChip(
                        onClick = onCycleSpeed,
                        label = { Text("${state.playbackSpeed}x", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                        colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurfaceHigh),
                        border = BorderStroke(0.75.dp, StudioBorder)
                    )
                    IconButton(
                        onClick = onLike,
                        colors = studioIconButtonColors(
                            contentColor = if (rating == 1) AccentEmerald else TextSecondary,
                            containerColor = if (rating == 1) AccentEmerald.copy(alpha = 0.14f) else Color.Transparent
                        )
                    ) {
                        Icon(
                            Icons.Filled.ThumbUp,
                            contentDescription = "Like"
                        )
                    }
                    IconButton(
                        onClick = onDislike,
                        colors = studioIconButtonColors(
                            contentColor = if (rating == -1) AccentRose else TextSecondary,
                            containerColor = if (rating == -1) AccentRose.copy(alpha = 0.14f) else Color.Transparent
                        )
                    ) {
                        Icon(
                            Icons.Filled.ThumbDown,
                            contentDescription = "Dislike"
                        )
                    }
                    IconButton(
                        onClick = onDownload,
                        colors = studioIconButtonColors(
                            contentColor = if (state.isOffline) AccentEmerald else TextPrimary,
                            containerColor = if (state.isOffline) AccentEmerald.copy(alpha = 0.14f) else Color.Transparent
                        )
                    ) {
                        Icon(
                            Icons.Filled.Download,
                            contentDescription = "Download"
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        colors = studioIconButtonColors(contentColor = TextPrimary)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = "Share")
                    }
                }
            }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val m = totalSec / 60
    val s = totalSec % 60
    return String.format("%d:%02d", m, s)
}
