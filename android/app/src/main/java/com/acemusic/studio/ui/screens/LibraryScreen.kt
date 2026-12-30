package com.acemusic.studio.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.acemusic.studio.MainUiState
import com.acemusic.studio.R
import com.acemusic.studio.data.DownloadTaskState
import com.acemusic.studio.data.RetakeRequest
import com.acemusic.studio.data.SongDetail
import com.acemusic.studio.data.SongItem
import com.acemusic.studio.player.AudioDownloader
import com.acemusic.studio.player.PlayerState
import com.acemusic.studio.ui.components.AlbumArtwork
import com.acemusic.studio.ui.components.AnimatedEqualizer
import com.acemusic.studio.ui.components.AnimatedStudioProgressBar
import com.acemusic.studio.ui.components.StatusPillBadge
import com.acemusic.studio.ui.components.StudioButtonCompactShape
import com.acemusic.studio.ui.components.StudioButtonContentPadding
import com.acemusic.studio.ui.components.StudioButtonShape
import com.acemusic.studio.ui.components.StudioInputShape
import com.acemusic.studio.ui.components.StudioPanel
import com.acemusic.studio.ui.components.StudioPressable
import com.acemusic.studio.ui.components.StudioSearchFieldShape
import com.acemusic.studio.ui.components.StudioSegmentedControl
import com.acemusic.studio.ui.components.StudioTextAreaShape
import com.acemusic.studio.ui.components.StudioTextButtonContentPadding
import com.acemusic.studio.ui.components.TrackVisualState
import com.acemusic.studio.ui.components.classifyTrackState
import com.acemusic.studio.ui.components.studioButtonElevation
import com.acemusic.studio.ui.components.studioCircularIconButtonSurface
import com.acemusic.studio.ui.components.studioDangerButtonColors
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
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioSurface
import com.acemusic.studio.ui.theme.StudioSurfaceHigh
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary
import com.acemusic.studio.ui.theme.TextTertiary

@Composable
fun LibraryScreen(
    ui: MainUiState,
    playerState: PlayerState,
    activeDownload: DownloadTaskState?,
    coverUrlBuilder: (String, String?) -> String?,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    onSortChange: (String) -> Unit,
    onSelectWorkspace: (String?) -> Unit,
    onSelectPlaylist: (String?) -> Unit,
    onCreateWorkspace: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onAddSongToPlaylist: (playlistId: String, songId: String) -> Unit,
    onUploadClick: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onTogglePauseCurrent: () -> Unit,
    onDownloadSong: (id: String, title: String, format: String?) -> Unit,
    onShareSong: (id: String, title: String) -> Unit,
    onDismissDownload: () -> Unit,
    onRateSong: (id: String, rating: Int) -> Unit,
    onDeleteSong: (id: String) -> Unit,
    onOpenDetail: (SongItem) -> Unit,
    onCloseDetail: () -> Unit,
    onUpdateSongMeta: (id: String, title: String?, comment: String?, workspace: String?) -> Unit,
    onFetchScore: (id: String) -> Unit,
    onUseAsCover: (SongDetail) -> Unit,
    onReuseInputs: (SongDetail) -> Unit,
    onSavePromptFromDetail: (SongDetail) -> Unit,
    onRetake: (sourceId: String, sourceTitle: String, req: RetakeRequest, label: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateCollectionDialog by remember { mutableStateOf<String?>(null) }
    var pendingDeleteSong by remember { mutableStateOf<SongItem?>(null) }
    var stateFilter by remember { mutableStateOf("all") } // all, complete, unfinished, offline

    val counts = remember(ui.songs, ui.downloadedMap) {
        var complete = 0
        var unfinished = 0
        var offline = 0
        ui.songs.forEach { s ->
            val st = classifyTrackState(s.status, s.seconds)
            if (st == TrackVisualState.COMPLETE) complete++ else unfinished++
            if (ui.downloadedMap.containsKey(s.id)) offline++
        }
        Triple(complete, unfinished, offline)
    }

    val displayedSongs = remember(ui.songs, ui.downloadedMap, stateFilter) {
        when (stateFilter) {
            "complete" -> ui.songs.filter { classifyTrackState(it.status, it.seconds) == TrackVisualState.COMPLETE }
            "unfinished" -> ui.songs.filter { classifyTrackState(it.status, it.seconds) != TrackVisualState.COMPLETE }
            "offline" -> ui.songs.filter { ui.downloadedMap.containsKey(it.id) }
            else -> ui.songs
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        // Header Row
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
                    text = "Music Library",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "${counts.first} mastered · ${counts.second} unfinished · ${counts.third} offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ui.uploadingAudio) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = AccentAmber)
                } else {
                    val uploadInteraction = remember { MutableInteractionSource() }
                    IconButton(
                        onClick = onUploadClick,
                        interactionSource = uploadInteraction,
                        colors = studioIconButtonColors(contentColor = AccentAmber),
                        modifier = Modifier
                            .size(38.dp)
                            .studioCircularIconButtonSurface(
                                interactionSource = uploadInteraction,
                                accent = AccentAmber,
                                shadowElevation = 4.dp
                            )
                    ) {
                        Icon(Icons.Filled.UploadFile, "Upload Audio", modifier = Modifier.size(18.dp))
                    }
                }
                val libRefreshInteraction = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onRefresh,
                    interactionSource = libRefreshInteraction,
                    colors = studioIconButtonColors(contentColor = TextPrimary),
                    modifier = Modifier
                        .size(38.dp)
                        .studioCircularIconButtonSurface(
                            interactionSource = libRefreshInteraction,
                            shadowElevation = 4.dp
                        )
                ) {
                    Icon(Icons.Filled.Refresh, "Refresh Library", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Mini KPI Metrics Strip
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LibraryStatCard(
                label = "Completed",
                value = counts.first.toString(),
                accent = AccentEmerald,
                selected = stateFilter == "complete",
                onClick = { stateFilter = if (stateFilter == "complete") "all" else "complete" },
                modifier = Modifier.weight(1f)
            )
            LibraryStatCard(
                label = "Unfinished",
                value = counts.second.toString(),
                accent = AccentAmber,
                selected = stateFilter == "unfinished",
                onClick = { stateFilter = if (stateFilter == "unfinished") "all" else "unfinished" },
                modifier = Modifier.weight(1f)
            )
            LibraryStatCard(
                label = "Offline",
                value = counts.third.toString(),
                accent = AccentCoral,
                selected = stateFilter == "offline",
                onClick = { stateFilter = if (stateFilter == "offline") "all" else "offline" },
                modifier = Modifier.weight(1f)
            )
        }

        // Active Download Banner
        AnimatedVisibility(
            visible = activeDownload != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            activeDownload?.let { dl ->
                Spacer(Modifier.height(12.dp))
                val dlColor = when (dl.status) {
                    "saved" -> AccentEmerald
                    "failed" -> AccentRose
                    else -> AccentAmber
                }
                StudioPanel(
                    containerColor = StudioSurfaceHigh,
                    glowColor = dlColor.copy(alpha = 0.4f),
                    contentPadding = 14.dp,
                    verticalSpacing = 8.dp
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = when (dl.status) {
                                "saved" -> "Saved offline: ${dl.title}"
                                "failed" -> "Download failed: ${dl.error}"
                                else -> "Downloading ${dl.format.uppercase()} · ${dl.title}"
                            },
                            color = dlColor,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        TextButton(
                            onClick = onDismissDownload,
                            shape = StudioButtonCompactShape,
                            colors = studioTextButtonColors(TextSecondary),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text("Hide", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    if (dl.status == "downloading") {
                        AnimatedStudioProgressBar(
                            progress = dl.progressFraction,
                            color = AccentAmber,
                            secondaryColor = AccentCoral,
                            height = 5.dp,
                            shimmer = true
                        )
                        Text(
                            text = "${AudioDownloader.formatBytes(dl.bytesRead)}" +
                                (dl.totalBytes.takeIf { it > 0 }?.let { " / ${AudioDownloader.formatBytes(it)}" } ?: "") +
                                (dl.speedBytesPerSec.takeIf { it > 0 }?.let { " · ${AudioDownloader.formatBytes(it)}/s" } ?: ""),
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        val libSearchInteraction = remember { MutableInteractionSource() }
        OutlinedTextField(
            value = ui.libraryQuery,
            onValueChange = onQueryChange,
            interactionSource = libSearchInteraction,
            placeholder = {
                Text(
                    "Search tracks, prompts, styles, notes...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = { Icon(Icons.Filled.Search, null, modifier = Modifier.size(18.dp)) },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 4.dp)
                ) {
                    if (ui.libraryQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onQueryChange(""); onSearch() },
                            colors = studioIconButtonColors(contentColor = TextSecondary),
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Filled.Close, "Clear", modifier = Modifier.size(16.dp))
                        }
                    }
                    TextButton(
                        onClick = onSearch,
                        shape = StudioButtonCompactShape,
                        colors = studioTextButtonColors(AccentCoral),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Go", fontWeight = FontWeight.Bold) }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            shape = StudioSearchFieldShape,
            modifier = Modifier
                .fillMaxWidth()
                .studioInputFocusRing(
                    interactionSource = libSearchInteraction,
                    cornerRadius = 15.dp,
                    hasLabel = false
                ),
            colors = studioTextFieldColors(
                container = StudioSurface,
                isFilled = ui.libraryQuery.isNotBlank(),
                interactionSource = libSearchInteraction
            )
        )

        Spacer(Modifier.height(10.dp))
        StudioSegmentedControl(
            options = listOf("newest" to "Newest", "oldest" to "Oldest", "liked" to "Liked"),
            selectedKey = ui.librarySort,
            onSelect = onSortChange,
            accentColor = AccentCoral
        )

        // Workspaces & Playlists filter strip
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = ui.selectedWorkspace == null && ui.selectedPlaylist == null,
                onClick = { onSelectWorkspace(null) },
                label = { Text("All") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AccentCoral.copy(alpha = 0.2f),
                    selectedLabelColor = TextPrimary
                )
            )
            ui.libraryMeta.workspaces.filter { it.id != "default" || it.name.isNotBlank() }.forEach { ws ->
                FilterChip(
                    selected = ui.selectedWorkspace == ws.id,
                    onClick = { onSelectWorkspace(ws.id) },
                    label = { Text(ws.name.ifBlank { ws.id }) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentCoral.copy(alpha = 0.2f),
                        selectedLabelColor = TextPrimary
                    )
                )
            }
            ui.libraryMeta.playlists.forEach { pl ->
                FilterChip(
                    selected = ui.selectedPlaylist == pl.id,
                    onClick = { onSelectPlaylist(pl.id) },
                    label = { Text("${pl.name} (${pl.songs.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AccentAmber.copy(alpha = 0.2f),
                        selectedLabelColor = TextPrimary
                    )
                )
            }
            AssistChip(
                onClick = { showCreateCollectionDialog = "ws" },
                leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(14.dp), tint = AccentCoral) },
                label = { Text("Workspace", color = TextPrimary) },
                colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurface),
                border = BorderStroke(0.75.dp, StudioBorder)
            )
            AssistChip(
                onClick = { showCreateCollectionDialog = "pl" },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, Modifier.size(14.dp), tint = AccentAmber) },
                label = { Text("Playlist", color = TextPrimary) },
                colors = AssistChipDefaults.assistChipColors(containerColor = StudioSurface),
                border = BorderStroke(0.75.dp, StudioBorder)
            )
        }

        ui.libraryError?.let { err ->
            Spacer(Modifier.height(4.dp))
            StatusPillBadge(label = err, color = AccentAmber, showDot = true)
        }

        Spacer(Modifier.height(10.dp))
        if (displayedSongs.isEmpty() && !ui.libraryLoading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 36.dp, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .border(1.dp, StudioBorderLight.copy(alpha = 0.4f), RoundedCornerShape(32.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.library_vault_art),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (stateFilter == "all") "Your vault is empty" else "No $stateFilter tracks yet",
                    color = TextPrimary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (stateFilter == "all") "Generate a beat in Create or upload audio to begin building your catalog."
                    else "Tap the filter card above to view all tracks.",
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 2.dp, bottom = 140.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(displayedSongs, key = { it.id }) { song ->
                    val isCurrent = playerState.songId == song.id
                    val isOffline = ui.downloadedMap.containsKey(song.id)
                    SongCard(
                        song = song,
                        coverUrl = coverUrlBuilder(song.id, song.coverPath),
                        isCurrent = isCurrent,
                        isPlaying = isCurrent && playerState.isPlaying,
                        isOffline = isOffline,
                        onPlay = {
                            if (isCurrent) onTogglePauseCurrent() else onPlaySong(song)
                        },
                        onDownload = { onDownloadSong(song.id, song.title, null) },
                        onShare = { onShareSong(song.id, song.title) },
                        onLike = { onRateSong(song.id, 1) },
                        onDelete = { pendingDeleteSong = song },
                        onClick = { onOpenDetail(song) }
                    )
                }

                if (ui.libraryHasMore && stateFilter == "all") {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val loadMoreEnabled = !ui.libraryLoading
                            val loadMoreInteraction = remember { MutableInteractionSource() }
                            OutlinedButton(
                                onClick = onLoadMore,
                                enabled = loadMoreEnabled,
                                interactionSource = loadMoreInteraction,
                                shape = StudioButtonShape,
                                colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                                border = studioInteractiveBorder(
                                    enabled = loadMoreEnabled,
                                    interactionSource = loadMoreInteraction
                                ),
                                contentPadding = StudioButtonContentPadding
                            ) {
                                if (ui.libraryLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentCoral)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load more tracks", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                } else if (ui.libraryLoading) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AccentCoral)
                        }
                    }
                }
            }
        }
    }

    // Create Workspace / Playlist Dialog
    showCreateCollectionDialog?.let { kind ->
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCollectionDialog = null },
            containerColor = StudioSurface,
            title = { Text(if (kind == "ws") "New Workspace" else "New Playlist", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                val colNameInteraction = remember { MutableInteractionSource() }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    interactionSource = colNameInteraction,
                    label = { Text("Name") },
                    singleLine = true,
                    shape = StudioInputShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .studioInputFocusRing(
                            interactionSource = colNameInteraction,
                            cornerRadius = 14.dp,
                            hasLabel = true
                        ),
                    colors = studioTextFieldColors(
                        isFilled = name.isNotBlank(),
                        interactionSource = colNameInteraction
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (kind == "ws") onCreateWorkspace(name) else onCreatePlaylist(name)
                        showCreateCollectionDialog = null
                    },
                    enabled = name.isNotBlank(),
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation()
                ) { Text("Create", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateCollectionDialog = null },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }

    // Delete confirmation
    pendingDeleteSong?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSong = null },
            containerColor = StudioSurface,
            title = { Text("Delete track?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("Permanently remove \"${song.title}\" from the library and playlists?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSong(song.id)
                        pendingDeleteSong = null
                    },
                    shape = StudioButtonShape,
                    colors = studioDangerButtonColors(),
                    elevation = studioButtonElevation()
                ) { Text("Delete", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { pendingDeleteSong = null },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }

    // Song Detail / Studio Sheet
    ui.selectedSongDetail?.let { detail ->
        SongDetailSheet(
            detail = detail,
            coverUrl = coverUrlBuilder(detail.id, detail.coverPath),
            isOffline = ui.downloadedMap.containsKey(detail.id),
            loading = ui.songDetailLoading,
            score = ui.selectedSongScore,
            scoreLoading = ui.selectedSongScoreLoading,
            playlists = ui.libraryMeta.playlists.map { it.id to it.name },
            onDismiss = onCloseDetail,
            onPlay = {
                val item = ui.songs.firstOrNull { it.id == detail.id } ?: SongItem(
                    id = detail.id, title = detail.title, caption = detail.caption,
                    status = detail.status, seconds = detail.duration ?: 0.0,
                    seed = detail.seed, rating = detail.rating, workspace = detail.workspace,
                    comment = detail.comment, updated = 0.0, coverPath = detail.coverPath
                )
                onPlaySong(item)
            },
            onSaveMeta = { title, comment -> onUpdateSongMeta(detail.id, title, comment, null) },
            onLike = { onRateSong(detail.id, 1) },
            onDislike = { onRateSong(detail.id, -1) },
            onDownloadFormat = { fmt -> onDownloadSong(detail.id, detail.title, fmt) },
            onShare = { onShareSong(detail.id, detail.title) },
            onAddToPlaylist = { plId -> onAddSongToPlaylist(plId, detail.id) },
            onFetchScore = { onFetchScore(detail.id) },
            onUseAsCover = { onUseAsCover(detail) },
            onReuseInputs = { onReuseInputs(detail) },
            onSavePrompt = { onSavePromptFromDetail(detail) },
            onRetake = { req, label -> onRetake(detail.id, detail.title, req, label) },
            onDelete = {
                onDeleteSong(detail.id)
                onCloseDetail()
            }
        )
    }
}

@Composable
private fun LibraryStatCard(
    label: String,
    value: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.16f) else StudioSurface,
        border = BorderStroke(
            width = if (selected) 1.2.dp else 0.9.dp,
            color = if (selected) accent.copy(alpha = 0.65f) else StudioBorder
        ),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (selected) accent else TextPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) TextPrimary else TextSecondary
            )
        }
    }
}

@Composable
private fun SongCard(
    song: SongItem,
    coverUrl: String?,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isOffline: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onLike: () -> Unit,
    onDelete: () -> Unit,
    onClick: () -> Unit
) {
    val visualState = remember(song.status, song.seconds) {
        classifyTrackState(song.status, song.seconds)
    }
    val isPlayable = visualState == TrackVisualState.COMPLETE || visualState == TrackVisualState.PARTIAL_STOPPED

    val stateAccent = when (visualState) {
        TrackVisualState.COMPLETE -> if (isCurrent) AccentCoral else AccentEmerald
        TrackVisualState.GENERATING -> AccentCoral
        TrackVisualState.QUEUED -> AccentAmber
        TrackVisualState.PAUSED -> AccentAmber
        TrackVisualState.PARTIAL_STOPPED -> AccentAmber
        TrackVisualState.FAILED -> AccentRose
    }

    val stateLabel = when (visualState) {
        TrackVisualState.COMPLETE -> null
        TrackVisualState.GENERATING -> "GENERATING"
        TrackVisualState.QUEUED -> "QUEUED"
        TrackVisualState.PAUSED -> "PAUSED"
        TrackVisualState.PARTIAL_STOPPED -> "PARTIAL"
        TrackVisualState.FAILED -> if (song.status == "stopped") "STOPPED" else "FAILED"
    }

    val cardBg = when {
        isCurrent -> StudioSurfaceHigh
        visualState == TrackVisualState.COMPLETE -> StudioSurface
        else -> StudioSurfaceLow
    }

    val borderCol = when {
        isCurrent -> AccentCoral.copy(alpha = 0.65f)
        visualState == TrackVisualState.FAILED -> AccentRose.copy(alpha = 0.35f)
        visualState == TrackVisualState.GENERATING -> AccentCoral.copy(alpha = 0.45f)
        visualState != TrackVisualState.COMPLETE -> AccentAmber.copy(alpha = 0.30f)
        else -> StudioBorder
    }

    StudioPanel(
        containerColor = cardBg,
        borderColor = borderCol,
        glowColor = when {
            isCurrent -> AccentCoral.copy(alpha = 0.55f)
            visualState == TrackVisualState.GENERATING -> AccentCoral.copy(alpha = 0.35f)
            else -> null
        },
        shadowElevation = if (isCurrent) 10.dp else 4.dp,
        contentPadding = 14.dp,
        verticalSpacing = 10.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Album Artwork (completed) OR Distinct Unfinished Status Visual
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .then(if (isPlayable) Modifier.clickable(onClick = onPlay) else Modifier),
                contentAlignment = Alignment.Center
            ) {
                AlbumArtwork(
                    songId = song.id,
                    title = song.title,
                    caption = song.caption,
                    status = song.status,
                    seconds = song.seconds,
                    seed = song.seed,
                    coverUrl = coverUrl,
                    size = 62.dp,
                    cornerRadius = 15.dp,
                    showOverlayLabel = false
                )
                if (isPlayable) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(0xA607070A))
                            .border(0.75.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isPlaying) {
                            AnimatedEqualizer(
                                isPlaying = true,
                                color = AccentCoral,
                                modifier = Modifier.height(12.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play",
                                tint = TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = song.title.ifBlank { "Untitled Track" },
                        color = if (visualState == TrackVisualState.FAILED) TextPrimary.copy(alpha = 0.72f) else TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isOffline) {
                        Icon(
                            Icons.Filled.OfflinePin,
                            contentDescription = "Offline",
                            tint = AccentEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                Text(
                    text = song.caption.ifBlank { "No style description" },
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (stateLabel != null) {
                        StatusPillBadge(
                            label = stateLabel,
                            color = stateAccent,
                            showDot = true,
                            pulseDot = visualState == TrackVisualState.GENERATING
                        )
                    }
                    Text(
                        text = buildString {
                            if (song.seconds > 0.5) append(formatTrackDuration(song.seconds))
                            song.seed?.let {
                                if (isNotEmpty()) append(" · ")
                                append("#${it.toString().takeLast(6)}")
                            }
                        }.ifBlank { if (visualState == TrackVisualState.COMPLETE) "Mastered" else "In progress" },
                        color = if (visualState == TrackVisualState.COMPLETE) TextTertiary else stateAccent,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }

        // Animated progress shimmer strip for actively generating library items
        if (visualState == TrackVisualState.GENERATING) {
            AnimatedStudioProgressBar(
                progress = null,
                color = AccentCoral,
                secondaryColor = AccentAmber,
                height = 3.5.dp,
                shimmer = true
            )
        }

        // Clean bottom quick action strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onLike,
                    colors = studioIconButtonColors(
                        contentColor = if (song.rating == 1) AccentEmerald else TextSecondary,
                        containerColor = if (song.rating == 1) AccentEmerald.copy(alpha = 0.14f) else Color.Transparent
                    ),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.ThumbUp,
                        "Like",
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (isPlayable) {
                    IconButton(
                        onClick = onDownload,
                        colors = studioIconButtonColors(
                            contentColor = if (isOffline) AccentEmerald else TextSecondary,
                            containerColor = if (isOffline) AccentEmerald.copy(alpha = 0.14f) else Color.Transparent
                        ),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.Download,
                            "Download",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onShare,
                        colors = studioIconButtonColors(contentColor = TextSecondary),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            Icons.Filled.Share,
                            "Share",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlayable) {
                    Text(
                        text = if (isPlaying) "Playing" else "Tap to edit",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isPlaying) AccentCoral else TextTertiary
                    )
                    Spacer(Modifier.width(6.dp))
                }
                IconButton(
                    onClick = onDelete,
                    colors = studioIconButtonColors(contentColor = AccentRose.copy(alpha = 0.82f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        "Delete",
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun formatTrackDuration(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return if (m > 0) String.format("%d:%02d", m, s) else "${s}s"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongDetailSheet(
    detail: SongDetail,
    coverUrl: String?,
    isOffline: Boolean,
    loading: Boolean,
    score: String?,
    scoreLoading: Boolean,
    playlists: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
    onSaveMeta: (title: String, comment: String) -> Unit,
    onLike: () -> Unit,
    onDislike: () -> Unit,
    onDownloadFormat: (String) -> Unit,
    onShare: () -> Unit,
    onAddToPlaylist: (String) -> Unit,
    onFetchScore: () -> Unit,
    onUseAsCover: () -> Unit,
    onReuseInputs: () -> Unit,
    onSavePrompt: () -> Unit,
    onRetake: (RetakeRequest, String) -> Unit,
    onDelete: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var titleInput by remember(detail.id, detail.title) { mutableStateOf(detail.title) }
    var commentInput by remember(detail.id, detail.comment) { mutableStateOf(detail.comment) }
    var showRetakeDialog by remember { mutableStateOf(false) }
    var showFormatPicker by remember { mutableStateOf(false) }
    var showPlaylistPicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 4.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Artwork + Track Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AlbumArtwork(
                    songId = detail.id,
                    title = detail.title,
                    caption = detail.caption,
                    status = detail.status,
                    seconds = detail.duration ?: 0.0,
                    seed = detail.seed,
                    coverUrl = coverUrl,
                    size = 92.dp,
                    cornerRadius = 18.dp,
                    showOverlayLabel = false,
                    modifier = Modifier.shadow(12.dp, RoundedCornerShape(18.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Song Studio", style = MaterialTheme.typography.labelSmall, color = AccentCoral, fontWeight = FontWeight.Bold)
                    Text(
                        text = detail.title.ifBlank { "Untitled" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val st = classifyTrackState(detail.status, detail.duration ?: 0.0)
                    StatusPillBadge(
                        label = when (st) {
                            TrackVisualState.COMPLETE -> if (isOffline) "COMPLETE · OFFLINE" else "COMPLETE"
                            TrackVisualState.PARTIAL_STOPPED -> "PARTIAL"
                            TrackVisualState.GENERATING -> "GENERATING"
                            TrackVisualState.QUEUED -> "QUEUED"
                            TrackVisualState.PAUSED -> "PAUSED"
                            TrackVisualState.FAILED -> "FAILED"
                        },
                        color = when (st) {
                            TrackVisualState.COMPLETE -> AccentEmerald
                            TrackVisualState.FAILED -> AccentRose
                            TrackVisualState.GENERATING -> AccentCoral
                            else -> AccentAmber
                        }
                    )
                }
                if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentCoral)
            }

            // Metadata chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                detail.duration?.let { MetaChip("${it.toInt()}s") }
                detail.seed?.let { MetaChip("Seed $it") }
                detail.bpm?.let { MetaChip("$it BPM") }
                detail.keyscale?.let { MetaChip(it) }
                detail.sampler?.let { MetaChip(it.uppercase()) }
                detail.steps?.let { MetaChip("$it steps") }
            }

            // Primary actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val playInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = onPlay,
                    interactionSource = playInteraction,
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation(),
                    border = studioFilledButtonBorder(interactionSource = playInteraction),
                    contentPadding = StudioButtonContentPadding
                ) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Play", fontWeight = FontWeight.Bold)
                }
                val dlInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { showFormatPicker = true },
                    interactionSource = dlInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                    border = studioInteractiveBorder(interactionSource = dlInteraction),
                    contentPadding = StudioButtonContentPadding
                ) {
                    Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Download", fontWeight = FontWeight.SemiBold)
                }
                val shareInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = onShare,
                    interactionSource = shareInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                    border = studioInteractiveBorder(interactionSource = shareInteraction),
                    contentPadding = StudioButtonContentPadding
                ) {
                    Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Share", fontWeight = FontWeight.SemiBold)
                }
                val retakeInteraction = remember { MutableInteractionSource() }
                OutlinedButton(
                    onClick = { showRetakeDialog = true },
                    interactionSource = retakeInteraction,
                    shape = StudioButtonShape,
                    colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                    border = studioInteractiveBorder(interactionSource = retakeInteraction),
                    contentPadding = StudioButtonContentPadding
                ) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Retake", fontWeight = FontWeight.SemiBold)
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(onClick = onReuseInputs, label = { Text("Reuse Inputs") })
                AssistChip(onClick = onUseAsCover, label = { Text("Cover Song") })
                AssistChip(
                    onClick = onSavePrompt,
                    leadingIcon = { Icon(Icons.Filled.BookmarkAdd, null, Modifier.size(14.dp)) },
                    label = { Text("Save Prompt") }
                )
                if (playlists.isNotEmpty()) {
                    AssistChip(
                        onClick = { showPlaylistPicker = true },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, Modifier.size(14.dp)) },
                        label = { Text("Playlist") }
                    )
                }
                AssistChip(
                    onClick = onFetchScore,
                    label = { Text(if (scoreLoading) "Loading..." else "View Score") }
                )
            }

            val titleFieldInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                interactionSource = titleFieldInteraction,
                label = { Text("Title") },
                singleLine = true,
                shape = StudioInputShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = titleFieldInteraction,
                        cornerRadius = 14.dp,
                        hasLabel = true
                    ),
                colors = studioTextFieldColors(
                    isFilled = titleInput.isNotBlank(),
                    interactionSource = titleFieldInteraction
                )
            )
            val commentFieldInteraction = remember { MutableInteractionSource() }
            OutlinedTextField(
                value = commentInput,
                onValueChange = { commentInput = it },
                interactionSource = commentFieldInteraction,
                label = { Text("Note / Comment") },
                minLines = 2,
                maxLines = 4,
                shape = StudioTextAreaShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .studioInputFocusRing(
                        interactionSource = commentFieldInteraction,
                        cornerRadius = 16.dp,
                        hasLabel = true
                    ),
                colors = studioTextFieldColors(
                    isFilled = commentInput.isNotBlank(),
                    interactionSource = commentFieldInteraction
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                val saveDetailsInteraction = remember { MutableInteractionSource() }
                Button(
                    onClick = { onSaveMeta(titleInput.trim(), commentInput.trim()) },
                    interactionSource = saveDetailsInteraction,
                    shape = StudioButtonShape,
                    colors = studioPrimaryButtonColors(),
                    elevation = studioButtonElevation(),
                    border = studioFilledButtonBorder(interactionSource = saveDetailsInteraction),
                    contentPadding = StudioButtonContentPadding
                ) { Text("Save Details", fontWeight = FontWeight.SemiBold) }
                IconButton(
                    onClick = onLike,
                    colors = studioIconButtonColors(
                        contentColor = if (detail.rating == 1) AccentEmerald else TextSecondary,
                        containerColor = if (detail.rating == 1) AccentEmerald.copy(alpha = 0.14f) else Color.Transparent
                    )
                ) {
                    Icon(Icons.Filled.ThumbUp, "Like")
                }
                IconButton(
                    onClick = onDislike,
                    colors = studioIconButtonColors(
                        contentColor = if (detail.rating == -1) AccentRose else TextSecondary,
                        containerColor = if (detail.rating == -1) AccentRose.copy(alpha = 0.14f) else Color.Transparent
                    )
                ) {
                    Icon(Icons.Filled.ThumbDown, "Dislike")
                }
            }

            if (detail.caption.isNotBlank()) {
                Text("Prompt", style = MaterialTheme.typography.labelLarge, color = AccentAmber)
                Text(
                    text = detail.caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(StudioBg)
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                )
            }

            if (!score.isNullOrBlank()) {
                Text("ABC Score", style = MaterialTheme.typography.labelLarge, color = AccentCoral)
                Text(
                    text = score.take(1200),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBg, RoundedCornerShape(10.dp))
                        .border(0.75.dp, StudioBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp)
                )
            }

            TextButton(
                onClick = { showDeleteConfirm = true },
                shape = StudioButtonShape,
                colors = studioTextButtonColors(AccentRose),
                contentPadding = StudioTextButtonContentPadding
            ) {
                Icon(Icons.Filled.Delete, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete Track", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showFormatPicker) {
        AlertDialog(
            onDismissRequest = { showFormatPicker = false },
            containerColor = StudioSurface,
            title = { Text("Export Format", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("mp3", "flac", "m4a", "opus", "ogg", "wav").forEach { fmt ->
                        val fmtInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                onDownloadFormat(fmt)
                                showFormatPicker = false
                            },
                            interactionSource = fmtInteraction,
                            shape = StudioButtonShape,
                            colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                            border = studioInteractiveBorder(interactionSource = fmtInteraction),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) {
                            Text(fmt.uppercase(), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showFormatPicker = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Close") }
            }
        )
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = StudioSurface,
            title = { Text("Add to Playlist", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    playlists.forEach { (id, name) ->
                        val plInteraction = remember { MutableInteractionSource() }
                        OutlinedButton(
                            onClick = {
                                onAddToPlaylist(id)
                                showPlaylistPicker = false
                            },
                            interactionSource = plInteraction,
                            shape = StudioButtonShape,
                            colors = studioOutlinedButtonColors(contentColor = TextPrimary),
                            border = studioInteractiveBorder(interactionSource = plInteraction),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 44.dp)
                        ) { Text(name, fontWeight = FontWeight.Medium) }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showPlaylistPicker = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = StudioSurface,
            title = { Text("Delete track?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This action cannot be undone.", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    },
                    shape = StudioButtonShape,
                    colors = studioDangerButtonColors(),
                    elevation = studioButtonElevation()
                ) { Text("Delete", fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteConfirm = false },
                    shape = StudioButtonCompactShape,
                    colors = studioTextButtonColors(TextSecondary)
                ) { Text("Cancel") }
            }
        )
    }

    if (showRetakeDialog) {
        RetakeDialog(
            maxSec = (detail.duration ?: 60.0).coerceAtLeast(10.0),
            onDismiss = { showRetakeDialog = false },
            onSubmit = { req, label ->
                showRetakeDialog = false
                onRetake(req, label)
            }
        )
    }
}

@Composable
private fun RetakeDialog(
    maxSec: Double,
    onDismiss: () -> Unit,
    onSubmit: (RetakeRequest, String) -> Unit
) {
    var mode by remember { mutableStateOf("continue") }
    var fromSec by remember { mutableStateOf("10") }
    var untilSec by remember { mutableStateOf("20") }
    var lengthSec by remember { mutableStateOf("10") }
    var strength by remember { mutableStateOf(0.7f) }
    var caption by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Edit / Retake Track", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "continue" to "Continue",
                        "rewrite" to "Rewrite",
                        "insert" to "Insert",
                        "cut" to "Cut",
                        "vary" to "Vary"
                    ).forEach { (k, label) ->
                        FilterChip(selected = mode == k, onClick = { mode = k }, label = { Text(label) })
                    }
                }

                if (mode != "vary") {
                    val fromInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = fromSec,
                        onValueChange = { fromSec = it },
                        interactionSource = fromInteraction,
                        label = { Text("From seconds (0..${maxSec.toInt()})") },
                        singleLine = true,
                        shape = StudioInputShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = fromInteraction,
                                cornerRadius = 14.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            isFilled = fromSec.isNotBlank(),
                            interactionSource = fromInteraction
                        )
                    )
                }
                if (mode == "rewrite" || mode == "cut") {
                    val untilInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = untilSec,
                        onValueChange = { untilSec = it },
                        interactionSource = untilInteraction,
                        label = { Text("Until seconds") },
                        singleLine = true,
                        shape = StudioInputShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = untilInteraction,
                                cornerRadius = 14.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            isFilled = untilSec.isNotBlank(),
                            interactionSource = untilInteraction
                        )
                    )
                }
                if (mode == "rewrite" || mode == "insert") {
                    val lengthInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = lengthSec,
                        onValueChange = { lengthSec = it },
                        interactionSource = lengthInteraction,
                        label = { Text("New section length (sec)") },
                        singleLine = true,
                        shape = StudioInputShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = lengthInteraction,
                                cornerRadius = 14.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            isFilled = lengthSec.isNotBlank(),
                            interactionSource = lengthInteraction
                        )
                    )
                }
                if (mode == "vary") {
                    Text("Variation strength: ${String.format("%.2f", strength)}", color = AccentAmber)
                    Slider(
                        value = strength,
                        onValueChange = { strength = it },
                        valueRange = 0.1f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = TextPrimary, activeTrackColor = AccentCoral)
                    )
                }
                if (mode != "cut") {
                    val retakeCaptionInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        interactionSource = retakeCaptionInteraction,
                        label = { Text("Override style (optional)") },
                        shape = StudioTextAreaShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = retakeCaptionInteraction,
                                cornerRadius = 16.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            isFilled = caption.isNotBlank(),
                            interactionSource = retakeCaptionInteraction
                        )
                    )
                    val retakeLyricsInteraction = remember { MutableInteractionSource() }
                    OutlinedTextField(
                        value = lyrics,
                        onValueChange = { lyrics = it },
                        interactionSource = retakeLyricsInteraction,
                        label = { Text("Override lyrics (optional)") },
                        minLines = 2,
                        shape = StudioTextAreaShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .studioInputFocusRing(
                                interactionSource = retakeLyricsInteraction,
                                accent = AccentAmber,
                                cornerRadius = 16.dp,
                                hasLabel = true
                            ),
                        colors = studioTextFieldColors(
                            focusedBorder = AccentAmber,
                            isFilled = lyrics.isNotBlank(),
                            interactionSource = retakeLyricsInteraction
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val f = fromSec.toDoubleOrNull() ?: 10.0
                    val u = untilSec.toDoubleOrNull() ?: (f + 10.0)
                    val l = lengthSec.toDoubleOrNull()
                    val cap = caption.trim().takeIf { it.isNotBlank() }
                    val lyr = lyrics.trim().takeIf { it.isNotBlank() }
                    val req = when (mode) {
                        "continue" -> RetakeRequest(seconds = f, caption = cap, lyrics = lyr)
                        "rewrite" -> RetakeRequest(seconds = f, until = u, length = l, caption = cap, lyrics = lyr)
                        "insert" -> RetakeRequest(seconds = f, until = f, length = l ?: 10.0, caption = cap, lyrics = lyr)
                        "cut" -> RetakeRequest(seconds = f, until = u, length = 0.0)
                        else -> RetakeRequest(rerender = true, strength = strength.toDouble(), caption = cap, lyrics = lyr)
                    }
                    onSubmit(req, mode.replaceFirstChar { it.uppercase() })
                },
                shape = StudioButtonShape,
                colors = studioPrimaryButtonColors(),
                elevation = studioButtonElevation()
            ) { Text("Start", fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                shape = StudioButtonCompactShape,
                colors = studioTextButtonColors(TextSecondary)
            ) { Text("Cancel") }
        }
    )
}

@Composable
private fun MetaChip(text: String) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = StudioSurfaceHigh,
        border = BorderStroke(0.75.dp, StudioBorder)
    ) {
        Text(
            text,
            color = TextSecondary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
