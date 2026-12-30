package com.acemusic.studio.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.R
import com.acemusic.studio.data.BeatBlockCategory
import com.acemusic.studio.data.BeatBuildingBlock
import com.acemusic.studio.data.HipHopPreset
import com.acemusic.studio.data.HipHopStudioData
import com.acemusic.studio.ui.theme.AccentAmber
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AccentEmerald
import com.acemusic.studio.ui.theme.AccentRose
import com.acemusic.studio.ui.theme.StudioBorder
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceHighest
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import com.acemusic.studio.ui.theme.TextTertiary

/**
 * Interactive, searchable Hip-Hop Beat Studio deck with:
 * - Visual editorial banner (`beat_lab_banner`)
 * - One-tap full curated beat presets (with BPM/Key/Duration auto-apply)
 * - Searchable building-block chips across 9 categories (Subgenres, Drums, 808/Bass,
 *   Instruments, Sound Combos, FX Chains, Mixing Styles, Moods, Creative Keywords)
 * - Active ingredient count & instant Beat Recipe Shuffler
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HipHopBeatStudioDeck(
    currentCaption: String,
    currentBpm: String,
    onToggleBlock: (BeatBuildingBlock) -> Unit,
    onApplyPreset: (HipHopPreset) -> Unit,
    onShuffleRecipe: (caption: String, bpm: Int) -> Unit,
    onApplyBpm: (Int) -> Unit,
    initiallyExpanded: Boolean = true,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<BeatBlockCategory?>(null) } // null = All
    var deckMode by remember { mutableStateOf("blocks") } // "blocks" or "presets"

    val activeBlocks = remember(currentCaption) {
        HipHopStudioData.blocks.filter { HipHopStudioData.isBlockActive(currentCaption, it) }
    }

    val filteredBlocks = remember(searchQuery, selectedCategory) {
        val q = searchQuery.trim().lowercase()
        HipHopStudioData.blocks.filter { block ->
            val catOk = selectedCategory == null || block.category == selectedCategory
            val qOk = q.isEmpty() ||
                block.label.lowercase().contains(q) ||
                block.promptPhrase.lowercase().contains(q) ||
                block.category.label.lowercase().contains(q) ||
                block.tags.any { it.lowercase().contains(q) }
            catOk && qOk
        }
    }

    val filteredPresets = remember(searchQuery) {
        val q = searchQuery.trim().lowercase()
        HipHopStudioData.presets.filter { p ->
            q.isEmpty() ||
                p.title.lowercase().contains(q) ||
                p.subgenre.lowercase().contains(q) ||
                p.mood.lowercase().contains(q) ||
                p.caption.lowercase().contains(q)
        }
    }

    val visibleBlocks = remember(filteredBlocks, searchQuery, selectedCategory) {
        if (searchQuery.isNotBlank() || selectedCategory != null) filteredBlocks
        else filteredBlocks.take(28)
    }

    StudioPanel(
        modifier = modifier.animateContentSize(animationSpec = tween(280)),
        contentPadding = 0.dp,
        verticalSpacing = 0.dp,
        shadowElevation = 10.dp,
        glowColor = AccentCoral.copy(alpha = 0.32f)
    ) {
        // Editorial Artwork Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
                .clickable { expanded = !expanded }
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
                            colors = listOf(
                                Color(0xEE0B0C11),
                                Color(0xCC0D0E14),
                                Color(0x550D0E14)
                            )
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
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPillBadge(
                            label = "BEAT LAB",
                            color = AccentAmber,
                            showDot = true
                        )
                        if (activeBlocks.isNotEmpty()) {
                            StatusPillBadge(
                                label = "${activeBlocks.size} active",
                                color = AccentCoral
                            )
                        }
                    }
                    Text(
                        text = "Hip-Hop Beat Builder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "${HipHopStudioData.blocks.size} blocks · ${HipHopStudioData.presets.size} recipes",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shuffleIconInteraction = remember { MutableInteractionSource() }
                    val shuffleIconBorder = studioInteractiveBorder(
                        enabled = true,
                        accent = AccentAmber,
                        interactionSource = shuffleIconInteraction,
                        defaultAlpha = 0.52f
                    )
                    Surface(
                        shape = CircleShape,
                        color = StudioSurfaceHigh.copy(alpha = 0.90f),
                        border = shuffleIconBorder,
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = shuffleIconInteraction,
                                indication = ripple(color = AccentAmber.copy(alpha = 0.28f))
                            ) {
                                val (cap, bpm) = HipHopStudioData.shuffleRecipe()
                                onShuffleRecipe(cap, bpm)
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Casino,
                                contentDescription = "Shuffle hip-hop recipe",
                                tint = AccentAmber,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = StudioSurfaceHigh.copy(alpha = 0.90f),
                        border = BorderStroke(1.dp, StudioBorderLight.copy(alpha = 0.58f)),
                        shadowElevation = 3.dp,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = if (expanded) "Collapse" else "Expand",
                                tint = TextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically(tween(240)) + fadeIn(tween(200)),
            exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Mode Switch: Building Blocks vs Curated Recipes
                StudioSegmentedControl(
                    options = listOf(
                        "blocks" to "Building Blocks (${HipHopStudioData.blocks.size})",
                        "presets" to "Full Recipes (${HipHopStudioData.presets.size})"
                    ),
                    selectedKey = deckMode,
                    onSelect = { deckMode = it },
                    accentColor = AccentCoral
                )

                // Search bar
                val searchInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    interactionSource = searchInteraction,
                    placeholder = {
                        Text(
                            if (deckMode == "blocks") "Search 808, boom bap, Rhodes, vinyl, drill..."
                            else "Search preset, mood, subgenre...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { searchQuery = "" },
                                colors = studioIconButtonColors(contentColor = TextSecondary),
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(Icons.Filled.Close, "Clear search", modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = StudioSearchFieldShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = searchInteraction,
                            cornerRadius = 15.dp,
                            hasLabel = false
                        ),
                    colors = studioTextFieldColors(
                        container = StudioSurfaceLow,
                        isFilled = searchQuery.isNotBlank(),
                        interactionSource = searchInteraction
                    )
                )

                if (deckMode == "blocks") {
                    // Active Building Blocks Summary Strip
                    if (activeBlocks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "In mix:",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                            activeBlocks.forEach { block ->
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = AccentCoral.copy(alpha = 0.2f),
                                    border = BorderStroke(0.75.dp, AccentCoral.copy(alpha = 0.55f)),
                                    modifier = Modifier.clickable { onToggleBlock(block) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = block.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Icon(
                                            Icons.Filled.Close,
                                            contentDescription = "Remove",
                                            tint = AccentCoral,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Category Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryChip(
                            label = "All",
                            selected = selectedCategory == null,
                            accent = AccentCoral,
                            onClick = { selectedCategory = null }
                        )
                        BeatBlockCategory.entries.forEach { cat ->
                            val catAccent = categoryAccent(cat)
                            CategoryChip(
                                label = cat.shortLabel,
                                selected = selectedCategory == cat,
                                accent = catAccent,
                                onClick = {
                                    selectedCategory = if (selectedCategory == cat) null else cat
                                }
                            )
                        }
                    }

                    // Building Block Chips Grid
                    if (filteredBlocks.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No building blocks match \"$searchQuery\"",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            visibleBlocks.forEach { block ->
                                val active = HipHopStudioData.isBlockActive(currentCaption, block)
                                val catColor = categoryAccent(block.category)
                                val bg by animateColorAsState(
                                    targetValue = if (active) catColor.copy(alpha = 0.22f) else StudioSurfaceHigh,
                                    animationSpec = tween(180),
                                    label = "chipBg"
                                )
                                val border by animateColorAsState(
                                    targetValue = if (active) catColor.copy(alpha = 0.7f) else StudioBorder,
                                    animationSpec = tween(180),
                                    label = "chipBorder"
                                )
                                Surface(
                                    shape = RoundedCornerShape(11.dp),
                                    color = bg,
                                    border = BorderStroke(0.9.dp, border),
                                    modifier = Modifier.clickable {
                                        onToggleBlock(block)
                                        if (!active && block.suggestedBpm != null && currentBpm.isBlank()) {
                                            onApplyBpm(block.suggestedBpm)
                                        }
                                    }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        if (active) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = null,
                                                tint = catColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(catColor.copy(alpha = 0.75f))
                                            )
                                        }
                                        Text(
                                            text = block.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (active) TextPrimary else TextPrimary.copy(alpha = 0.88f),
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                        )
                                        if (block.suggestedBpm != null) {
                                            Text(
                                                text = "${block.suggestedBpm}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextTertiary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (filteredBlocks.size > visibleBlocks.size) {
                            TextButton(
                                onClick = { selectedCategory = BeatBlockCategory.SUBGENRE },
                                shape = StudioButtonCompactShape,
                                colors = studioTextButtonColors(AccentAmber),
                                contentPadding = StudioTextButtonContentPadding,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    "Pick a category or search to browse all ${filteredBlocks.size} blocks",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    // Bottom action bar: Shuffle Recipe
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val randomRecipeInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                val (cap, bpm) = HipHopStudioData.shuffleRecipe()
                                onShuffleRecipe(cap, bpm)
                            },
                            interactionSource = randomRecipeInteraction,
                            shape = StudioButtonShape,
                            colors = studioOutlinedButtonColors(
                                contentColor = TextPrimary,
                                containerColor = AccentAmber.copy(alpha = 0.08f)
                            ),
                            border = studioInteractiveBorder(
                                enabled = true,
                                accent = AccentAmber,
                                interactionSource = randomRecipeInteraction,
                                defaultAlpha = 0.50f
                            ),
                            contentPadding = StudioButtonContentPadding,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Casino, null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Random Hip-Hop Recipe", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                } else {
                    // Curated Full Beat Presets Horizontal Cards
                    if (filteredPresets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "No recipes match \"$searchQuery\"",
                                color = TextSecondary,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            filteredPresets.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { preset ->
                                        BeatPresetTile(
                                            preset = preset,
                                            onClick = { onApplyPreset(preset) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryChip(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else StudioSurfaceLow,
        border = BorderStroke(0.9.dp, if (selected) accent.copy(alpha = 0.65f) else StudioBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) TextPrimary else TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun BeatPresetTile(
    preset: HipHopPreset,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when (preset.accentIndex % 4) {
        0 -> AccentCoral
        1 -> AccentAmber
        2 -> AccentEmerald
        else -> AccentRose
    }
    StudioPressable(onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(15.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.16f),
                            StudioSurfaceHigh,
                            StudioSurfaceLow
                        )
                    )
                )
                .border(0.9.dp, accent.copy(alpha = 0.30f), RoundedCornerShape(15.dp))
                .clickable(onClick = onClick)
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = preset.subgenre.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp)
                    )
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = accent.copy(alpha = 0.85f),
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.mood,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiniMetaPill("${preset.bpm} BPM")
                    MiniMetaPill(preset.key.replace(" minor", "m").replace(" major", "M"))
                }
            }
        }
    }
}

@Composable
private fun MiniMetaPill(text: String) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(StudioSurfaceHighest.copy(alpha = 0.8f))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = TextPrimary.copy(alpha = 0.86f),
            fontWeight = FontWeight.Medium
        )
    }
}

private fun categoryAccent(cat: BeatBlockCategory): Color = when (cat) {
    BeatBlockCategory.SUBGENRE -> AccentCoral
    BeatBlockCategory.DRUMS -> AccentAmber
    BeatBlockCategory.BASS -> AccentRose
    BeatBlockCategory.INSTRUMENT -> AccentEmerald
    BeatBlockCategory.COMBO -> Color(0xFFFF9676)
    BeatBlockCategory.EFFECT -> Color(0xFF7CA7F5)
    BeatBlockCategory.MIX -> Color(0xFFAAB2C9)
    BeatBlockCategory.MOOD -> Color(0xFFD68CE8)
    BeatBlockCategory.KEYWORD -> Color(0xFF42CFC0)
}
