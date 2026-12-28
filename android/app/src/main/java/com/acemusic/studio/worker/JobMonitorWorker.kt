package com.acemusic.studio.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.acemusic.studio.MainActivity
import com.acemusic.studio.api.AceMusicApi
import com.acemusic.studio.data.LocalLibraryDb
import com.acemusic.studio.data.SettingsStore
import com.acemusic.studio.player.AudioDownloader
import java.util.concurrent.TimeUnit

/**
 * Background WorkManager monitor for active or quota-held music generation jobs.
 * When a track finishes while the app is closed or screen is off, it optionally
 * auto-downloads the audio file and posts a tap-to-open notification.
 */
class JobMonitorWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val sessionId = inputData.getString(KEY_SESSION_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.failure()
        val title = inputData.getString(KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "ACE Track"

        val settings = SettingsStore(applicationContext)
        if (settings.serverUrl.isBlank()) return Result.failure()

        val api = AceMusicApi(
            baseUrlProvider = { settings.serverUrl },
            tokenProvider = { settings.apiToken }
        )

        return try {
            val page = api.getEvents(sessionId, since = 0L)
            when (page.status.lowercase()) {
                "complete" -> {
                    var downloadedNote = ""
                    if (settings.autoDownloadOnComplete && settings.getDownloadedMap()[sessionId] == null) {
                        try {
                            val downloader = AudioDownloader(applicationContext, api)
                            val savedFile = downloader.downloadTrack(sessionId, title, settings.downloadFormat).getOrNull()
                            savedFile?.absolutePath?.let { path ->
                                settings.recordDownloadedFile(sessionId, path)
                                LocalLibraryDb(applicationContext).setLocalPath(sessionId, path)
                                downloadedNote = " · Saved offline"
                            }
                        } catch (_: Exception) {
                            // Still notify completion even if auto-download failed
                        }
                    }
                    postNotification(
                        id = sessionId.hashCode(),
                        title = "Your track is ready!",
                        text = "$title$downloadedNote"
                    )
                    Result.success()
                }
                "failed" -> {
                    val err = page.events.lastOrNull { it.event == "error" }?.message
                        ?: "Generation failed. Open app for logs."
                    postNotification(
                        id = sessionId.hashCode(),
                        title = "Generation failed",
                        text = err.take(120)
                    )
                    Result.failure()
                }
                "stopped", "cancelled" -> Result.success()
                else -> Result.retry()
            }
        } catch (_: Exception) {
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
        }
    }

    private fun postNotification(id: Int, title: String, text: String) {
        ensureChannel()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(applicationContext).notify(id, notif)
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Music Generation",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "Notifies when background ACE Music tracks finish generating."
                    }
                )
            }
        }
    }

    companion object {
        private const val CHANNEL_ID = "ace_music_jobs"
        private const val KEY_SESSION_ID = "session_id"
        private const val KEY_TITLE = "title"
        private const val MAX_RETRIES = 120

        fun enqueue(context: Context, sessionId: String, title: String) {
            val req = OneTimeWorkRequestBuilder<JobMonitorWorker>()
                .setInputData(workDataOf(KEY_SESSION_ID to sessionId, KEY_TITLE to title))
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .setInitialDelay(20, TimeUnit.SECONDS)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("monitor_$sessionId", ExistingWorkPolicy.REPLACE, req)
        }

        fun cancel(context: Context, sessionId: String) {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork("monitor_$sessionId")
        }
    }
}
