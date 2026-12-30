package com.acemusic.studio.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.R
import com.acemusic.studio.data.BeatBuildingBlock
import com.acemusic.studio.data.HipHopPreset
import com.acemusic.studio.data.SavedPrompt
import com.acemusic.studio.ui.components.HipHopBeatStudioDeck
import com.acemusic.studio.ui.components.StatusPillBadge
import com.acemusic.studio.ui.components.StudioPanel
import com.acemusic.studio.ui.components.StudioSegmentedControl
import com.acemusic.studio.ui.components.studioTextFieldColors
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary

@Composable
fun PromptsScreen(
    ui: MainUiState,
    onUsePrompt: (caption: String, lyrics: String, language: String) -> Unit,
    onDice: () -> Unit,
    onSavePrompt: (name: String, caption: String, lyrics: String, language: String, style: String) -> Unit,
    onUpdatePrompt: (id: String, name: String, caption: String, lyrics: String) -> Unit,
    onDeletePrompt: (id: String) -> Unit,
    onToggleBeatBlock: (BeatBuildingBlock) -> Unit,
    onApplyHipHopPreset: (HipHopPreset) -> Unit,
    onShuffleRecipe: (caption: String, bpm: Int) -> Unit,
    onApplyBpm: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf("lab") } // "lab", "examples", "mine"
    var query by remember { mutableStateOf("") }
    var selectedLang by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var editingPrompt by remember { mutableStateOf<SavedPrompt?>(null) }

    val languages = remember(ui.examples) {
        listOf("All") + ui.examples.map { it.language }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredExamples = remember(ui.examples, query, selectedLang) {
        ui.examples.filter { item ->
            val langOk = selectedLang == "All" || item.language.equals(selectedLang, ignoreCase = true)
            val q = query.trim()
            val queryOk = q.isEmpty() ||
                item.style.contains(q, true) ||
                item.family.contains(q, true) ||
                item.caption.contains(q, true) ||
                item.lyrics.contains(q, true)
            langOk && queryOk
        }
    }

    val filteredMine = remember(ui.savedPrompts, query) {
        val q = query.trim()
        ui.savedPrompts.filter { p ->
            q.isEmpty() ||
                p.name.contains(q, true) ||
                p.caption.contains(q, true) ||
                p.lyrics.contains(q, true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        // Editorial Creative Studio Banner
        StudioPanel(contentPadding = 0.dp, shadowElevation = 10.dp, glowColor = AccentAmber.copy(alpha = 0.25f)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                Image(
                    painter = painterResource(R.drawable.beat_lab_banner),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xF0090A0E), Color(0xBD090A0E), Color(0x44090A0E))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        StatusPillBadge(label = "CREATIVE STUDIO", color = AccentCoral, showDot = true)
                        Text(
                            text = "Sound Lab & Prompts",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = if (ui.examplesLoadedFromServer) "${ui.examples.size} examples · ${ui.savedPrompts.size} saved"
                            else "Hip-Hop Lab + curated starters",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.End) {
                        AssistChip(
                            onClick = onDice,
                            leadingIcon = { Icon(Icons.Filled.Casino, null, Modifier.size(15.dp), tint = AccentAmber) },
                            label = { Text("Dice", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xCC13141C)),
                            border = BorderStroke(0.75.dp, AccentAmber.copy(alpha = 0.4f))
                        )
                        AssistChip(
                            onClick = { showCreateDialog = true },
                            leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(15.dp), tint = AccentCoral) },
                            label = { Text("Save", color = TextPrimary, fontWeight = FontWeight.SemiBold) },
                            colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xCC13141C)),
                            border = BorderStroke(0.75.dp, AccentCoral.copy(alpha = 0.4f))
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        StudioSegmentedControl(
            options = listOf(
                "lab" to "Beat Lab",
                "examples" to "Examples (${ui.examples.size})",
                "mine" to "Saved (${ui.savedPrompts.size})"
            ),
            selectedKey = activeTab,
            onSelect = { activeTab = it },
            accentColor = AccentCoral
        )

        Spacer(Modifier.height(10.dp))

        when (activeTab) {
            "lab" -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 132.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        HipHopBeatStudioDeck(
                            currentCaption = ui.draft.caption,
                            currentBpm = ui.draft.bpm,
                            onToggleBlock = onToggleBeatBlock,
                            onApplyPreset = onApplyHipHopPreset,
                            onShuffleRecipe = onShuffleRecipe,
                            onApplyBpm = onApplyBpm,
                            initiallyExpanded = true
                        )
                    }
                    if (ui.draft.caption.isNotBlank()) {
                        item {
                            StudioPanel(glowColor = AccentEmerald.copy(alpha = 0.35f)) {
                                Text("Active Draft Preview", style = MaterialTheme.typography.labelLarge, color = AccentEmerald)
                                Text(
                                    text = ui.draft.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                                Button(
                                    onClick = { onUsePrompt(ui.draft.caption, ui.draft.lyrics, ui.draft.language) },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral)
                                ) {
                                    Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open in Create", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            "examples" -> {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search genre, instrument, mood, lyrics...") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Filled.Close, "Clear", tint = TextSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = studioTextFieldColors(container = StudioSurface)
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(languages) { lang ->
                        FilterChip(
                            selected = selectedLang == lang,
                            onClick = { selectedLang = lang },
                            label = { Text(lang.uppercase()) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AccentCoral.copy(alpha = 0.2f),
                                selectedLabelColor = TextPrimary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 132.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredExamples, key = { it.id }) { item ->
                        StudioPanel {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.style.ifBlank { item.family },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPillBadge(
                                    label = "${item.family} · ${item.language}".trim(' ', '·').uppercase(),
                                    color = AccentAmber
                                )
                            }
                            Text(
                                text = item.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.lyrics.isNotBlank()) {
                                StatusPillBadge(label = "INCLUDES LYRICS", color = AccentCoral)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onUsePrompt(
                                            item.caption,
                                            item.lyrics,
                                            item.language.takeUnless { it == "instrumental" }.orEmpty()
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text("Use in Create", fontWeight = FontWeight.SemiBold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onSavePrompt(
                                            item.style.ifBlank { item.family },
                                            item.caption,
                                            item.lyrics,
                                            item.language,
                                            item.style
                                        )
                                    },
                                    shape = RoundedCornerShape(11.dp),
                                    border = BorderStroke(1.dp, StudioBorder)
                                ) {
                                    Text("Bookmark", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search your saved prompts...") },
                    leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextSecondary, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = studioTextFieldColors(container = StudioSurface)
                )
                Spacer(Modifier.height(10.dp))
                if (filteredMine.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No saved prompts yet", color = TextPrimary, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Bookmark examples or tap Save to build your personal prompt vault.",
                            color = TextSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 132.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredMine, key = { it.id }) { p ->
                            StudioPanel {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { editingPrompt = p }) {
                                        Icon(Icons.Filled.Edit, "Edit", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onDeletePrompt(p.id) }) {
                                        Icon(Icons.Filled.Delete, "Delete", tint = AccentRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(
                                    text = p.caption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = { onUsePrompt(p.caption, p.lyrics, p.language) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentCoral),
                                    shape = RoundedCornerShape(11.dp)
                                ) {
                                    Text("Use in Create", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        PromptEditorDialog(
            title = "Save Prompt",
            initialName = "",
            initialCaption = ui.draft.caption,
            initialLyrics = ui.draft.lyrics,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, cap, lyr ->
                onSavePrompt(name, cap, lyr, ui.draft.language, "")
                showCreateDialog = false
            }
        )
    }

    editingPrompt?.let { p ->
        PromptEditorDialog(
            title = "Edit Saved Prompt",
            initialName = p.name,
            initialCaption = p.caption,
            initialLyrics = p.lyrics,
            onDismiss = { editingPrompt = null },
            onConfirm = { name, cap, lyr ->
                onUpdatePrompt(p.id, name, cap, lyr)
                editingPrompt = null
            }
        )
    }
}

@Composable
private fun PromptEditorDialog(
    title: String,
    initialName: String,
    initialCaption: String,
    initialLyrics: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, caption: String, lyrics: String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var caption by remember { mutableStateOf(initialCaption) }
    var lyrics by remember { mutableStateOf(initialLyrics) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text(title, color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = studioTextFieldColors()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Style / Prompt") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = studioTextFieldColors()
                )
                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it },
                    label = { Text("Lyrics (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = studioTextFieldColors()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, caption, lyrics) },
                enabled = caption.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentCoral)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
