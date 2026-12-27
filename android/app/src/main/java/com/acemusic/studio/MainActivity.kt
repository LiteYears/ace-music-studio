package com.acemusic.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.util.UnstableApi
import com.acemusic.studio.ui.components.MiniPlayerBar
import com.acemusic.studio.ui.screens.ConnectScreen
import com.acemusic.studio.ui.screens.CreateScreen
import com.acemusic.studio.ui.screens.LibraryScreen
import com.acemusic.studio.ui.screens.PromptsScreen
import com.acemusic.studio.ui.theme.AceMusicTheme
import com.acemusic.studio.ui.theme.StudioBg
import com.acemusic.studio.ui.theme.StudioSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AceMusicTheme {
                AceMusicStudioApp()
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun AceMusicStudioApp(vm: MainViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val playerState by vm.playerState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearToast()
        }
    }

    Scaffold(
        containerColor = StudioBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Column {
                MiniPlayerBar(
                    playerState = playerState,
                    onTogglePlayPause = { vm.playerManager.togglePlayPause() },
                    onSeek = { vm.playerManager.seekToFraction(it) },
                    onClose = { vm.playerManager.stop() }
                )
                NavigationBar(containerColor = StudioSurface) {
                    AppTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            AppTab.CREATE -> Icons.Rounded.AutoAwesome
                            AppTab.LIBRARY -> Icons.Rounded.LibraryMusic
                            AppTab.PROMPTS -> Icons.Rounded.Lightbulb
                            AppTab.CONNECT -> Icons.Rounded.SettingsEthernet
                        }
                        NavigationBarItem(
                            selected = state.activeTab == tab,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.activeTab) {
                AppTab.CREATE -> CreateScreen(
                    state = state,
                    onCaptionChange = vm::updateCaption,
                    onLyricsChange = vm::updateLyrics,
                    onAppendTag = vm::appendLyricTag,
                    onAutoDurationChange = vm::updateAutoDuration,
                    onDurationChange = vm::updateDuration,
                    onWriteAbcChange = vm::updateWriteAbc,
                    onSeedChange = vm::updateSeed,
                    onBpmChange = vm::updateBpm,
                    onKeyChange = vm::updateKeyScale,
                    onLanguageChange = vm::updateLanguageCode,
                    onSamplerChange = vm::updateSampler,
                    onStepsChange = vm::updateSteps,
                    onGenerate = vm::generateSong,
                    onPause = vm::pauseGeneration,
                    onResume = vm::resumeGeneration,
                    onStop = vm::stopGeneration,
                    onDismissGeneration = vm::dismissGenerationCard,
                    onPlayGenerated = vm::playGeneratedSong,
                    onOpenConnect = { vm.selectTab(AppTab.CONNECT) }
                )

                AppTab.LIBRARY -> LibraryScreen(
                    state = state,
                    playerState = playerState,
                    coverUrlProvider = { song -> vm.api.coverUrl(song.id, song.coverPath) },
                    onQueryChange = vm::updateLibraryQuery,
                    onRefresh = vm::refreshLibrary,
                    onSortChange = vm::updateLibrarySort,
                    onPlay = vm::playSong,
                    onToggleLike = vm::toggleLike,
                    onDownload = vm::downloadSong,
                    onRetake = vm::retakeSong,
                    onViewScore = vm::viewScore,
                    onDelete = vm::deleteSong,
                    onDismissScore = vm::dismissScoreDialog
                )

                AppTab.PROMPTS -> PromptsScreen(
                    state = state,
                    onQueryChange = vm::updatePromptQuery,
                    onUsePrompt = vm::usePrompt
                )

                AppTab.CONNECT -> ConnectScreen(
                    state = state,
                    onServerUrlChange = vm::updateServerUrl,
                    onApiTokenChange = vm::updateApiToken,
                    onDownloadFormatChange = vm::updateDownloadFormat,
                    onTestAndSave = vm::saveAndTestConnection
                )
            }
        }
    }
}
