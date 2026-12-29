package com.acemusic.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.StudioDraft
import com.acemusic.studio.data.DownloadTaskState
import com.acemusic.studio.data.GenerationState
import com.acemusic.studio.player.AudioDownloader
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCyan
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentIndigo
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.AccentViolet
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary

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
    modifier: Modifier = Modifier
) {
    val draft = ui.draft
    var showAdvanced by remember { mutableStateOf(false) }
    var showSavePromptDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(10.dp))

        // Header + Musical Studio Emblem + Accurate Health Pill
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
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(AccentViolet, AccentIndigo)
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "ACE Studio",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (ui.spaceMode == "int4") "V1 FLASH · INT4 QUOTA MODE" else "V1 FLASH · BF16 MASTER MODE",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
            HealthPill(
                status = ui.health.status,
                latencyMs = ui.health.latencyMs,
                onClick = onOpenConnect
            )
        }

        // Daily ZeroGPU Quota Meter (exact seconds left today)
        val qRem = ui.serverInfo?.quotaRemainingSec
        val qLimit = ui.serverInfo?.quotaDailyLimitSec
        if (qRem != null && qLimit != null && qLimit > 0) {
            val frac = (qRem.toFloat() / qLimit.toFloat()).coerceIn(0f, 1f)
            val qColor = when {
                frac <= 0.2f -> AccentRose
                frac <= 0.5f -> AccentAmber
                else -> AccentEmerald
            }
            val resetText = ui.serverInfo.quotaResetAt?.let { resetSec ->
                val diff = (resetSec - (System.currentTimeMillis() / 1000L)).coerceAtLeast(0L)
                if (diff > 0L) {
                    val h = diff / 3600L
                    val m = (diff % 3600L) / 60L
                    " · resets in ${h}h ${m}m"
                } else ""
            }.orEmpty()
            Surface(
                color = StudioSurface,
                shape = RoundedCornerShape(18.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth().clickable { onOpenConnect() }
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.MusicNote, null, tint = qColor, modifier = Modifier.size(16.dp))
                            Text(
                                text = "Today's ZeroGPU Time",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${qRem}s / ${qLimit}s left$resetText",
                                style = MaterialTheme.typography.labelSmall,
                                color = qColor,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = onRefreshQuota,
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh quota",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp)),
                        color = qColor,
                        trackColor = StudioBorder
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isInt4 = ui.spaceMode == "int4"
                        FilterChip(
                            selected = !isInt4,
                            enabled = !ui.spaceModeSwitching,
                            onClick = { onSwitchSpaceMode("bf16") },
                            label = { Text("BF16 · Max Quality", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = isInt4,
                            enabled = !ui.spaceModeSwitching,
                            onClick = { onSwitchSpaceMode("int4") },
                            label = { Text(if (ui.spaceModeSwitching) "Switching..." else "INT4 · More Songs/Day", maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick Tools Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = onDice,
                leadingIcon = { Icon(Icons.Filled.Casino, null, Modifier.size(16.dp), tint = AccentAmber) },
                label = { Text("Dice", color = TextPrimary) }
            )
            AssistChip(
                onClick = { showSavePromptDialog = true },
                enabled = draft.caption.isNotBlank(),
                leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(16.dp), tint = AccentViolet) },
                label = { Text("Bookmark", color = TextPrimary) }
            )
            AssistChip(
                onClick = { showImportDialog = true },
                leadingIcon = { Icon(Icons.Filled.FileUpload, null, Modifier.size(16.dp), tint = TextSecondary) },
                label = { Text("Import JSON", color = TextPrimary) }
            )
            AssistChip(
                onClick = {
                    exportedJson = onExportJson()
                    showExportDialog = true
                },
                enabled = draft.caption.isNotBlank() && draft.coverScore == null,
                leadingIcon = { Icon(Icons.Filled.FileDownload, null, Modifier.size(16.dp), tint = TextSecondary) },
                label = { Text("Export JSON", color = TextPrimary) }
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

        // Cover Mode Banner
        if (!draft.coverScore.isNullOrBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = AccentViolet.copy(alpha = 0.14f)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.MusicNote, null, tint = AccentViolet, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Covering: ${draft.coverSourceTitle ?: "ABC Score"}",
                                color = TextPrimary,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onClearCover, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Filled.Close, "Clear cover", tint = TextSecondary, modifier = Modifier.size(18.dp))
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
        }

        // Prompt Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val combinedLen = draft.caption.trim().length + draft.lyrics.trim().length
                val countColor = when {
                    combinedLen > 4096 -> AccentRose
                    combinedLen > 3400 -> AccentAmber
                    else -> TextSecondary
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Style & Prompt", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "$combinedLen / 4096",
                        style = MaterialTheme.typography.labelSmall,
                        color = countColor
                    )
                }
                OutlinedTextField(
                    value = draft.caption,
                    onValueChange = { v -> onUpdateDraft { it.copy(caption = v) } },
                    placeholder = { Text("Describe genre, instruments, vocal, mood, tempo...", color = TextSecondary) },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentViolet,
                        unfocusedBorderColor = StudioBorder,
                        focusedContainerColor = StudioSurfaceHigh,
                        unfocusedContainerColor = StudioSurfaceHigh,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        }

        // Lyrics Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lyrics (optional)", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    if (draft.lyrics.isNotBlank()) {
                        TextButton(onClick = { onUpdateDraft { it.copy(lyrics = "") } }) {
                            Text("Clear", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            label = { Text(tag, color = AccentAmber, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = draft.lyrics,
                    onValueChange = { v -> onUpdateDraft { it.copy(lyrics = v) } },
                    placeholder = { Text("Leave empty for instrumental music", color = TextSecondary) },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentViolet,
                        unfocusedBorderColor = StudioBorder,
                        focusedContainerColor = StudioSurfaceHigh,
                        unfocusedContainerColor = StudioSurfaceHigh,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    )
                )
            }
        }

        // Mode & Plan Preview Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Output Mode", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "audio" to "Audio",
                        "score_audio" to "Score + Audio",
                        "score_only" to "Score Only"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = draft.mode == key,
                            onClick = { onUpdateDraft { it.copy(mode = key) } },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = onPreviewPlan,
                        enabled = !ui.planLoading && draft.caption.isNotBlank() && ui.health.isUsable,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        if (ui.planLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Preview Plan", color = TextPrimary)
                    }
                    if (ui.planPreview != null || draft.planCaption.isNotBlank()) {
                        TextButton(onClick = {
                            onClearPlan()
                            onUpdateDraft { it.copy(planCaption = "", planCaptionPrompt = false) }
                        }) {
                            Text("Clear Plan", color = TextSecondary)
                        }
                    }
                }

                if (ui.planPreview != null || draft.planCaption.isNotBlank()) {
                    OutlinedTextField(
                        value = draft.planCaption,
                        onValueChange = { v -> onUpdateDraft { it.copy(planCaption = v) } },
                        label = { Text("Editable Plan Description") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentAmber,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Also use plan caption in score/music prompt", color = TextSecondary, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(
                            checked = draft.planCaptionPrompt,
                            onCheckedChange = { v -> onUpdateDraft { it.copy(planCaptionPrompt = v) } }
                        )
                    }
                }
            }
        }

        // Duration & Behavior Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Duration", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = draft.durationSeconds?.let { formatDurationLabel(it) } ?: "Auto",
                        color = AccentAmber,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                            label = { Text(label) }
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
                    colors = SliderDefaults.colors(
                        thumbColor = AccentViolet,
                        activeTrackColor = AccentViolet,
                        inactiveTrackColor = StudioBorder
                    )
                )

                // One-tap Quality Recipe presets optimized for ACE Music V1 Flash
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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

                val estRequiredQuota = remember(draft.durationSeconds, draft.steps, draft.sampler, draft.mode) {
                    estimateZeroGpuRequiredQuota(
                        durationSeconds = draft.durationSeconds ?: 60,
                        steps = (draft.steps.toIntOrNull() ?: 15).coerceIn(1, 64),
                        sampler = draft.sampler,
                        abc = draft.mode == "score_audio" || draft.mode == "score_only"
                    )
                }
                val quotaLeft = ui.serverInfo?.quotaRemainingSec
                val overQuota = quotaLeft != null && estRequiredQuota > quotaLeft
                val estColor = if (overQuota) AccentAmber else AccentCyan
                Surface(
                    color = estColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (overQuota) {
                            "Est. GPU check: ~${estRequiredQuota}s (${quotaLeft}s left today) · Will auto-queue until reset"
                        } else {
                            "Est. GPU check: ~${estRequiredQuota}s" + (quotaLeft?.let { " · fits in ${it}s left today" } ?: "")
                        },
                        color = estColor,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Batch variations", color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
                        Text("Generate multiple seeds in sequence", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onUpdateDraft { it.copy(batch = (it.batch - 1).coerceIn(1, 4)) } }) {
                            Icon(Icons.Filled.Remove, "Decrease batch", tint = TextPrimary)
                        }
                        Text("${draft.batch}", color = AccentAmber, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { onUpdateDraft { it.copy(batch = (it.batch + 1).coerceIn(1, 4)) } }) {
                            Icon(Icons.Filled.Add, "Increase batch", tint = TextPrimary)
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
        }

        // Expandable Advanced Studio Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdvanced = !showAdvanced },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Tune, null, tint = AccentViolet, modifier = Modifier.size(18.dp))
                        Text("Advanced Options", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    Icon(
                        if (showAdvanced) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = null,
                        tint = TextSecondary
                    )
                }

                if (showAdvanced) {
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = draft.seed,
                                onValueChange = { v -> onUpdateDraft { it.copy(seed = v.filter { c -> c.isDigit() }) } },
                                label = { Text("Seed (blank = random)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onRandomizeSeed) {
                                Icon(Icons.Filled.Casino, "Random seed", tint = AccentAmber)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.bpm,
                                onValueChange = { v -> onUpdateDraft { it.copy(bpm = v.filter { c -> c.isDigit() }) } },
                                label = { Text("BPM") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.maxDurationSeconds,
                                onValueChange = { v -> onUpdateDraft { it.copy(maxDurationSeconds = v.filter { c -> c.isDigit() }) } },
                                label = { Text("Max sec") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.keyscale,
                                onValueChange = { v -> onUpdateDraft { it.copy(keyscale = v) } },
                                label = { Text("Key (e.g. A minor)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.timesignature,
                                onValueChange = { v -> onUpdateDraft { it.copy(timesignature = v) } },
                                label = { Text("Meter (e.g. 4/4)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        OutlinedTextField(
                            value = draft.language,
                            onValueChange = { v -> onUpdateDraft { it.copy(language = v) } },
                            label = { Text("Vocal Language Code (en, ar, fr, ja, ko...)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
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
                            OutlinedTextField(
                                value = draft.steps,
                                onValueChange = { v -> onUpdateDraft { it.copy(steps = v.filter { c -> c.isDigit() }) } },
                                label = { Text("Steps (1–64)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.cfgScale,
                                onValueChange = { v -> onUpdateDraft { it.copy(cfgScale = v.filter { c -> c.isDigit() || c == '.' }) } },
                                label = { Text("CFG Scale") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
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
                            OutlinedTextField(
                                value = draft.musicTemp,
                                onValueChange = { v -> onUpdateDraft { it.copy(musicTemp = v) } },
                                label = { Text("Temp") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.musicTopK,
                                onValueChange = { v -> onUpdateDraft { it.copy(musicTopK = v.filter { c -> c.isDigit() }) } },
                                label = { Text("Top-K") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draft.musicTopP,
                                onValueChange = { v -> onUpdateDraft { it.copy(musicTopP = v) } },
                                label = { Text("Top-P") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = draft.musicPenalty,
                                onValueChange = { v -> onUpdateDraft { it.copy(musicPenalty = v) } },
                                label = { Text("Penalty") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }

                        TextButton(onClick = onResetAdvanced) {
                            Icon(Icons.Filled.RestartAlt, null, modifier = Modifier.size(16.dp), tint = AccentAmber)
                            Spacer(Modifier.width(6.dp))
                            Text("Reset to Recommended ZeroGPU Defaults", color = AccentAmber)
                        }
                    }
                }
            }
        }

        // Primary Generate CTA (gated by real server health)
        val canGenerate = draft.caption.isNotBlank() && ui.health.isUsable && !ui.generation.isActive
        val ctaLabel = when {
            ui.generation.isActive -> "Generating..."
            ui.health.status == "offline" -> "Server Offline — Connect First"
            ui.health.status == "failed" -> "Server Warmup Failed — Check Logs"
            ui.health.status == "warming" -> "Server Warming Up..."
            ui.health.status == "cold" -> "Server Cold — Wake Models First"
            draft.mode == "score_only" -> "Generate ABC Score"
            draft.batch > 1 -> "Generate ${draft.batch} Variations"
            else -> "Generate Music"
        }
        Button(
            onClick = {
                if (!ui.health.isUsable) onOpenConnect() else onGenerate()
            },
            enabled = (draft.caption.isNotBlank() && !ui.generation.isActive) || !ui.health.isUsable,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = when {
                    !ui.health.isUsable -> StudioSurfaceHigh
                    canGenerate -> AccentViolet
                    else -> StudioSurfaceHigh
                }
            )
        ) {
            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(ctaLabel, fontWeight = FontWeight.Bold)
        }
    }

    if (showSavePromptDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSavePromptDialog = false },
            containerColor = StudioSurface,
            title = { Text("Bookmark Prompt", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Prompt name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSavePrompt(name, draft.caption, draft.lyrics, draft.language, "")
                        showSavePromptDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showSavePromptDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showImportDialog) {
        var jsonInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = StudioSurface,
            title = { Text("Import Inputs JSON", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = jsonInput,
                    onValueChange = { jsonInput = it },
                    label = { Text("Paste acemusic-generation-inputs JSON") },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (onImportJson(jsonInput)) showImportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = StudioSurface,
            title = { Text("Exported Inputs JSON", color = TextPrimary) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBg, RoundedCornerShape(10.dp))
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
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) {
                    Icon(Icons.Filled.ContentCopy, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Close", color = TextSecondary) }
            }
        )
    }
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
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.16f),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(text, color = color, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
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
    var localElapsed by remember(gen.sessionId) { mutableStateOf(gen.elapsedSeconds.toLong().coerceAtLeast(0L)) }
    androidx.compose.runtime.LaunchedEffect(gen.sessionId, gen.isActive, gen.elapsedSeconds) {
        val serverSec = gen.elapsedSeconds.toLong().coerceAtLeast(0L)
        if (serverSec > localElapsed) localElapsed = serverSec
        if (gen.isActive) {
            while (true) {
                kotlinx.coroutines.delay(1000L)
                localElapsed += 1L
            }
        }
    }
    val stageColor = when (gen.status) {
        "complete" -> AccentEmerald
        "failed" -> AccentRose
        "paused", "pausing", "stopped" -> AccentAmber
        else -> AccentViolet
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurfaceHigh),
        shape = RoundedCornerShape(20.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = gen.title.ifBlank { "Generation" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = stageColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = gen.status.uppercase(),
                        color = stageColor,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (gen.isReconnecting) {
                Surface(
                    color = AccentAmber.copy(alpha = 0.16f),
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

            // Stage pipeline chips (includes ZeroGPU Init / Upload stages)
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
                        color = if (active) AccentViolet else StudioSurface
                    ) {
                        Text(
                            text = label,
                            color = if (active) Color.White else TextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (gen.isActive) {
                val frac = gen.progressFraction
                if (frac != null) {
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = AccentViolet,
                        trackColor = StudioBorder
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = AccentViolet,
                        trackColor = StudioBorder
                    )
                }
            }

            // Friendly human hint for cloud queue/init/retry stages
            val stageHint = when (gen.stage.lowercase()) {
                "initializing", "loading_models" -> "Starting ZeroGPU & loading full BF16 models..."
                "quota_wait" -> "Waiting for daily ZeroGPU reset — will run automatically"
                "retry_wait" -> "Waiting to retry (ZeroGPU quota or transient error)..."
                "queued" -> "Queued — waiting for next available ZeroGPU slot..."
                "encode_audio" -> "Encoding finished audio..."
                else -> null
            }
            if (gen.isActive && stageHint != null) {
                Text(
                    text = stageHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentAmber
                )
            }

            // Telemetry line with live ticking elapsed fallback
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

            // Plan metadata pills
            if (gen.planBpm != null || !gen.planKey.isNullOrBlank()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    gen.planBpm?.let { SmallBadge("$it BPM") }
                    gen.planKey?.takeIf { it.isNotBlank() }?.let { SmallBadge(it) }
                    gen.planMeter?.takeIf { it.isNotBlank() }?.let { SmallBadge(it) }
                    gen.planLanguage?.takeIf { it.isNotBlank() }?.let { SmallBadge(it.uppercase()) }
                }
            }

            // Auto-download status bar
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
                        val f = activeDownload.progressFraction
                        if (f != null) {
                            LinearProgressIndicator(
                                progress = { f },
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = AccentAmber,
                                trackColor = StudioBorder
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(4.dp),
                                color = AccentAmber,
                                trackColor = StudioBorder
                            )
                        }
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
                        .background(StudioBg, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                )
            }

            gen.errorMessage?.let { err ->
                Text(err, color = AccentRose, style = MaterialTheme.typography.bodySmall)
            }

            // Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (gen.isActive) {
                    if (supportsPause) {
                        OutlinedButton(onClick = onPause) {
                            Icon(Icons.Filled.Pause, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pause")
                        }
                    }
                    OutlinedButton(onClick = onStop) {
                        Icon(Icons.Filled.Stop, null, Modifier.size(16.dp), tint = AccentRose)
                        Spacer(Modifier.width(4.dp))
                        Text(if (supportsPause) "Stop" else "Cancel", color = AccentRose)
                    }
                } else if (gen.status == "paused" && supportsPause) {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume")
                    }
                    OutlinedButton(onClick = onStop) {
                        Text("Stop", color = AccentRose)
                    }
                }

                if (!gen.isScoreOnly && (gen.status == "complete" || gen.generatedAudioSeconds > 0.5)) {
                    Button(
                        onClick = onListen,
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Listen")
                    }
                    OutlinedButton(onClick = onDownload) {
                        Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (gen.autoDownloadState == "saved") "Re-save" else "Save")
                    }
                    OutlinedButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallBadge(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = StudioSurface) {
        Text(text, color = AccentAmber, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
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
    Surface(modifier = modifier, shape = RoundedCornerShape(10.dp), color = StudioSurface) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onDec, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Remove, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text(if (value > 0) "+$value" else "$value", style = MaterialTheme.typography.labelMedium, color = AccentViolet, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = onInc, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Filled.Add, null, tint = TextPrimary, modifier = Modifier.size(16.dp))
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
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = TextPrimary, style = MaterialTheme.typography.bodyMedium)
            Text(subtitle, color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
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
