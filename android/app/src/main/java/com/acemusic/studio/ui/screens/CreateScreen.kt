package com.acemusic.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.R
import com.acemusic.studio.StudioDraft
import com.acemusic.studio.data.BeatBuildingBlock
import com.acemusic.studio.data.DownloadTaskState
import com.acemusic.studio.data.GenerationState
import com.acemusic.studio.data.HipHopPreset
import com.acemusic.studio.player.AudioDownloader
import com.acemusic.studio.ui.components.AnimatedStudioProgressBar
import com.acemusic.studio.ui.components.HipHopBeatStudioDeck
import com.acemusic.studio.ui.components.LiveQuotaTrackerCard
import com.acemusic.studio.ui.components.StatusPillBadge
import com.acemusic.studio.ui.components.StudioButtonCompactShape
import com.acemusic.studio.ui.components.StudioButtonContentPadding
import com.acemusic.studio.ui.components.StudioButtonShape
import com.acemusic.studio.ui.components.StudioCtaShape
import com.acemusic.studio.ui.components.StudioInputShape
import com.acemusic.studio.ui.components.StudioPanel
import com.acemusic.studio.ui.components.StudioPressable
import com.acemusic.studio.ui.components.StudioSectionHeader
import com.acemusic.studio.ui.components.StudioSegmentedControl
import com.acemusic.studio.ui.components.StudioTextAreaShape
import com.acemusic.studio.ui.components.StudioTextButtonContentPadding
import com.acemusic.studio.ui.components.studioButtonElevation
import com.acemusic.studio.ui.components.studioCircularIconButtonSurface
import com.acemusic.studio.ui.components.studioFilledButtonBorder
import com.acemusic.studio.ui.components.studioIconButtonColors
import com.acemusic.studio.ui.components.studioInputFocusRing
import com.acemusic.studio.ui.components.studioInteractiveBorder
import com.acemusic.studio.ui.components.studioOutlinedButtonColors
import com.acemusic.studio.ui.components.studioPrimaryButtonColors
import com.acemusic.studio.ui.components.studioSuccessButtonColors
import com.acemusic.studio.ui.components.studioTextButtonColors
import com.acemusic.studio.ui.components.studioTextFieldColors
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentCoralDeep
import com.acemusic.studio.ui.theme.AccentCoralSoft
import com.acemusic.studio.ui.theme.AccentCyan
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceHighest
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import com.acemusic.studio.ui.theme.TextTertiary
import kotlinx.coroutines.delay

@Composable
fun CreateScreen(
    ui: MainUiState,
    activeDownload: DownloadTaskState?,
    onUpdateDraft: ((StudioDraft) -> StudioDraft) -> Unit,
    onRandomizeSeed: () -> Unit,
    onResetAdvanced: () -> Unit,
    onDice: () -> Unit,
    onSavePrompt: (name: String, caption: String, lyrics: String, language: String, style: String) -> Unit,
    onExportJson: () -> String,
    onImportJson: (String) -> Boolean,
    onPreviewPlan: () -> Unit,
    onClearPlan: () -> Unit,
    onClearCover: () -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onToggleAutoPlay: (Boolean) -> Unit,
    onGenerate: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onPlayGenerated: (id: String, title: String) -> Unit,
    onDownloadGenerated: (id: String, title: String) -> Unit,
    onShareGenerated: (id: String, title: String) -> Unit,
    onOpenConnect: () -> Unit,
    onSwitchSpaceMode: (String) -> Unit,
    onRefreshQuota: () -> Unit,
    onToggleBeatBlock: (BeatBuildingBlock) -> Unit,
    onApplyHipHopPreset: (HipHopPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val draft = ui.draft
    var showAdvanced by remember { mutableStateOf(false) }
    var showSavePromptDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    val estRequiredQuota = remember(draft.durationSeconds, draft.steps, draft.sampler, draft.mode) {
        estimateZeroGpuRequiredQuota(
            durationSeconds = draft.durationSeconds ?: 60,
            steps = (draft.steps.toIntOrNull() ?: 15).coerceIn(1, 64),
            sampler = draft.sampler,
            abc = draft.mode == "score_audio" || draft.mode == "score_only"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Original 3D Hero Studio Banner Header
        StudioPanel(
            contentPadding = 0.dp,
            verticalSpacing = 0.dp,
            shadowElevation = 14.dp,
            glowColor = AccentCoral.copy(alpha = 0.42f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.studio_hero_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    Color(0xF208080D),
                                    Color(0xC908080D),
                                    Color(0x3808080D)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Brush.linearGradient(listOf(AccentCoral, AccentCoralDeep)))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.GraphicEq, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = "ACE Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        HealthPill(
                            status = ui.health.status,
                            latencyMs = ui.health.latencyMs,
                            onClick = onOpenConnect
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Craft your next record",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (ui.spaceMode == "int4") "V1 FLASH · INT4 QUOTA EFFICIENCY MODE" else "V1 FLASH · BF16 MASTER AUDIO ENGINE",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentAmber
                        )
                    }
                }
            }
        }

        // Real-Time Quota Tracker (with live ticking countdown & cost preview)
        val qRem = ui.serverInfo?.quotaRemainingSec
        val qLimit = ui.serverInfo?.quotaDailyLimitSec
        if (qRem != null && qLimit != null && qLimit > 0) {
            LiveQuotaTrackerCard(
                remainingSec = qRem,
                dailyLimitSec = qLimit,
                resetAtEpochSec = ui.serverInfo.quotaResetAt,
                estimatedCostSec = estRequiredQuota,
                spaceMode = ui.spaceMode,
                switching = ui.spaceModeSwitching,
                showModeToggle = true,
                onRefresh = onRefreshQuota,
                onSwitchMode = onSwitchSpaceMode,
                onOpenSettings = onOpenConnect
            )
        }

        // Live Generation Studio Card
        if (ui.generation.sessionId != null) {
            GenerationStudioCard(
                gen = ui.generation,
                activeDownload = activeDownload,
                supportsPause = ui.identity?.version?.contains("control-plane") != true,
                onPause = onPause,
                onResume = onResume,
                onStop = onStop,
                onListen = {
                    val id = ui.generation.sessionId
                    onPlayGenerated(id, ui.generation.title.ifBlank { "Generated Track" })
                },
                onDownload = {
                    val id = ui.generation.sessionId
                    onDownloadGenerated(id, ui.generation.title.ifBlank { "Generated Track" })
                },
                onShare = {
                    val id = ui.generation.sessionId
                    onShareGenerated(id, ui.generation.title.ifBlank { "Generated Track" })
                }
            )
        }

        // Quick Tools Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioToolChip(Icons.Filled.Casino, "Surprise Me", AccentAmber, onClick = onDice)
            StudioToolChip(
                Icons.Filled.BookmarkAdd, "Save Prompt", AccentCoral,
                enabled = draft.caption.isNotBlank(),
                onClick = { showSavePromptDialog = true }
            )
            StudioToolChip(Icons.Filled.FileUpload, "Import JSON", TextSecondary, onClick = { showImportDialog = true })
            StudioToolChip(
                Icons.Filled.FileDownload, "Export JSON", TextSecondary,
                enabled = draft.caption.isNotBlank() && draft.coverScore == null,
                onClick = {
                    exportedJson = onExportJson()
                    showExportDialog = true
                }
            )
        }

        // Searchable Hip-Hop Beat Studio Deck (Building Blocks + Full Beat Recipes)
        HipHopBeatStudioDeck(
            currentCaption = draft.caption,
            currentBpm = draft.bpm,
            onToggleBlock = onToggleBeatBlock,
            onApplyPreset = onApplyHipHopPreset,
            onShuffleRecipe = { cap, bpm ->
                onUpdateDraft { it.copy(caption = cap, bpm = bpm.toString(), planCaption = "") }
            },
            onApplyBpm = { bpm -> onUpdateDraft { it.copy(bpm = bpm.toString()) } },
            initiallyExpanded = false
        )

        // Cover Mode Banner
        if (!draft.coverScore.isNullOrBlank()) {
            StudioPanel(
                containerColor = StudioSurfaceHigh,
                glowColor = AccentCoral.copy(alpha = 0.45f)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.MusicNote, null, tint = AccentCoral, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Covering: ${draft.coverSourceTitle ?: "ABC Score"}",
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val clearCoverInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onClearCover,
                        interactionSource = clearCoverInteraction,
                        colors = studioIconButtonColors(contentColor = TextSecondary),
                        modifier = Modifier
                            .size(30.dp)
                            .studioCircularIconButtonSurface(
                                interactionSource = clearCoverInteraction,
                                containerColor = StudioSurfaceLow.copy(alpha = 0.75f),
                                shadowElevation = 0.dp
                            )
                    ) {
                        Icon(Icons.Filled.Close, "Clear cover", modifier = Modifier.size(16.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SmallStepper(
                        label = "Octaves",
                        value = draft.coverOctaves,
                        onDec = { onUpdateDraft { it.copy(coverOctaves = (it.coverOctaves - 1).coerceIn(-2, 2)) } },
                        onInc = { onUpdateDraft { it.copy(coverOctaves = (it.coverOctaves + 1).coerceIn(-2, 2)) } },
                        modifier = Modifier.weight(1f)
                    )
                    SmallStepper(
                        label = "Semitones",
                        value = draft.coverSemitones,
                        onDec = { onUpdateDraft { it.copy(coverSemitones = (it.coverSemitones - 1).coerceIn(-12, 12)) } },
                        onInc = { onUpdateDraft { it.copy(coverSemitones = (it.coverSemitones + 1).coerceIn(-12, 12)) } },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Style & Prompt Panel
        StudioPanel {
            val combinedLen = draft.caption.trim().length + draft.lyrics.trim().length
            val countColor = when {
                combinedLen > 4096 -> AccentRose
                combinedLen > 3400 -> AccentAmber
                else -> TextSecondary
            }
            StudioSectionHeader(
                title = "Style & Prompt",
                subtitle = "Describe genre, instruments, mood, FX, and tempo",
                icon = Icons.Filled.AutoAwesome,
                iconTint = AccentCoral,
                trailing = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (draft.caption.isNotBlank()) {
                            TextButton(
                                onClick = { onUpdateDraft { it.copy(caption = "") } },
                                shape = StudioButtonCompactShape,
                                colors = studioTextButtonColors(TextSecondary),
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text("Clear", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        StatusPillBadge(label = "$combinedLen/4096", color = countColor)
                    }
                }
            )
            val captionFieldInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = draft.caption,
                onValueChange = { v -> onUpdateDraft { it.copy(caption = v) } },
                interactionSource = captionFieldInteraction,
                placeholder = { Text("Tap blocks above or describe your track...") },
                minLines = 3,
                maxLines = 6,
                shape = StudioTextAreaShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = captionFieldInteraction,
                        cornerRadius = 16.dp,
                        hasLabel = false
                    ),
                colors = studioTextFieldColors(
                    container = StudioSurfaceLow,
                    isFilled = draft.caption.isNotBlank(),
                    interactionSource = captionFieldInteraction
                )
            )
        }

        // Lyrics Panel
        StudioPanel {
            StudioSectionHeader(
                title = "Lyrics (optional)",
                subtitle = "Leave blank for pure instrumentals & beats",
                icon = Icons.Filled.Lyrics,
                iconTint = AccentAmber,
                trailing = {
                    if (draft.lyrics.isNotBlank()) {
                        TextButton(
                            onClick = { onUpdateDraft { it.copy(lyrics = "") } },
                            shape = StudioButtonCompactShape,
                            colors = studioTextButtonColors(TextSecondary),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Clear", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("[Intro]", "[Verse]", "[Pre-Chorus]", "[Chorus]", "[Bridge]", "[Outro]", "[Instrumental]").forEach { tag ->
                    AssistChip(
                        onClick = {
                            onUpdateDraft { prev ->
                                val cur = prev.lyrics
                                val sep = when {
                                    cur.isEmpty() -> ""
                                    cur.endsWith("\n\n") -> ""
                                    cur.endsWith("\n") -> "\n"
                                    else -> "\n\n"
                                }
                                prev.copy(lyrics = "$cur$sep$tag\n")
                            }
                        },
                        colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurfaceHigh),
                        border = BorderStroke(0.75.dp, StudioBorder),
                        label = { Text(tag, color = AccentAmber, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            val lyricsFieldInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = draft.lyrics,
                onValueChange = { v -> onUpdateDraft { it.copy(lyrics = v) } },
                interactionSource = lyricsFieldInteraction,
                placeholder = { Text("Write verses or leave blank for instrumental...") },
                minLines = 3,
                maxLines = 8,
                shape = StudioTextAreaShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = lyricsFieldInteraction,
                        accent = AccentAmber,
                        cornerRadius = 16.dp,
                        hasLabel = false
                    ),
                colors = studioTextFieldColors(
                    focusedBorder = AccentAmber,
                    container = StudioSurfaceLow,
                    isFilled = draft.lyrics.isNotBlank(),
                    interactionSource = lyricsFieldInteraction
                )
            )
        }

        // Output Mode & Plan Preview Panel
        StudioPanel(modifier = Modifier.animateContentSize(tween(240))) {
            StudioSectionHeader(
                title = "Output Mode",
                subtitle = "Audio render, ABC score, or blueprint preview",
                icon = Icons.Filled.MusicNote,
                iconTint = AccentCoral
            )
            StudioSegmentedControl(
                options = listOf(
                    "audio" to "Audio",
                    "score_audio" to "Score + Audio",
                    "score_only" to "Score Only"
                ),
                selectedKey = draft.mode,
                onSelect = { key -> onUpdateDraft { it.copy(mode = key) } },
                accentColor = AccentCoral
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val previewEnabled = !ui.planLoading && draft.caption.isNotBlank() && ui.health.isUsable
                val previewInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onPreviewPlan,
                    enabled = previewEnabled,
                    interactionSource = previewInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(
                        contentColor = TextPrimary,
                        containerColor = StudioSurfaceHigh.copy(alpha = 0.60f)
                    ),
                    border = studioInteractiveBorder(
                        enabled = previewEnabled,
                        accent = AccentCoral,
                        interactionSource = previewInteraction,
                        defaultAlpha = 0.42f
                    ),
                    contentPadding = StudioButtonContentPadding
                ) {
                    if (ui.planLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Preview Plan", fontWeight = FontWeight.SemiBold)
                }
                if (ui.planPreview != null || draft.planCaption.isNotBlank()) {
                    TextButton(
                        onClick = {
                            onClearPlan()
                            onUpdateDraft { it.copy(planCaption = "", planCaptionPrompt = false) }
                        },
                        shape = StudioButtonCompactShape,
                        colors = studioTextButtonColors(TextSecondary),
                        contentPadding = StudioTextButtonContentPadding
                    ) {
                        Text("Clear Plan", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (ui.planPreview != null || draft.planCaption.isNotBlank()) {
                val planFieldInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = draft.planCaption,
                    onValueChange = { v -> onUpdateDraft { it.copy(planCaption = v) } },
                    interactionSource = planFieldInteraction,
                    label = { Text("Editable Plan Description") },
                    minLines = 2,
                    maxLines = 4,
                    shape = StudioTextAreaShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = planFieldInteraction,
                            accent = AccentAmber,
                            cornerRadius = 16.dp,
                            hasLabel = true
                        ),
                    colors = studioTextFieldColors(
                        focusedBorder = AccentAmber,
                        isFilled = draft.planCaption.isNotBlank(),
                        interactionSource = planFieldInteraction
                    )
                )
                MiniToggle(
                    "Apply plan caption in prompt",
                    "Guides both score and final audio generation",
                    draft.planCaptionPrompt
                ) { v -> onUpdateDraft { it.copy(planCaptionPrompt = v) } }
            }
        }

        // Duration, Quality Recipe & Behavior Panel
        StudioPanel {
            StudioSectionHeader(
                title = "Duration & Recipe",
                subtitle = "Tune length, solver quality, and batch count",
                icon = Icons.Filled.Timer,
                iconTint = AccentAmber,
                trailing = {
                    StatusPillBadge(
                        label = draft.durationSeconds?.let { formatDurationLabel(it) } ?: "AUTO",
                        color = AccentAmber
                    )
                }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf<Pair<Int?, String>>(
                    null to "Auto",
                    15 to "15s",
                    30 to "30s",
                    60 to "60s",
                    120 to "2m",
                    240 to "4m",
                    360 to "6m"
                ).forEach { (sec, label) ->
                    FilterChip(
                        selected = draft.durationSeconds == sec,
                        onClick = { onUpdateDraft { it.copy(durationSeconds = sec) } },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCoral.copy(alpha = 0.2f),
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }

            Slider(
                value = (draft.durationSeconds ?: 60).toFloat().coerceIn(15f, 360f),
                onValueChange = { v ->
                    val snapped = ((v / 5f).toInt() * 5).coerceIn(15, 360)
                    onUpdateDraft { it.copy(durationSeconds = snapped) }
                },
                valueRange = 15f..360f,
                modifier = Modifier.height(32.dp),
                colors = SliderDefaults.colors(
                    thumbColor = TextPrimary,
                    activeTrackColor = AccentCoral,
                    inactiveTrackColor = StudioSurfaceHighest
                )
            )

            // One-tap quality recipes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = draft.sampler == "ab3" && draft.steps == "15",
                    onClick = { onUpdateDraft { it.copy(sampler = "ab3", steps = "15") } },
                    label = { Text("Balanced (AB3 · 15)") }
                )
                FilterChip(
                    selected = draft.sampler == "midpoint" && draft.steps == "16",
                    onClick = { onUpdateDraft { it.copy(sampler = "midpoint", steps = "16") } },
                    label = { Text("Master (Midpoint · 16)") }
                )
                FilterChip(
                    selected = draft.sampler == "euler16" && draft.steps == "16",
                    onClick = { onUpdateDraft { it.copy(sampler = "euler16", steps = "16") } },
                    label = { Text("Quick (Euler · 16)") }
                )
            }

            val quotaLeft = ui.serverInfo?.quotaRemainingSec
            val overQuota = quotaLeft != null && estRequiredQuota > quotaLeft
            val estColor = if (overQuota) AccentAmber else AccentEmerald
            Surface(
                color = estColor.copy(alpha = 0.12f),
                border = BorderStroke(0.75.dp, estColor.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(11.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (overQuota) {
                        "Est. GPU check: ~${estRequiredQuota}s (${quotaLeft}s left today) · Auto-queues until reset"
                    } else {
                        "Est. GPU check: ~${estRequiredQuota}s" + (quotaLeft?.let { " · fits in ${it}s left today" } ?: "")
                    },
                    color = estColor,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Batch variations", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    Text("Generate multiple seeds sequentially", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioSurfaceLow)
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                ) {
                    IconButton(
                        onClick = { onUpdateDraft { it.copy(batch = (it.batch - 1).coerceIn(1, 4)) } },
                        colors = studioIconButtonColors(
                            contentColor = if (draft.batch > 1) TextPrimary else TextTertiary.copy(alpha = 0.45f),
                            containerColor = StudioSurfaceHigh.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                    ) {
                        Icon(Icons.Filled.Remove, "Decrease batch", modifier = Modifier.size(16.dp))
                    }
                    Text("${draft.batch}", color = AccentAmber, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp))
                    IconButton(
                        onClick = { onUpdateDraft { it.copy(batch = (it.batch + 1).coerceIn(1, 4)) } },
                        colors = studioIconButtonColors(
                            contentColor = if (draft.batch < 4) TextPrimary else TextTertiary.copy(alpha = 0.45f),
                            containerColor = StudioSurfaceHigh.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(9.dp))
                    ) {
                        Icon(Icons.Filled.Add, "Increase batch", modifier = Modifier.size(16.dp))
                    }
                }
            }

            MiniToggle(
                "Stream while generating",
                if (draft.mode == "score_only") "Disabled in Score Only mode" else "Off = whole-song (fastest on ZeroGPU)",
                draft.streaming && draft.mode != "score_only"
            ) { v ->
                if (draft.mode != "score_only") onUpdateDraft { it.copy(streaming = v) }
            }
            MiniToggle("Auto-download when complete", "Saves to Music/ACE Music Studio", ui.autoDownloadOnComplete, onToggleAutoDownload)
            MiniToggle("Auto-play when ready", "Starts playback immediately", ui.autoPlayOnComplete, onToggleAutoPlay)
        }

        // Expandable Advanced Studio Controls
        StudioPanel(modifier = Modifier.animateContentSize(tween(240))) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showAdvanced = !showAdvanced },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .background(AccentCoral.copy(alpha = 0.14f))
                            .border(0.75.dp, AccentCoral.copy(alpha = 0.28f), RoundedCornerShape(9.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Tune, null, tint = AccentCoral, modifier = Modifier.size(16.dp))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Advanced Engineering", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text("Seed, BPM, key, DiT solver & LM sampling", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                }
                Icon(
                    if (showAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    tint = TextSecondary
                )
            }

            AnimatedVisibility(
                visible = showAdvanced,
                enter = expandVertically(tween(220)) + fadeIn(),
                exit = shrinkVertically(tween(180)) + fadeOut()
            ) {
                Column(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val seedFieldInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.seed,
                            onValueChange = { v -> onUpdateDraft { it.copy(seed = v.filter { c -> c.isDigit() }) } },
                            interactionSource = seedFieldInteraction,
                            label = { Text("Seed (blank = random)") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = seedFieldInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.seed.isNotBlank(),
                                interactionSource = seedFieldInteraction
                            )
                        )
                        val seedBtnInteraction = remember { MutableInteractionSource() }
                        IconButton(
                            onClick = onRandomizeSeed,
                            interactionSource = seedBtnInteraction,
                            colors = studioIconButtonColors(contentColor = AccentAmber),
                            modifier = Modifier
                                .size(44.dp)
                                .studioCircularIconButtonSurface(
                                    interactionSource = seedBtnInteraction,
                                    accent = AccentAmber,
                                    containerColor = StudioSurfaceHigh,
                                    shadowElevation = 3.dp
                                )
                        ) {
                            Icon(Icons.Filled.Casino, "Random seed", modifier = Modifier.size(20.dp))
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val bpmInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.bpm,
                            onValueChange = { v -> onUpdateDraft { it.copy(bpm = v.filter { c -> c.isDigit() }) } },
                            interactionSource = bpmInteraction,
                            label = { Text("BPM") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = bpmInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.bpm.isNotBlank(),
                                interactionSource = bpmInteraction
                            )
                        )
                        val maxDurInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.maxDurationSeconds,
                            onValueChange = { v -> onUpdateDraft { it.copy(maxDurationSeconds = v.filter { c -> c.isDigit() }) } },
                            interactionSource = maxDurInteraction,
                            label = { Text("Max sec") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = maxDurInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.maxDurationSeconds.isNotBlank(),
                                interactionSource = maxDurInteraction
                            )
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val keyInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.keyscale,
                            onValueChange = { v -> onUpdateDraft { it.copy(keyscale = v) } },
                            interactionSource = keyInteraction,
                            label = { Text("Key (e.g. A minor)") },
                            singleLine = true,
                            shape = StudioInputShape,
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = keyInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.keyscale.isNotBlank(),
                                interactionSource = keyInteraction
                            )
                        )
                        val meterInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.timesignature,
                            onValueChange = { v -> onUpdateDraft { it.copy(timesignature = v) } },
                            interactionSource = meterInteraction,
                            label = { Text("Meter (e.g. 4/4)") },
                            singleLine = true,
                            shape = StudioInputShape,
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = meterInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.timesignature.isNotBlank(),
                                interactionSource = meterInteraction
                            )
                        )
                    }

                    val langInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = draft.language,
                        onValueChange = { v -> onUpdateDraft { it.copy(language = v) } },
                        interactionSource = langInteraction,
                        label = { Text("Vocal Language Code (en, ar, fr, ja, ko...)") },
                        singleLine = true,
                        shape = StudioInputShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = langInteraction,
                                cornerRadius = 14.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            isFilled = draft.language.isNotBlank(),
                            interactionSource = langInteraction
                        )
                    )

                    Text("DiT Solver", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "ab3" to "AB3 (Best)",
                            "euler16" to "Euler 16",
                            "midpoint" to "Midpoint (HQ)",
                            "euler50" to "Euler 50 (Slow)"
                        ).forEach { (k, label) ->
                            FilterChip(
                                selected = draft.sampler == k,
                                onClick = { onUpdateDraft { it.copy(sampler = k) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val stepsInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.steps,
                            onValueChange = { v -> onUpdateDraft { it.copy(steps = v.filter { c -> c.isDigit() }) } },
                            interactionSource = stepsInteraction,
                            label = { Text("Steps (1–64)") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = stepsInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.steps.isNotBlank(),
                                interactionSource = stepsInteraction
                            )
                        )
                        val cfgInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.cfgScale,
                            onValueChange = { v -> onUpdateDraft { it.copy(cfgScale = v.filter { c -> c.isDigit() || c == '.' }) } },
                            interactionSource = cfgInteraction,
                            label = { Text("CFG Scale") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = cfgInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.cfgScale.isNotBlank(),
                                interactionSource = cfgInteraction
                            )
                        )
                    }

                    Text("Redo Passes (valid: 12, 16, 32)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("" to "Auto", "12" to "12", "16" to "16", "32" to "32").forEach { (valStr, label) ->
                            FilterChip(
                                selected = draft.redo == valStr,
                                onClick = { onUpdateDraft { it.copy(redo = valStr) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text("LM Music Sampling (optional)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val tempInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.musicTemp,
                            onValueChange = { v -> onUpdateDraft { it.copy(musicTemp = v) } },
                            interactionSource = tempInteraction,
                            label = { Text("Temp") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = tempInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.musicTemp.isNotBlank(),
                                interactionSource = tempInteraction
                            )
                        )
                        val topKInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.musicTopK,
                            onValueChange = { v -> onUpdateDraft { it.copy(musicTopK = v.filter { c -> c.isDigit() }) } },
                            interactionSource = topKInteraction,
                            label = { Text("Top-K") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = topKInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.musicTopK.isNotBlank(),
                                interactionSource = topKInteraction
                            )
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val topPInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.musicTopP,
                            onValueChange = { v -> onUpdateDraft { it.copy(musicTopP = v) } },
                            interactionSource = topPInteraction,
                            label = { Text("Top-P") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = topPInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.musicTopP.isNotBlank(),
                                interactionSource = topPInteraction
                            )
                        )
                        val penaltyInteraction = remember { MutableInteractionSource() }
                        OutlinedTextField(
                            value = draft.musicPenalty,
                            onValueChange = { v -> onUpdateDraft { it.copy(musicPenalty = v) } },
                            interactionSource = penaltyInteraction,
                            label = { Text("Penalty") },
                            singleLine = true,
                            shape = StudioInputShape,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .studioInputFocusRing(
                                    interactionSource = penaltyInteraction,
                                    cornerRadius = 14.dp,
                                    hasLabel = true
                                ),
                            colors = studioTextFieldColors(
                                isFilled = draft.musicPenalty.isNotBlank(),
                                interactionSource = penaltyInteraction
                            )
                        )
                    }

                    TextButton(
                        onClick = onResetAdvanced,
                        shape = StudioButtonCompactShape,
                        colors = studioTextButtonColors(AccentAmber),
                        contentPadding = StudioTextButtonContentPadding
                    ) {
                        Icon(Icons.Filled.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Reset to Recommended Defaults", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Elevated Primary Generate CTA
        val canGenerate = draft.caption.isNotBlank() && ui.health.isUsable && !ui.generation.isActive
        val ctaEnabled = (draft.caption.isNotBlank() && !ui.generation.isActive) || !ui.health.isUsable
        val ctaLabel = when {
            ui.generation.isActive -> "Generating Track..."
            ui.health.status == "offline" -> "Server Offline — Tap to Connect"
            ui.health.status == "failed" -> "Server Warmup Failed — Check Logs"
            ui.health.status == "warming" -> "Server Warming Up..."
            ui.health.status == "cold" -> "Server Cold — Wake Models"
            draft.mode == "score_only" -> "Generate ABC Score"
            draft.batch > 1 -> "Generate ${draft.batch} Variations"
            else -> "Generate Music"
        }

        StudioPressable(
            onClick = { if (!ui.health.isUsable) onOpenConnect() else onGenerate() },
            enabled = ctaEnabled
        ) { ctaInteraction ->
            val ctaPressed by ctaInteraction.collectIsPressedAsState()
            val ctaHovered by ctaInteraction.collectIsHoveredAsState()
            val ctaFocused by ctaInteraction.collectIsFocusedAsState()
            val ctaElev by animateDpAsState(
                targetValue = when {
                    !ctaEnabled -> 0.dp
                    ctaPressed -> 4.dp
                    canGenerate && (ctaHovered || ctaFocused) -> 20.dp
                    canGenerate -> 14.dp
                    ctaHovered || ctaFocused -> 8.dp
                    else -> 4.dp
                },
                animationSpec = tween(140, easing = FastOutSlowInEasing),
                label = "ctaElev"
            )
            val ctaBorderColor by animateColorAsState(
                targetValue = when {
                    !ctaEnabled -> StudioBorder.copy(alpha = 0.45f)
                    ctaFocused -> Color.White.copy(alpha = 0.72f)
                    canGenerate && ctaPressed -> Color.White.copy(alpha = 0.16f)
                    canGenerate && ctaHovered -> Color.White.copy(alpha = 0.48f)
                    canGenerate -> Color.White.copy(alpha = 0.28f)
                    ctaPressed || ctaHovered -> AccentCoral.copy(alpha = 0.72f)
                    else -> AccentCoral.copy(alpha = 0.40f)
                },
                animationSpec = tween(140, easing = FastOutSlowInEasing),
                label = "ctaBorder"
            )
            val ctaBrush = when {
                !ctaEnabled -> Brush.horizontalGradient(listOf(StudioSurfaceHigh.copy(alpha = 0.55f), StudioSurfaceLow.copy(alpha = 0.55f)))
                canGenerate && ctaPressed -> Brush.horizontalGradient(listOf(AccentCoralDeep, AccentCoralDeep))
                canGenerate && ctaHovered -> Brush.horizontalGradient(listOf(AccentCoralSoft, AccentCoral, AccentAmber))
                canGenerate -> Brush.horizontalGradient(listOf(AccentCoral, AccentCoralDeep, AccentAmber.copy(alpha = 0.90f)))
                ctaPressed -> Brush.horizontalGradient(listOf(StudioSurfaceHighest, StudioSurfaceHigh))
                ctaHovered -> Brush.horizontalGradient(listOf(StudioSurfaceHighest, StudioSurfaceHigh))
                else -> Brush.horizontalGradient(listOf(StudioSurfaceHigh, StudioSurface))
            }
            val ctaContentColor = when {
                !ctaEnabled -> TextTertiary
                canGenerate -> Color.White
                else -> TextPrimary
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .shadow(
                        elevation = ctaElev,
                        shape = StudioCtaShape,
                        ambientColor = Color.Black,
                        spotColor = if (canGenerate) AccentCoral.copy(alpha = 0.68f) else AccentCoral.copy(alpha = 0.22f)
                    )
                    .clip(StudioCtaShape)
                    .background(ctaBrush)
                    .border(
                        width = if (ctaEnabled && ctaFocused) 1.5.dp else 1.dp,
                        color = ctaBorderColor,
                        shape = StudioCtaShape
                    )
                    .clickable(
                        interactionSource = ctaInteraction,
                        indication = ripple(color = if (canGenerate) Color.White.copy(alpha = 0.28f) else AccentCoral.copy(alpha = 0.22f)),
                        enabled = ctaEnabled
                    ) {
                        if (!ui.health.isUsable) onOpenConnect() else onGenerate()
                    },
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    if (ui.generation.isActive) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentCoral)
                    } else {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            null,
                            tint = when {
                                !ctaEnabled -> TextTertiary
                                canGenerate -> Color.White
                                else -> AccentCoral
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ctaContentColor
                    )
                }
            }
        }
    }

    if (showSavePromptDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePromptDialog = false },
            containerColor = StudioSurface,
            title = { Text("Bookmark Prompt", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                val promptNameInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    interactionSource = promptNameInteraction,
                    label = { Text("Prompt name") },
                    singleLine = true,
                    shape = StudioInputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = promptNameInteraction,
                            cornerRadius = 14.dp,
                            hasLabel = true
                        ),
                    colors = studioTextFieldColors(
                        isFilled = name.isNotBlank(),
                        interactionSource = promptNameInteraction
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePrompt(name, draft.caption, draft.lyrics, draft.language, "")
                        showSavePromptDialog = false
                    },
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation()
                ) { Text("Save", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSavePromptDialog = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = StudioSurface,
            title = { Text("Import Inputs JSON", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                val jsonFieldInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    interactionSource = jsonFieldInteraction,
                    label = { Text("Paste acemusic-generation-inputs JSON") },
                    minLines = 5,
                    maxLines = 10,
                    shape = StudioTextAreaShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = jsonFieldInteraction,
                            cornerRadius = 16.dp,
                            hasLabel = true
                        ),
                    colors = studioTextFieldColors(
                        isFilled = jsonInput.isNotBlank(),
                        interactionSource = jsonFieldInteraction
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = { if (onImportJson(jsonInput)) showImportDialog = false },
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation()
                ) { Text("Import", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showImportDialog = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = StudioSurface,
            title = { Text("Exported Inputs JSON", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBg, RoundedCornerShape(10.dp))
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = exportedJson.take(1500),
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(exportedJson))
                        showExportDialog = false
                    },
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation()
                ) {
                    Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showExportDialog = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Close") }
            }
        )
    }
}

@Composable
private fun StudioToolChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        enabled = enabled,
        leadingIcon = { Icon(icon, null, Modifier.size(15.dp), tint = if (enabled) tint else tint.copy(alpha = 0.4f)) },
        label = { Text(label, color = if (enabled) TextPrimary else TextSecondary) },
        colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurface),
        border = BorderStroke(0.85.dp, StudioBorder)
    )
}

@Composable
private fun HealthPill(status: String, latencyMs: Long?, onClick: () -> Unit) {
    val color = when (status) {
        "ready" -> AccentEmerald
        "busy", "warming", "connecting" -> AccentAmber
        "failed", "offline", "cold" -> AccentRose
        else -> TextSecondary
    }
    val text = when (status) {
        "ready" -> if (latencyMs != null) "Ready · ${latencyMs}ms" else "Ready"
        "busy" -> "Busy"
        "warming" -> "Warming"
        "cold" -> "Cold"
        "failed" -> "Failed"
        "connecting" -> "Connecting"
        else -> "Offline"
    }
    StatusPillBadge(
        label = text,
        color = color,
        showDot = true,
        pulseDot = status in setOf("busy", "warming", "connecting"),
        modifier = Modifier.clickable(onClick = onClick)
    )
}

@Composable
private fun GenerationStudioCard(
    gen: GenerationState,
    activeDownload: DownloadTaskState?,
    supportsPause: Boolean = false,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onListen: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit
) {
    var localElapsed by remember(gen.sessionId) { mutableLongStateOf(gen.elapsedSeconds.toLong().coerceAtLeast(0L)) }
    LaunchedEffect(gen.sessionId, gen.isActive, gen.elapsedSeconds) {
        val serverSec = gen.elapsedSeconds.toLong().coerceAtLeast(0L)
        if (serverSec > localElapsed) localElapsed = serverSec
        if (gen.isActive) {
            while (true) {
                delay(1000L)
                localElapsed += 1L
            }
        }
    }

    val stageColor = when (gen.status) {
        "complete" -> AccentEmerald
        "failed" -> AccentRose
        "paused", "pausing", "stopped" -> AccentAmber
        else -> AccentCoral
    }

    StudioPanel(
        containerColor = StudioSurfaceHigh,
        glowColor = stageColor.copy(alpha = 0.5f),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = gen.title.ifBlank { "Live Generation" },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            StatusPillBadge(
                label = gen.status.uppercase(),
                color = stageColor,
                showDot = true,
                pulseDot = gen.isActive
            )
        }

        if (gen.isReconnecting) {
            Surface(
                color = AccentAmber.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, AccentAmber.copy(alpha = 0.35f)),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.CloudOff, null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                    Text(
                        "Tunnel hiccup — reconnecting (attempt ${gen.reconnectAttempt})...",
                        color = AccentAmber,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // Stage pipeline chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "initializing" to "Init",
                "plan" to "Plan",
                "abc" to "Score",
                "music" to "Music",
                "dit" to "DiT",
                "decoder" to "Decode",
                "encode_audio" to "Encode",
                "upload" to "Upload"
            ).forEach { (k, label) ->
                val active = gen.stage.equals(k, ignoreCase = true) ||
                    (k == "initializing" && gen.stage.equals("loading_models", ignoreCase = true))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (active) AccentCoral else StudioSurfaceLow,
                    border = BorderStroke(0.75.dp, if (active) AccentCoral else StudioBorder)
                ) {
                    Text(
                        text = label,
                        color = if (active) Color.White else TextSecondary,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (gen.isActive) {
            AnimatedStudioProgressBar(
                progress = gen.progressFraction,
                color = AccentCoral,
                secondaryColor = AccentAmber,
                height = 7.dp,
                shimmer = true
            )
        }

        val stageHint = when (gen.stage.lowercase()) {
            "initializing", "loading_models" -> "Starting ZeroGPU & loading studio models..."
            "quota_wait" -> "Waiting for daily ZeroGPU reset — runs automatically"
            "retry_wait" -> "Waiting to retry (ZeroGPU quota or transient error)..."
            "queued" -> "Queued — waiting for next available ZeroGPU slot..."
            "encode_audio" -> "Encoding mastered audio..."
            else -> null
        }
        if (gen.isActive && stageHint != null) {
            Text(stageHint, style = MaterialTheme.typography.labelSmall, color = AccentAmber)
        }

        Text(
            text = buildString {
                val shownElapsed = maxOf(localElapsed, gen.elapsedSeconds.toLong().coerceAtLeast(0L))
                append("Elapsed ${shownElapsed}s")
                if (gen.generatedAudioSeconds > 0.0) {
                    append(" · Audio ${String.format("%.1f", gen.generatedAudioSeconds)}s")
                }
                if (gen.progressTotal != null && gen.progressTotal > 0) {
                    append(" · ${gen.progressCurrent}/${gen.progressTotal}")
                }
                if (gen.tokens > 0) append(" · ${gen.tokens} tok")
                gen.resolvedSeed?.let { append(" · Seed $it") }
            },
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )

        if (gen.planBpm != null || !gen.planKey.isNullOrBlank()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                gen.planBpm?.let { SmallBadge("$it BPM") }
                gen.planKey?.takeIf { it.isNotBlank() }?.let { SmallBadge(it) }
                gen.planMeter?.takeIf { it.isNotBlank() }?.let { SmallBadge(it) }
                gen.planLanguage?.takeIf { it.isNotBlank() }?.let { SmallBadge(it.uppercase()) }
            }
        }

        if (activeDownload != null && activeDownload.songId == gen.sessionId) {
            val dlColor = when (activeDownload.status) {
                "saved" -> AccentEmerald
                "failed" -> AccentRose
                else -> AccentAmber
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = when (activeDownload.status) {
                        "saved" -> "Saved offline (${AudioDownloader.formatBytes(activeDownload.bytesRead)})"
                        "failed" -> "Download failed: ${activeDownload.error}"
                        else -> "Downloading ${activeDownload.format.uppercase()} · ${AudioDownloader.formatBytes(activeDownload.bytesRead)}" +
                            (activeDownload.totalBytes.takeIf { it > 0 }?.let { " / ${AudioDownloader.formatBytes(it)}" } ?: "")
                    },
                    color = dlColor,
                    style = MaterialTheme.typography.labelSmall
                )
                if (activeDownload.status == "downloading") {
                    AnimatedStudioProgressBar(
                        progress = activeDownload.progressFraction,
                        color = AccentAmber,
                        secondaryColor = AccentCoral,
                        height = 5.dp,
                        shimmer = true
                    )
                }
            }
        }

        if (gen.abcPreview.isNotBlank()) {
            Text(
                text = gen.abcPreview.takeLast(240),
                color = TextSecondary,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(StudioBg, RoundedCornerShape(10.dp))
                    .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp)
            )
        }

        gen.errorMessage?.let { err ->
            Text(err, color = AccentRose, style = MaterialTheme.typography.bodySmall)
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (gen.isActive) {
                if (supportsPause) {
                    val pauseInteraction = remember { MutableInteractionSource() }
                    OutlinedButton(
                        onClick = onPause,
                        interactionSource = pauseInteraction,
                        shape = StudioButtonShape,
                        colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                        border = studioInteractiveBorder(interactionSource = pauseInteraction)
                    ) {
                        Icon(Icons.Filled.Pause, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Pause", fontWeight = FontWeight.SemiBold)
                    }
                }
                val stopActiveInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onStop,
                    interactionSource = stopActiveInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(
                        contentColor = AccentRose,
                        containerColor = AccentRose.copy(alpha = 0.10f)
                    ),
                    border = studioInteractiveBorder(
                        accent = AccentRose,
                        interactionSource = stopActiveInteraction,
                        defaultAlpha = 0.52f
                    )
                ) {
                    Icon(Icons.Filled.Stop, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (supportsPause) "Stop" else "Cancel", fontWeight = FontWeight.SemiBold)
                }
            } else if (gen.status == "paused" && supportsPause) {
                val resumeInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onResume,
                    interactionSource = resumeInteraction,
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation(),
                    border = studioFilledButtonBorder(interactionSource = resumeInteraction)
                ) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Resume", fontWeight = FontWeight.Bold)
                }
                val stopPausedInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onStop,
                    interactionSource = stopPausedInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(
                        contentColor = AccentRose,
                        containerColor = AccentRose.copy(alpha = 0.10f)
                    ),
                    border = studioInteractiveBorder(
                        accent = AccentRose,
                        interactionSource = stopPausedInteraction,
                        defaultAlpha = 0.52f
                    )
                ) {
                    Text("Stop", fontWeight = FontWeight.SemiBold)
                }
            }

            if (!gen.isScoreOnly && (gen.status == "complete" || gen.generatedAudioSeconds > 0.5)) {
                val listenInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onListen,
                    interactionSource = listenInteraction,
                    shape = StudioButtonShape,
                    colors = studioSuccessButtonColors(),
                    elevation = studioButtonElevation(),
                    border = studioFilledButtonBorder(interactionSource = listenInteraction)
                ) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Listen", fontWeight = FontWeight.Bold)
                }
                val saveInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onDownload,
                    interactionSource = saveInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                    border = studioInteractiveBorder(interactionSource = saveInteraction)
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(if (gen.autoDownloadState == "saved") "Re-save" else "Save", fontWeight = FontWeight.SemiBold)
                }
                val shareInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onShare,
                    interactionSource = shareInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                    border = studioInteractiveBorder(interactionSource = shareInteraction)
                ) {
                    Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = StudioSurfaceLow,
        border = BorderStroke(0.75.dp, StudioBorder)
    ) {
        Text(
            text,
            color = AccentAmber,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun SmallStepper(
    label: String,
    value: Int,
    onDec: () -> Unit,
    onInc: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = StudioSurfaceLow,
        border = BorderStroke(0.75.dp, StudioBorder)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(
                onClick = onDec,
                colors = studioIconButtonColors(
                    contentColor = TextPrimary,
                    containerColor = StudioSurfaceHigh.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                Icon(Icons.Filled.Remove, null, modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(
                    if (value > 0) "+$value" else "$value",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentCoral,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = onInc,
                colors = studioIconButtonColors(
                    contentColor = TextPrimary,
                    containerColor = StudioSurfaceHigh.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
            ) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun MiniToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = AccentCoral,
                uncheckedTrackColor = StudioSurfaceHigh
            )
        )
    }
}

private fun formatDurationLabel(seconds: Int): String {
    return if (seconds >= 60) {
        val m = seconds / 60
        val s = seconds % 60
        if (s == 0) "${m}m" else "${m}m ${s}s"
    } else "${seconds}s"
}

private fun estimateZeroGpuRequiredQuota(
    durationSeconds: Int,
    steps: Int,
    sampler: String,
    abc: Boolean
): Int {
    val secs = durationSeconds.coerceIn(15, 360).toDouble()
    val stepFactor = maxOf(1.0, steps.toDouble() / 15.0)
    val samplerFactor = if (sampler == "midpoint" || sampler == "euler50") 1.6 else 1.0
    val abcBonus = if (abc) 12.0 else 0.0
    val estGpuSec = kotlin.math.min(240.0, kotlin.math.max(45.0, kotlin.math.ceil(35.0 + 0.25 * secs * stepFactor * samplerFactor + abcBonus)))
    return kotlin.math.ceil(estGpuSec * 1.5).toInt()
}
