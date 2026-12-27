package com.acemusic.studio

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import com.acemusic.studio.api.AceMusicApi
import com.acemusic.studio.data.CreateSongRequest
import com.acemusic.studio.data.CuratedPrompts
import com.acemusic.studio.data.ExamplePrompt
import com.acemusic.studio.data.GenerationState
import com.acemusic.studio.data.ServerIdentity
import com.acemusic.studio.data.ServerInfo
import com.acemusic.studio.data.SettingsStore
import com.acemusic.studio.data.SongItem
import com.acemusic.studio.player.AudioPlayerManager
import com.acemusic.studio.player.PlayerState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class AppTab(val label: String) {
    CREATE("Create"),
    LIBRARY("Library"),
    PROMPTS("Prompts"),
    CONNECT("Connect")
}

data class MainUiState(
    val activeTab: AppTab = AppTab.CREATE,
    // Connection
    val serverUrl: String = "http://127.0.0.1:23765",
    val apiToken: String = "",
    val downloadFormat: String = "mp3",
    val isTestingConnection: Boolean = false,
    val isConnected: Boolean = false,
    val serverIdentity: ServerIdentity? = null,
    val serverInfo: ServerInfo? = null,
    val connectionError: String? = null,
    // Composer
    val caption: String = "",
    val lyrics: String = "",
    val autoDuration: Boolean = false,
    val durationSeconds: Float = 90f,
    val seedText: String = "",
    val writeAbc: Boolean = false,
    val bpmText: String = "",
    val keyScale: String = "",
    val languageCode: String = "",
    val sampler: String = "ab3",
    val stepsText: String = "15",
    // Generation
    val generation: GenerationState = GenerationState(),
    // Library
    val songs: List<SongItem> = emptyList(),
    val isLoadingLibrary: Boolean = false,
    val libraryQuery: String = "",
    val librarySort: String = "newest",
    val libraryError: String? = null,
    val scoreDialogTitle: String? = null,
    val scoreDialogAbc: String? = null,
    // Prompts
    val prompts: List<ExamplePrompt> = CuratedPrompts.starters,
    val promptQuery: String = "",
    val isUsingRemotePrompts: Boolean = false,
    // Feedback banner
    val toastMessage: String? = null
)

@OptIn(UnstableApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val settings = SettingsStore(application)
    val api = AceMusicApi(
        baseUrlProvider = { settings.serverUrl },
        tokenProvider = { settings.apiToken }
    )
    val playerManager = AudioPlayerManager(
        context = application,
        httpClient = api.httpClient,
        authHeadersProvider = { api.authHeaders() }
    )

    private val _uiState = MutableStateFlow(
        MainUiState(
            serverUrl = settings.serverUrl,
            apiToken = settings.apiToken,
            downloadFormat = settings.downloadFormat
        )
    )
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()
    val playerState: StateFlow<PlayerState> = playerManager.state

    private var pollJob: Job? = null

    init {
        testConnection(silent = true)
    }

    fun selectTab(tab: AppTab) {
        _uiState.value = _uiState.value.copy(activeTab = tab)
        if (tab == AppTab.LIBRARY && _uiState.value.isConnected && _uiState.value.songs.isEmpty()) {
            refreshLibrary()
        }
        if (tab == AppTab.PROMPTS && _uiState.value.isConnected && !_uiState.value.isUsingRemotePrompts) {
            loadRemotePrompts()
        }
    }

    fun updateServerUrl(url: String) {
        _uiState.value = _uiState.value.copy(serverUrl = url)
    }

    fun updateApiToken(token: String) {
        _uiState.value = _uiState.value.copy(apiToken = token)
    }

    fun updateDownloadFormat(format: String) {
        settings.downloadFormat = format
        _uiState.value = _uiState.value.copy(downloadFormat = format)
    }

    fun saveAndTestConnection() {
        val normalized = SettingsStore.normalizeUrl(_uiState.value.serverUrl)
        settings.serverUrl = normalized
        settings.apiToken = _uiState.value.apiToken
        _uiState.value = _uiState.value.copy(serverUrl = normalized)
        testConnection(silent = false)
    }

    fun testConnection(silent: Boolean = false) {
        viewModelScope.launch {
            if (!silent) {
                _uiState.value = _uiState.value.copy(isTestingConnection = true, connectionError = null)
            }
            try {
                val identity = api.getIdentity()
                val info = api.getInfo()
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    isConnected = true,
                    serverIdentity = identity,
                    serverInfo = info,
                    connectionError = null,
                    toastMessage = if (!silent) "Connected to ACE Music ${identity.version}" else null
                )
                refreshLibrary()
                loadRemotePrompts()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isTestingConnection = false,
                    isConnected = false,
                    serverIdentity = null,
                    serverInfo = null,
                    connectionError = if (!silent) (e.message ?: "Unable to reach server") else null
                )
            }
        }
    }

    fun updateCaption(text: String) {
        _uiState.value = _uiState.value.copy(caption = text)
    }

    fun updateLyrics(text: String) {
        _uiState.value = _uiState.value.copy(lyrics = text)
    }

    fun updateAutoDuration(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(autoDuration = enabled)
    }

    fun updateDuration(seconds: Float) {
        _uiState.value = _uiState.value.copy(durationSeconds = seconds)
    }

    fun updateSeed(text: String) {
        _uiState.value = _uiState.value.copy(seedText = text.filter { it.isDigit() || it == '-' })
    }

    fun updateWriteAbc(enabled: Boolean) {
        _uiState.value = _uiState.value.copy(writeAbc = enabled)
    }

    fun updateBpm(text: String) {
        _uiState.value = _uiState.value.copy(bpmText = text.filter { it.isDigit() })
    }

    fun updateKeyScale(text: String) {
        _uiState.value = _uiState.value.copy(keyScale = text)
    }

    fun updateLanguageCode(text: String) {
        _uiState.value = _uiState.value.copy(languageCode = text)
    }

    fun updateSampler(sampler: String) {
        _uiState.value = _uiState.value.copy(sampler = sampler)
    }

    fun updateSteps(text: String) {
        _uiState.value = _uiState.value.copy(stepsText = text.filter { it.isDigit() })
    }

    fun appendLyricTag(tag: String) {
        val current = _uiState.value.lyrics
        val prefix = if (current.isBlank() || current.endsWith("\n")) "" else "\n\n"
        _uiState.value = _uiState.value.copy(lyrics = "$current$prefix$tag\n")
    }

    fun usePrompt(prompt: ExamplePrompt) {
        _uiState.value = _uiState.value.copy(
            caption = prompt.caption,
            lyrics = prompt.lyrics,
            languageCode = if (prompt.language == "instrumental") "" else prompt.language,
            activeTab = AppTab.CREATE,
            toastMessage = "Loaded prompt: ${prompt.style.ifBlank { prompt.id }}"
        )
    }

    fun generateSong() {
        val s = _uiState.value
        val caption = s.caption.trim()
        if (caption.isEmpty()) {
            _uiState.value = s.copy(toastMessage = "Describe your song first!")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                generation = GenerationState(
                    title = caption.take(64),
                    status = "running",
                    stage = "starting",
                    targetDurationSeconds = if (s.autoDuration) null else s.durationSeconds.toDouble()
                )
            )
            try {
                val request = CreateSongRequest(
                    caption = caption,
                    lyrics = s.lyrics.trim(),
                    duration = if (s.autoDuration) null else s.durationSeconds.toDouble(),
                    seed = s.seedText.toLongOrNull(),
                    abc = s.writeAbc,
                    bpm = s.bpmText.toIntOrNull(),
                    keyscale = s.keyScale.trim().ifBlank { null },
                    language = s.languageCode.trim().ifBlank { null },
                    sampler = s.sampler.ifBlank { "ab3" },
                    steps = (s.stepsText.toIntOrNull() ?: 15).coerceIn(1, 50)
                )
                val (id, status) = api.createSession(request)
                _uiState.value = _uiState.value.copy(
                    isConnected = true,
                    generation = _uiState.value.generation.copy(
                        sessionId = id,
                        status = status,
                        stage = "queued"
                    )
                )
                startPolling(id)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    generation = _uiState.value.generation.copy(
                        status = "failed",
                        errorMessage = e.message ?: "Failed to start generation. Check Connect tab."
                    )
                )
            }
        }
    }

    private fun startPolling(sessionId: String) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var since = 0L
            while (isActive) {
                try {
                    val page = api.getEvents(sessionId, since)
                    var gen = _uiState.value.generation
                    for (ev in page.events) {
                        if (ev.seq > since) since = ev.seq
                        gen = gen.copy(
                            lastSeq = since,
                            elapsedSeconds = ev.elapsed ?: gen.elapsedSeconds
                        )
                        when (ev.event) {
                            "status" -> ev.status?.let { gen = gen.copy(status = it) }
                            "metadata" -> gen = gen.copy(
                                planBpm = ev.bpm ?: gen.planBpm,
                                planKey = ev.keyscale ?: gen.planKey,
                                targetDurationSeconds = ev.planDuration ?: gen.targetDurationSeconds
                            )
                            "lm_progress" -> gen = gen.copy(
                                stage = ev.stage ?: gen.stage,
                                tokens = ev.tokens ?: gen.tokens
                            )
                            "audio" -> ev.audioEndSample?.let { endSample ->
                                val sec = endSample.toDouble() / ev.sampleRate.coerceAtLeast(1)
                                gen = gen.copy(generatedAudioSeconds = sec)
                            }
                            "abc", "abc_final" -> ev.abcText?.let { gen = gen.copy(abcPreview = it) }
                            "error" -> gen = gen.copy(errorMessage = ev.message ?: "Generation error")
                        }
                    }

                    val prog = page.progress
                    val fraction = if (prog != null && prog.total != null && prog.total > 0) {
                        (prog.current.toFloat() / prog.total.toFloat()).coerceIn(0f, 1f)
                    } else if (gen.targetDurationSeconds != null && gen.targetDurationSeconds!! > 0.0) {
                        (gen.generatedAudioSeconds / gen.targetDurationSeconds!!).toFloat().coerceIn(0f, 1f)
                    } else null

                    gen = gen.copy(
                        status = page.status,
                        stage = prog?.stage?.ifBlank { gen.stage } ?: gen.stage,
                        progressFraction = fraction
                    )
                    _uiState.value = _uiState.value.copy(generation = gen)

                    if (page.status in setOf("complete", "stopped", "failed", "paused")) {
                        if (page.status == "complete" || page.status == "stopped") {
                            refreshLibrary()
                            if (page.status == "complete" && gen.generatedAudioSeconds > 0.0) {
                                _uiState.value = _uiState.value.copy(toastMessage = "Song ready! Tap Play to listen.")
                            }
                        }
                        break
                    }
                } catch (e: Exception) {
                    delay(2000)
                }
                delay(1200)
            }
        }
    }

    fun pauseGeneration() {
        val id = _uiState.value.generation.sessionId ?: return
        viewModelScope.launch {
            try { api.pauseSession(id) } catch (e: Exception) {
                showToast(e.message ?: "Pause failed")
            }
        }
    }

    fun resumeGeneration() {
        val id = _uiState.value.generation.sessionId ?: return
        viewModelScope.launch {
            try {
                api.resumeSession(id)
                startPolling(id)
            } catch (e: Exception) {
                showToast(e.message ?: "Resume failed")
            }
        }
    }

    fun stopGeneration() {
        val id = _uiState.value.generation.sessionId ?: return
        viewModelScope.launch {
            try { api.stopSession(id) } catch (e: Exception) {
                showToast(e.message ?: "Stop failed")
            }
        }
    }

    fun dismissGenerationCard() {
        if (!_uiState.value.generation.isActive) {
            _uiState.value = _uiState.value.copy(generation = GenerationState())
        }
    }

    fun playGeneratedSong() {
        val gen = _uiState.value.generation
        val id = gen.sessionId ?: return
        val url = api.audioUrl(id, _uiState.value.downloadFormat)
        playerManager.play(
            songId = id,
            title = gen.title.ifBlank { "Generated Song" },
            subtitle = "ACE Music V1 Flash",
            url = url
        )
    }

    fun playSong(song: SongItem) {
        val url = api.audioUrl(song.id, _uiState.value.downloadFormat)
        playerManager.play(
            songId = song.id,
            title = song.title,
            subtitle = song.caption.take(60),
            url = url
        )
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoadingLibrary = true, libraryError = null)
            try {
                val items = api.listSessions(
                    query = _uiState.value.libraryQuery,
                    sort = _uiState.value.librarySort
                )
                _uiState.value = _uiState.value.copy(
                    songs = items,
                    isLoadingLibrary = false,
                    isConnected = true
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoadingLibrary = false,
                    libraryError = e.message ?: "Could not load library"
                )
            }
        }
    }

    fun updateLibraryQuery(q: String) {
        _uiState.value = _uiState.value.copy(libraryQuery = q)
    }

    fun updateLibrarySort(sort: String) {
        _uiState.value = _uiState.value.copy(librarySort = sort)
        refreshLibrary()
    }

    fun toggleLike(song: SongItem) {
        val newRating = if (song.rating == 1) 0 else 1
        viewModelScope.launch {
            try {
                api.setRating(song.id, newRating)
                _uiState.value = _uiState.value.copy(
                    songs = _uiState.value.songs.map {
                        if (it.id == song.id) it.copy(rating = newRating) else it
                    }
                )
            } catch (e: Exception) {
                showToast(e.message ?: "Rating failed")
            }
        }
    }

    fun deleteSong(song: SongItem) {
        viewModelScope.launch {
            try {
                api.deleteSong(song.id)
                if (playerState.value.songId == song.id) {
                    playerManager.stop()
                }
                _uiState.value = _uiState.value.copy(
                    songs = _uiState.value.songs.filterNot { it.id == song.id },
                    toastMessage = "Deleted \"${song.title}\""
                )
            } catch (e: Exception) {
                showToast(e.message ?: "Delete failed")
            }
        }
    }

    fun retakeSong(song: SongItem) {
        val cutAt = (song.seconds / 2.0).coerceAtLeast(8.0)
        viewModelScope.launch {
            try {
                val (newId, status) = api.retakeSession(song.id, cutAt)
                _uiState.value = _uiState.value.copy(
                    activeTab = AppTab.CREATE,
                    generation = GenerationState(
                        sessionId = newId,
                        title = "Retake: ${song.title}".take(64),
                        status = status,
                        stage = "starting",
                        targetDurationSeconds = song.seconds
                    )
                )
                startPolling(newId)
            } catch (e: Exception) {
                showToast(e.message ?: "Retake failed")
            }
        }
    }

    fun viewScore(song: SongItem) {
        viewModelScope.launch {
            try {
                val abc = api.fetchScore(song.id)
                _uiState.value = _uiState.value.copy(
                    scoreDialogTitle = song.title,
                    scoreDialogAbc = abc.ifBlank { "No ABC score available for this song." }
                )
            } catch (e: Exception) {
                showToast(e.message ?: "Could not load score")
            }
        }
    }

    fun dismissScoreDialog() {
        _uiState.value = _uiState.value.copy(scoreDialogTitle = null, scoreDialogAbc = null)
    }

    fun downloadSong(song: SongItem) {
        try {
            val fmt = _uiState.value.downloadFormat
            val url = api.audioUrl(song.id, fmt)
            val safeName = song.title.replace(Regex("[^a-zA-Z0-9._-]+"), "_").take(48).ifBlank { song.id.take(8) }
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(song.title)
                .setDescription("Downloading from ACE Music V1 Flash")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_MUSIC, "$safeName.$fmt")
            val token = settings.apiToken
            if (token.isNotEmpty()) {
                request.addRequestHeader("Authorization", "Bearer $token")
            }
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.enqueue(request)
            showToast("Downloading $safeName.$fmt to Music folder")
        } catch (e: Exception) {
            showToast(e.message ?: "Download failed")
        }
    }

    fun updatePromptQuery(q: String) {
        _uiState.value = _uiState.value.copy(promptQuery = q)
    }

    private fun loadRemotePrompts() {
        viewModelScope.launch {
            try {
                val remote = api.fetchExamples()
                if (remote.isNotEmpty()) {
                    _uiState.value = _uiState.value.copy(
                        prompts = remote,
                        isUsingRemotePrompts = true
                    )
                }
            } catch (_: Exception) {
                // Keep curated offline starter prompts
            }
        }
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    private fun showToast(msg: String) {
        _uiState.value = _uiState.value.copy(toastMessage = msg)
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
        playerManager.release()
    }
}
