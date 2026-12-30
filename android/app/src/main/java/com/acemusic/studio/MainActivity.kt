package com.acemusic.studio

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import coil.Coil
import coil.ImageLoader
import com.acemusic.studio.ui.components.MiniPlayerBar
import com.acemusic.studio.ui.components.NowPlayingSheet
import com.acemusic.studio.ui.screens.ConnectScreen
import com.acemusic.studio.ui.screens.CreateScreen
import com.acemusic.studio.ui.screens.LibraryScreen
import com.acemusic.studio.ui.screens.PromptsScreen
import com.acemusic.studio.ui.theme.AccentCoral
import com.acemusic.studio.ui.theme.AceMusicTheme
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioBorderLight
import com.acemusic.studio.ui.theme.StudioSurfaceLow
import com.acemusic.studio.ui.theme.TextPrimary
import com.acemusic.studio.ui.theme.TextSecondary

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Match system bars to the deep matte obsidian studio chrome.
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.parseColor("#08080C")
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.parseColor("#0E0F15")
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        // Share pooled OkHttpClient with auth headers so tunnel cover images load cleanly.
        val imageClient = viewModel.api.httpClient.newBuilder()
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                viewModel.api.authHeaders().forEach { (k, v) -> builder.header(k, v) }
                chain.proceed(builder.build())
            }
            .build()
        Coil.setImageLoader(
            ImageLoader.Builder(this)
                .okHttpClient(imageClient)
                .crossfade(true)
                .build()
        )

        setContent {
            AceMusicTheme {
                val ui by viewModel.ui.collectAsState()
                val playerState by viewModel.playerState.collectAsState()
                val activeDownload by viewModel.activeDownload.collectAsState()
                val snackbarHostState = remember { SnackbarHostState() }
                var showExpandedPlayer by remember { mutableStateOf(false) }

                val audioPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) viewModel.uploadAudio(uri)
                }

                val notifPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { _ -> }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val granted = ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                        if (!granted) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                    viewModel.messages.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                Scaffold(
                    containerColor = StudioBg,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        Column(
                            modifier = Modifier.background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, StudioBg.copy(alpha = 0.92f), StudioSurfaceLow)
                                )
                            )
                        ) {
                            MiniPlayerBar(
                                state = playerState,
                                onTogglePlay = viewModel.player::togglePlayPause,
                                onSeekStart = { viewModel.player.setSeeking(true) },
                                onSeekPreview = viewModel.player::previewSeek,
                                onSeekCommit = viewModel.player::seekTo,
                                onExpand = { showExpandedPlayer = true },
                                onClose = viewModel.player::stop,
                                onRetry = viewModel.player::retry,
                                onStreamFallback = viewModel.player::playOnlineFallback
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(0.8.dp)
                                    .background(StudioBorderLight.copy(alpha = 0.4f))
                            )
                            NavigationBar(
                                containerColor = StudioSurfaceLow,
                                tonalElevation = 0.dp
                            ) {
                                val items = listOf(
                                    Triple(0, "Create", Icons.Filled.AutoAwesome),
                                    Triple(1, "Library", Icons.Filled.LibraryMusic),
                                    Triple(2, "Studio", Icons.Filled.Explore),
                                    Triple(3, "Connect", Icons.Filled.SettingsEthernet)
                                )
                                items.forEach { (index, label, icon) ->
                                    val isSelected = ui.selectedTab == index
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = { viewModel.selectTab(index) },
                                        icon = {
                                            if (index == 0 && ui.generation.isActive) {
                                                BadgedBox(badge = { Badge(containerColor = AccentCoral) }) {
                                                    Icon(icon, contentDescription = label)
                                                }
                                            } else {
                                                Icon(icon, contentDescription = label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                label,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = AccentCoral,
                                            selectedTextColor = TextPrimary,
                                            indicatorColor = AccentCoral.copy(alpha = 0.16f),
                                            unselectedIconColor = TextSecondary,
                                            unselectedTextColor = TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color(0xFF0E0E15),
                                        StudioBg,
                                        StudioBg
                                    )
                                )
                            )
                            .padding(padding)
                    ) {
                        AnimatedContent(
                            targetState = ui.selectedTab,
                            transitionSpec = {
                                (fadeIn(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) +
                                    slideInVertically(tween(240, easing = androidx.compose.animation.core.FastOutSlowInEasing)) { it / 32 }) togetherWith
                                    fadeOut(tween(160, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                            },
                            label = "tabTransition"
                        ) { tab ->
                            when (tab) {
                                0 -> CreateScreen(
                                    ui = ui,
                                    activeDownload = activeDownload,
                                    onUpdateDraft = viewModel::updateDraft,
                                    onRandomizeSeed = viewModel::randomizeSeed,
                                    onResetAdvanced = viewModel::resetAdvancedOptions,
                                    onDice = { viewModel.pickRandomPrompt(jumpToCreate = false) },
                                    onSavePrompt = viewModel::savePrompt,
                                    onExportJson = viewModel::exportDraftJson,
                                    onImportJson = viewModel::importDraftJson,
                                    onPreviewPlan = viewModel::previewPlan,
                                    onClearPlan = viewModel::clearPlanPreview,
                                    onClearCover = viewModel::clearCoverScore,
                                    onToggleAutoDownload = viewModel::setAutoDownload,
                                    onToggleAutoPlay = viewModel::setAutoPlay,
                                    onGenerate = viewModel::startGeneration,
                                    onPause = viewModel::pauseGeneration,
                                    onResume = viewModel::resumeGeneration,
                                    onStop = viewModel::stopGeneration,
                                    onPlayGenerated = { id, title ->
                                        viewModel.playSong(
                                            songId = id,
                                            title = title,
                                            caption = ui.draft.caption,
                                            status = ui.generation.status.ifBlank { "complete" },
                                            seed = ui.generation.resolvedSeed
                                        )
                                    },
                                    onDownloadGenerated = { id, title -> viewModel.downloadSong(id, title) },
                                    onShareGenerated = viewModel::shareSong,
                                    onOpenConnect = { viewModel.selectTab(3) },
                                    onSwitchSpaceMode = viewModel::switchSpaceMode,
                                    onRefreshQuota = { viewModel.refreshQuota(showToast = true) },
                                    onToggleBeatBlock = viewModel::toggleBeatBlock,
                                    onApplyHipHopPreset = viewModel::applyHipHopPreset
                                )

                                1 -> LibraryScreen(
                                    ui = ui,
                                    playerState = playerState,
                                    activeDownload = activeDownload,
                                    coverUrlBuilder = { id, path -> viewModel.api.coverUrl(id, path) },
                                    onQueryChange = viewModel::setLibraryQuery,
                                    onSearch = { viewModel.refreshLibrary(reset = true) },
                                    onSortChange = viewModel::setLibrarySort,
                                    onSelectWorkspace = viewModel::selectWorkspaceFilter,
                                    onSelectPlaylist = viewModel::selectPlaylistFilter,
                                    onCreateWorkspace = viewModel::createWorkspace,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onAddSongToPlaylist = viewModel::addSongToPlaylist,
                                    onUploadClick = { audioPicker.launch("audio/*") },
                                    onRefresh = {
                                        viewModel.refreshLibrary(reset = true)
                                        viewModel.refreshLibraryMeta()
                                    },
                                    onLoadMore = viewModel::loadMoreSongs,
                                    onPlaySong = { song ->
                                        viewModel.playSong(
                                            songId = song.id,
                                            title = song.title,
                                            coverPath = song.coverPath,
                                            caption = song.caption,
                                            status = song.status,
                                            seed = song.seed
                                        )
                                    },
                                    onTogglePauseCurrent = viewModel.player::togglePlayPause,
                                    onDownloadSong = { id, title, fmt -> viewModel.downloadSong(id, title, fmt) },
                                    onShareSong = viewModel::shareSong,
                                    onDismissDownload = viewModel::dismissDownloadBanner,
                                    onRateSong = viewModel::toggleRating,
                                    onDeleteSong = viewModel::deleteSong,
                                    onOpenDetail = viewModel::openSongDetail,
                                    onCloseDetail = viewModel::closeSongDetail,
                                    onUpdateSongMeta = viewModel::updateSongMeta,
                                    onFetchScore = viewModel::fetchScoreForDetail,
                                    onUseAsCover = viewModel::useDetailAsCover,
                                    onReuseInputs = viewModel::reuseInputsFromDetail,
                                    onSavePromptFromDetail = { detail ->
                                        viewModel.savePrompt(detail.title, detail.caption, detail.lyrics, detail.language.orEmpty(), "")
                                    },
                                    onRetake = viewModel::startRetake
                                )

                                2 -> PromptsScreen(
                                    ui = ui,
                                    onUsePrompt = { cap, lyr, lang -> viewModel.applyPrompt(cap, lyr, lang, jumpToCreate = true) },
                                    onDice = { viewModel.pickRandomPrompt(jumpToCreate = true) },
                                    onSavePrompt = viewModel::savePrompt,
                                    onUpdatePrompt = viewModel::updateSavedPrompt,
                                    onDeletePrompt = viewModel::deleteSavedPrompt,
                                    onToggleBeatBlock = viewModel::toggleBeatBlock,
                                    onApplyHipHopPreset = { preset ->
                                        viewModel.applyHipHopPreset(preset)
                                        viewModel.selectTab(0)
                                    },
                                    onShuffleRecipe = { caption, bpm ->
                                        viewModel.updateDraft { it.copy(caption = caption, bpm = bpm.toString()) }
                                        viewModel.selectTab(0)
                                    },
                                    onApplyBpm = { bpm ->
                                        viewModel.updateDraft { it.copy(bpm = bpm.toString()) }
                                    }
                                )

                                else -> ConnectScreen(
                                    ui = ui,
                                    onSaveAndConnect = viewModel::saveConnection,
                                    onSelectFormat = viewModel::setDownloadFormat,
                                    onToggleAutoDownload = viewModel::setAutoDownload,
                                    onToggleAutoPlay = viewModel::setAutoPlay,
                                    onTogglePreferOffline = viewModel::setPreferOffline,
                                    onWakeServer = viewModel::wakeServer,
                                    onRefreshLogs = viewModel::refreshLogs,
                                    onUpdateHfToken = viewModel::updateHfToken,
                                    onSwitchSpaceMode = viewModel::switchSpaceMode,
                                    onRefreshQuota = { viewModel.refreshQuota(showToast = true) }
                                )
                            }
                        }
                    }
                }

                if (showExpandedPlayer && playerState.songId != null) {
                    val activeId = playerState.songId!!
                    val rating = ui.songs.firstOrNull { it.id == activeId }?.rating ?: 0
                    NowPlayingSheet(
                        state = playerState,
                        rating = rating,
                        onDismiss = { showExpandedPlayer = false },
                        onTogglePlay = viewModel.player::togglePlayPause,
                        onPrev = viewModel.player::playPrev,
                        onNext = viewModel.player::playNext,
                        onSkipBack = { viewModel.player.skipBy(-10_000L) },
                        onSkipForward = { viewModel.player.skipBy(10_000L) },
                        onSeekStart = { viewModel.player.setSeeking(true) },
                        onSeekPreview = viewModel.player::previewSeek,
                        onSeekCommit = viewModel.player::seekTo,
                        onCycleRepeat = viewModel.player::cycleRepeatMode,
                        onCycleSpeed = viewModel.player::cycleSpeed,
                        onRetry = viewModel.player::retry,
                        onStreamFallback = viewModel.player::playOnlineFallback,
                        onLike = { viewModel.toggleRating(activeId, 1) },
                        onDislike = { viewModel.toggleRating(activeId, -1) },
                        onDownload = { viewModel.downloadSong(activeId, playerState.title) },
                        onShare = { viewModel.shareSong(activeId, playerState.title) }
                    )
                }
            }
        }
    }
}
