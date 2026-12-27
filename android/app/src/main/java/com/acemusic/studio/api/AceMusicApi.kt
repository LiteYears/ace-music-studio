package com.acemusic.studio.api

import com.acemusic.studio.data.CreateSongRequest
import com.acemusic.studio.data.EventsPage
import com.acemusic.studio.data.ExamplePrompt
import com.acemusic.studio.data.GenerationProgress
import com.acemusic.studio.data.ServerIdentity
import com.acemusic.studio.data.ServerInfo
import com.acemusic.studio.data.SongEvent
import com.acemusic.studio.data.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class AceMusicApi(
    private val baseUrlProvider: () -> String,
    private val tokenProvider: () -> String
) {
    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = baseUrlProvider().trimEnd('/')

    private fun requestBuilder(path: String): Request.Builder {
        val builder = Request.Builder().url("${baseUrl()}$path")
        val token = tokenProvider().trim()
        if (token.isNotEmpty()) {
            builder.header("Authorization", "Bearer $token")
        }
        return builder
    }

    fun audioUrl(sessionId: String, format: String = "mp3"): String =
        "${baseUrl()}/api/sessions/$sessionId/$format"

    fun coverUrl(sessionId: String, coverPath: String?): String? {
        if (coverPath.isNullOrBlank()) return null
        return if (coverPath.startsWith("http")) coverPath else "${baseUrl()}$coverPath"
    }

    fun authHeaders(): Map<String, String> {
        val token = tokenProvider().trim()
        return if (token.isNotEmpty()) mapOf("Authorization" to "Bearer $token") else emptyMap()
    }

    private suspend fun getJsonString(path: String): String = withContext(Dispatchers.IO) {
        val req = requestBuilder(path).get().build()
        httpClient.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw ApiException(resp.code, parseErrorMessage(body, resp.message))
            }
            body
        }
    }

    private suspend fun postJson(path: String, payload: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) {
            val req = requestBuilder(path)
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw ApiException(resp.code, parseErrorMessage(body, resp.message))
                }
                if (body.isBlank()) JSONObject() else JSONObject(body)
            }
        }

    private fun parseErrorMessage(body: String, fallback: String): String {
        return try {
            val obj = JSONObject(body)
            obj.optString("error").ifBlank { fallback }
        } catch (_: Exception) {
            fallback.ifBlank { "Request failed" }
        }
    }

    suspend fun getIdentity(): ServerIdentity {
        val obj = JSONObject(getJsonString("/api/identity"))
        return ServerIdentity(
            service = obj.optString("service", "acemusic"),
            version = obj.optString("version", "unknown"),
            build = obj.optString("build", "")
        )
    }

    suspend fun getInfo(): ServerInfo {
        val obj = JSONObject(getJsonString("/api/info"))
        return ServerInfo(
            readiness = obj.optString("readiness", "unknown"),
            busy = obj.optBoolean("busy", false),
            lmBackend = obj.optString("lm_backend", ""),
            flashPrecision = obj.optString("flash_precision", ""),
            audioBackend = obj.optString("audio_backend", ""),
            audioDevice = obj.optString("audio_device", ""),
            warmupSeconds = if (obj.has("warmup_seconds") && !obj.isNull("warmup_seconds")) {
                obj.optDouble("warmup_seconds")
            } else null
        )
    }

    suspend fun createSession(request: CreateSongRequest): Pair<String, String> {
        val body = JSONObject().apply {
            put("caption", request.caption)
            if (request.lyrics.isNotBlank()) put("lyrics", request.lyrics)
            request.duration?.let { put("duration", it) }
            request.seed?.let { put("seed", it) }
            put("abc", request.abc)
            request.bpm?.let { put("bpm", it) }
            request.keyscale?.takeIf { it.isNotBlank() }?.let { put("keyscale", it) }
            request.timesignature?.takeIf { it.isNotBlank() }?.let { put("timesignature", it) }
            request.language?.takeIf { it.isNotBlank() }?.let { put("language", it) }
            put("sampler", request.sampler)
            put("steps", request.steps)
            put("streaming", true)
        }
        val resp = postJson("/api/sessions", body)
        return resp.getString("id") to resp.optString("status", "running")
    }

    suspend fun getEvents(sessionId: String, since: Long): EventsPage {
        val obj = JSONObject(getJsonString("/api/sessions/$sessionId/events?since=$since&progress=1"))
        val status = obj.optString("status", "running")
        val eventsArr = obj.optJSONArray("events") ?: JSONArray()
        val parsed = buildList {
            for (i in 0 until eventsArr.length()) {
                val e = eventsArr.optJSONObject(i) ?: continue
                val meta = e.optJSONObject("metadata")
                add(
                    SongEvent(
                        seq = e.optLong("seq"),
                        event = e.optString("event"),
                        status = if (e.has("status")) e.optString("status") else null,
                        elapsed = if (e.has("elapsed")) e.optDouble("elapsed") else null,
                        audioEndSample = if (e.has("end") && e.optString("event") == "audio") e.optLong("end") else null,
                        sampleRate = e.optInt("sample_rate", 48000),
                        abcText = if (e.has("text")) e.optString("text") else null,
                        stage = if (e.has("stage")) e.optString("stage") else null,
                        tokens = if (e.has("tokens")) e.optInt("tokens") else null,
                        message = if (e.has("message")) e.optString("message") else null,
                        bpm = meta?.takeIf { it.has("bpm") }?.optInt("bpm"),
                        keyscale = meta?.optString("keyscale")?.takeIf { it.isNotBlank() },
                        planDuration = meta?.takeIf { it.has("duration") }?.optDouble("duration")
                    )
                )
            }
        }
        val progObj = obj.optJSONObject("progress")
        val progress = progObj?.let {
            GenerationProgress(
                stage = it.optString("stage", ""),
                current = it.optInt("current", 0),
                total = if (it.has("total") && !it.isNull("total")) it.optInt("total") else null
            )
        }
        return EventsPage(status = status, events = parsed, progress = progress)
    }

    suspend fun pauseSession(sessionId: String) {
        postJson("/api/sessions/$sessionId/pause")
    }

    suspend fun resumeSession(sessionId: String) {
        postJson("/api/sessions/$sessionId/resume")
    }

    suspend fun stopSession(sessionId: String) {
        postJson("/api/sessions/$sessionId/stop")
    }

    suspend fun retakeSession(sessionId: String, fromSeconds: Double): Pair<String, String> {
        val body = JSONObject().put("seconds", fromSeconds)
        val resp = postJson("/api/sessions/$sessionId/retake", body)
        return resp.getString("id") to resp.optString("status", "running")
    }

    suspend fun fetchScore(sessionId: String): String {
        val resp = postJson("/api/sessions/$sessionId/score")
        return resp.optString("abc", "")
    }

    suspend fun listSessions(query: String = "", sort: String = "newest", offset: Int = 0): List<SongItem> {
        val encodedQ = URLEncoder.encode(query, "UTF-8")
        val obj = JSONObject(getJsonString("/api/sessions?q=$encodedQ&sort=$sort&offset=$offset"))
        val arr = obj.optJSONArray("sessions") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                add(
                    SongItem(
                        id = s.getString("id"),
                        title = s.optString("title", "Untitled"),
                        caption = s.optString("caption", ""),
                        status = s.optString("status", "complete"),
                        seconds = s.optDouble("seconds", 0.0),
                        seed = if (s.has("seed") && !s.isNull("seed")) s.optLong("seed") else null,
                        rating = s.optInt("rating", 0),
                        updated = s.optDouble("updated", 0.0),
                        coverPath = s.optString("cover").takeIf { it.isNotBlank() }
                    )
                )
            }
        }
    }

    suspend fun setRating(sessionId: String, rating: Int) {
        postJson("/api/sessions/$sessionId/song", JSONObject().put("rating", rating))
    }

    suspend fun deleteSong(sessionId: String) {
        postJson(
            "/api/library",
            JSONObject()
                .put("action", "delete_song")
                .put("id", sessionId)
        )
    }

    suspend fun fetchExamples(): List<ExamplePrompt> {
        val raw = getJsonString("/examples.json")
        val arr = JSONArray(raw)
        return buildList {
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                add(
                    ExamplePrompt(
                        id = e.optString("id", i.toString()),
                        language = e.optString("language", ""),
                        family = e.optString("family", ""),
                        style = e.optString("style", ""),
                        caption = e.optString("caption", ""),
                        lyrics = e.optString("lyrics", "")
                    )
                )
            }
        }
    }
}

class ApiException(val code: Int, message: String) : IOException(message)
