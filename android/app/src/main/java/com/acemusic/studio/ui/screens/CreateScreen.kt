package com.acemusic.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.ui.components.formatSeconds
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.AccentViolet
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.TextSecondary

private val stylePresets = listOf(
    "Lo-Fi Chill" to "Warm dusty lo-fi chillhop, mellow Rhodes chords, vinyl crackle, soft boom bap drums, 82 BPM",
    "City Pop" to "80s Japanese city pop, sparkling electric piano, slap bass, brass stabs, smooth female vocal, 114 BPM",
    "Synthwave" to "Cinematic retrowave synthwave, analog arpeggios, gated snare, wide atmospheric pads, 108 BPM",
    "Acoustic Folk" to "Intimate indie acoustic folk, fingerpicked guitar, warm cello, gentle vocal, 94 BPM",
    "Jazz Trio" to "Late-night jazz trio, grand piano, upright walking bass, brushed drums, swing feel, 98 BPM",
    "Trap Beat" to "Hard-hitting melodic trap beat, crisp hi-hat rolls, deep 808 bass, atmospheric bells, 140 BPM",
    "Orchestral" to "Epic orchestral film score, sweeping strings, heroic brass, taiko drums, emotional crescendo, 120 BPM",
    "House" to "Deep melodic house, four-on-the-floor kick, shimmering plucks, warm sub bass, hypnotic groove, 124 BPM"
)

private val lyricTags = listOf("[Verse]", "[Chorus]", "[Pre-Chorus]", "[Bridge]", "[Outro]", "[Instrumental]")

@Composable
fun CreateScreen(
    state: MainUiState,
    onCaptionChange: (String) -> Unit,
    onLyricsChange: (String) -> Unit,
    onAppendTag: (String) -> Unit,
    onAutoDurationChange: (Boolean) -> Unit,
    onDurationChange: (Float) -> Unit,
    onWriteAbcChange: (Boolean) -> Unit,
    onSeedChange: (String) -> Unit,
    onBpmChange: (String) -> Unit,
    onKeyChange: (String) -> Unit,
    onLanguageChange: (String) -> Unit,
    onSamplerChange: (String) -> Unit,
    onStepsChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onDismissGeneration: () -> Unit,
    onPlayGenerated: () -> Unit,
    onOpenConnect: () -> Unit
) {
    var showAdvanced by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Connection Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "ACE Music Studio",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Text to 48 kHz stereo song",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }

            Surface(
                onClick = onOpenConnect,
                shape = RoundedCornerShape(20.dp),
                color = if (state.isConnected) AccentEmerald.copy(alpha = 0.16f) else AccentRose.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, if (state.isConnected) AccentEmerald else AccentRose)
            ) {
                Text(
                    text = if (state.isConnected) "● Connected" else "○ Connect",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (state.isConnected) AccentEmerald else AccentRose,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        // Live Generation Progress Card
        AnimatedVisibility(visible = state.generation.status != "idle") {
            GenerationStatusCard(
                state = state,
                onPause = onPause,
                onResume = onResume,
                onStop = onStop,
                onDismiss = onDismissGeneration,
                onPlay = onPlayGenerated
            )
        }

        // Prompt Input Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Describe your song",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )

                OutlinedTextField(
                    value = state.caption,
                    onValueChange = onCaptionChange,
                    placeholder = {
                        Text(
                            "e.g. Dreamy indie rock, electric guitar arpeggios, warm male vocal, 112 BPM",
                            color = TextSecondary
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    stylePresets.forEach { (label, prompt) ->
                        FilterChip(
                            selected = state.caption == prompt,
                            onClick = { onCaptionChange(prompt) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }
        }

        // Lyrics Card
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Lyrics (optional — leave blank for instrumental)",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    lyricTags.forEach { tag ->
                        Surface(
                            onClick = { onAppendTag(tag) },
                            shape = RoundedCornerShape(8.dp),
                            color = StudioSurfaceHigh,
                            border = BorderStroke(1.dp, StudioBorder)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                color = AccentAmber,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.lyrics,
                    onValueChange = onLyricsChange,
                    placeholder = {
                        Text("[Verse]\nWrite your lyrics here...\n\n[Chorus]\n...", color = TextSecondary)
                    },
                    minLines = 4,
                    maxLines = 9,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
            }
        }

        // Duration & Score Controls
        Card(
            colors = CardDefaults.cardColors(containerColor = StudioSurface),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, StudioBorder)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = if (state.autoDuration) "Duration: Auto" else "Duration: ${formatSeconds(state.durationSeconds.toDouble())}",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "Up to 10 minutes on ACE Music V1 Flash",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = state.autoDuration,
                            onCheckedChange = onAutoDurationChange
                        )
                    }
                }

                if (!state.autoDuration) {
                    Slider(
                        value = state.durationSeconds.coerceIn(15f, 240f),
                        onValueChange = onDurationChange,
                        valueRange = 15f..240f,
                        colors = SliderDefaults.colors(
                            thumbColor = AccentAmber,
                            activeTrackColor = AccentViolet
                        )
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            15f to "15s",
                            30f to "30s",
                            60f to "60s",
                            120f to "120s",
                            240f to "4m"
                        ).forEach { (sec, label) ->
                            FilterChip(
                                selected = kotlin.math.abs(state.durationSeconds - sec) < 1f,
                                onClick = { onDurationChange(sec) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Write ABC Score First",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = "Generates editable melody & chords before audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.writeAbc,
                        onCheckedChange = onWriteAbcChange
                    )
                }

                TextButton(
                    onClick = { showAdvanced = !showAdvanced },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Advanced options")
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null
                    )
                }

                AnimatedVisibility(visible = showAdvanced) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = state.bpmText,
                                onValueChange = onBpmChange,
                                label = { Text("BPM") },
                                placeholder = { Text("118") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = state.seedText,
                                onValueChange = onSeedChange,
                                label = { Text("Seed") },
                                placeholder = { Text("Random") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = state.keyScale,
                                onValueChange = onKeyChange,
                                label = { Text("Key / Scale") },
                                placeholder = { Text("C major") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            OutlinedTextField(
                                value = state.languageCode,
                                onValueChange = onLanguageChange,
                                label = { Text("Language") },
                                placeholder = { Text("en, ar, fr, ja") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf("ab3" to "AB3 (fast)", "euler16" to "Euler16").forEach { (key, label) ->
                                FilterChip(
                                    selected = state.sampler == key,
                                    onClick = { onSamplerChange(key) },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AccentViolet.copy(alpha = 0.28f),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                            OutlinedTextField(
                                value = state.stepsText,
                                onValueChange = onStepsChange,
                                label = { Text("Steps") },
                                placeholder = { Text("15") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onGenerate,
            enabled = !state.generation.isActive,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (state.generation.isActive) "Generating..." else "Generate Song",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun GenerationStatusCard(
    state: MainUiState,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStop: () -> Unit,
    onDismiss: () -> Unit,
    onPlay: () -> Unit
) {
    val gen = state.generation
    val borderColor = when (gen.status) {
        "complete" -> AccentEmerald
        "failed" -> AccentRose
        "paused", "stopped" -> AccentAmber
        else -> AccentViolet
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = StudioSurfaceHigh),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = borderColor)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = gen.status.replaceFirstChar { it.uppercase() } +
                            if (gen.stage.isNotBlank()) " · ${gen.stage}" else "",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = borderColor
                    )
                }
                if (!gen.isActive) {
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = TextSecondary)
                    }
                }
            }

            if (gen.isActive) {
                val frac = gen.progressFraction
                if (frac != null) {
                    LinearProgressIndicator(
                        progress = { frac },
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentViolet,
                        trackColor = StudioBorder
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = AccentViolet,
                        trackColor = StudioBorder
                    )
                }
            }

            Text(
                text = buildString {
                    append("Elapsed: ${formatSeconds(gen.elapsedSeconds)}")
                    if (gen.generatedAudioSeconds > 0.0) {
                        append("  •  Audio: ${formatSeconds(gen.generatedAudioSeconds)}")
                    }
                    if (gen.planBpm != null) append("  •  ${gen.planBpm} BPM")
                    if (gen.planKey != null) append("  •  ${gen.planKey}")
                },
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            gen.errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = AccentRose)
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (gen.isActive) {
                    OutlinedButton(onClick = onPause, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pause")
                    }
                    OutlinedButton(onClick = onStop, shape = RoundedCornerShape(10.dp)) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Stop")
                    }
                } else if (gen.status == "paused") {
                    Button(
                        onClick = onResume,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentAmber)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Resume")
                    }
                }

                if (gen.generatedAudioSeconds > 0.0 || gen.status in setOf("complete", "stopped")) {
                    Button(
                        onClick = onPlay,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Listen")
                    }
                }
            }
        }
    }
}
