package com.acemusic.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.AccentViolet
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Connect & Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = TextPrimary
        )

        // Health Diagnostics Card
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
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(22.dp))
                        Column {
                            Text(
                                text = when (ui.health.status) {
                                    "ready" -> "Server Ready"
                                    "busy" -> "Server Busy Generating"
                                    "warming" -> "Warming Up Models"
                                    "cold" -> "Server Cold (Idle)"
                                    "failed" -> "Server Warmup Failed"
                                    "connecting" -> "Connecting..."
                                    else -> "Offline / Unreachable"
                                },
                                color = statusColor,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = buildString {
                                    ui.identity?.let { append("ACE v${it.version}") }
                                    ui.health.latencyMs?.let {
                                        if (isNotEmpty()) append(" · ")
                                        append("RTT ${it}ms")
                                    }
                                }.ifBlank { "No server metadata yet" },
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    IconButton(onClick = { onSaveAndConnect(urlInput, tokenInput) }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = TextPrimary)
                    }
                }

                ui.health.error?.let { err ->
                    Surface(
                        color = AccentRose.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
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
                        if (info.lmBackend.isNotBlank()) InfoPill("LM: ${info.lmBackend}")
                        if (info.flashPrecision.isNotBlank()) InfoPill("Prec: ${info.flashPrecision}")
                        if (info.audioBackend.isNotBlank()) InfoPill("Audio: ${info.audioBackend}")
                        if (info.audioDevice.isNotBlank()) InfoPill("Dev: ${info.audioDevice}")
                        info.loopDepth?.let { InfoPill("Depth: $it") }
                        if (info.queued.isNotEmpty()) InfoPill("Queued: ${info.queued.size}")
                    }
                    if (info.quotaDailyLimitSec != null && info.quotaRemainingSec != null) {
                        val rem = info.quotaRemainingSec
                        val limit = info.quotaDailyLimitSec.coerceAtLeast(1)
                        val frac = (rem.toFloat() / limit.toFloat()).coerceIn(0f, 1f)
                        val qColor = when {
                            frac <= 0.2f -> AccentRose
                            frac <= 0.5f -> AccentAmber
                            else -> AccentEmerald
                        }
                        val resetText = info.quotaResetAt?.let { resetSec ->
                            val diff = (resetSec - (System.currentTimeMillis() / 1000L)).coerceAtLeast(0L)
                            if (diff > 0L) {
                                val h = diff / 3600L
                                val m = (diff % 3600L) / 60L
                                " · resets in ${h}h ${m}m"
                            } else ""
                        }.orEmpty()
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = StudioSurfaceHigh,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Daily ZeroGPU Quota",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = "${rem}s / ${limit}s left$resetText",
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
                                androidx.compose.material3.LinearProgressIndicator(
                                    progress = { frac },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = qColor,
                                    trackColor = StudioBorder
                                )
                            }
                        }
                    }
                }

                if (ui.health.status == "cold" || ui.serverInfo?.canInitialize == true) {
                    OutlinedButton(onClick = onWakeServer, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Filled.Bolt, null, modifier = Modifier.size(16.dp), tint = AccentAmber)
                        Spacer(Modifier.width(6.dp))
                        Text("Wake Models", color = TextPrimary)
                    }
                }
            }
        }

        // Quality vs. Daily Quota Card (HF Space BF16 <-> INT4 toggle)
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            val isInt4 = ui.spaceMode == "int4"
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Quality vs. Daily Quota", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                Text(
                    text = if (isInt4) {
                        "Active: lm-int4 (4-bit LM + FP16 decoder). Uses less ZeroGPU time so you get more songs/day from the 300s/day cap."
                    } else {
                        "Active: Full unquantized BF16 LM + BF16 DiT + FP32 decoder. Max quality, slightly fewer songs/day from the 300s/day cap."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isInt4) {
                        Button(
                            onClick = { onSwitchSpaceMode("bf16") },
                            enabled = !ui.spaceModeSwitching,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("BF16 · Max Quality", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { onSwitchSpaceMode("int4") },
                            enabled = !ui.spaceModeSwitching,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (ui.spaceModeSwitching) "Switching..." else "INT4 · More Songs", maxLines = 1, color = TextPrimary)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { onSwitchSpaceMode("bf16") },
                            enabled = !ui.spaceModeSwitching,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(if (ui.spaceModeSwitching) "Switching..." else "BF16 · Max Quality", maxLines = 1, color = TextPrimary)
                        }
                        Button(
                            onClick = { onSwitchSpaceMode("int4") },
                            enabled = !ui.spaceModeSwitching,
                            colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("INT4 · More Songs", maxLines = 1, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Text(
                    text = "Updates the Hugging Face Space variables automatically and restarts the Space (~1–2 min). Requires your HF token to be saved below.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }

        // Endpoint Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Server API URL", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    placeholder = { Text("https://ace-music-control-plane.acemusic-guesmia.workers.dev", color = TextSecondary) },
                    singleLine = true,
                    trailingIcon = {
                        IconButton(onClick = {
                            clipboard.getText()?.text?.let { urlInput = it.trim() }
                        }) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = "Paste", tint = AccentViolet)
                        }
                    },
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

                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Bearer Token (required for cloud)") },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        Row {
                            IconButton(onClick = {
                                clipboard.getText()?.text?.let { tokenInput = it.trim() }
                            }) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "Paste token", tint = AccentViolet)
                            }
                            IconButton(onClick = { showToken = !showToken }) {
                                Icon(
                                    if (showToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Toggle token visibility",
                                    tint = TextSecondary
                                )
                            }
                        }
                    },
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

                Button(
                    onClick = { onSaveAndConnect(urlInput, tokenInput) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) {
                    if (ui.health.status == "connecting") {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("Save & Connect")
                }
            }
        }

        // Audio & Download Settings
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Download Format", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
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
                            }
                        )
                    }
                }

                ToggleRow(
                    title = "Auto-download on completion",
                    subtitle = "Stream & save finished tracks to Music/ACE Music Studio",
                    checked = ui.autoDownloadOnComplete,
                    onCheckedChange = onToggleAutoDownload
                )
                ToggleRow(
                    title = "Auto-play when ready",
                    subtitle = "Start playing as soon as a generated song completes",
                    checked = ui.autoPlayOnComplete,
                    onCheckedChange = onToggleAutoPlay
                )
                ToggleRow(
                    title = "Prefer offline playback",
                    subtitle = "Play local saved copy instead of re-streaming through tunnel",
                    checked = ui.preferOfflinePlayback,
                    onCheckedChange = onTogglePreferOffline
                )
            }
        }

        // Hugging Face Token Rotation Card (updates Cloudflare + Space secret)
        if (ui.hfTokenStatus != null || ui.serverUrl.contains("workers.dev")) {
            val hfStatus = ui.hfTokenStatus
            Card(
                colors = CardDefaults.cardColors(containerColor = StudioSurface),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Hugging Face Token", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        val label = when {
                            hfStatus == null -> "Checking..."
                            hfStatus.username != null -> "@${hfStatus.username} · ${hfStatus.source}"
                            hfStatus.configured -> "Active (${hfStatus.source})"
                            else -> "Not set"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (hfStatus?.configured == true) AccentEmerald else AccentAmber
                        )
                    }
                    Text(
                        text = "If you revoke your HF token, paste a new write-scoped hf_... token here to validate & sync it directly to Cloudflare and your ZeroGPU Space.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                    OutlinedTextField(
                        value = hfTokenInput,
                        onValueChange = { hfTokenInput = it },
                        label = { Text("New HF Token (hf_...)") },
                        singleLine = true,
                        visualTransformation = if (showHfToken) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Row {
                                IconButton(onClick = {
                                    clipboard.getText()?.text?.let { hfTokenInput = it.trim() }
                                }) {
                                    Icon(Icons.Filled.ContentPaste, contentDescription = "Paste HF token", tint = AccentViolet)
                                }
                                IconButton(onClick = { showHfToken = !showHfToken }) {
                                    Icon(
                                        if (showHfToken) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Toggle HF token visibility",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = AccentViolet,
                            unfocusedBorderColor = StudioBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        )
                    )
                    OutlinedButton(
                        onClick = {
                            onUpdateHfToken(hfTokenInput)
                            hfTokenInput = ""
                        },
                        enabled = !ui.hfTokenUpdating && hfTokenInput.trim().startsWith("hf_"),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        if (ui.hfTokenUpdating) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Validate & Update HF Token", color = TextPrimary)
                    }
                }
            }
        }

        // Expandable Server Logs
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Terminal, null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                        Text("Server Logs", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    }
                    TextButton(onClick = {
                        showLogs = !showLogs
                        if (showLogs && ui.serverLogs.isEmpty()) onRefreshLogs(ui.logsErrorsOnly)
                    }) {
                        Text(if (showLogs) "Hide" else "View", color = AccentViolet)
                    }
                }

                if (showLogs) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        FilterChip(
                            selected = ui.logsErrorsOnly,
                            onClick = { onRefreshLogs(!ui.logsErrorsOnly) },
                            label = { Text("Errors only") }
                        )
                        OutlinedButton(onClick = { onRefreshLogs(ui.logsErrorsOnly) }) {
                            Text("Refresh", color = TextPrimary)
                        }
                        if (ui.serverLogs.isNotEmpty()) {
                            OutlinedButton(onClick = {
                                val text = ui.serverLogs.joinToString("\n") { it.text }
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(text))
                            }) {
                                Text("Copy", color = AccentViolet)
                            }
                        }
                        if (ui.logsLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(StudioBg, RoundedCornerShape(10.dp))
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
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

        // Hosting Tips
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Cloud, null, tint = AccentViolet, modifier = Modifier.size(18.dp))
                    Text("Hosting Tips", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
                Text(
                    "• Kaggle CPU/GPU: Copy the https://*.trycloudflare.com URL printed by the notebook.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "• ZeroGPU runs unquantized BF16 LM + BF16 DiT + FP32 decoder; whole-song AB3 (15 steps) is recommended.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "• If a quick tunnel drops (Error 1033 / 502), restart the tunnel cell and paste the new URL here.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
private fun InfoPill(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StudioSurfaceHigh
    ) {
        Text(
            text = text,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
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
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
