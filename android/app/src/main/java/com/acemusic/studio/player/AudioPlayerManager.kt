package com.acemusic.studio.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class QueueTrack(
    val id: String,
    val title: String,
    val caption: String = "",
    val status: String = "complete",
    val seed: Long? = null,
    val localPath: String? = null,
    val remoteUrl: String,
    val coverUrl: String? = null,
    val isOffline: Boolean = false
)

data class PlayerState(
    val songId: String? = null,
    val title: String = "",
    val caption: String = "",
    val status: String = "complete",
    val seed: Long? = null,
    val coverUrl: String? = null,
    val isOffline: Boolean = false,
    val canStreamFallback: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isSeeking: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedFraction: Float = 0f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF, // OFF, ONE, ALL
    val playbackSpeed: Float = 1f,
    val hasPrev: Boolean = false,
    val hasNext: Boolean = false,
    val error: String? = null
)

@OptIn(UnstableApi::class)
class AudioPlayerManager(
    context: Context,
    private val headersProvider: () -> Map<String, String>
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var queue: List<QueueTrack> = emptyList()
    private var currentIndex: Int = -1
    private var lastLoadedTrack: QueueTrack? = null

    private val httpFactory = DefaultHttpDataSource.Factory()
        .setConnectTimeoutMs(20_000)
        .setReadTimeoutMs(45_000)
        .setAllowCrossProtocolRedirects(true)

    // MUST wrap httpFactory in DefaultDataSource.Factory so BOTH file:// (offline)
    // and http(s):// (tunnel streaming) URIs play properly without throwing "Source error".
    private val dataSourceFactory = DefaultDataSource.Factory(context.applicationContext, httpFactory)

    private val player: ExoPlayer = ExoPlayer.Builder(context.applicationContext)
        .setMediaSourceFactory(DefaultMediaSourceFactory(context.applicationContext).setDataSourceFactory(dataSourceFactory))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        .build()

    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _state.update { it.copy(isPlaying = isPlaying, error = if (isPlaying) null else it.error) }
                if (isPlaying) startProgressLoop() else stopProgressLoop()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> _state.update { it.copy(isBuffering = true) }
                    Player.STATE_READY -> {
                        _state.update {
                            it.copy(
                                isBuffering = false,
                                durationMs = player.duration.coerceAtLeast(0L),
                                bufferedFraction = calcBufferedFraction()
                            )
                        }
                    }
                    Player.STATE_ENDED -> {
                        if (_state.value.repeatMode == Player.REPEAT_MODE_ONE) {
                            player.seekTo(0L)
                            player.play()
                        } else if (currentIndex + 1 < queue.size) {
                            playAtIndex(currentIndex + 1)
                        } else if (_state.value.repeatMode == Player.REPEAT_MODE_ALL && queue.isNotEmpty()) {
                            playAtIndex(0)
                        } else {
                            _state.update { it.copy(isPlaying = false, isBuffering = false, positionMs = it.durationMs) }
                        }
                    }
                    Player.STATE_IDLE -> _state.update { it.copy(isBuffering = false) }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val track = lastLoadedTrack
                val wasOffline = _state.value.isOffline
                val detail = error.cause?.localizedMessage?.takeIf { it.isNotBlank() }
                val friendly = when {
                    wasOffline && track != null ->
                        "Offline file failed to play (${detail ?: "corrupt or unreadable"}). Tap Stream or re-download."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS ->
                        "Audio not ready or server returned an HTTP error${detail?.let { " ($it)" } ?: ""}."
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                        "Tunnel connection lost while streaming. Tap Retry or download offline."
                    error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED ->
                        "Audio stream was incomplete or server returned an error page."
                    else -> detail ?: error.localizedMessage ?: "Playback failed"
                }
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = false,
                        canStreamFallback = wasOffline && !track?.remoteUrl.isNullOrBlank(),
                        error = friendly
                    )
                }
            }
        })
    }

    fun play(
        songId: String,
        title: String,
        url: String,
        coverUrl: String? = null,
        localFile: File? = null,
        preferOffline: Boolean = true,
        queueTracks: List<QueueTrack>? = null,
        caption: String = "",
        status: String = "complete",
        seed: Long? = null
    ) {
        val validLocal = localFile?.takeIf { it.exists() && it.length() > 0L }
        val track = QueueTrack(
            id = songId,
            title = title,
            caption = caption,
            status = status,
            seed = seed,
            localPath = validLocal?.absolutePath,
            remoteUrl = url,
            coverUrl = coverUrl,
            isOffline = preferOffline && validLocal != null
        )
        if (!queueTracks.isNullOrEmpty()) {
            queue = queueTracks
            currentIndex = queue.indexOfFirst { it.id == songId }.takeIf { it >= 0 } ?: 0
        } else {
            val existing = queue.indexOfFirst { it.id == songId }
            if (existing >= 0) {
                currentIndex = existing
                queue = queue.toMutableList().also { it[existing] = track }
            } else {
                queue = listOf(track)
                currentIndex = 0
            }
        }
        loadAndPlay(track)
    }

    fun playOnlineFallback() {
        val track = lastLoadedTrack ?: return
        if (track.remoteUrl.isBlank()) return
        loadAndPlay(track.copy(isOffline = false))
    }

    private fun playAtIndex(index: Int) {
        if (index !in queue.indices) return
        currentIndex = index
        loadAndPlay(queue[index])
    }

    private fun loadAndPlay(track: QueueTrack) {
        lastLoadedTrack = track
        val offlineFile = track.localPath?.let(::File)?.takeIf { it.exists() && it.length() > 0L }
        val useOffline = offlineFile != null && track.isOffline

        if (!useOffline) {
            httpFactory.setDefaultRequestProperties(headersProvider())
        }

        val mediaUri = if (useOffline) Uri.fromFile(offlineFile) else Uri.parse(track.remoteUrl)
        val mediaItem = MediaItem.Builder()
            .setUri(mediaUri)
            .setMediaId(track.id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.title.ifBlank { "Untitled" })
                    .setArtist("ACE Music Studio")
                    .build()
            )
            .build()

        player.stop()
        player.setMediaItem(mediaItem)
        player.prepare()
        player.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        player.playWhenReady = true

        _state.update {
            it.copy(
                songId = track.id,
                title = track.title,
                caption = track.caption,
                status = track.status,
                seed = track.seed,
                coverUrl = track.coverUrl,
                isOffline = useOffline,
                canStreamFallback = false,
                isBuffering = true,
                isSeeking = false,
                positionMs = 0L,
                durationMs = 0L,
                bufferedFraction = if (useOffline) 1f else 0f,
                hasPrev = currentIndex > 0 || queue.size > 1,
                hasNext = currentIndex + 1 < queue.size || (it.repeatMode == Player.REPEAT_MODE_ALL && queue.size > 1),
                error = null
            )
        }
    }

    fun retry() {
        val track = lastLoadedTrack ?: return
        loadAndPlay(track)
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            player.pause()
        } else if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
            player.play()
        } else if (player.playbackState == Player.STATE_IDLE && lastLoadedTrack != null) {
            retry()
        } else {
            player.play()
        }
    }

    fun playPrev() {
        if (player.currentPosition > 4000L || queue.size <= 1) {
            player.seekTo(0L)
            _state.update { it.copy(positionMs = 0L) }
        } else {
            val prev = if (currentIndex > 0) currentIndex - 1 else queue.lastIndex
            playAtIndex(prev)
        }
    }

    fun playNext() {
        if (queue.isEmpty()) return
        val next = if (currentIndex + 1 < queue.size) currentIndex + 1 else 0
        playAtIndex(next)
    }

    fun skipBy(deltaMs: Long) {
        val max = player.duration.coerceAtLeast(0L)
        val target = (player.currentPosition + deltaMs).coerceIn(0L, if (max > 0L) max else Long.MAX_VALUE)
        player.seekTo(target)
        _state.update { it.copy(positionMs = target) }
    }

    fun setSeeking(seeking: Boolean) {
        _state.update { it.copy(isSeeking = seeking) }
    }

    fun previewSeek(positionMs: Long) {
        _state.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekTo(positionMs: Long) {
        val max = player.duration.coerceAtLeast(0L)
        val clamped = if (max > 0L) positionMs.coerceIn(0L, max) else positionMs.coerceAtLeast(0L)
        player.seekTo(clamped)
        _state.update { it.copy(positionMs = clamped, isSeeking = false) }
    }

    fun cycleRepeatMode() {
        val next = when (_state.value.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _state.update {
            it.copy(
                repeatMode = next,
                hasNext = currentIndex + 1 < queue.size || (next == Player.REPEAT_MODE_ALL && queue.size > 1)
            )
        }
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1f, 1.25f, 1.5f)
        val idx = speeds.indexOfFirst { kotlin.math.abs(it - _state.value.playbackSpeed) < 0.05f }
        val next = speeds[(idx + 1) % speeds.size]
        player.playbackParameters = PlaybackParameters(next)
        _state.update { it.copy(playbackSpeed = next) }
    }

    fun stop() {
        player.stop()
        stopProgressLoop()
        _state.value = PlayerState()
    }

    fun release() {
        stopProgressLoop()
        player.release()
    }

    private fun calcBufferedFraction(): Float {
        val dur = player.duration
        return if (dur > 0L) (player.bufferedPosition.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                if (!_state.value.isSeeking) {
                    _state.update {
                        it.copy(
                            positionMs = player.currentPosition.coerceAtLeast(0L),
                            durationMs = player.duration.coerceAtLeast(it.durationMs),
                            bufferedFraction = if (it.isOffline) 1f else calcBufferedFraction()
                        )
                    }
                }
                delay(300L)
            }
        }
    }

    private fun stopProgressLoop() {
        progressJob?.cancel()
        progressJob = null
    }
}
