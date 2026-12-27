package com.acemusic.studio.data

data class ServerIdentity(
    val service: String,
    val version: String,
    val build: String
)

data class ServerInfo(
    val readiness: String,
    val busy: Boolean,
    val lmBackend: String,
    val flashPrecision: String,
    val audioBackend: String,
    val audioDevice: String,
    val warmupSeconds: Double?
)

data class CreateSongRequest(
    val caption: String,
    val lyrics: String = "",
    val duration: Double? = null,
    val seed: Long? = null,
    val abc: Boolean = false,
    val bpm: Int? = null,
    val keyscale: String? = null,
    val timesignature: String? = null,
    val language: String? = null,
    val sampler: String = "ab3",
    val steps: Int = 15
)

data class SongItem(
    val id: String,
    val title: String,
    val caption: String,
    val status: String,
    val seconds: Double,
    val seed: Long?,
    val rating: Int,
    val updated: Double,
    val coverPath: String?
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
    val audioEndSample: Long? = null,
    val sampleRate: Int = 48000,
    val abcText: String? = null,
    val stage: String? = null,
    val tokens: Int? = null,
    val message: String? = null,
    val bpm: Int? = null,
    val keyscale: String? = null,
    val planDuration: Double? = null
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

data class GenerationState(
    val sessionId: String? = null,
    val title: String = "",
    val status: String = "idle", // idle, running, queued, pausing, paused, stopped, complete, failed
    val stage: String = "",
    val elapsedSeconds: Double = 0.0,
    val generatedAudioSeconds: Double = 0.0,
    val targetDurationSeconds: Double? = null,
    val progressFraction: Float? = null,
    val tokens: Int = 0,
    val abcPreview: String = "",
    val planBpm: Int? = null,
    val planKey: String? = null,
    val errorMessage: String? = null,
    val lastSeq: Long = 0L
) {
    val isActive: Boolean
        get() = status in setOf("created", "queued", "running", "pausing")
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
        )
    )
}
