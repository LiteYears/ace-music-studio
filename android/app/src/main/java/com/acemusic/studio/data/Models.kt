package com.acemusic.studio.data

data class ServerIdentity(
    val service: String,
    val version: String,
    val build: String
)

data class ServerInfo(
    val readiness: String,
    val busy: Boolean,
    val current: String? = null,
    val running: List<String> = emptyList(),
    val queued: List<String> = emptyList(),
    val lmBackend: String = "",
    val flashPrecision: String = "",
    val audioBackend: String = "",
    val audioDevice: String = "",
    val warmupSeconds: Double? = null,
    val loopDepth: Int? = null,
    val canInitialize: Boolean = false,
    val quotaDailyLimitSec: Int? = null,
    val quotaRemainingSec: Int? = null,
    val quotaResetAt: Long? = null,
    val quotaSource: String = "",
    val spaceMode: String = "bf16"
)

data class SpaceModeStatus(
    val mode: String = "bf16",
    val label: String = "Max Quality (BF16 + FP32)",
    val lmFolder: String = "lm",
    val updatedAt: Long? = null,
    val hfTokenConfigured: Boolean = true
)

data class HfTokenStatus(
    val configured: Boolean = false,
    val source: String = "none",
    val username: String? = null,
    val updatedAt: Long? = null
)

data class ServerLogLine(
    val text: String,
    val isError: Boolean
)

data class ExportFormat(
    val id: String,
    val media: String,
    val available: Boolean,
    val reason: String? = null
)

data class ConnectionHealth(
    val status: String = "offline", // offline, connecting, ready, warming, busy, cold, failed
    val latencyMs: Long? = null,
    val lastCheckedMs: Long = 0L,
    val consecutiveFailures: Int = 0,
    val error: String? = null
) {
    val isReachable: Boolean
        get() = status in setOf("ready", "warming", "busy", "cold", "failed")
    val isUsable: Boolean
        get() = status in setOf("ready", "busy")
}

data class SamplingConfig(
    val temperature: String = "",
    val topK: String = "",
    val topP: String = "",
    val penalty: String = ""
) {
    fun hasAny(): Boolean =
        temperature.isNotBlank() || topK.isNotBlank() || topP.isNotBlank() || penalty.isNotBlank()
}

data class CreateSongRequest(
    val caption: String,
    val lyrics: String = "",
    val duration: Double? = null,
    val maxDuration: Double? = null,
    val seed: Long? = null,
    val abc: Boolean = false,
    val music: Boolean = true,
    val score: String? = null,
    val scoreOctaves: Int = 0,
    val scoreSemitones: Int = 0,
    val bpm: Int? = null,
    val keyscale: String? = null,
    val timesignature: String? = null,
    val language: String? = null,
    val planCaption: String? = null,
    val planCaptionPrompt: Boolean = false,
    val streaming: Boolean = false,
    val batch: Int = 1,
    val concurrency: Int = 1,
    val workspace: String? = null,
    val sampler: String = "ab3",
    val steps: Int = 15,
    val cfgScale: Double? = null,
    val redo: Int? = null,
    val musicSampling: SamplingConfig? = null
)

data class CreatedSession(
    val primaryId: String,
    val status: String,
    val batchIds: List<String>,
    val resolvedSeed: Long?
)

data class RetakeRequest(
    val seconds: Double? = null,
    val until: Double? = null,
    val length: Double? = null,
    val rerender: Boolean = false,
    val strength: Double? = null,
    val seed: Long? = null,
    val caption: String? = null,
    val lyrics: String? = null,
    val nextLine: Int? = null
)

data class PlanPreview(
    val sessionId: String = "",
    val caption: String = "",
    val bpm: Int? = null,
    val keyscale: String = "",
    val timesignature: String = "",
    val language: String = "",
    val duration: Double? = null,
    val resolvedSeed: Long? = null
)

data class SongItem(
    val id: String,
    val title: String,
    val caption: String,
    val status: String,
    val seconds: Double,
    val seed: Long?,
    val rating: Int,
    val workspace: String = "default",
    val comment: String = "",
    val updated: Double,
    val coverPath: String?
)

data class SongDetail(
    val id: String,
    val status: String,
    val title: String,
    val caption: String,
    val lyrics: String,
    val comment: String,
    val workspace: String,
    val rating: Int,
    val duration: Double?,
    val seed: Long?,
    val bpm: Int?,
    val keyscale: String?,
    val timesignature: String?,
    val language: String?,
    val sampler: String?,
    val steps: Int?,
    val cfgScale: Double?,
    val abc: Boolean,
    val coverPath: String?,
    val rawOptionsJson: String = "{}"
)

data class LibraryPage(
    val sessions: List<SongItem>,
    val more: Boolean
)

data class WorkspaceItem(
    val id: String,
    val name: String
)

data class PlaylistItem(
    val id: String,
    val name: String,
    val songs: List<String>
)

data class LibraryMeta(
    val workspaces: List<WorkspaceItem> = listOf(WorkspaceItem("default", "")),
    val playlists: List<PlaylistItem> = emptyList()
)

data class GenerationProgress(
    val stage: String,
    val current: Int,
    val total: Int?
)

data class SongEvent(
    val seq: Long,
    val event: String,
    val status: String? = null,
    val elapsed: Double? = null,
    val seed: Long? = null,
    val audioEndSample: Long? = null,
    val sampleRate: Int = 48000,
    val abcText: String? = null,
    val stage: String? = null,
    val tokens: Int? = null,
    val message: String? = null,
    val bpm: Int? = null,
    val keyscale: String? = null,
    val timesignature: String? = null,
    val language: String? = null,
    val planCaption: String? = null,
    val planDuration: Double? = null,
    val samples: Long? = null
)

data class EventsPage(
    val status: String,
    val events: List<SongEvent>,
    val progress: GenerationProgress?
)

data class ExamplePrompt(
    val id: String,
    val language: String,
    val family: String,
    val style: String,
    val caption: String,
    val lyrics: String
)

data class SavedPrompt(
    val id: String,
    val created: Double,
    val name: String,
    val caption: String,
    val lyrics: String,
    val language: String,
    val style: String
)

data class GenerationState(
    val sessionId: String? = null,
    val batchIds: List<String> = emptyList(),
    val title: String = "",
    val status: String = "idle", // idle, created, queued, running, pausing, paused, stopped, complete, failed
    val stage: String = "",
    val progressCurrent: Int = 0,
    val progressTotal: Int? = null,
    val elapsedSeconds: Double = 0.0,
    val generatedAudioSeconds: Double = 0.0,
    val targetDurationSeconds: Double? = null,
    val progressFraction: Float? = null,
    val tokens: Int = 0,
    val resolvedSeed: Long? = null,
    val abcPreview: String = "",
    val planBpm: Int? = null,
    val planKey: String? = null,
    val planMeter: String? = null,
    val planLanguage: String? = null,
    val planCaption: String? = null,
    val isScoreOnly: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val warnings: List<String> = emptyList(),
    val errorMessage: String? = null,
    val lastSeq: Long = 0L,
    val autoDownloadState: String = "", // "", downloading, saved, failed
    val savedLocalPath: String? = null
) {
    val isActive: Boolean
        get() = status in setOf("created", "queued", "running", "pausing")
}

data class DownloadTaskState(
    val songId: String,
    val title: String,
    val format: String,
    val status: String = "downloading", // downloading, saved, failed
    val bytesRead: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val localPath: String? = null,
    val error: String? = null
) {
    val progressFraction: Float?
        get() = if (totalBytes > 0L) (bytesRead.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else null
}

object CuratedPrompts {
    val starters = listOf(
        ExamplePrompt(
            id = "starter-citypop",
            language = "en",
            family = "Pop",
            style = "City Pop",
            caption = "80s Japanese city pop, sparkling electric piano, slapping bassline, brass stabs, smooth female vocal, upbeat nostalgic groove, 114 BPM",
            lyrics = "[Verse]\nNeon mirrors on the bay\nMidnight highway fades away\nCassette spinning in the dash\nGolden memories in a flash\n\n[Chorus]\nDrive with me beneath the glow\nWhere the summer breezes blow\nHold the rhythm, don't let go\nTokyo radio plays it slow"
        ),
        ExamplePrompt(
            id = "starter-lofi",
            language = "instrumental",
            family = "Electronic",
            style = "Lo-Fi Hip-Hop",
            caption = "Warm dusty lo-fi chillhop beat, mellow Rhodes chords, vinyl crackle, soft boom bap drums, deep round sub bass, relaxing late-night study vibe, 82 BPM",
            lyrics = ""
        ),
        ExamplePrompt(
            id = "starter-synthwave",
            language = "instrumental",
            family = "Electronic",
            style = "Synthwave",
            caption = "Cinematic retrowave synthwave, pulsing analog arpeggios, gated reverb snare, soaring lead synth, wide atmospheric pads, night drive energy, 108 BPM",
            lyrics = ""
        ),
        ExamplePrompt(
            id = "starter-acoustic",
            language = "en",
            family = "Folk",
            style = "Indie Folk",
            caption = "Intimate indie acoustic folk, fingerpicked steel-string guitar, warm cello swell, gentle whispered male vocal, campfire storytelling mood, 94 BPM",
            lyrics = "[Verse]\nMorning fog across the pines\nCoffee cooling in my hands\nEvery road leaves winding lines\nBack to where the cabin stands\n\n[Chorus]\nOh the wind remembers names\nLong before the seasons turn\nThrough the quiet falling rain\nSteady little lanterns burn"
        ),
        ExamplePrompt(
            id = "starter-jazz",
            language = "instrumental",
            family = "Jazz",
            style = "Jazz Trio",
            caption = "Cozy late-night jazz trio, warm grand piano improvisation, upright walking bass, brushed snare drums, smoky lounge acoustics, swing feel, 98 BPM",
            lyrics = ""
        ),
        ExamplePrompt(
            id = "starter-orchestral",
            language = "instrumental",
            family = "Soundtrack",
            style = "Cinematic",
            caption = "Epic orchestral film score, sweeping string section, heroic French horns, thunderous taiko percussion, soaring choir swells, emotional crescendo, 120 BPM",
            lyrics = ""
        ),
        ExamplePrompt(
            id = "starter-rai",
            language = "ar",
            family = "World",
            style = "Modern Rai",
            caption = "Modern North African Rai pop fusion, emotional male vocal, expressive accordion synth, crisp darbuka and kick groove, warm electric guitar riff, nostalgic summer night vibe, 106 BPM",
            lyrics = ""
        ),
        ExamplePrompt(
            id = "starter-house",
            language = "instrumental",
            family = "Electronic",
            style = "Melodic House",
            caption = "Deep melodic house, four-on-the-floor kick, shimmering synth plucks, warm sub bass, airy vocal chops, hypnotic late-night club groove, 124 BPM",
            lyrics = ""
        )
    )
}
