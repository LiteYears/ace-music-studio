package com.acemusic.studio

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.acemusic.studio.api.AceMusicApi
import com.acemusic.studio.data.ConnectionHealth
import com.acemusic.studio.data.CreateSongRequest
import com.acemusic.studio.data.CuratedPrompts
import com.acemusic.studio.data.DownloadTaskState
import com.acemusic.studio.data.ExamplePrompt
import com.acemusic.studio.data.ExportFormat
import com.acemusic.studio.data.GenerationState
import com.acemusic.studio.data.HfTokenStatus
import com.acemusic.studio.data.LibraryMeta
import com.acemusic.studio.data.LocalLibraryDb
import com.acemusic.studio.data.PlanPreview
import com.acemusic.studio.data.RetakeRequest
import com.acemusic.studio.data.SamplingConfig
import com.acemusic.studio.data.SavedPrompt
import com.acemusic.studio.data.ServerIdentity
import com.acemusic.studio.data.ServerInfo
import com.acemusic.studio.data.ServerLogLine
import com.acemusic.studio.data.SettingsStore
import com.acemusic.studio.data.SongDetail
import com.acemusic.studio.data.SongItem
import com.acemusic.studio.player.AudioDownloader
import com.acemusic.studio.player.AudioPlayerManager
import com.acemusic.studio.player.PlayerState
import com.acemusic.studio.player.QueueTrack
import com.acemusic.studio.worker.JobMonitorWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

data class StudioDraft(
    val caption: String = "",
    val lyrics: String = "",
    val mode: String = "audio", // audio, score_audio, score_only
    val durationSeconds: Int? = 60,
    val maxDurationSeconds: String = "",
    val seed: String = "",
    val bpm: String = "",
    val keyscale: String = "",
    val timesignature: String = "",
    val language: String = "",
    val sampler: String = "ab3",
    val steps: String = "15",
    val cfgScale: String = "",
    val redo: String = "",
    val streaming: Boolean = false,
    val batch: Int = 1,
    val planCaption: String = "",
    val planCaptionPrompt: Boolean = false,
    val musicTemp: String = "",
    val musicTopK: String = "",
    val musicTopP: String = "",
    val musicPenalty: String = "",
    val coverScore: String? = null,
    val coverSourceTitle: String? = null,
    val coverOctaves: Int = 0,
    val coverSemitones: Int = 0
)

data class MainUiState(
    val serverUrl: String = "",
    val recentUrls: List<String> = emptyList(),
    val apiToken: String = "",
    val downloadFormat: String = "mp3",
    val autoDownloadOnComplete: Boolean = true,
    val autoPlayOnComplete: Boolean = false,
    val preferOfflinePlayback: Boolean = true,
    val streamingEnabled: Boolean = false,
    val health: ConnectionHealth = ConnectionHealth(),
    val identity: ServerIdentity? = null,
    val serverInfo: ServerInfo? = null,
    val exportFormats: List<ExportFormat> = emptyList(),
    val serverLogs: List<ServerLogLine> = emptyList(),
    val logsLoading: Boolean = false,
    val logsErrorsOnly: Boolean = false,
    val hfTokenStatus: HfTokenStatus? = null,
    val hfTokenUpdating: Boolean = false,
    val spaceMode: String = "bf16",
    val spaceModeSwitching: Boolean = false,
    val draft: StudioDraft = StudioDraft(),
    val planPreview: PlanPreview? = null,
    val planLoading: Boolean = false,
    val generation: GenerationState = GenerationState(),
    val songs: List<SongItem> = emptyList(),
    val libraryLoading: Boolean = false,
    val libraryHasMore: Boolean = false,
    val libraryOffset: Int = 0,
    val libraryError: String? = null,
    val libraryQuery: String = "",
    val librarySort: String = "newest",
    val libraryMeta: LibraryMeta = LibraryMeta(),
    val selectedWorkspace: String? = null,
    val selectedPlaylist: String? = null,
    val uploadingAudio: Boolean = false,
    val selectedSongDetail: SongDetail? = null,
    val songDetailLoading: Boolean = false,
    val selectedSongScore: String? = null,
    val selectedSongScoreLoading: Boolean = false,
    val downloadedMap: Map<String, String> = emptyMap(),
    val examples: List<ExamplePrompt> = CuratedPrompts.starters,
    val examplesLoadedFromServer: Boolean = false,
    val savedPrompts: List<SavedPrompt> = emptyList(),
    val promptsLoading: Boolean = false,
    val selectedTab: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    val settings = SettingsStore(application)
    private val localDb = LocalLibraryDb(application)

    val api = AceMusicApi(
        baseUrlProvider = { settings.serverUrl },
        tokenProvider = { settings.apiToken }
    )

    val downloader = AudioDownloader(application, api)

    val player = AudioPlayerManager(application) { api.authHeaders() }
    val playerState: StateFlow<PlayerState> = player.state
    val activeDownload: StateFlow<DownloadTaskState?> = downloader.activeDownload

    private val _ui = MutableStateFlow(
        MainUiState(
            serverUrl = settings.serverUrl,
            recentUrls = settings.recentUrls,
            apiToken = settings.apiToken,
            downloadFormat = settings.downloadFormat,
            autoDownloadOnComplete = settings.autoDownloadOnComplete,
            autoPlayOnComplete = settings.autoPlayOnComplete,
            preferOfflinePlayback = settings.preferOfflinePlayback,
            streamingEnabled = settings.streamingEnabled,
            draft = StudioDraft(streaming = settings.streamingEnabled),
            downloadedMap = settings.getDownloadedMap(),
            songs = runCatching { localDb.getSongs() }.getOrDefault(emptyList())
        )
    )
    val ui: StateFlow<MainUiState> = _ui.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var pollJob: Job? = null
    private var healthJob: Job? = null
    private var planPollJob: Job? = null
    private var downloadJob: Job? = null
    private var lastAutoDownloadedId: String? = null
    private val appLogBuffer = ArrayDeque<ServerLogLine>()
    private val logTimeFmt = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)

    private fun logEvent(message: String, isError: Boolean = false) {
        val ts = synchronized(logTimeFmt) { logTimeFmt.format(java.util.Date()) }
        val entry = ServerLogLine(text = "[$ts APP] $message", isError = isError)
        synchronized(appLogBuffer) {
            appLogBuffer.addLast(entry)
            while (appLogBuffer.size > 80) {
                appLogBuffer.removeFirst()
            }
        }
    }

    init {
        val cachedCount = _ui.value.songs.size
        logEvent("App started (v${BuildConfig.VERSION_NAME}) · cached=$cachedCount · server=${settings.serverUrl.ifBlank { "<empty>" }}")
        if (settings.serverUrl.isNotBlank()) {
            connectAndSync(showToast = false)
        }
        startHealthLoop()
    }

    private fun emitMessage(text: String) {
        logEvent("UI: $text", isError = text.contains("fail", true) || text.contains("error", true) || text.contains("exceed", true))
        _messages.tryEmit(text)
    }

    fun selectTab(index: Int) {
        _ui.update { it.copy(selectedTab = index) }
        if (index == 1 && _ui.value.health.isReachable && _ui.value.songs.isEmpty()) {
            refreshLibrary(reset = true)
            refreshLibraryMeta()
        } else if (index == 2 && _ui.value.health.isReachable) {
            if (!_ui.value.examplesLoadedFromServer) loadExamples()
            loadSavedPrompts()
        }
    }

    // ---- Preferences & Connection ----

    fun setDownloadFormat(format: String) {
        settings.downloadFormat = format
        _ui.update { it.copy(downloadFormat = format) }
        emitMessage("Audio format set to ${format.uppercase()}")
    }

    fun setAutoDownload(enabled: Boolean) {
        settings.autoDownloadOnComplete = enabled
        _ui.update { it.copy(autoDownloadOnComplete = enabled) }
    }

    fun setAutoPlay(enabled: Boolean) {
        settings.autoPlayOnComplete = enabled
        _ui.update { it.copy(autoPlayOnComplete = enabled) }
    }

    fun setPreferOffline(enabled: Boolean) {
        settings.preferOfflinePlayback = enabled
        _ui.update { it.copy(preferOfflinePlayback = enabled) }
    }

    fun saveConnection(url: String, token: String) {
        settings.serverUrl = url
        settings.apiToken = token
        _ui.update {
            it.copy(
                serverUrl = settings.serverUrl,
                recentUrls = settings.recentUrls,
                apiToken = settings.apiToken
            )
        }
        connectAndSync(showToast = true)
    }

    fun connectAndSync(showToast: Boolean = true) {
        viewModelScope.launch {
            _ui.update {
                it.copy(health = it.health.copy(status = "connecting", error = null))
            }
            val startMs = SystemClock.elapsedRealtime()
            try {
                val id = api.getIdentity(maxAttempts = 2)
                val info = api.getInfo(maxAttempts = 2)
                val rtt = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                val resolvedStatus = mapServerHealthStatus(info)
                _ui.update {
                    it.copy(
                        identity = id,
                        serverInfo = info,
                        spaceMode = info.spaceMode,
                        health = ConnectionHealth(
                            status = resolvedStatus,
                            latencyMs = rtt,
                            lastCheckedMs = System.currentTimeMillis(),
                            consecutiveFailures = 0,
                            error = if (info.readiness == "failed") "Server warmup failed — check server logs." else null
                        )
                    )
                }
                val quotaNote = info.quotaRemainingSec?.let { " · quota=${it}/${info.quotaDailyLimitSec ?: 300}s" }.orEmpty()
                logEvent("Connected: status=$resolvedStatus rtt=${rtt}ms lm=${info.lmBackend}$quotaNote")
                if (showToast) {
                    val label = when (resolvedStatus) {
                        "ready" -> "Ready (${rtt}ms)"
                        "busy" -> "Busy generating (${rtt}ms)"
                        "warming" -> "Server is warming up models..."
                        "cold" -> "Server is cold — tap Wake Models."
                        "failed" -> "Reached tunnel, but server reported readiness=failed."
                        else -> "Connected ($resolvedStatus)"
                    }
                    emitMessage(label)
                }

                // Parallel metadata sync
                launch { loadExportFormats() }
                launch { refreshLibraryMeta() }
                launch { refreshLibrary(reset = true) }
                launch { loadExamples() }
                launch { loadSavedPrompts() }
                launch { loadHfTokenStatus() }

                // Auto-attach to an active running or queued job if we're idle locally
                val activeId = info.current ?: info.running.firstOrNull() ?: info.queued.firstOrNull()
                if (activeId != null && !_ui.value.generation.isActive && _ui.value.generation.sessionId != activeId) {
                    attachToSession(activeId)
                }
            } catch (e: Exception) {
                logEvent("Connect failed: ${e.message ?: "Unable to connect"}", isError = true)
                _ui.update {
                    it.copy(
                        health = it.health.copy(
                            status = "offline",
                            lastCheckedMs = System.currentTimeMillis(),
                            consecutiveFailures = it.health.consecutiveFailures + 1,
                            error = e.message ?: "Unable to connect"
                        )
                    )
                }
                if (showToast) emitMessage(e.message ?: "Connection failed")
            }
        }
    }

    private fun startHealthLoop() {
        healthJob?.cancel()
        healthJob = viewModelScope.launch {
            while (true) {
                val intervalMs = when {
                    _ui.value.health.status == "warming" -> 5_000L
                    _ui.value.generation.isActive -> 12_000L
                    _ui.value.health.isReachable -> 18_000L
                    else -> 25_000L
                }
                delay(intervalMs)
                if (settings.serverUrl.isBlank()) continue
                try {
                    val startMs = SystemClock.elapsedRealtime()
                    val info = api.getInfo(maxAttempts = 1)
                    val rtt = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                    val status = mapServerHealthStatus(info)
                    _ui.update {
                        it.copy(
                            serverInfo = info,
                            health = ConnectionHealth(
                                status = status,
                                latencyMs = rtt,
                                lastCheckedMs = System.currentTimeMillis(),
                                consecutiveFailures = 0,
                                error = if (info.readiness == "failed") "Server model warmup failed." else null
                            )
                        )
                    }
                    // Auto-attach if server started generating or has a queued job
                    val activeId = info.current ?: info.running.firstOrNull() ?: info.queued.firstOrNull()
                    if (activeId != null && !_ui.value.generation.isActive && _ui.value.generation.sessionId != activeId) {
                        attachToSession(activeId)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _ui.update {
                        val fails = it.health.consecutiveFailures + 1
                        it.copy(
                            health = it.health.copy(
                                status = if (fails >= 2) "offline" else it.health.status,
                                lastCheckedMs = System.currentTimeMillis(),
                                consecutiveFailures = fails,
                                error = e.message
                            )
                        )
                    }
                }
            }
        }
    }

    private fun mapServerHealthStatus(info: ServerInfo): String = when {
        info.readiness == "failed" -> "failed"
        info.readiness == "warming" -> "warming"
        info.readiness == "cold" -> "cold"
        info.busy || info.running.isNotEmpty() -> "busy"
        info.readiness == "ready" -> "ready"
        else -> info.readiness.ifBlank { "ready" }
    }

    fun wakeServer() {
        viewModelScope.launch {
            try {
                api.wakeModel()
                emitMessage("Waking server models...")
                delay(1000L)
                connectAndSync(showToast = false)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Wake request failed")
            }
        }
    }

    private suspend fun loadExportFormats() {
        try {
            val formats = api.getExportFormats()
            if (formats.isNotEmpty()) {
                _ui.update { it.copy(exportFormats = formats) }
                val currentFmt = _ui.value.downloadFormat
                if (formats.none { it.id == currentFmt && it.available }) {
                    val fallback = formats.firstOrNull { it.available }?.id
                    if (fallback != null) {
                        settings.downloadFormat = fallback
                        _ui.update { it.copy(downloadFormat = fallback) }
                    }
                }
            }
        } catch (_: Exception) {
            // Keep default formats list
        }
    }

    fun refreshLogs(errorsOnly: Boolean = _ui.value.logsErrorsOnly) {
        viewModelScope.launch {
            _ui.update { it.copy(logsLoading = true, logsErrorsOnly = errorsOnly) }
            val localLines = synchronized(appLogBuffer) {
                appLogBuffer.filter { !errorsOnly || it.isError }
            }
            val remoteLines = try {
                api.fetchLogs(errorsOnly)
            } catch (e: Exception) {
                logEvent("Fetch server logs failed: ${e.message}", isError = true)
                listOf(ServerLogLine("[SERVER] Logs unavailable: ${e.message}", true))
            }
            val combined = buildList {
                if (localLines.isNotEmpty()) {
                    add(ServerLogLine("── App Lifecycle Logs (${localLines.size}) ──", false))
                    addAll(localLines)
                }
                if (remoteLines.isNotEmpty()) {
                    add(ServerLogLine("── Server & ZeroGPU Logs (${remoteLines.size}) ──", false))
                    addAll(remoteLines)
                }
            }
            _ui.update { it.copy(serverLogs = combined, logsLoading = false) }
        }
    }

    private suspend fun loadHfTokenStatus() {
        try {
            val status = api.getHfTokenStatus()
            _ui.update { it.copy(hfTokenStatus = status) }
        } catch (_: Exception) {
            // Legacy Kaggle/self-host servers don't expose /api/admin/hf-token
        }
    }

    fun updateHfToken(newToken: String) {
        val trimmed = newToken.trim()
        if (!trimmed.startsWith("hf_") || trimmed.length < 20) {
            emitMessage("Enter a valid Hugging Face token starting with hf_")
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(hfTokenUpdating = true) }
            try {
                val (status, message) = api.updateHfToken(trimmed)
                _ui.update { it.copy(hfTokenStatus = status, hfTokenUpdating = false) }
                logEvent("HF token updated: @${status.username ?: "ok"} (source=${status.source})")
                emitMessage(message)
                refreshQuota(showToast = false)
            } catch (e: Exception) {
                _ui.update { it.copy(hfTokenUpdating = false) }
                logEvent("HF token update failed: ${e.message}", isError = true)
                emitMessage(e.message ?: "Failed to update HF token")
            }
        }
    }

    fun refreshQuota(showToast: Boolean = true) {
        if (settings.serverUrl.isBlank()) {
            if (showToast) emitMessage("Connect to a server first.")
            return
        }
        viewModelScope.launch {
            val startMs = SystemClock.elapsedRealtime()
            try {
                val info = api.getInfo(maxAttempts = 2)
                val rtt = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(1L)
                val status = mapServerHealthStatus(info)
                _ui.update {
                    it.copy(
                        serverInfo = info,
                        spaceMode = info.spaceMode,
                        health = ConnectionHealth(
                            status = status,
                            latencyMs = rtt,
                            lastCheckedMs = System.currentTimeMillis(),
                            consecutiveFailures = 0,
                            error = if (info.readiness == "failed") "Server model warmup failed." else null
                        )
                    )
                }
                launch { loadHfTokenStatus() }
                val rem = info.quotaRemainingSec
                val limit = info.quotaDailyLimitSec ?: 300
                val msg = if (rem != null) "Quota refreshed: ${rem}s / ${limit}s left" else "Server status refreshed (${rtt}ms)"
                logEvent(msg)
                if (showToast) emitMessage(msg)
            } catch (e: Exception) {
                logEvent("Quota refresh failed: ${e.message}", isError = true)
                if (showToast) emitMessage(e.message ?: "Failed to refresh quota")
            }
        }
    }

    fun switchSpaceMode(targetMode: String) {
        val clean = targetMode.trim().lowercase()
        if (clean != "bf16" && clean != "int4") return
        if (_ui.value.spaceModeSwitching || _ui.value.spaceMode == clean) return
        viewModelScope.launch {
            _ui.update { it.copy(spaceModeSwitching = true) }
            try {
                val (status, message) = api.setSpaceMode(clean)
                _ui.update {
                    it.copy(
                        spaceMode = status.mode,
                        spaceModeSwitching = false
                    )
                }
                logEvent("Space precision switched to ${status.label} (${status.lmFolder})")
                emitMessage(message)
                connectAndSync(showToast = false)
            } catch (e: Exception) {
                _ui.update { it.copy(spaceModeSwitching = false) }
                logEvent("Space mode switch failed: ${e.message}", isError = true)
                emitMessage(e.message ?: "Failed to switch Space precision mode")
            }
        }
    }

    // ---- Draft & Composer ----

    fun updateDraft(transform: (StudioDraft) -> StudioDraft) {
        _ui.update {
            val updated = transform(it.draft)
            if (updated.streaming != it.streamingEnabled) {
                settings.streamingEnabled = updated.streaming
            }
            it.copy(draft = updated, streamingEnabled = updated.streaming)
        }
    }

    fun randomizeSeed() {
        val seed = Random.nextLong(1L, 2_147_483_647L)
        updateDraft { it.copy(seed = seed.toString()) }
    }

    fun resetAdvancedOptions() {
        updateDraft {
            it.copy(
                maxDurationSeconds = "",
                seed = "",
                bpm = "",
                keyscale = "",
                timesignature = "",
                language = "",
                sampler = "ab3",
                steps = "15",
                cfgScale = "",
                redo = "",
                streaming = false,
                batch = 1,
                planCaption = "",
                planCaptionPrompt = false,
                musicTemp = "",
                musicTopK = "",
                musicTopP = "",
                musicPenalty = ""
            )
        }
        emitMessage("Reset to recommended ZeroGPU recipe (AB3 · 15 steps)")
    }

    fun clearCoverScore() {
        updateDraft {
            it.copy(coverScore = null, coverSourceTitle = null, coverOctaves = 0, coverSemitones = 0)
        }
    }

    fun clearPlanPreview() {
        _ui.update { it.copy(planPreview = null) }
    }

    fun applyPrompt(caption: String, lyrics: String, language: String = "", jumpToCreate: Boolean = true) {
        updateDraft {
            it.copy(
                caption = caption,
                lyrics = lyrics,
                language = language.ifBlank { it.language },
                planCaption = ""
            )
        }
        _ui.update { it.copy(selectedTab = if (jumpToCreate) 0 else it.selectedTab) }
        if (jumpToCreate) emitMessage("Prompt loaded into Create")
    }

    fun pickRandomPrompt(jumpToCreate: Boolean = true) {
        val pool = _ui.value.examples.ifEmpty { CuratedPrompts.starters }
        val chosen = pool.random()
        applyPrompt(
            caption = chosen.caption,
            lyrics = chosen.lyrics,
            language = chosen.language.takeUnless { it == "instrumental" }.orEmpty(),
            jumpToCreate = jumpToCreate
        )
        emitMessage("Loaded: ${chosen.style}")
    }

    fun applyHipHopPreset(preset: com.acemusic.studio.data.HipHopPreset) {
        updateDraft {
            it.copy(
                caption = preset.caption,
                lyrics = "",
                bpm = preset.bpm.toString(),
                keyscale = preset.key,
                durationSeconds = preset.durationSec,
                planCaption = ""
            )
        }
        emitMessage("Loaded preset: ${preset.title} (${preset.bpm} BPM)")
    }

    fun toggleBeatBlock(block: com.acemusic.studio.data.BeatBuildingBlock) {
        updateDraft {
            it.copy(
                caption = com.acemusic.studio.data.HipHopStudioData.toggleBlockInCaption(it.caption, block)
            )
        }
    }

    fun exportDraftJson(): String {
        val d = _ui.value.draft
        val resolvedSeed = d.seed.toLongOrNull() ?: Random.nextLong(1L, 2_147_483_647L).also {
            updateDraft { prev -> prev.copy(seed = it.toString()) }
        }
        val options = JSONObject().apply {
            put("caption", d.caption.trim())
            if (d.lyrics.isNotBlank()) put("lyrics", d.lyrics)
            d.durationSeconds?.let { put("duration", it) }
            d.maxDurationSeconds.toIntOrNull()?.let { put("max_duration", it) }
            put("seed", resolvedSeed)
            put("abc", d.mode == "score_audio" || d.mode == "score_only")
            put("music", d.mode != "score_only")
            d.bpm.toIntOrNull()?.let { put("bpm", it) }
            if (d.keyscale.isNotBlank()) put("keyscale", d.keyscale.trim())
            if (d.timesignature.isNotBlank()) put("timesignature", d.timesignature.trim())
            if (d.language.isNotBlank()) put("language", d.language.trim())
            if (d.planCaption.isNotBlank()) {
                put("plan_caption", d.planCaption.trim())
                if (d.planCaptionPrompt) put("plan_caption_prompt", true)
            }
            put("streaming", d.streaming)
            put("sampler", d.sampler)
            put("steps", d.steps.toIntOrNull() ?: 15)
            d.cfgScale.toDoubleOrNull()?.let { put("cfg_scale", it) }
            d.redo.toIntOrNull()?.let { put("redo", it) }
        }
        val runtime = JSONObject().put("model", "flash")
        return JSONObject()
            .put("format", "acemusic-generation-inputs")
            .put("version", 1)
            .put("options", options)
            .put("runtime", runtime)
            .toString(2)
    }

    fun importDraftJson(raw: String): Boolean {
        return try {
            if (raw.length > 65_536) throw IllegalArgumentException("File exceeds 64 KiB limit")
            val root = JSONObject(raw)
            val opts = if (root.has("options")) root.getJSONObject("options") else root
            val abc = opts.optBoolean("abc", false)
            val music = opts.optBoolean("music", true)
            val mode = when {
                !music -> "score_only"
                abc -> "score_audio"
                else -> "audio"
            }
            updateDraft {
                it.copy(
                    caption = opts.optString("caption", it.caption),
                    lyrics = opts.optString("lyrics", ""),
                    mode = mode,
                    durationSeconds = if (opts.has("duration") && !opts.isNull("duration")) opts.optInt("duration") else null,
                    maxDurationSeconds = if (opts.has("max_duration") && !opts.isNull("max_duration")) opts.optInt("max_duration").toString() else "",
                    seed = if (opts.has("seed") && !opts.isNull("seed")) opts.optLong("seed").toString() else "",
                    bpm = if (opts.has("bpm") && !opts.isNull("bpm")) opts.optInt("bpm").toString() else "",
                    keyscale = opts.optString("keyscale", "").takeUnless { s -> s == "null" }.orEmpty(),
                    timesignature = opts.optString("timesignature", "").takeUnless { s -> s == "null" }.orEmpty(),
                    language = opts.optString("language", "").takeUnless { s -> s == "null" }.orEmpty(),
                    planCaption = opts.optString("plan_caption", "").takeUnless { s -> s == "null" }.orEmpty(),
                    planCaptionPrompt = opts.optBoolean("plan_caption_prompt", false),
                    streaming = opts.optBoolean("streaming", it.streaming),
                    sampler = opts.optString("sampler", "ab3").ifBlank { "ab3" },
                    steps = opts.optInt("steps", 15).toString(),
                    cfgScale = if (opts.has("cfg_scale") && !opts.isNull("cfg_scale")) opts.optDouble("cfg_scale").toString() else "",
                    redo = if (opts.has("redo") && !opts.isNull("redo")) opts.optInt("redo").toString() else ""
                )
            }
            emitMessage("Imported generation inputs")
            true
        } catch (e: Exception) {
            emitMessage("Invalid inputs JSON: ${e.message}")
            false
        }
    }

    // ---- Plan Preview (abc:false, music:false) ----

    fun previewPlan() {
        val d = _ui.value.draft
        if (d.caption.isBlank()) {
            emitMessage("Write a music style prompt first.")
            return
        }
        planPollJob?.cancel()
        planPollJob = viewModelScope.launch {
            _ui.update { it.copy(planLoading = true) }
            try {
                val created = api.createSession(
                    CreateSongRequest(
                        caption = d.caption.trim(),
                        lyrics = d.lyrics.trim(),
                        duration = d.durationSeconds?.toDouble(),
                        maxDuration = d.maxDurationSeconds.toDoubleOrNull(),
                        seed = d.seed.toLongOrNull(),
                        abc = false,
                        music = false,
                        bpm = d.bpm.toIntOrNull(),
                        keyscale = d.keyscale.trim().takeIf { it.isNotBlank() },
                        timesignature = d.timesignature.trim().takeIf { it.isNotBlank() },
                        language = d.language.trim().takeIf { it.isNotBlank() },
                        streaming = false,
                        sampler = d.sampler,
                        steps = d.steps.toIntOrNull() ?: 15
                    )
                )
                var since = 0L
                var preview = PlanPreview(sessionId = created.primaryId, resolvedSeed = created.resolvedSeed)
                val deadline = System.currentTimeMillis() + 180_000L
                while (System.currentTimeMillis() < deadline) {
                    val page = api.getEvents(created.primaryId, since)
                    for (ev in page.events) {
                        since = maxOf(since, ev.seq)
                        if (ev.event == "metadata") {
                            preview = preview.copy(
                                caption = ev.planCaption ?: preview.caption,
                                bpm = ev.bpm ?: preview.bpm,
                                keyscale = ev.keyscale ?: preview.keyscale,
                                timesignature = ev.timesignature ?: preview.timesignature,
                                language = ev.language ?: preview.language,
                                duration = ev.planDuration ?: preview.duration
                            )
                        }
                    }
                    if (page.status in TERMINAL_STATUSES) break
                    delay(1500L)
                }
                _ui.update { it.copy(planLoading = false, planPreview = preview) }
                updateDraft { prev ->
                    prev.copy(
                        planCaption = preview.caption.ifBlank { prev.planCaption },
                        seed = preview.resolvedSeed?.toString() ?: prev.seed,
                        bpm = preview.bpm?.toString() ?: prev.bpm,
                        keyscale = preview.keyscale.ifBlank { prev.keyscale },
                        timesignature = preview.timesignature.ifBlank { prev.timesignature },
                        language = preview.language.ifBlank { prev.language }
                    )
                }
                emitMessage("Plan ready — edit any field before generating.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _ui.update { it.copy(planLoading = false) }
                emitMessage(e.message ?: "Plan preview failed")
            }
        }
    }

    // ---- Generation & Resilient Polling ----

    fun startGeneration() {
        val d = _ui.value.draft
        val trimmedCaption = d.caption.trim()
        val trimmedLyrics = d.lyrics.trim()
        if (trimmedCaption.isBlank()) {
            emitMessage("Please describe the music you want to generate.")
            return
        }
        if (trimmedCaption.length > 2000) {
            emitMessage("Style prompt must be 2,000 characters or less (currently ${trimmedCaption.length}).")
            return
        }
        if (trimmedCaption.length + trimmedLyrics.length > 4096) {
            emitMessage("Prompt + lyrics combined must be 4,096 characters or less (currently ${trimmedCaption.length + trimmedLyrics.length}).")
            return
        }
        val healthStatus = _ui.value.health.status
        if (healthStatus == "failed") {
            emitMessage("Server warmup failed. Check logs in Connect tab before generating.")
            return
        }
        if (healthStatus == "warming") {
            emitMessage("Server is still warming up models. Please wait until Ready.")
            return
        }
        if (healthStatus == "cold") {
            emitMessage("Server is cold. Tap Wake Models in Connect tab first.")
            return
        }

        val isScoreOnly = d.mode == "score_only"
        val wantsAbc = d.mode == "score_audio" || isScoreOnly || !d.coverScore.isNullOrBlank()
        val validRedo = d.redo.toIntOrNull()?.takeIf { it in setOf(12, 16, 32) }
        val clampedDuration = d.durationSeconds?.coerceIn(15, 360)?.toDouble()
        val clampedMaxDuration = d.maxDurationSeconds.toDoubleOrNull()?.coerceIn(15.0, 360.0)
        val request = CreateSongRequest(
            caption = trimmedCaption,
            lyrics = trimmedLyrics,
            duration = clampedDuration,
            maxDuration = clampedMaxDuration,
            seed = d.seed.toLongOrNull(),
            abc = if (d.coverScore.isNullOrBlank()) wantsAbc else false,
            music = !isScoreOnly,
            score = d.coverScore,
            scoreOctaves = d.coverOctaves,
            scoreSemitones = d.coverSemitones,
            bpm = d.bpm.toIntOrNull(),
            keyscale = d.keyscale.trim().takeIf { it.isNotBlank() },
            timesignature = d.timesignature.trim().takeIf { it.isNotBlank() },
            language = d.language.trim().takeIf { it.isNotBlank() },
            planCaption = d.planCaption.trim().takeIf { it.isNotBlank() },
            planCaptionPrompt = d.planCaptionPrompt,
            streaming = d.streaming && !isScoreOnly,
            batch = d.batch.coerceIn(1, 4),
            concurrency = 1,
            workspace = _ui.value.selectedWorkspace,
            sampler = d.sampler,
            steps = (d.steps.toIntOrNull() ?: 15).coerceIn(1, 64),
            cfgScale = d.cfgScale.toDoubleOrNull(),
            redo = validRedo,
            musicSampling = SamplingConfig(
                temperature = d.musicTemp,
                topK = d.musicTopK,
                topP = d.musicTopP,
                penalty = d.musicPenalty
            ).takeIf { it.hasAny() }
        )

        viewModelScope.launch {
            try {
                val created = api.createSession(request)
                lastAutoDownloadedId = null
                _ui.update {
                    it.copy(
                        generation = GenerationState(
                            sessionId = created.primaryId,
                            batchIds = created.batchIds,
                            title = d.caption.trim().take(56),
                            status = created.status,
                            targetDurationSeconds = d.durationSeconds?.toDouble(),
                            resolvedSeed = created.resolvedSeed,
                            isScoreOnly = isScoreOnly
                        )
                    )
                }
                startPolling(created.primaryId)
                JobMonitorWorker.enqueue(getApplication(), created.primaryId, d.caption.trim().take(56).ifBlank { "ACE Track" })
                val extra = if (created.batchIds.size > 1) " (batch of ${created.batchIds.size})" else ""
                emitMessage("Generation started$extra")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to start generation")
            }
        }
    }

    fun startRetake(sourceId: String, sourceTitle: String, request: RetakeRequest, modeLabel: String) {
        viewModelScope.launch {
            try {
                val created = api.retakeSession(sourceId, request)
                lastAutoDownloadedId = null
                val title = "$modeLabel · $sourceTitle".take(56)
                _ui.update {
                    it.copy(
                        selectedTab = 0,
                        selectedSongDetail = null,
                        generation = GenerationState(
                            sessionId = created.primaryId,
                            batchIds = listOf(created.primaryId),
                            title = title,
                            status = created.status,
                            resolvedSeed = created.resolvedSeed
                        )
                    )
                }
                startPolling(created.primaryId)
                JobMonitorWorker.enqueue(getApplication(), created.primaryId, title)
                emitMessage("$modeLabel started")
            } catch (e: Exception) {
                emitMessage(e.message ?: "$modeLabel failed")
            }
        }
    }

    fun attachToSession(sessionId: String) {
        viewModelScope.launch {
            var title = "Active Session"
            var dur: Double? = null
            var seed: Long? = null
            try {
                val detail = api.getSessionDetail(sessionId)
                title = detail.title
                dur = detail.duration
                seed = detail.seed
            } catch (_: Exception) {
            }
            _ui.update {
                it.copy(
                    generation = GenerationState(
                        sessionId = sessionId,
                        batchIds = listOf(sessionId),
                        title = title,
                        status = "running",
                        targetDurationSeconds = dur,
                        resolvedSeed = seed
                    )
                )
            }
            startPolling(sessionId)
            JobMonitorWorker.enqueue(getApplication(), sessionId, title)
        }
    }

    private fun startPolling(sessionId: String) {
        pollJob?.cancel()
        pollJob = viewModelScope.launch {
            var since = 0L
            var consecutiveErrors = 0
            while (true) {
                try {
                    val page = api.getEvents(sessionId, since)
                    consecutiveErrors = 0

                    _ui.update { state ->
                        var g = state.generation.copy(
                            status = page.status,
                            isReconnecting = false,
                            reconnectAttempt = 0
                        )
                        for (ev in page.events) {
                            since = maxOf(since, ev.seq)
                            ev.elapsed?.let { g = g.copy(elapsedSeconds = it) }
                            ev.seed?.let { g = g.copy(resolvedSeed = it) }
                            when (ev.event) {
                                "status" -> ev.samples?.takeIf { it > 0L }?.let { samples ->
                                    g = g.copy(generatedAudioSeconds = samples.toDouble() / ev.sampleRate.coerceAtLeast(1))
                                }
                                "audio" -> ev.audioEndSample?.let { endSample ->
                                    g = g.copy(generatedAudioSeconds = endSample.toDouble() / ev.sampleRate.coerceAtLeast(1))
                                }
                                "metadata" -> {
                                    g = g.copy(
                                        planBpm = ev.bpm ?: g.planBpm,
                                        planKey = ev.keyscale ?: g.planKey,
                                        planMeter = ev.timesignature ?: g.planMeter,
                                        planLanguage = ev.language ?: g.planLanguage,
                                        planCaption = ev.planCaption ?: g.planCaption,
                                        targetDurationSeconds = ev.planDuration ?: g.targetDurationSeconds
                                    )
                                }
                                "abc", "abc_final" -> ev.abcText?.let {
                                    g = g.copy(abcPreview = it)
                                }
                                "lm_progress" -> {
                                    g = g.copy(
                                        stage = ev.stage ?: g.stage,
                                        tokens = ev.tokens ?: g.tokens
                                    )
                                }
                                "dit" -> g = g.copy(stage = "dit")
                                "decoder" -> g = g.copy(stage = "decoder")
                                "warning" -> ev.message?.let { msg ->
                                    if (msg !in g.warnings) {
                                        g = g.copy(warnings = (g.warnings + msg).takeLast(4))
                                    }
                                }
                                "error" -> ev.message?.let { msg ->
                                    g = g.copy(errorMessage = msg)
                                }
                            }
                        }
                        page.progress?.let { p ->
                            val frac = p.total?.takeIf { it > 0 }?.let { (p.current.toFloat() / it.toFloat()).coerceIn(0f, 1f) }
                            g = g.copy(
                                stage = p.stage.ifBlank { g.stage },
                                progressCurrent = p.current,
                                progressTotal = p.total,
                                progressFraction = frac
                            )
                        }
                        g = g.copy(lastSeq = since)
                        state.copy(generation = g)
                    }

                    if (page.status in TERMINAL_STATUSES) {
                        JobMonitorWorker.cancel(getApplication(), sessionId)
                        val gen = _ui.value.generation
                        refreshLibrary(reset = true)
                        refreshQuota(showToast = false)
                        when (page.status) {
                            "complete" -> {
                                if (!gen.isScoreOnly && settings.autoDownloadOnComplete && lastAutoDownloadedId != sessionId) {
                                    lastAutoDownloadedId = sessionId
                                    handleCompletionDownload(sessionId, gen.title, settings.autoPlayOnComplete)
                                } else {
                                    emitMessage(if (gen.isScoreOnly) "Score ready!" else "Song complete!")
                                    if (!gen.isScoreOnly && settings.autoPlayOnComplete) {
                                        playSong(sessionId, gen.title)
                                    }
                                }
                            }
                            "stopped" -> {
                                if (gen.generatedAudioSeconds > 0.5) {
                                    emitMessage("Stopped — partial audio kept (${String.format("%.1f", gen.generatedAudioSeconds)}s)")
                                } else {
                                    emitMessage("Generation stopped")
                                }
                            }
                            "failed" -> emitMessage(gen.errorMessage ?: "Generation failed")
                        }
                        break
                    }

                    val delayMs = when {
                        page.status == "paused" -> 3_000L
                        page.events.isNotEmpty() -> 1_400L
                        else -> 2_200L
                    }
                    delay(delayMs)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    consecutiveErrors++
                    val backoffMs = (1_500L * consecutiveErrors).coerceAtMost(10_000L)
                    _ui.update {
                        it.copy(
                            generation = it.generation.copy(
                                isReconnecting = true,
                                reconnectAttempt = consecutiveErrors,
                                errorMessage = if (consecutiveErrors >= 3) e.message else it.generation.errorMessage
                            )
                        )
                    }
                    delay(backoffMs)
                }
            }
        }
    }

    private fun handleCompletionDownload(sessionId: String, title: String, autoPlay: Boolean) {
        viewModelScope.launch {
            _ui.update { it.copy(generation = it.generation.copy(autoDownloadState = "downloading")) }
            val result = downloader.downloadTrack(
                songId = sessionId,
                title = title,
                format = _ui.value.downloadFormat,
                saveToMediaStore = true
            )
            result.onSuccess { file ->
                settings.recordDownloadedFile(sessionId, file.absolutePath)
                runCatching { localDb.setLocalPath(sessionId, file.absolutePath) }
                _ui.update {
                    it.copy(
                        downloadedMap = settings.getDownloadedMap(),
                        generation = it.generation.copy(
                            autoDownloadState = "saved",
                            savedLocalPath = file.absolutePath
                        )
                    )
                }
                emitMessage("Saved offline: ${file.name}")
                if (autoPlay) {
                    playSong(sessionId, title)
                }
            }.onFailure { err ->
                _ui.update {
                    it.copy(
                        generation = it.generation.copy(
                            autoDownloadState = "failed",
                            errorMessage = err.message
                        )
                    )
                }
                emitMessage("Song ready, but auto-download failed: ${err.message}")
                if (autoPlay) {
                    playSong(sessionId, title)
                }
            }
        }
    }

    fun pauseGeneration() {
        val id = _ui.value.generation.sessionId ?: return
        viewModelScope.launch {
            try {
                api.pauseSession(id)
                emitMessage("Pausing at next safe point...")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Pause failed")
            }
        }
    }

    fun resumeGeneration() {
        val id = _ui.value.generation.sessionId ?: return
        viewModelScope.launch {
            try {
                api.resumeSession(id)
                emitMessage("Resuming generation...")
                startPolling(id)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Resume failed")
            }
        }
    }

    fun stopGeneration() {
        val id = _ui.value.generation.sessionId ?: return
        JobMonitorWorker.cancel(getApplication(), id)
        viewModelScope.launch {
            try {
                api.stopSession(id)
                emitMessage("Stopping generation...")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Stop failed")
            }
        }
    }

    // ---- Playback, Download & Share ----

    fun playSong(
        songId: String,
        title: String,
        coverPath: String? = null,
        caption: String = "",
        status: String = "complete",
        seed: Long? = null
    ) {
        val fmt = _ui.value.downloadFormat
        val localPath = _ui.value.downloadedMap[songId] ?: settings.getDownloadedMap()[songId]
        val localFile = localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        val remoteUrl = api.audioUrl(songId, fmt)
        val queue = _ui.value.songs
            .filter { it.seconds > 0 || it.status == "complete" }
            .map { s ->
                val lp = _ui.value.downloadedMap[s.id]
                val lf = lp?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
                QueueTrack(
                    id = s.id,
                    title = s.title,
                    caption = s.caption,
                    status = s.status,
                    seed = s.seed,
                    localPath = lf?.absolutePath,
                    remoteUrl = api.audioUrl(s.id, fmt),
                    coverUrl = api.coverUrl(s.id, s.coverPath),
                    isOffline = settings.preferOfflinePlayback && lf != null
                )
            }
        val matched = _ui.value.songs.firstOrNull { it.id == songId }
        player.play(
            songId = songId,
            title = title,
            url = remoteUrl,
            coverUrl = api.coverUrl(songId, coverPath ?: matched?.coverPath),
            localFile = localFile,
            preferOffline = settings.preferOfflinePlayback,
            queueTracks = if (queue.any { it.id == songId }) queue else null,
            caption = caption.ifBlank { matched?.caption.orEmpty() },
            status = status.ifBlank { matched?.status ?: "complete" },
            seed = seed ?: matched?.seed
        )
    }

    fun downloadSong(songId: String, title: String, formatOverride: String? = null, shareAfter: Boolean = false) {
        val fmt = formatOverride ?: _ui.value.downloadFormat
        downloadJob?.cancel()
        downloadJob = viewModelScope.launch {
            val result = downloader.downloadTrack(
                songId = songId,
                title = title,
                format = fmt,
                saveToMediaStore = true
            )
            result.onSuccess { file ->
                settings.recordDownloadedFile(songId, file.absolutePath)
                runCatching { localDb.setLocalPath(songId, file.absolutePath) }
                _ui.update { it.copy(downloadedMap = settings.getDownloadedMap()) }
                emitMessage("Downloaded ${file.name}")
                if (shareAfter) {
                    downloader.shareAudio(file, title, fmt)
                }
            }.onFailure { err ->
                emitMessage(err.message ?: "Download failed")
            }
        }
    }

    fun shareSong(songId: String, title: String) {
        val existingPath = _ui.value.downloadedMap[songId] ?: settings.getDownloadedMap()[songId]
        val existingFile = existingPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        if (existingFile != null) {
            val fmt = existingFile.extension.ifBlank { _ui.value.downloadFormat }
            if (!downloader.shareAudio(existingFile, title, fmt)) {
                emitMessage("Could not open Android share sheet.")
            }
        } else {
            emitMessage("Downloading track to share...")
            downloadSong(songId, title, shareAfter = true)
        }
    }

    fun dismissDownloadBanner() {
        downloader.clearDownloadState()
    }

    // ---- Library, Pagination, Upload, Workspaces & Playlists ----

    fun setLibraryQuery(query: String) {
        _ui.update { it.copy(libraryQuery = query) }
    }

    fun setLibrarySort(sort: String) {
        _ui.update { it.copy(librarySort = sort) }
        refreshLibrary(reset = true)
    }

    fun selectWorkspaceFilter(workspaceId: String?) {
        _ui.update { it.copy(selectedWorkspace = workspaceId, selectedPlaylist = null) }
        refreshLibrary(reset = true)
    }

    fun selectPlaylistFilter(playlistId: String?) {
        _ui.update { it.copy(selectedPlaylist = playlistId) }
        refreshLibrary(reset = true)
    }

    fun refreshLibrary(reset: Boolean = true) {
        viewModelScope.launch {
            val targetOffset = if (reset) 0 else _ui.value.libraryOffset
            _ui.update { it.copy(libraryLoading = true, libraryError = null) }
            try {
                val page = api.listSessions(
                    query = _ui.value.libraryQuery,
                    sort = _ui.value.librarySort,
                    offset = targetOffset,
                    workspace = _ui.value.selectedWorkspace,
                    playlist = _ui.value.selectedPlaylist
                )
                val merged = if (reset) page.sessions else (_ui.value.songs + page.sessions).distinctBy { it.id }
                withContext(Dispatchers.IO) {
                    runCatching { localDb.upsertSongs(merged) }
                }
                _ui.update { state ->
                    state.copy(
                        songs = merged,
                        libraryHasMore = page.more,
                        libraryOffset = merged.size,
                        libraryLoading = false,
                        downloadedMap = settings.getDownloadedMap()
                    )
                }
            } catch (e: Exception) {
                val cached = withContext(Dispatchers.IO) {
                    runCatching {
                        localDb.getSongs(_ui.value.libraryQuery, _ui.value.selectedWorkspace)
                    }.getOrDefault(emptyList())
                }
                _ui.update {
                    it.copy(
                        songs = if (it.songs.isEmpty()) cached else it.songs,
                        libraryLoading = false,
                        libraryError = if (cached.isNotEmpty() || it.songs.isNotEmpty()) {
                            "Offline — showing saved library"
                        } else {
                            e.message ?: "Failed to load library"
                        }
                    )
                }
            }
        }
    }

    fun loadMoreSongs() {
        if (_ui.value.libraryLoading || !_ui.value.libraryHasMore) return
        refreshLibrary(reset = false)
    }

    fun refreshLibraryMeta() {
        viewModelScope.launch {
            try {
                val meta = api.getLibraryMeta()
                _ui.update { it.copy(libraryMeta = meta) }
            } catch (_: Exception) {
            }
        }
    }

    fun createWorkspace(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("create_workspace", mapOf("name" to name.trim()))
                _ui.update { it.copy(libraryMeta = meta) }
                emitMessage("Workspace \"$name\" created")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not create workspace")
            }
        }
    }

    fun deleteWorkspace(id: String) {
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("delete_workspace", mapOf("id" to id))
                _ui.update {
                    it.copy(
                        libraryMeta = meta,
                        selectedWorkspace = if (it.selectedWorkspace == id) null else it.selectedWorkspace
                    )
                }
                refreshLibrary(reset = true)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not delete workspace")
            }
        }
    }

    fun createPlaylist(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("create_playlist", mapOf("name" to name.trim()))
                _ui.update { it.copy(libraryMeta = meta) }
                emitMessage("Playlist \"$name\" created")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not create playlist")
            }
        }
    }

    fun deletePlaylist(id: String) {
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("delete_playlist", mapOf("id" to id))
                _ui.update {
                    it.copy(
                        libraryMeta = meta,
                        selectedPlaylist = if (it.selectedPlaylist == id) null else it.selectedPlaylist
                    )
                }
                refreshLibrary(reset = true)
            } catch (e: Exception) {
                emitMessage(e.message ?: "Could not delete playlist")
            }
        }
    }

    fun addSongToPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("add_song", mapOf("id" to playlistId, "song" to songId))
                _ui.update { it.copy(libraryMeta = meta) }
                emitMessage("Added to playlist")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to add to playlist")
            }
        }
    }

    fun removeSongFromPlaylist(playlistId: String, songId: String) {
        viewModelScope.launch {
            try {
                val meta = api.libraryAction("remove_song", mapOf("id" to playlistId, "song" to songId))
                _ui.update { it.copy(libraryMeta = meta) }
                if (_ui.value.selectedPlaylist == playlistId) refreshLibrary(reset = true)
                emitMessage("Removed from playlist")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to remove from playlist")
            }
        }
    }

    fun uploadAudio(uri: Uri) {
        viewModelScope.launch {
            _ui.update { it.copy(uploadingAudio = true) }
            var tempFile: File? = null
            try {
                val app = getApplication<Application>()
                val (filename, mimeType, file) = withContext(Dispatchers.IO) {
                    val name = resolveDisplayName(app, uri) ?: "upload.mp3"
                    val mime = app.contentResolver.getType(uri)
                    val tmp = File(app.cacheDir, "upload_${System.currentTimeMillis()}.tmp")
                    var copied = 0L
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        tmp.outputStream().use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val r = input.read(buf)
                                if (r == -1) break
                                copied += r
                                if (copied > 300L * 1024L * 1024L) {
                                    throw IllegalArgumentException("File exceeds 300 MB limit")
                                }
                                output.write(buf, 0, r)
                            }
                            output.flush()
                        }
                    } ?: throw IllegalStateException("Could not read selected file")
                    if (copied <= 0L) throw IllegalArgumentException("Selected file is empty")
                    Triple(name, mime, tmp)
                }
                tempFile = file
                api.uploadAudioFile(file, filename, mimeType, _ui.value.selectedWorkspace ?: "default")
                _ui.update { it.copy(uploadingAudio = false) }
                emitMessage("Uploaded $filename to library")
                refreshLibrary(reset = true)
            } catch (e: Exception) {
                _ui.update { it.copy(uploadingAudio = false) }
                emitMessage(e.message ?: "Upload failed")
            } finally {
                tempFile?.delete()
            }
        }
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    // ---- Song Detail, Edit, Score & Cover ----

    fun openSongDetail(song: SongItem) {
        _ui.update {
            it.copy(
                songDetailLoading = true,
                selectedSongScore = null,
                selectedSongDetail = SongDetail(
                    id = song.id,
                    status = song.status,
                    title = song.title,
                    caption = song.caption,
                    lyrics = "",
                    comment = song.comment,
                    workspace = song.workspace,
                    rating = song.rating,
                    duration = song.seconds.takeIf { s -> s > 0 },
                    seed = song.seed,
                    bpm = null,
                    keyscale = null,
                    timesignature = null,
                    language = null,
                    sampler = null,
                    steps = null,
                    cfgScale = null,
                    abc = false,
                    coverPath = song.coverPath
                )
            )
        }
        viewModelScope.launch {
            try {
                val detail = api.getSessionDetail(song.id)
                _ui.update { it.copy(selectedSongDetail = detail, songDetailLoading = false) }
            } catch (e: Exception) {
                _ui.update { it.copy(songDetailLoading = false) }
                emitMessage(e.message ?: "Could not load full details")
            }
        }
    }

    fun closeSongDetail() {
        _ui.update { it.copy(selectedSongDetail = null, selectedSongScore = null) }
    }

    fun updateSongMeta(songId: String, title: String?, comment: String?, workspace: String?) {
        viewModelScope.launch {
            try {
                api.updateSong(sessionId = songId, title = title, comment = comment, workspace = workspace)
                if (title != null) runCatching { localDb.updateTitle(songId, title) }
                _ui.update { state ->
                    state.copy(
                        selectedSongDetail = state.selectedSongDetail?.takeIf { it.id == songId }?.copy(
                            title = title ?: state.selectedSongDetail.title,
                            comment = comment ?: state.selectedSongDetail.comment,
                            workspace = workspace ?: state.selectedSongDetail.workspace
                        ),
                        songs = state.songs.map {
                            if (it.id == songId) it.copy(
                                title = title ?: it.title,
                                comment = comment ?: it.comment,
                                workspace = workspace ?: it.workspace
                            ) else it
                        }
                    )
                }
                emitMessage("Song updated")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Update failed")
            }
        }
    }

    fun toggleRating(songId: String, targetRating: Int) {
        viewModelScope.launch {
            val current = _ui.value.songs.firstOrNull { it.id == songId }?.rating
                ?: _ui.value.selectedSongDetail?.takeIf { it.id == songId }?.rating
                ?: 0
            val next = if (current == targetRating) 0 else targetRating
            try {
                api.setRating(songId, next)
                runCatching { localDb.updateRating(songId, next) }
                _ui.update { state ->
                    state.copy(
                        songs = state.songs.map { if (it.id == songId) it.copy(rating = next) else it },
                        selectedSongDetail = state.selectedSongDetail?.takeIf { it.id == songId }?.copy(rating = next)
                    )
                }
            } catch (e: Exception) {
                emitMessage(e.message ?: "Rating failed")
            }
        }
    }

    fun deleteSong(songId: String) {
        viewModelScope.launch {
            try {
                api.deleteSong(songId)
                settings.removeDownloadedFile(songId)
                runCatching { localDb.deleteSong(songId) }
                JobMonitorWorker.cancel(getApplication(), songId)
                _ui.update { state ->
                    state.copy(
                        songs = state.songs.filterNot { it.id == songId },
                        downloadedMap = settings.getDownloadedMap(),
                        selectedSongDetail = if (state.selectedSongDetail?.id == songId) null else state.selectedSongDetail
                    )
                }
                if (_ui.value.generation.sessionId == songId) {
                    _ui.update { it.copy(generation = GenerationState()) }
                }
                emitMessage("Song deleted")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Delete failed")
            }
        }
    }

    fun fetchScoreForDetail(songId: String) {
        viewModelScope.launch {
            _ui.update { it.copy(selectedSongScoreLoading = true) }
            try {
                val abc = api.fetchScore(songId)
                _ui.update { it.copy(selectedSongScore = abc, selectedSongScoreLoading = false) }
                if (abc.isBlank()) emitMessage("No score available for this song")
            } catch (e: Exception) {
                _ui.update { it.copy(selectedSongScoreLoading = false) }
                emitMessage(e.message ?: "Score unavailable")
            }
        }
    }

    fun useDetailAsCover(detail: SongDetail) {
        viewModelScope.launch {
            val score = _ui.value.selectedSongScore?.takeIf { it.isNotBlank() } ?: run {
                try {
                    api.fetchScore(detail.id)
                } catch (e: Exception) {
                    emitMessage(e.message ?: "Cannot make cover without an ABC score")
                    return@launch
                }
            }
            if (score.isBlank()) {
                emitMessage("This song has no ABC score to cover.")
                return@launch
            }
            updateDraft {
                it.copy(
                    coverScore = score,
                    coverSourceTitle = detail.title,
                    lyrics = detail.lyrics.ifBlank { it.lyrics },
                    durationSeconds = detail.duration?.toInt() ?: it.durationSeconds,
                    mode = "audio"
                )
            }
            _ui.update { it.copy(selectedSongDetail = null, selectedTab = 0) }
            emitMessage("Loaded cover score from \"${detail.title}\"")
        }
    }

    fun reuseInputsFromDetail(detail: SongDetail) {
        updateDraft {
            it.copy(
                caption = detail.caption,
                lyrics = detail.lyrics,
                durationSeconds = detail.duration?.toInt() ?: it.durationSeconds,
                seed = detail.seed?.toString().orEmpty(),
                bpm = detail.bpm?.toString().orEmpty(),
                keyscale = detail.keyscale.orEmpty(),
                timesignature = detail.timesignature.orEmpty(),
                language = detail.language.orEmpty(),
                sampler = detail.sampler ?: it.sampler,
                steps = detail.steps?.toString() ?: it.steps,
                cfgScale = detail.cfgScale?.toString().orEmpty(),
                mode = if (detail.abc) "score_audio" else "audio"
            )
        }
        _ui.update { it.copy(selectedSongDetail = null, selectedTab = 0) }
        emitMessage("Inputs copied to Create")
    }

    // ---- Prompts ----

    fun loadExamples() {
        viewModelScope.launch {
            try {
                val list = api.fetchExamples()
                if (list.isNotEmpty()) {
                    _ui.update { it.copy(examples = list, examplesLoadedFromServer = true) }
                }
            } catch (_: Exception) {
                // Keep curated fallback starters
            }
        }
    }

    fun loadSavedPrompts() {
        viewModelScope.launch {
            _ui.update { it.copy(promptsLoading = true) }
            try {
                val list = api.fetchSavedPrompts()
                _ui.update { it.copy(savedPrompts = list, promptsLoading = false) }
            } catch (_: Exception) {
                _ui.update { it.copy(promptsLoading = false) }
            }
        }
    }

    fun savePrompt(name: String, caption: String, lyrics: String, language: String = "", style: String = "") {
        if (caption.isBlank()) {
            emitMessage("Prompt caption cannot be empty.")
            return
        }
        viewModelScope.launch {
            try {
                api.savePrompt(
                    name = name.ifBlank { caption.take(28) },
                    caption = caption.trim(),
                    lyrics = lyrics.trim(),
                    language = language.trim(),
                    style = style.trim()
                )
                loadSavedPrompts()
                emitMessage("Prompt saved to Mine")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to save prompt")
            }
        }
    }

    fun updateSavedPrompt(id: String, name: String, caption: String, lyrics: String) {
        viewModelScope.launch {
            try {
                api.updatePrompt(id, name.trim(), caption.trim(), lyrics.trim())
                loadSavedPrompts()
                emitMessage("Prompt updated")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to update prompt")
            }
        }
    }

    fun deleteSavedPrompt(id: String) {
        viewModelScope.launch {
            try {
                api.deletePrompt(id)
                _ui.update { it.copy(savedPrompts = it.savedPrompts.filterNot { p -> p.id == id }) }
                emitMessage("Prompt deleted")
            } catch (e: Exception) {
                emitMessage(e.message ?: "Failed to delete prompt")
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
        healthJob?.cancel()
        planPollJob?.cancel()
        downloadJob?.cancel()
        player.release()
    }

    companion object {
        private val TERMINAL_STATUSES = setOf("complete", "stopped", "failed")
    }
}
