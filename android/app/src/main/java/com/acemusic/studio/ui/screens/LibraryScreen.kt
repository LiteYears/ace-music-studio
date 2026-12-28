package com.acemusic.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.acemusic.studio.MainUiState
import com.acemusic.studio.data.DownloadTaskState
import com.acemusic.studio.data.RetakeRequest
import com.acemusic.studio.data.SongDetail
import com.acemusic.studio.data.SongItem
import com.acemusic.studio.player.AudioDownloader
import com.acemusic.studio.player.PlayerState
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
    var showCreateCollectionDialog by remember { mutableStateOf<String?>(null) } // "ws" or "pl"
    var pendingDeleteSong by remember { mutableStateOf<SongItem?>(null) }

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
                    text = "Library",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary
                )
                Text(
                    text = "${ui.songs.size} loaded · ${ui.downloadedMap.size} offline",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (ui.uploadingAudio) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onUploadClick) {
                        Icon(Icons.Filled.UploadFile, "Upload Audio", tint = AccentAmber)
                    }
                }
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Filled.Refresh, "Refresh Library", tint = TextPrimary)
                }
            }
        }

        // Download Progress Banner
        if (activeDownload != null) {
            Spacer(Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = StudioSurfaceHigh),
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StudioBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = when (activeDownload.status) {
                                "saved" -> "Saved: ${activeDownload.title}"
                                "failed" -> "Failed: ${activeDownload.error}"
                                else -> "Downloading ${activeDownload.format.uppercase()}: ${activeDownload.title}"
                            },
                            color = when (activeDownload.status) {
                                "saved" -> AccentEmerald
                                "failed" -> AccentRose
                                else -> AccentAmber
                            },
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onDismissDownload) {
                            Text("Hide", color = TextSecondary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (activeDownload.status == "downloading") {
                        val frac = activeDownload.progressFraction
                        if (frac != null) {
                            LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth().height(4.dp), color = AccentAmber)
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp), color = AccentAmber)
                        }
                        Text(
                            text = "${AudioDownloader.formatBytes(activeDownload.bytesRead)}" +
                                (activeDownload.totalBytes.takeIf { it > 0 }?.let { " / ${AudioDownloader.formatBytes(it)}" } ?: "") +
                                (activeDownload.speedBytesPerSec.takeIf { it > 0 }?.let { " · ${AudioDownloader.formatBytes(it)}/s" } ?: ""),
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = ui.libraryQuery,
            onValueChange = onQueryChange,
            placeholder = { Text("Search songs, prompts, comments...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = TextSecondary) },
            trailingIcon = {
                TextButton(onClick = onSearch) { Text("Go", color = AccentViolet) }
            },
            singleLine = true,
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                imeAction = androidx.compose.ui.text.input.ImeAction.Search
            ),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                onSearch = { onSearch() }
            ),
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

        Spacer(Modifier.height(8.dp))
        // Sort chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("newest" to "Newest", "oldest" to "Oldest", "liked" to "Liked").forEach { (k, label) ->
                FilterChip(
                    selected = ui.librarySort == k,
                    onClick = { onSortChange(k) },
                    label = { Text(label) }
                )
            }
        }

        // Workspaces & Playlists filter strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = ui.selectedWorkspace == null && ui.selectedPlaylist == null,
                onClick = { onSelectWorkspace(null) },
                label = { Text("All") }
            )
            ui.libraryMeta.workspaces.filter { it.id != "default" || it.name.isNotBlank() }.forEach { ws ->
                FilterChip(
                    selected = ui.selectedWorkspace == ws.id,
                    onClick = { onSelectWorkspace(ws.id) },
                    label = { Text("WS: ${ws.name.ifBlank { ws.id }}") }
                )
            }
            ui.libraryMeta.playlists.forEach { pl ->
                FilterChip(
                    selected = ui.selectedPlaylist == pl.id,
                    onClick = { onSelectPlaylist(pl.id) },
                    label = { Text("${pl.name} (${pl.songs.size})") }
                )
            }
            AssistChip(
                onClick = { showCreateCollectionDialog = "ws" },
                leadingIcon = { Icon(Icons.Filled.Add, null, Modifier.size(14.dp)) },
                label = { Text("Workspace") }
            )
            AssistChip(
                onClick = { showCreateCollectionDialog = "pl" },
                leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, Modifier.size(14.dp)) },
                label = { Text("Playlist") }
            )
        }

        ui.libraryError?.let { err ->
            Spacer(Modifier.height(6.dp))
            Text(err, color = AccentRose, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(Modifier.height(6.dp))
        if (ui.songs.isEmpty() && !ui.libraryLoading) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 60.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Filled.LibraryMusic, null, tint = TextSecondary, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(8.dp))
                Text("No songs found", color = TextPrimary, style = MaterialTheme.typography.titleMedium)
                Text("Generate a track in Create or upload an audio file.", color = TextSecondary, style = MaterialTheme.typography.bodySmall)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(ui.songs, key = { it.id }) { song ->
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

                if (ui.libraryHasMore) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            OutlinedButton(
                                onClick = onLoadMore,
                                enabled = !ui.libraryLoading,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                if (ui.libraryLoading) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text("Load more songs", color = TextPrimary)
                            }
                        }
                    }
                } else if (ui.libraryLoading) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = AccentViolet)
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
            title = { Text(if (kind == "ws") "New Workspace" else "New Playlist", color = TextPrimary) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (kind == "ws") onCreateWorkspace(name) else onCreatePlaylist(name)
                        showCreateCollectionDialog = null
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCollectionDialog = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    // Delete confirmation
    pendingDeleteSong?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSong = null },
            containerColor = StudioSurface,
            title = { Text("Delete song?", color = TextPrimary) },
            text = { Text("Permanently remove \"${song.title}\" from the server library and playlists?", color = TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteSong(song.id)
                        pendingDeleteSong = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentRose)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSong = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    // Song Detail / Studio Sheet
    ui.selectedSongDetail?.let { detail ->
        SongDetailSheet(
            detail = detail,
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
    Card(
        colors = CardDefaults.cardColors(containerColor = if (isCurrent) StudioSurfaceHigh else StudioSurface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(StudioBorder)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                if (!coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUrl,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Icon(Icons.Filled.MusicNote, null, tint = AccentViolet)
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(StudioBg.copy(alpha = 0.35f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = "Play",
                        tint = TextPrimary
                    )
                }
            }

            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = song.title.ifBlank { "Untitled" },
                        color = TextPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isOffline) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Filled.OfflinePin, "Offline", tint = AccentEmerald, modifier = Modifier.size(14.dp))
                    }
                }
                Text(
                    text = song.caption,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val statusColor = when (song.status) {
                    "complete" -> if (song.seconds > 0) AccentAmber else AccentEmerald
                    "stopped" -> AccentAmber
                    "failed" -> AccentRose
                    "running", "queued", "created" -> AccentViolet
                    else -> TextSecondary
                }
                Text(
                    text = buildString {
                        if (song.seconds > 0) append("${song.seconds.toInt()}s")
                        else append(song.status)
                        song.seed?.let { append(" · Seed $it") }
                    },
                    color = statusColor,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            IconButton(onClick = onLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Filled.ThumbUp,
                    "Like",
                    tint = if (song.rating == 1) AccentEmerald else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onDownload, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Filled.Download,
                    "Download",
                    tint = if (isOffline) AccentEmerald else TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onShare, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Share, "Share", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Filled.Delete, "Delete", tint = AccentRose.copy(alpha = 0.8f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongDetailSheet(
    detail: SongDetail,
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
        containerColor = StudioSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Song Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
                if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            }

            OutlinedTextField(
                value = titleInput,
                onValueChange = { titleInput = it },
                label = { Text("Title") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = commentInput,
                onValueChange = { commentInput = it },
                label = { Text("Note / Comment") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onSaveMeta(titleInput.trim(), commentInput.trim()) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
                ) { Text("Save Details") }
                IconButton(onClick = onLike) {
                    Icon(Icons.Filled.ThumbUp, "Like", tint = if (detail.rating == 1) AccentEmerald else TextSecondary)
                }
                IconButton(onClick = onDislike) {
                    Icon(Icons.Filled.ThumbDown, "Dislike", tint = if (detail.rating == -1) AccentRose else TextSecondary)
                }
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
                if (isOffline) MetaChip("Offline")
            }

            // Primary actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald)) {
                    Icon(Icons.Filled.PlayArrow, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Play")
                }
                OutlinedButton(onClick = { showFormatPicker = true }) {
                    Icon(Icons.Filled.Download, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Download")
                }
                OutlinedButton(onClick = onShare) {
                    Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                OutlinedButton(onClick = { showRetakeDialog = true }) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit / Retake")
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
                        label = { Text("Add to Playlist") }
                    )
                }
                AssistChip(
                    onClick = onFetchScore,
                    label = { Text(if (scoreLoading) "Loading..." else "View Score") }
                )
            }

            if (detail.caption.isNotBlank()) {
                Text("Prompt", style = MaterialTheme.typography.labelLarge, color = AccentAmber)
                Text(detail.caption, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }

            if (!score.isNullOrBlank()) {
                Text("ABC Score", style = MaterialTheme.typography.labelLarge, color = AccentViolet)
                Text(
                    text = score.take(1200),
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(StudioBg, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                )
            }

            TextButton(onClick = { showDeleteConfirm = true }) {
                Icon(Icons.Filled.Delete, null, tint = AccentRose, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Delete Song", color = AccentRose)
            }
        }
    }

    if (showFormatPicker) {
        AlertDialog(
            onDismissRequest = { showFormatPicker = false },
            containerColor = StudioSurface,
            title = { Text("Choose Download Format", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("mp3", "flac", "m4a", "opus", "ogg", "wav").forEach { fmt ->
                        OutlinedButton(
                            onClick = {
                                onDownloadFormat(fmt)
                                showFormatPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(fmt.uppercase(), color = TextPrimary)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFormatPicker = false }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    if (showPlaylistPicker) {
        AlertDialog(
            onDismissRequest = { showPlaylistPicker = false },
            containerColor = StudioSurface,
            title = { Text("Add to Playlist", color = TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    playlists.forEach { (id, name) ->
                        OutlinedButton(
                            onClick = {
                                onAddToPlaylist(id)
                                showPlaylistPicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(name, color = TextPrimary) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaylistPicker = false }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = StudioSurface,
            title = { Text("Delete song?", color = TextPrimary) },
            text = { Text("This cannot be undone.", color = TextSecondary) },
            confirmButton = {
                Button(onClick = {
                    showDeleteConfirm = false
                    onDelete()
                }, colors = ButtonDefaults.buttonColors(containerColor = AccentRose)) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel", color = TextSecondary) }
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
    var mode by remember { mutableStateOf("continue") } // continue, rewrite, insert, cut, vary
    var fromSec by remember { mutableStateOf("10") }
    var untilSec by remember { mutableStateOf("20") }
    var lengthSec by remember { mutableStateOf("10") }
    var strength by remember { mutableStateOf(0.7f) }
    var caption by remember { mutableStateOf("") }
    var lyrics by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = StudioSurface,
        title = { Text("Edit / Retake Song", color = TextPrimary) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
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
                    OutlinedTextField(
                        value = fromSec,
                        onValueChange = { fromSec = it },
                        label = { Text("From seconds (0..${maxSec.toInt()})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode == "rewrite" || mode == "cut") {
                    OutlinedTextField(
                        value = untilSec,
                        onValueChange = { untilSec = it },
                        label = { Text("Until seconds") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode == "rewrite" || mode == "insert") {
                    OutlinedTextField(
                        value = lengthSec,
                        onValueChange = { lengthSec = it },
                        label = { Text("New section length (sec)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (mode == "vary") {
                    Text("Variation strength: ${String.format("%.2f", strength)}", color = AccentAmber)
                    Slider(value = strength, onValueChange = { strength = it }, valueRange = 0.1f..1.0f)
                }
                if (mode != "cut") {
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it },
                        label = { Text("Override style (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lyrics,
                        onValueChange = { lyrics = it },
                        label = { Text("Override lyrics (optional)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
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
                colors = ButtonDefaults.buttonColors(containerColor = AccentViolet)
            ) { Text("Start") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun MetaChip(text: String) {
    Surface(shape = RoundedCornerShape(999.dp), color = StudioSurfaceHigh) {
        Text(text, color = TextSecondary, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
    }
}
