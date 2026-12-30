package com.acemusic.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.BuildConfig
import com.acemusic.studio.MainUiState
import com.acemusic.studio.ui.components.LiveQuotaTrackerCard
import com.acemusic.studio.ui.components.StatusPillBadge
import com.acemusic.studio.ui.components.StudioButtonCompactShape
import com.acemusic.studio.ui.components.StudioButtonContentPadding
import com.acemusic.studio.ui.components.StudioButtonShape
import com.acemusic.studio.ui.components.StudioInputShape
import com.acemusic.studio.ui.components.StudioPanel
import com.acemusic.studio.ui.components.StudioSectionHeader
import com.acemusic.studio.ui.components.StudioSegmentedControl
import com.acemusic.studio.ui.components.studioButtonElevation
import com.acemusic.studio.ui.components.studioCircularIconButtonSurface
import com.acemusic.studio.ui.components.studioFilledButtonBorder
import com.acemusic.studio.ui.components.studioIconButtonColors
import com.acemusic.studio.ui.components.studioInputFocusRing
import com.acemusic.studio.ui.components.studioInteractiveBorder
import com.acemusic.studio.ui.components.studioOutlinedButtonColors
import com.acemusic.studio.ui.components.studioPrimaryButtonColors
import com.acemusic.studio.ui.components.studioTextButtonColors
import com.acemusic.studio.ui.components.studioTextFieldColors
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary

@Composable
fun ConnectScreen(
    ui: MainUiState,
    onSaveAndConnect: (url: String, token: String) -> Unit,
    onSelectFormat: (String) -> Unit,
    onToggleAutoDownload: (Boolean) -> Unit,
    onToggleAutoPlay: (Boolean) -> Unit,
    onTogglePreferOffline: (Boolean) -> Unit,
    onWakeServer: () -> Unit,
    onRefreshLogs: (errorsOnly: Boolean) -> Unit,
    onUpdateHfToken: (String) -> Unit,
    onSwitchSpaceMode: (String) -> Unit,
    onRefreshQuota: () -> Unit,
    modifier: Modifier = Modifier
) {
    var urlInput by remember(ui.serverUrl) { mutableStateOf(ui.serverUrl) }
    var tokenInput by remember(ui.apiToken) { mutableStateOf(ui.apiToken) }
    var showToken by remember { mutableStateOf(false) }
    var hfTokenInput by remember { mutableStateOf("") }
    var showHfToken by remember { mutableStateOf(false) }
    var showLogs by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    val formatOptions = remember(ui.exportFormats) {
        if (ui.exportFormats.isNotEmpty()) {
            ui.exportFormats.map { it.id to it.available }
        } else {
            listOf("mp3" to true, "flac" to true, "m4a" to true, "opus" to true, "ogg" to true, "wav" to true)
        }
    }

    val statusColor = when (ui.health.status) {
        "ready" -> AccentEmerald
        "busy", "warming", "connecting" -> AccentAmber
        "failed", "offline" -> AccentRose
        else -> TextSecondary
    }
    val statusIcon = when (ui.health.status) {
        "ready" -> Icons.Filled.CheckCircle
        "warming", "busy", "connecting" -> Icons.Filled.HourglassTop
        "failed" -> Icons.Filled.Error
        else -> Icons.Filled.WifiOff
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 16.dp, bottom = 140.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Connect",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "Backend telemetry, quota & audio pipeline · v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            StatusPillBadge(
                label = ui.health.status.uppercase(),
                color = statusColor,
                showDot = true,
                pulseDot = ui.health.status in setOf("warming", "busy", "connecting")
            )
        }

        // Server Health Diagnostics Panel
        StudioPanel(glowColor = statusColor.copy(alpha = 0.5f), shadowElevation = 10.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusColor.copy(alpha = 0.14f))
                            .border(0.9.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(22.dp))
                    }
                    Column {
                        Text(
                            text = when (ui.health.status) {
                                "ready" -> "Server Ready"
                                "busy" -> "Busy Generating"
                                "warming" -> "Warming Up Models"
                                "cold" -> "Server Cold (Idle)"
                                "failed" -> "Warmup Failed"
                                "connecting" -> "Connecting..."
                                else -> "Offline / Unreachable"
                            },
                            color = TextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = buildString {
                                ui.identity?.let { append("ACE v${it.version}") }
                                ui.health.latencyMs?.let {
                                    if (isNotEmpty()) append(" · ")
                                    append("RTT ${it}ms")
                                }
                            }.ifBlank { "No server telemetry yet" },
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                val diagRefreshInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = { onSaveAndConnect(urlInput, tokenInput) },
                    interactionSource = diagRefreshInteraction,
                    colors = studioIconButtonColors(contentColor = TextPrimary),
                    modifier = Modifier
                        .size(38.dp)
                        .studioCircularIconButtonSurface(
                            interactionSource = diagRefreshInteraction,
                            accent = statusColor,
                            shadowElevation = 4.dp
                        )
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                }
            }

            ui.health.error?.let { err ->
                Surface(
                    color = AccentRose.copy(alpha = 0.14f),
                    border = BorderStroke(0.75.dp, AccentRose.copy(alpha = 0.35f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = AccentRose,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            ui.serverInfo?.let { info ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (info.lmBackend.isNotBlank()) InfoPill("LM · ${info.lmBackend}")
                    if (info.flashPrecision.isNotBlank()) InfoPill("Prec · ${info.flashPrecision}")
                    if (info.audioBackend.isNotBlank()) InfoPill("Audio · ${info.audioBackend}")
                    if (info.audioDevice.isNotBlank()) InfoPill("Dev · ${info.audioDevice}")
                    info.loopDepth?.let { InfoPill("Depth · $it") }
                    if (info.queued.isNotEmpty()) InfoPill("Queued · ${info.queued.size}")
                }
            }

            if (ui.health.status == "cold" || ui.serverInfo?.canInitialize == true) {
                val wakeInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onWakeServer,
                    interactionSource = wakeInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(
                        contentColor = TextPrimary,
                        containerColor = AccentAmber.copy(alpha = 0.10f)
                    ),
                    border = studioInteractiveBorder(
                        accent = AccentAmber,
                        interactionSource = wakeInteraction,
                        defaultAlpha = 0.50f
                    ),
                    contentPadding = StudioButtonContentPadding
                ) {
                    Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(16.dp), tint = AccentAmber)
                    Spacer(Modifier.width(6.dp))
                    Text("Wake Models", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Real-Time Quota Tracker (with live ticking countdown)
        val qRem = ui.serverInfo?.quotaRemainingSec
        val qLimit = ui.serverInfo?.quotaDailyLimitSec
        if (qRem != null && qLimit != null && qLimit > 0) {
            LiveQuotaTrackerCard(
                remainingSec = qRem,
                dailyLimitSec = qLimit,
                resetAtEpochSec = ui.serverInfo.quotaResetAt,
                spaceMode = ui.spaceMode,
                switching = ui.spaceModeSwitching,
                showModeToggle = false,
                onRefresh = onRefreshQuota,
                onSwitchMode = onSwitchSpaceMode
            )
        }

        // Quality vs. Daily Quota Card
        val isInt4 = ui.spaceMode == "int4"
        StudioPanel {
            StudioSectionHeader(
                title = "Precision & Daily Quota Mode",
                subtitle = if (isInt4) "INT4 LM + FP16 decoder · more tracks/day" else "BF16 LM + BF16 DiT + FP32 decoder · max quality",
                icon = Icons.Filled.Speed,
                iconTint = if (isInt4) AccentEmerald else AccentCoral
            )
            StudioSegmentedControl(
                options = listOf(
                    "bf16" to "BF16 · Max Quality",
                    "int4" to if (ui.spaceModeSwitching) "Switching..." else "INT4 · More Songs"
                ),
                selectedKey = if (isInt4) "int4" else "bf16",
                enabled = !ui.spaceModeSwitching,
                accentColor = if (isInt4) AccentEmerald else AccentCoral,
                onSelect = onSwitchSpaceMode
            )
            Text(
                text = "Automatically updates your Hugging Face Space variables and restarts the Space (~1–2 min). Requires your HF token below.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }

        // Endpoint & Auth Panel
        StudioPanel {
            StudioSectionHeader(
                title = "Server Endpoint",
                subtitle = "Cloudflare control plane, Kaggle, or self-host URL",
                icon = Icons.Filled.SettingsEthernet,
                iconTint = AccentCoral
            )
            val urlInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                interactionSource = urlInteraction,
                placeholder = {
                    Text(
                        "https://ace-music-control-plane.acemusic-guesmia.workers.dev",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = { clipboard.getText()?.text?.let { urlInput = it.trim() } },
                        colors = studioIconButtonColors(contentColor = AccentCoral)
                    ) {
                        Icon(Icons.Filled.ContentPaste, contentDescription = "Paste")
                    }
                },
                shape = StudioInputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = urlInteraction,
                        cornerRadius = 14.dp,
                        hasLabel = false
                    ),
                colors = studioTextFieldColors(
                    isFilled = urlInput.isNotBlank(),
                    interactionSource = urlInteraction
                )
            )

            if (ui.recentUrls.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ui.recentUrls.forEach { recent ->
                        AssistChip(
                            onClick = { urlInput = recent },
                            colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurfaceHigh),
                            border = BorderStroke(0.75.dp, StudioBorder),
                            label = {
                                Text(
                                    recent.removePrefix("https://").removePrefix("http://").take(26),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = TextSecondary
                                )
                            }
                        )
                    }
                }
            }

            val tokenInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                interactionSource = tokenInteraction,
                label = { Text("Bearer Token (required for cloud)") },
                singleLine = true,
                visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Row {
                        IconButton(
                            onClick = { clipboard.getText()?.text?.let { tokenInput = it.trim() } },
                            colors = studioIconButtonColors(contentColor = AccentCoral)
                        ) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = "Paste token")
                        }
                        IconButton(
                            onClick = { showToken = !showToken },
                            colors = studioIconButtonColors(contentColor = TextSecondary)
                        ) {
                            Icon(
                                if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = "Toggle token visibility"
                            )
                        }
                    }
                },
                shape = StudioInputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = tokenInteraction,
                        cornerRadius = 14.dp,
                        hasLabel = true
                    ),
                colors = studioTextFieldColors(
                    isFilled = tokenInput.isNotBlank(),
                    interactionSource = tokenInteraction
                )
            )

            val saveConnectInteraction = remember { MutableInteractionSource() }
            Button(
                onClick = { onSaveAndConnect(urlInput, tokenInput) },
                interactionSource = saveConnectInteraction,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = StudioButtonShape,
                colors = studioPrimaryButtonColors(),
                elevation = studioButtonElevation(defaultElevation = 6.dp),
                border = studioFilledButtonBorder(interactionSource = saveConnectInteraction)
            ) {
                if (ui.health.status == "connecting") {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text("Save & Connect", fontWeight = FontWeight.Bold)
            }
        }

        // Audio & Download Settings Panel
        StudioPanel {
            StudioSectionHeader(
                title = "Audio & Export Pipeline",
                subtitle = "Format & offline playback defaults",
                icon = Icons.Filled.Tune,
                iconTint = AccentAmber
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                formatOptions.forEach { (fmt, available) ->
                    FilterChip(
                        selected = ui.downloadFormat == fmt,
                        enabled = available,
                        onClick = { onSelectFormat(fmt) },
                        label = {
                            Text(if (available) fmt.uppercase() else "${fmt.uppercase()} (N/A)")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AccentCoral.copy(alpha = 0.2f),
                            selectedLabelColor = TextPrimary
                        )
                    )
                }
            }

            ToggleRow(
                title = "Auto-download on completion",
                subtitle = "Saves finished tracks to Music/ACE Music Studio",
                checked = ui.autoDownloadOnComplete,
                onCheckedChange = onToggleAutoDownload
            )
            ToggleRow(
                title = "Auto-play when ready",
                subtitle = "Starts playback immediately after completion",
                checked = ui.autoPlayOnComplete,
                onCheckedChange = onToggleAutoPlay
            )
            ToggleRow(
                title = "Prefer offline playback",
                subtitle = "Plays saved local copy instead of re-streaming",
                checked = ui.preferOfflinePlayback,
                onCheckedChange = onTogglePreferOffline
            )
        }

        // Hugging Face Token Rotation Panel
        if (ui.hfTokenStatus != null || ui.serverUrl.contains("workers.dev")) {
            val hfStatus = ui.hfTokenStatus
            StudioPanel {
                StudioSectionHeader(
                    title = "Hugging Face Token",
                    subtitle = "Sync write-scoped hf_ token to Cloudflare & Space",
                    icon = Icons.Filled.Key,
                    iconTint = if (hfStatus?.configured == true) AccentEmerald else AccentAmber,
                    trailing = {
                        StatusPillBadge(
                            label = when {
                                hfStatus == null -> "CHECKING"
                                hfStatus.username != null -> "@${hfStatus.username}"
                                hfStatus.configured -> "ACTIVE"
                                else -> "NOT SET"
                            },
                            color = if (hfStatus?.configured == true) AccentEmerald else AccentAmber
                        )
                    }
                )
                val hfInputInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = hfTokenInput,
                    onValueChange = { hfTokenInput = it },
                    interactionSource = hfInputInteraction,
                    label = { Text("New HF Token (hf_...)") },
                    singleLine = true,
                    visualTransformation = if (showHfToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(
                                onClick = { clipboard.getText()?.text?.let { hfTokenInput = it.trim() } },
                                colors = studioIconButtonColors(contentColor = AccentCoral)
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "Paste HF token")
                            }
                            IconButton(
                                onClick = { showHfToken = !showHfToken },
                                colors = studioIconButtonColors(contentColor = TextSecondary)
                            ) {
                                Icon(
                                    if (showHfToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle HF token visibility"
                                )
                            }
                        }
                    },
                    shape = StudioInputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = hfInputInteraction,
                            cornerRadius = 14.dp,
                            hasLabel = true
                        ),
                    colors = studioTextFieldColors(
                        isFilled = hfTokenInput.isNotBlank(),
                        interactionSource = hfInputInteraction
                    )
                )
                val hfBtnEnabled = !ui.hfTokenUpdating && hfTokenInput.trim().startsWith("hf_")
                val hfBtnInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = {
                        onUpdateHfToken(hfTokenInput)
                        hfTokenInput = ""
                    },
                    enabled = hfBtnEnabled,
                    interactionSource = hfBtnInteraction,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(
                        contentColor = TextPrimary,
                        containerColor = AccentCoral.copy(alpha = 0.08f)
                    ),
                    border = studioInteractiveBorder(
                        enabled = hfBtnEnabled,
                        accent = AccentCoral,
                        interactionSource = hfBtnInteraction,
                        defaultAlpha = 0.48f
                    )
                ) {
                    if (ui.hfTokenUpdating) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Validate & Update HF Token", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Expandable Server Logs Console
        StudioPanel(modifier = Modifier.animateContentSize(tween(240))) {
            StudioSectionHeader(
                title = "Server & App Logs",
                subtitle = "${ui.serverLogs.size} lines buffered",
                icon = Icons.Filled.Terminal,
                iconTint = AccentAmber,
                trailing = {
                    TextButton(
                        onClick = {
                            showLogs = !showLogs
                            if (showLogs && ui.serverLogs.isEmpty()) onRefreshLogs(ui.logsErrorsOnly)
                        },
                        shape = StudioButtonCompactShape,
                        colors = studioTextButtonColors(AccentCoral),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Text(if (showLogs) "Hide" else "Inspect", fontWeight = FontWeight.SemiBold)
                    }
                }
            )

            AnimatedVisibility(
                visible = showLogs,
                enter = expandVertically(tween(220)) + fadeIn(),
                exit = shrinkVertically(tween(180)) + fadeOut()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = ui.logsErrorsOnly,
                            onClick = { onRefreshLogs(!ui.logsErrorsOnly) },
                            label = { Text("Errors only") }
                        )
                        val refreshLogsInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = { onRefreshLogs(ui.logsErrorsOnly) },
                            interactionSource = refreshLogsInteraction,
                            shape = StudioButtonShape,
                            colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                            border = studioInteractiveBorder(interactionSource = refreshLogsInteraction),
                            contentPadding = StudioButtonContentPadding
                        ) {
                            Text("Refresh", fontWeight = FontWeight.SemiBold)
                        }
                        if (ui.serverLogs.isNotEmpty()) {
                            val copyLogsInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = {
                                    val text = ui.serverLogs.joinToString("\n") { it.text }
                                    clipboard.setText(AnnotatedString(text))
                                },
                                interactionSource = copyLogsInteraction,
                                shape = StudioButtonShape,
                                colors = studioOutlinedButtonColors(
                                    contentColor = AccentCoral,
                                    containerColor = AccentCoral.copy(alpha = 0.08f)
                                ),
                                border = studioInteractiveBorder(
                                    accent = AccentCoral,
                                    interactionSource = copyLogsInteraction,
                                    defaultAlpha = 0.45f
                                ),
                                contentPadding = StudioButtonContentPadding
                            ) {
                                Text("Copy", fontWeight = FontWeight.SemiBold)
                            }
                        }
                        if (ui.logsLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(StudioBg)
                            .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (ui.serverLogs.isEmpty()) {
                            Text("No logs yet. Tap Refresh after connecting.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
                        } else {
                            ui.serverLogs.takeLast(120).forEach { line ->
                                Text(
                                    text = line.text,
                                    color = when {
                                        line.text.startsWith("──") -> AccentAmber
                                        line.isError -> AccentRose
                                        else -> TextSecondary
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hosting Tips Panel
        StudioPanel {
            StudioSectionHeader(
                title = "Quick Hosting Notes",
                icon = Icons.Filled.Cloud,
                iconTint = AccentCoral
            )
            Text("• Kaggle CPU/GPU: Paste the https://*.trycloudflare.com URL printed by your notebook.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("• ZeroGPU runs BF16 LM + BF16 DiT + FP32 decoder; whole-song AB3 (15 steps) is recommended.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            Text("• If a quick tunnel drops (Error 1033 / 502), restart the tunnel cell and update the URL here.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StudioSurfaceLow,
        border = BorderStroke(0.75.dp, StudioBorder)
    ) {
        Text(
            text = text,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ToggleRow(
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
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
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
