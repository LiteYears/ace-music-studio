package com.acemusic.studio.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.data.SavedPrompt
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.AccentViolet
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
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
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Examples, 1 = Mine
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
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Prompts",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = if (ui.examplesLoadedFromServer) "${ui.examples.size} examples · ${ui.savedPrompts.size} saved"
                    else "Curated starters · connect for 200+ prompts",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = onDice,
                    leadingIcon = { Icon(Icons.Filled.Casino, null, modifier = Modifier.size(16.dp), tint = AccentAmber) },
                    label = { Text("Dice", color = TextPrimary) }
                )
                AssistChip(
                    onClick = { showCreateDialog = true },
                    leadingIcon = { Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp), tint = AccentViolet) },
                    label = { Text("Save", color = TextPrimary) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        TabRow(
            selectedTabIndex = activeTab,
            containerColor = StudioSurface,
            contentColor = AccentViolet
        ) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Examples (${ui.examples.size})") }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = { Text("Mine (${ui.savedPrompts.size})") }
            )
        }

        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search genre, instrument, mood, lyrics...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentViolet,
                unfocusedBorderColor = StudioBorder,
                focusedContainerColor = StudioSurface,
                unfocusedContainerColor = StudioSurface,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            )
        )

        if (activeTab == 0) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(languages) { lang ->
                    FilterChip(
                        selected = selectedLang == lang,
                        onClick = { selectedLang = lang },
                        label = { Text(lang.uppercase()) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredExamples, key = { it.id }) { item ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = StudioSurface),
                        shape = RoundedCornerShape(18.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.style.ifBlank { item.family },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    color = StudioSurfaceHigh,
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = "${item.family} · ${item.language}".trim(' ', '·'),
                                        color = AccentAmber,
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = item.caption,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (item.lyrics.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Includes lyrics",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentViolet
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onUsePrompt(
                                            item.caption,
                                            item.lyrics,
                                            item.language.takeUnless { it == "instrumental" }.orEmpty()
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Use in Create")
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
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Bookmark", color = TextPrimary)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            Spacer(Modifier.height(8.dp))
            if (filteredMine.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 48.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No saved prompts yet", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Bookmark examples or tap Save to build your personal prompt bank.",
                        color = TextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredMine, key = { it.id }) { p ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StudioSurface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = p.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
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
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    onClick = { onUsePrompt(p.caption, p.lyrics, p.language) },
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Use in Create")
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
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    label = { Text("Style / Prompt") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = lyrics,
                    onValueChange = { lyrics = it },
                    label = { Text("Lyrics (optional)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, caption, lyrics) },
                enabled = caption.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
