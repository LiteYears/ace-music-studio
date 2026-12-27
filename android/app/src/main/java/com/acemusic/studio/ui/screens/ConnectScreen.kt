package com.acemusic.studio.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.AccentViolet
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.TextSecondary

@Composable
fun ConnectScreen(
    state: MainUiState,
    onServerUrlChange: (String) -> Unit,
    onApiTokenChange: (String) -> Unit,
    onDownloadFormatChange: (String) -> Unit,
    onTestAndSave: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column {
            Text(
                text = "Connect Server",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
            )
            Text(
                text = "Point the app at your free ACE Music V1 Flash backend",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = state.serverUrl,
                    onValueChange = onServerUrlChange,
                    label = { Text("ACE Music Server URL") },
                    placeholder = { Text("https://xxxx.trycloudflare.com") },
                    leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = state.apiToken,
                    onValueChange = onApiTokenChange,
                    label = { Text("Optional Bearer Token (for reverse proxy)") },
                    placeholder = { Text("Leave blank if none") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Streaming & Download Format",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("mp3", "flac", "wav", "m4a", "opus").forEach { fmt ->
                            FilterChip(
                                selected = state.downloadFormat == fmt,
                                onClick = { onDownloadFormatChange(fmt) },
                                label = { Text(fmt.uppercase()) }
                            )
                        }
                    }
                }

                Button(
                    onClick = onTestAndSave,
                    enabled = !state.isTestingConnection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) {
                    if (state.isTestingConnection) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = androidx.compose.ui.graphics.Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Testing...")
                    } else {
                        Text("Save & Test Connection", fontWeight = FontWeight.SemiBold)
                    }
                }

                if (state.isConnected && state.serverIdentity != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AccentEmerald)
                        Column {
                            Text(
                                text = "Connected · ${state.serverIdentity.service} v${state.serverIdentity.version}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AccentEmerald
                            )
                            state.serverInfo?.let { info ->
                                Text(
                                    text = "State: ${info.readiness} · LM: ${info.lmBackend} (${info.flashPrecision}) · Audio: ${info.audioBackend}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                } else if (state.connectionError != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = AccentRose)
                        Text(
                            text = state.connectionError,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentRose
                        )
                    }
                }
            }
        }

        // Free Hosting Guide Cards
        Text(
            text = "Free Hosting Options",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )

        HostingOptionCard(
            title = "1. Modal Serverless ($30/mo Free)",
            subtitle = "Scales to zero when idle. Permanent HTTPS URL.",
            command = "modal deploy hosting/modal_server.py"
        )

        HostingOptionCard(
            title = "2. Kaggle GPU T4 x2 (30 hrs/week Free)",
            subtitle = "Run kaggle_notebook_setup.sh with Internet ON and paste the printed trycloudflare.com URL above.",
            command = "!bash kaggle_notebook_setup.sh"
        )

        HostingOptionCard(
            title = "3. Your PC / Mac + Tailscale (Unlimited)",
            subtitle = "Start acemusic locally (8+ GB VRAM or Apple Silicon) and connect over your private Tailscale IP.",
            command = "ACEMUSIC_ALLOWED_HOSTS=\"*\" acemusic service start"
        )

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun HostingOptionCard(
    title: String,
    subtitle: String,
    command: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurface),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, StudioBorder)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Cloud, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            Text(
                text = command,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = AccentViolet
            )
        }
    }
}
