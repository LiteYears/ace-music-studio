package com.acemusic.studio.player

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.acemusic.studio.api.AceMusicApi
import com.acemusic.studio.data.DownloadTaskState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class AudioDownloader(
    private val context: Context,
    private val api: AceMusicApi
) {
    private val _activeDownload = MutableStateFlow<DownloadTaskState?>(null)
    val activeDownload: StateFlow<DownloadTaskState?> = _activeDownload.asStateFlow()

    private fun downloadsDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: context.filesDir
        return File(base, "downloads").apply { mkdirs() }
    }

    fun targetFile(songId: String, title: String, format: String): File {
        val safeTitle = title
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_', '.')
            .take(42)
            .ifBlank { "ace_track" }
        val shortId = songId.take(8)
        return File(downloadsDir(), "${safeTitle}_${shortId}.${format.lowercase()}")
    }

    suspend fun downloadTrack(
        songId: String,
        title: String,
        format: String,
        saveToMediaStore: Boolean = true
    ): Result<File> {
        val cleanFormat = format.lowercase().ifBlank { "mp3" }
        val destFile = targetFile(songId, title, cleanFormat)
        _activeDownload.value = DownloadTaskState(
            songId = songId,
            title = title,
            format = cleanFormat,
            status = "downloading"
        )

        return try {
            val saved = api.downloadAudioToFile(
                sessionId = songId,
                format = cleanFormat,
                destFile = destFile
            ) { bytesRead, totalBytes, speed ->
                _activeDownload.value = DownloadTaskState(
                    songId = songId,
                    title = title,
                    format = cleanFormat,
                    status = "downloading",
                    bytesRead = bytesRead,
                    totalBytes = totalBytes,
                    speedBytesPerSec = speed
                )
            }

            if (saveToMediaStore) {
                exportToMusicLibrary(saved, title, cleanFormat)
            }

            _activeDownload.value = DownloadTaskState(
                songId = songId,
                title = title,
                format = cleanFormat,
                status = "saved",
                bytesRead = saved.length(),
                totalBytes = saved.length(),
                localPath = saved.absolutePath
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            _activeDownload.value = null
            throw e
        } catch (e: Exception) {
            _activeDownload.value = DownloadTaskState(
                songId = songId,
                title = title,
                format = cleanFormat,
                status = "failed",
                error = e.message ?: "Download failed"
            )
            Result.failure(e)
        }
    }

    fun clearDownloadState() {
        _activeDownload.value = null
    }

    private suspend fun exportToMusicLibrary(sourceFile: File, title: String, format: String) =
        withContext(Dispatchers.IO) {
            try {
                val mimeType = mimeForFormat(format)
                val fileName = sourceFile.name
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val resolver = context.contentResolver
                    val relativePath = "${Environment.DIRECTORY_MUSIC}/ACE Music Studio/"
                    // Remove any previous copy with the exact same name in our folder to avoid (1)/(2) duplicates.
                    resolver.delete(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        "${MediaStore.Audio.Media.DISPLAY_NAME} = ? AND ${MediaStore.Audio.Media.RELATIVE_PATH} = ?",
                        arrayOf(fileName, relativePath)
                    )
                    val values = ContentValues().apply {
                        put(MediaStore.Audio.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Audio.Media.TITLE, title.ifBlank { fileName })
                        put(MediaStore.Audio.Media.ARTIST, "ACE Music Studio")
                        put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/ACE Music Studio")
                        put(MediaStore.Audio.Media.IS_PENDING, 1)
                    }
                    val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out)
                        }
                    }
                    values.clear()
                    values.put(MediaStore.Audio.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } else {
                    @Suppress("DEPRECATION")
                    val publicDir = File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
                        "ACE Music Studio"
                    )
                    if (publicDir.mkdirs() || publicDir.exists()) {
                        val copy = File(publicDir, fileName)
                        FileInputStream(sourceFile).use { input ->
                            FileOutputStream(copy).use { output ->
                                input.copyTo(output)
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // App-private copy still succeeded and remains playable offline.
            }
        }

    fun shareAudio(file: File, title: String, format: String): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mimeForFormat(format)
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share $title").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        fun mimeForFormat(format: String): String = when (format.lowercase()) {
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            else -> "audio/mpeg"
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024) return String.format("%.0f KB", kb)
            val mb = kb / 1024.0
            return String.format("%.1f MB", mb)
        }
    }
}
