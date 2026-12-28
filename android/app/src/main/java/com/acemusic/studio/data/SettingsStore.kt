package com.acemusic.studio.data

import android.content.Context
import android.content.SharedPreferences
import com.acemusic.studio.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("ace_music_prefs", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER_URL, DEFAULT_CLOUD_URL) ?: DEFAULT_CLOUD_URL
        set(value) {
            val normalized = normalizeUrl(value)
            prefs.edit().putString(KEY_SERVER_URL, normalized).apply()
            if (normalized.isNotBlank()) addRecentUrl(normalized)
        }

    var recentUrls: List<String>
        get() {
            val raw = prefs.getString(KEY_RECENT_URLS, "[]") ?: "[]"
            return try {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val u = arr.optString(i)
                        if (u.isNotBlank()) add(u)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
        private set(value) {
            val arr = JSONArray()
            value.distinct().take(6).forEach { arr.put(it) }
            prefs.edit().putString(KEY_RECENT_URLS, arr.toString()).apply()
        }

    private fun addRecentUrl(url: String) {
        recentUrls = (listOf(url) + recentUrls.filterNot { it == url }).take(6)
    }

    var apiToken: String
        get() {
            val saved = prefs.getString(KEY_API_TOKEN, "")?.trim().orEmpty()
            if (saved.isNotEmpty()) return saved
            return if (serverUrl == DEFAULT_CLOUD_URL) BuildConfig.DEFAULT_API_TOKEN else ""
        }
        set(value) {
            prefs.edit().putString(KEY_API_TOKEN, value.trim()).apply()
        }

    var downloadFormat: String
        get() = prefs.getString(KEY_FORMAT, "mp3") ?: "mp3"
        set(value) {
            prefs.edit().putString(KEY_FORMAT, value).apply()
        }

    var autoDownloadOnComplete: Boolean
        get() = prefs.getBoolean(KEY_AUTO_DOWNLOAD, true)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_DOWNLOAD, value).apply()
        }

    var autoPlayOnComplete: Boolean
        get() = prefs.getBoolean(KEY_AUTO_PLAY, false)
        set(value) {
            prefs.edit().putBoolean(KEY_AUTO_PLAY, value).apply()
        }

    var preferOfflinePlayback: Boolean
        get() = prefs.getBoolean(KEY_PREFER_OFFLINE, true)
        set(value) {
            prefs.edit().putBoolean(KEY_PREFER_OFFLINE, value).apply()
        }

    var streamingEnabled: Boolean
        get() = prefs.getBoolean(KEY_STREAMING, false)
        set(value) {
            prefs.edit().putBoolean(KEY_STREAMING, value).apply()
        }

    fun getDownloadedMap(): Map<String, String> {
        val raw = prefs.getString(KEY_DOWNLOADED_MAP, "{}") ?: "{}"
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val path = obj.optString(id)
                if (path.isNotBlank() && File(path).exists()) {
                    result[id] = path
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun recordDownloadedFile(songId: String, path: String) {
        val current = getDownloadedMap().toMutableMap()
        current[songId] = path
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_DOWNLOADED_MAP, obj.toString()).apply()
    }

    fun removeDownloadedFile(songId: String) {
        val current = getDownloadedMap().toMutableMap()
        current.remove(songId)
        val obj = JSONObject()
        current.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(KEY_DOWNLOADED_MAP, obj.toString()).apply()
    }

    companion object {
        const val DEFAULT_CLOUD_URL = "https://ace-music-control-plane.acemusic-guesmia.workers.dev"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_RECENT_URLS = "recent_urls"
        private const val KEY_API_TOKEN = "api_token"
        private const val KEY_FORMAT = "download_format"
        private const val KEY_AUTO_DOWNLOAD = "auto_download"
        private const val KEY_AUTO_PLAY = "auto_play"
        private const val KEY_PREFER_OFFLINE = "prefer_offline"
        private const val KEY_STREAMING = "streaming_enabled"
        private const val KEY_DOWNLOADED_MAP = "downloaded_files_map"

        fun normalizeUrl(raw: String): String {
            var trimmed = raw.trim().replace("\\s+".toRegex(), "").trimEnd('/')
            if (trimmed.endsWith("/api")) {
                trimmed = trimmed.removeSuffix("/api").trimEnd('/')
            }
            if (trimmed.isNotEmpty() && !trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                val isLocal = trimmed.startsWith("127.") ||
                    trimmed.startsWith("10.") ||
                    trimmed.startsWith("192.168.") ||
                    trimmed.startsWith("100.") ||
                    trimmed.startsWith("localhost")
                trimmed = if (isLocal) "http://$trimmed" else "https://$trimmed"
            }
            return trimmed
        }
    }
}
