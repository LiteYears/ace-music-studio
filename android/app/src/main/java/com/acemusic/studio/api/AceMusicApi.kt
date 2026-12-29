package com.acemusic.studio.api

import com.acemusic.studio.data.CreateSongRequest
import com.acemusic.studio.data.CreatedSession
import com.acemusic.studio.data.EventsPage
import com.acemusic.studio.data.ExamplePrompt
import com.acemusic.studio.data.ExportFormat
import com.acemusic.studio.data.GenerationProgress
import com.acemusic.studio.data.LibraryMeta
import com.acemusic.studio.data.LibraryPage
import com.acemusic.studio.data.PlaylistItem
import com.acemusic.studio.data.RetakeRequest
import com.acemusic.studio.data.SavedPrompt
import com.acemusic.studio.data.ServerIdentity
import com.acemusic.studio.data.ServerInfo
import com.acemusic.studio.data.ServerLogLine
import com.acemusic.studio.data.SongDetail
import com.acemusic.studio.data.SongEvent
import com.acemusic.studio.data.SongItem
import com.acemusic.studio.data.WorkspaceItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

class AceMusicApi(
    private val baseUrlProvider: () -> String,
    private val tokenProvider: () -> String
) {
    private val connectionPool = ConnectionPool(5, 5, TimeUnit.MINUTES)

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectionPool(connectionPool)
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .addInterceptor { chain ->
            val req = chain.request().newBuilder()
                .header("User-Agent", USER_AGENT)
                .header("Accept", "application/json, */*;q=0.8")
                .build()
            chain.proceed(req)
        }
        .build()

    private val uploadClient: OkHttpClient = httpClient.newBuilder()
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(5, TimeUnit.MINUTES)
        .callTimeout(10, TimeUnit.MINUTES)
        .build()

    private val downloadClient: OkHttpClient = httpClient.newBuilder()
        .readTimeout(5, TimeUnit.MINUTES)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String = baseUrlProvider().trim().trimEnd('/')

    private fun requestBuilder(path: String): Request.Builder {
        val base = baseUrl()
        if (base.isBlank()) {
            throw ApiException(0, "Server URL is empty. Set it in the Connect tab.")
        }
        val builder = Request.Builder().url("$base$path")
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
        val map = mutableMapOf("User-Agent" to USER_AGENT)
        val token = tokenProvider().trim()
        if (token.isNotEmpty()) {
            map["Authorization"] = "Bearer $token"
        }
        return map
    }

    private suspend fun <T> withGetRetry(
        maxAttempts: Int = 3,
        block: suspend (attempt: Int) -> T
    ): T {
        var lastError: Throwable? = null
        for (attempt in 1..maxAttempts) {
            coroutineContext.ensureActive()
            try {
                return block(attempt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: ApiException) {
                lastError = e
                val retryable = e.code in RETRYABLE_HTTP_CODES
                if (!retryable || attempt == maxAttempts) throw e
                val backoffMs = e.retryAfterMs ?: (600L * (1L shl (attempt - 1))).coerceAtMost(5000L)
                delay(backoffMs)
            } catch (e: IOException) {
                lastError = e
                val retryable = e is SocketTimeoutException ||
                    e is ConnectException ||
                    e is SocketException ||
                    e is InterruptedIOException ||
                    e is UnknownHostException
                if (!retryable || attempt == maxAttempts) {
                    throw ApiException(0, friendlyNetworkError(e))
                }
                delay((700L * (1L shl (attempt - 1))).coerceAtMost(5000L))
            }
        }
        throw lastError ?: ApiException(0, "Request failed")
    }

    private suspend fun getJsonString(path: String, maxAttempts: Int = 3): String =
        withGetRetry(maxAttempts) {
            withContext(Dispatchers.IO) {
                val req = requestBuilder(path)
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val retryAfter = resp.header("Retry-After")?.toLongOrNull()?.times(1000L)
                        throw ApiException(
                            code = resp.code,
                            message = parseErrorMessage(resp.code, body, resp.message, resp.header("Content-Type")),
                            retryAfterMs = retryAfter?.coerceIn(500L, 10_000L)
                        )
                    }
                    if (looksLikeHtml(body, resp.header("Content-Type"))) {
                        throw ApiException(
                            502,
                            "Tunnel returned an HTML page instead of JSON. Check that the tunnel URL points to the ACE Music server."
                        )
                    }
                    body
                }
            }
        }

    private suspend fun postJson(path: String, payload: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.IO) {
            try {
                val req = requestBuilder(path)
                    .post(payload.toString().toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw ApiException(
                            code = resp.code,
                            message = parseErrorMessage(resp.code, body, resp.message, resp.header("Content-Type"))
                        )
                    }
                    if (body.isBlank()) JSONObject()
                    else if (looksLikeHtml(body, resp.header("Content-Type"))) {
                        throw ApiException(502, "Server or tunnel returned HTML instead of JSON.")
                    } else JSONObject(body)
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                throw ApiException(0, friendlyNetworkError(e))
            }
        }

    private fun looksLikeHtml(body: String, contentType: String?): Boolean {
        if (contentType?.contains("text/html", ignoreCase = true) == true) return true
        val head = body.trimStart().take(120).lowercase()
        return head.startsWith("<!doctype") || head.startsWith("<html")
    }

    private fun parseErrorMessage(
        code: Int,
        body: String,
        fallback: String,
        contentType: String?
    ): String {
        val lower = body.lowercase()
        if (looksLikeHtml(body, contentType) || lower.contains("cloudflare") || lower.contains("argo tunnel")) {
            return when {
                lower.contains("error 1033") || lower.contains("argo tunnel") ->
                    "Cloudflare tunnel is offline (Error 1033). Restart the Kaggle/server tunnel and paste the new URL."
                code == 502 || lower.contains("bad gateway") ->
                    "Tunnel reached Cloudflare, but the ACE Music server isn't responding (502 Bad Gateway)."
                code == 504 || lower.contains("gateway time-out") || lower.contains("timeout") ->
                    "Tunnel timed out waiting for the server (504). If on CPU, retry in a moment."
                code == 503 ->
                    "ACE Music server is starting or temporarily unavailable (503)."
                code == 530 || code == 521 || code == 522 || code == 523 || code == 524 ->
                    "Tunnel connection error (HTTP $code). Verify the server is still running."
                code == 404 ->
                    "Endpoint not found (404). Make sure the URL points directly to ACE Music."
                else ->
                    "Tunnel returned an HTML error page (HTTP $code)."
            }
        }
        return try {
            val obj = JSONObject(body)
            obj.optString("error")
                .ifBlank { obj.optString("detail") }
                .ifBlank { fallback.ifBlank { "HTTP $code error" } }
        } catch (_: Exception) {
            when (code) {
                401, 403 -> "Access denied (HTTP $code). Check your Bearer token or tunnel host settings."
                502 -> "Model process failed (502)."
                503 -> "Models are still loading or warming up (503)."
                else -> fallback.ifBlank { "Request failed (HTTP $code)" }
            }
        }
    }

    private fun friendlyNetworkError(e: IOException): String = when (e) {
        is UnknownHostException -> "Cannot resolve server hostname. Check internet connection or tunnel URL."
        is SocketTimeoutException -> "Connection timed out waiting for the tunnel/server."
        is ConnectException -> "Could not connect to server. Is it running?"
        else -> e.message?.takeIf { it.isNotBlank() } ?: "Network error talking to server."
    }

    // ---- Health, Info & Diagnostics ----

    suspend fun getIdentity(maxAttempts: Int = 2): ServerIdentity {
        val obj = JSONObject(getJsonString("/api/identity", maxAttempts))
        return ServerIdentity(
            service = obj.optString("service", "acemusic"),
            version = obj.optString("version", "unknown"),
            build = obj.optString("build", "")
        )
    }

    suspend fun getInfo(maxAttempts: Int = 2): ServerInfo {
        val obj = JSONObject(getJsonString("/api/info", maxAttempts))
        val runningArr = obj.optJSONArray("running") ?: JSONArray()
        val queuedArr = obj.optJSONArray("queued") ?: JSONArray()
        val running = buildList {
            for (i in 0 until runningArr.length()) {
                val id = runningArr.optString(i)
                if (id.isNotBlank()) add(id)
            }
        }
        val queued = buildList {
            for (i in 0 until queuedArr.length()) {
                val id = queuedArr.optString(i)
                if (id.isNotBlank()) add(id)
            }
        }
        return ServerInfo(
            readiness = obj.optString("readiness", "unknown"),
            busy = obj.optBoolean("busy", false),
            current = obj.optString("current").takeIf { it.isNotBlank() && it != "null" },
            running = running,
            queued = queued,
            lmBackend = obj.optString("lm_backend", ""),
            flashPrecision = obj.optString("flash_precision", ""),
            audioBackend = obj.optString("audio_backend", ""),
            audioDevice = obj.optString("audio_device", ""),
            warmupSeconds = obj.optDoubleOrNull("warmup_seconds"),
            loopDepth = obj.optIntOrNull("loop_depth"),
            canInitialize = obj.optBoolean("can_initialize", false),
            quotaDailyLimitSec = obj.optIntOrNull("quota_daily_limit_sec"),
            quotaRemainingSec = obj.optIntOrNull("quota_remaining_sec"),
            quotaResetAt = obj.optLongOrNull("quota_reset_at"),
            quotaSource = obj.optString("quota_source", ""),
            spaceMode = obj.optString("space_mode", "bf16").ifBlank { "bf16" }
        )
    }

    suspend fun getExportFormats(): List<ExportFormat> {
        val obj = JSONObject(getJsonString("/api/export/formats", maxAttempts = 2))
        val arr = obj.optJSONArray("formats") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val f = arr.optJSONObject(i) ?: continue
                add(
                    ExportFormat(
                        id = f.optString("id"),
                        media = f.optString("media"),
                        available = f.optBoolean("available", false),
                        reason = f.optString("reason").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
    }

    suspend fun fetchLogs(errorsOnly: Boolean = false): List<ServerLogLine> {
        val q = if (errorsOnly) "?errors=1" else ""
        val obj = JSONObject(getJsonString("/api/logs$q", maxAttempts = 1))
        val available = obj.optBoolean("available", true)
        if (!available) return emptyList()
        val arr = obj.optJSONArray("lines") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val line = arr.optJSONObject(i) ?: continue
                add(
                    ServerLogLine(
                        text = line.optString("text"),
                        isError = line.optBoolean("error", false)
                    )
                )
            }
        }
    }

    suspend fun wakeModel() {
        postJson("/api/model/wake")
    }

    suspend fun getHfTokenStatus(): com.acemusic.studio.data.HfTokenStatus {
        val obj = JSONObject(getJsonString("/api/admin/hf-token", maxAttempts = 1))
        return com.acemusic.studio.data.HfTokenStatus(
            configured = obj.optBoolean("configured", false),
            source = obj.optString("source", "none"),
            username = obj.optString("username").takeIf { it.isNotBlank() && it != "null" },
            updatedAt = obj.optLongOrNull("updated_at")
        )
    }

    suspend fun updateHfToken(token: String): Pair<com.acemusic.studio.data.HfTokenStatus, String> {
        val resp = postJson("/api/admin/hf-token", JSONObject().put("token", token.trim()))
        val status = com.acemusic.studio.data.HfTokenStatus(
            configured = resp.optBoolean("configured", true),
            source = resp.optString("source", "app"),
            username = resp.optString("username").takeIf { it.isNotBlank() && it != "null" },
            updatedAt = resp.optLongOrNull("updated_at")
        )
        return status to resp.optString("message", "Hugging Face token updated.")
    }

    suspend fun getSpaceMode(): com.acemusic.studio.data.SpaceModeStatus {
        val obj = JSONObject(getJsonString("/api/admin/space-mode", maxAttempts = 1))
        return com.acemusic.studio.data.SpaceModeStatus(
            mode = obj.optString("mode", "bf16").ifBlank { "bf16" },
            label = obj.optString("label", "Max Quality (BF16 + FP32)"),
            lmFolder = obj.optString("lm_folder", "lm"),
            updatedAt = obj.optLongOrNull("updated_at"),
            hfTokenConfigured = obj.optBoolean("hf_token_configured", true)
        )
    }

    suspend fun setSpaceMode(mode: String): Pair<com.acemusic.studio.data.SpaceModeStatus, String> {
        val resp = postJson("/api/admin/space-mode", JSONObject().put("mode", mode.trim().lowercase()))
        val status = com.acemusic.studio.data.SpaceModeStatus(
            mode = resp.optString("mode", mode),
            label = resp.optString("label", if (mode == "int4") "More Songs/Day (INT4)" else "Max Quality (BF16 + FP32)"),
            lmFolder = resp.optString("lm_folder", if (mode == "int4") "lm-int4" else "lm"),
            updatedAt = resp.optLongOrNull("updated_at"),
            hfTokenConfigured = true
        )
        return status to resp.optString("message", "Space precision mode updated.")
    }

    // ---- Session Creation & Control ----

    suspend fun createSession(request: CreateSongRequest): CreatedSession {
        val body = JSONObject().apply {
            put("caption", request.caption)
            if (request.lyrics.isNotBlank()) put("lyrics", request.lyrics)
            request.duration?.let { put("duration", it) }
            request.maxDuration?.let { put("max_duration", it) }
            request.seed?.let { put("seed", it) }
            put("abc", request.abc)
            put("music", request.music)
            request.score?.takeIf { it.isNotBlank() }?.let { score ->
                put("score", score)
                if (request.scoreOctaves != 0) put("score_octaves", request.scoreOctaves)
                if (request.scoreSemitones != 0) put("score_semitones", request.scoreSemitones)
            }
            request.bpm?.let { put("bpm", it) }
            request.keyscale?.takeIf { it.isNotBlank() }?.let { put("keyscale", it) }
            request.timesignature?.takeIf { it.isNotBlank() }?.let { put("timesignature", it) }
            request.language?.takeIf { it.isNotBlank() }?.let { put("language", it) }
            request.planCaption?.takeIf { it.isNotBlank() }?.let { pc ->
                put("plan_caption", pc)
                if (request.planCaptionPrompt) put("plan_caption_prompt", true)
            }
            put("streaming", request.streaming)
            if (request.batch > 1) {
                put("batch", request.batch.coerceIn(1, 4))
                put("concurrency", request.concurrency.coerceIn(1, 4))
            }
            request.workspace?.takeIf { it.isNotBlank() && it != "default" }?.let {
                put("workspace", it)
            }
            put("sampler", request.sampler)
            put("steps", request.steps)
            request.cfgScale?.let { put("cfg_scale", it) }
            request.redo?.let { put("redo", it) }
            request.musicSampling?.takeIf { it.hasAny() }?.let { ms ->
                val musicObj = JSONObject().apply {
                    ms.temperature.toDoubleOrNull()?.let { put("temperature", it) }
                    ms.topK.toIntOrNull()?.let { put("top_k", it) }
                    ms.topP.toDoubleOrNull()?.let { put("top_p", it) }
                    ms.penalty.toDoubleOrNull()?.let { put("penalty", it) }
                }
                if (musicObj.length() > 0) {
                    put("sampling", JSONObject().put("music", musicObj))
                }
            }
        }
        val resp = postJson("/api/sessions", body)
        val primaryId = resp.getString("id")
        val batchArr = resp.optJSONArray("batch")
        val batchIds = buildList {
            if (batchArr != null) {
                for (i in 0 until batchArr.length()) {
                    val id = batchArr.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
            if (isEmpty()) add(primaryId)
        }
        val optionsObj = resp.optJSONObject("options")
        return CreatedSession(
            primaryId = primaryId,
            status = resp.optString("status", "running"),
            batchIds = batchIds,
            resolvedSeed = optionsObj?.optLongOrNull("seed")
        )
    }

    suspend fun getSessionDetail(sessionId: String): SongDetail {
        val obj = JSONObject(getJsonString("/api/sessions/$sessionId", maxAttempts = 2))
        val options = obj.optJSONObject("options") ?: JSONObject()
        val song = obj.optJSONObject("song") ?: JSONObject()
        return SongDetail(
            id = obj.optString("id", sessionId),
            status = obj.optString("status", "complete"),
            title = song.optString("title", options.optString("caption", "Untitled").take(48)),
            caption = song.optString("caption").ifBlank { options.optString("caption", "") },
            lyrics = song.optString("lyrics").ifBlank { options.optString("lyrics", "") },
            comment = song.optString("comment", ""),
            workspace = song.optString("workspace", "default"),
            rating = song.optInt("rating", 0),
            duration = options.optDoubleOrNull("duration"),
            seed = options.optLongOrNull("seed"),
            bpm = options.optIntOrNull("bpm"),
            keyscale = options.optString("keyscale").takeIf { it.isNotBlank() && it != "null" },
            timesignature = options.optString("timesignature").takeIf { it.isNotBlank() && it != "null" },
            language = options.optString("language").takeIf { it.isNotBlank() && it != "null" },
            sampler = options.optString("sampler").takeIf { it.isNotBlank() && it != "null" },
            steps = options.optIntOrNull("steps"),
            cfgScale = options.optDoubleOrNull("cfg_scale"),
            abc = options.optBoolean("abc", false),
            coverPath = song.optString("cover").takeIf { it.isNotBlank() && it != "null" },
            rawOptionsJson = options.toString()
        )
    }

    suspend fun getEvents(sessionId: String, since: Long): EventsPage {
        val obj = JSONObject(
            getJsonString("/api/sessions/$sessionId/events?since=$since&progress=1", maxAttempts = 2)
        )
        val status = obj.optString("status", "running")
        val eventsArr = obj.optJSONArray("events") ?: JSONArray()
        val parsed = buildList {
            for (i in 0 until eventsArr.length()) {
                val e = eventsArr.optJSONObject(i) ?: continue
                val evName = e.optString("event")
                val meta = e.optJSONObject("metadata")
                add(
                    SongEvent(
                        seq = e.optLong("seq"),
                        event = evName,
                        status = if (e.has("status") && !e.isNull("status")) e.optString("status") else null,
                        elapsed = e.optDoubleOrNull("elapsed"),
                        seed = e.optLongOrNull("seed"),
                        audioEndSample = if (evName == "audio" && e.has("end") && !e.isNull("end")) e.optLong("end") else null,
                        sampleRate = e.optInt("sample_rate", 48000),
                        abcText = if (e.has("text") && !e.isNull("text")) e.optString("text") else null,
                        stage = if (e.has("stage") && !e.isNull("stage")) e.optString("stage") else null,
                        tokens = e.optIntOrNull("tokens"),
                        message = if (e.has("message") && !e.isNull("message")) e.optString("message") else null,
                        bpm = meta?.optIntOrNull("bpm"),
                        keyscale = meta?.optString("keyscale")?.takeIf { it.isNotBlank() && it != "null" },
                        timesignature = meta?.optString("timesignature")?.takeIf { it.isNotBlank() && it != "null" },
                        language = meta?.optString("language")?.takeIf { it.isNotBlank() && it != "null" },
                        planCaption = meta?.optString("caption")?.takeIf { it.isNotBlank() && it != "null" },
                        planDuration = meta?.optDoubleOrNull("duration"),
                        samples = e.optLongOrNull("samples")
                    )
                )
            }
        }
        val progObj = obj.optJSONObject("progress")
        val progress = progObj?.let {
            GenerationProgress(
                stage = it.optString("stage", ""),
                current = it.optInt("current", 0),
                total = it.optIntOrNull("total")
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

    suspend fun retakeSession(sessionId: String, request: RetakeRequest): CreatedSession {
        val body = JSONObject().apply {
            if (request.rerender) {
                put("rerender", true)
                request.strength?.let { put("strength", it.coerceIn(0.05, 1.0)) }
            } else {
                request.seconds?.let { put("seconds", it) }
                request.until?.let { put("until", it) }
                request.length?.let { put("length", it) }
                request.nextLine?.let { put("next_line", it) }
            }
            request.seed?.let { put("seed", it) }
            request.caption?.takeIf { it.isNotBlank() }?.let { put("caption", it) }
            request.lyrics?.takeIf { it.isNotBlank() }?.let { put("lyrics", it) }
        }
        val resp = postJson("/api/sessions/$sessionId/retake", body)
        val newId = resp.getString("id")
        val optionsObj = resp.optJSONObject("options")
        return CreatedSession(
            primaryId = newId,
            status = resp.optString("status", "running"),
            batchIds = listOf(newId),
            resolvedSeed = optionsObj?.optLongOrNull("seed")
        )
    }

    suspend fun fetchScore(sessionId: String): String {
        val resp = postJson("/api/sessions/$sessionId/score")
        return resp.optString("abc", "")
    }

    // ---- Streaming Audio Download (Atomic .part + Retries + Speed) ----

    suspend fun downloadAudioToFile(
        sessionId: String,
        format: String,
        destFile: File,
        onProgress: (bytesRead: Long, totalBytes: Long, speedBytesPerSec: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        destFile.parentFile?.mkdirs()
        val tempFile = File(destFile.parentFile, "${destFile.name}.part")
        var lastError: Exception? = null

        for (attempt in 1..3) {
            coroutineContext.ensureActive()
            try {
                if (tempFile.exists()) tempFile.delete()
                val req = requestBuilder("/api/sessions/$sessionId/$format")
                    .header("Accept", "audio/*, application/octet-stream, */*")
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()

                downloadClient.newCall(req).execute().use { resp ->
                    val contentType = resp.header("Content-Type")
                    if (!resp.isSuccessful) {
                        val errBody = resp.body?.string().orEmpty()
                        val msg = parseErrorMessage(resp.code, errBody, resp.message, contentType)
                        throw ApiException(resp.code, msg)
                    }
                    if (contentType?.contains("text/html", ignoreCase = true) == true) {
                        throw ApiException(502, "Tunnel returned an HTML error page instead of audio.")
                    }

                    val body = resp.body ?: throw ApiException(502, "Empty audio response from server.")
                    val totalBytes = body.contentLength()
                    var bytesRead = 0L
                    val startedAt = System.currentTimeMillis()
                    var lastReportAt = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var checkedHeader = false
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (!checkedHeader && read > 0) {
                                    val head = String(buffer, 0, minOf(read, 128), Charsets.UTF_8)
                                        .trimStart()
                                        .lowercase()
                                    if (head.startsWith("<!doctype") || head.startsWith("<html")) {
                                        throw ApiException(502, "Tunnel returned an HTML error page instead of audio.")
                                    }
                                    checkedHeader = true
                                }
                                output.write(buffer, 0, read)
                                bytesRead += read

                                val now = System.currentTimeMillis()
                                if (now - lastReportAt >= 120L || (totalBytes > 0 && bytesRead == totalBytes)) {
                                    val elapsedMs = (now - startedAt).coerceAtLeast(1L)
                                    val speed = (bytesRead * 1000L) / elapsedMs
                                    onProgress(bytesRead, totalBytes, speed)
                                    lastReportAt = now
                                }
                            }
                            output.flush()
                        }
                    }

                    if (bytesRead <= 0L) {
                        throw ApiException(502, "Downloaded audio file was empty.")
                    }
                    if (totalBytes > 0L && bytesRead < totalBytes) {
                        throw IOException("Download interrupted ($bytesRead of $totalBytes bytes).")
                    }
                    if (destFile.exists()) destFile.delete()
                    if (!tempFile.renameTo(destFile)) {
                        tempFile.copyTo(destFile, overwrite = true)
                        tempFile.delete()
                    }
                    val elapsedMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                    onProgress(bytesRead, bytesRead, (bytesRead * 1000L) / elapsedMs)
                    return@withContext destFile
                }
            } catch (e: CancellationException) {
                tempFile.delete()
                throw e
            } catch (e: ApiException) {
                tempFile.delete()
                lastError = e
                val retryable = e.code in RETRYABLE_HTTP_CODES
                if (!retryable || attempt == 3) throw e
                delay(1000L * attempt)
            } catch (e: IOException) {
                tempFile.delete()
                lastError = e
                if (attempt == 3) throw ApiException(0, friendlyNetworkError(e))
                delay(1200L * attempt)
            }
        }
        throw lastError ?: ApiException(0, "Audio download failed.")
    }

    // ---- Library, Workspaces, Playlists & Upload ----

    suspend fun listSessions(
        query: String = "",
        sort: String = "newest",
        offset: Int = 0,
        workspace: String? = null,
        playlist: String? = null
    ): LibraryPage {
        val params = buildList {
            add("q=${URLEncoder.encode(query, "UTF-8")}")
            add("sort=${URLEncoder.encode(sort, "UTF-8")}")
            add("offset=$offset")
            if (!workspace.isNullOrBlank()) {
                add("workspace=${URLEncoder.encode(workspace, "UTF-8")}")
            }
            if (!playlist.isNullOrBlank()) {
                add("playlist=${URLEncoder.encode(playlist, "UTF-8")}")
            }
        }.joinToString("&")

        val obj = JSONObject(getJsonString("/api/sessions?$params", maxAttempts = 2))
        val arr = obj.optJSONArray("sessions") ?: JSONArray()
        val songs = buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                add(
                    SongItem(
                        id = s.getString("id"),
                        title = s.optString("title", "Untitled"),
                        caption = s.optString("caption", ""),
                        status = s.optString("status", "complete"),
                        seconds = s.optDouble("seconds", 0.0),
                        seed = s.optLongOrNull("seed"),
                        rating = s.optInt("rating", 0),
                        workspace = s.optString("workspace", "default"),
                        comment = s.optString("comment", ""),
                        updated = s.optDouble("updated", 0.0),
                        coverPath = s.optString("cover").takeIf { it.isNotBlank() && it != "null" }
                    )
                )
            }
        }
        return LibraryPage(sessions = songs, more = obj.optBoolean("more", false))
    }

    suspend fun updateSong(
        sessionId: String,
        title: String? = null,
        rating: Int? = null,
        workspace: String? = null,
        comment: String? = null,
        caption: String? = null,
        lyrics: String? = null
    ) {
        val body = JSONObject().apply {
            title?.let { put("title", it) }
            rating?.let { put("rating", it) }
            workspace?.let { put("workspace", it) }
            comment?.let { put("comment", it) }
            caption?.let { put("caption", it) }
            lyrics?.let { put("lyrics", it) }
        }
        postJson("/api/sessions/$sessionId/song", body)
    }

    suspend fun setRating(sessionId: String, rating: Int) =
        updateSong(sessionId = sessionId, rating = rating)

    suspend fun uploadAudioFile(
        file: File,
        filename: String,
        mimeType: String?,
        workspace: String = "default"
    ): String = withContext(Dispatchers.IO) {
        try {
            val encodedName = URLEncoder.encode(filename, "UTF-8").replace("+", "%20")
            val encodedWs = URLEncoder.encode(workspace, "UTF-8").replace("+", "%20")
            val media = (mimeType ?: "application/octet-stream").toMediaTypeOrNull()
                ?: "application/octet-stream".toMediaType()
            val body = okhttp3.RequestBody.create(media, file)
            val req = requestBuilder("/api/library/upload")
                .header("X-Filename", encodedName)
                .header("X-Workspace", encodedWs)
                .post(body)
                .build()
            uploadClient.newCall(req).execute().use { resp ->
                val respBody = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw ApiException(
                        resp.code,
                        parseErrorMessage(resp.code, respBody, resp.message, resp.header("Content-Type"))
                    )
                }
                val obj = if (respBody.isBlank()) JSONObject() else JSONObject(respBody)
                obj.optString("id")
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(0, friendlyNetworkError(e))
        }
    }

    suspend fun uploadAudio(
        bytes: ByteArray,
        filename: String,
        mimeType: String?,
        workspace: String = "default"
    ): String = withContext(Dispatchers.IO) {
        try {
            val encodedName = URLEncoder.encode(filename, "UTF-8").replace("+", "%20")
            val encodedWs = URLEncoder.encode(workspace, "UTF-8").replace("+", "%20")
            val media = (mimeType ?: "application/octet-stream").toMediaTypeOrNull()
                ?: "application/octet-stream".toMediaType()
            val req = requestBuilder("/api/library/upload")
                .header("X-Filename", encodedName)
                .header("X-Workspace", encodedWs)
                .post(bytes.toRequestBody(media))
                .build()
            uploadClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    throw ApiException(
                        resp.code,
                        parseErrorMessage(resp.code, body, resp.message, resp.header("Content-Type"))
                    )
                }
                val obj = if (body.isBlank()) JSONObject() else JSONObject(body)
                obj.optString("id")
            }
        } catch (e: ApiException) {
            throw e
        } catch (e: IOException) {
            throw ApiException(0, friendlyNetworkError(e))
        }
    }

    suspend fun getLibraryMeta(): LibraryMeta =
        parseLibraryMeta(JSONObject(getJsonString("/api/library", maxAttempts = 2)))

    suspend fun libraryAction(action: String, fields: Map<String, String>): LibraryMeta {
        val body = JSONObject().put("action", action)
        fields.forEach { (k, v) -> body.put(k, v) }
        return parseLibraryMeta(postJson("/api/library", body))
    }

    suspend fun deleteSong(sessionId: String) {
        libraryAction("delete_song", mapOf("id" to sessionId))
    }

    private fun parseLibraryMeta(obj: JSONObject): LibraryMeta {
        val wsArr = obj.optJSONArray("workspaces") ?: JSONArray()
        val workspaces = buildList {
            for (i in 0 until wsArr.length()) {
                val w = wsArr.optJSONObject(i) ?: continue
                add(WorkspaceItem(id = w.optString("id", "default"), name = w.optString("name", "")))
            }
            if (isEmpty()) add(WorkspaceItem("default", ""))
        }
        val plArr = obj.optJSONArray("playlists") ?: JSONArray()
        val playlists = buildList {
            for (i in 0 until plArr.length()) {
                val p = plArr.optJSONObject(i) ?: continue
                val songsArr = p.optJSONArray("songs") ?: JSONArray()
                val songIds = buildList {
                    for (j in 0 until songsArr.length()) {
                        val id = songsArr.optString(j)
                        if (id.isNotBlank()) add(id)
                    }
                }
                add(PlaylistItem(id = p.optString("id"), name = p.optString("name"), songs = songIds))
            }
        }
        return LibraryMeta(workspaces = workspaces, playlists = playlists)
    }

    // ---- Prompts (Built-in 200 + Saved Mine) ----

    suspend fun fetchExamples(): List<ExamplePrompt> {
        val raw = try {
            getJsonString("/api/examples", maxAttempts = 1)
        } catch (_: Exception) {
            getJsonString("/examples.json", maxAttempts = 1)
        }.trim()
        val arr = if (raw.startsWith("{")) {
            JSONObject(raw).optJSONArray("examples") ?: JSONArray()
        } else {
            JSONArray(raw)
        }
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

    suspend fun fetchSavedPrompts(): List<SavedPrompt> {
        val obj = JSONObject(getJsonString("/api/prompts", maxAttempts = 2))
        val arr = obj.optJSONArray("prompts") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(parseSavedPrompt(p))
            }
        }
    }

    suspend fun savePrompt(
        name: String,
        caption: String,
        lyrics: String,
        language: String = "",
        style: String = ""
    ): SavedPrompt {
        val body = JSONObject()
            .put("action", "save")
            .put("name", name)
            .put("caption", caption)
            .put("lyrics", lyrics)
            .put("language", language)
            .put("style", style)
        return parseSavedPrompt(postJson("/api/prompts", body))
    }

    suspend fun updatePrompt(
        id: String,
        name: String,
        caption: String,
        lyrics: String,
        language: String = "",
        style: String = ""
    ): SavedPrompt {
        val body = JSONObject()
            .put("action", "update")
            .put("id", id)
            .put("name", name)
            .put("caption", caption)
            .put("lyrics", lyrics)
            .put("language", language)
            .put("style", style)
        return parseSavedPrompt(postJson("/api/prompts", body))
    }

    suspend fun deletePrompt(id: String) {
        postJson("/api/prompts", JSONObject().put("action", "delete").put("id", id))
    }

    private fun parseSavedPrompt(p: JSONObject): SavedPrompt = SavedPrompt(
        id = p.optString("id"),
        created = p.optDouble("created", 0.0),
        name = p.optString("name", "Saved Prompt"),
        caption = p.optString("caption", ""),
        lyrics = p.optString("lyrics", ""),
        language = p.optString("language", ""),
        style = p.optString("style", "")
    )

    private fun JSONObject.optDoubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { !it.isNaN() } else null

    private fun JSONObject.optIntOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optLongOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null

    companion object {
        private const val USER_AGENT = "ACEMusicStudio-Android/2.0"
        private val RETRYABLE_HTTP_CODES = setOf(429, 502, 503, 504, 520, 521, 522, 523, 524)
    }
}

class ApiException(
    val code: Int,
    message: String,
    val retryAfterMs: Long? = null
) : IOException(message)
