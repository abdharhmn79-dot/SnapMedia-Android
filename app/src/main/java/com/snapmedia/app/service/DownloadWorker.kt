package com.snapmedia.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.snapmedia.app.MainActivity
import com.snapmedia.app.R
import com.snapmedia.app.SnapMediaApp
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.core.util.FormatUtils
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.data.local.DownloadDao
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class DownloadWorker(
    private val appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override suspend fun doWork(): Result {
        val taskId = inputData.getString(KEY_TASK_ID) ?: return Result.failure()
        val app = appContext.applicationContext as SnapMediaApp
        val dao = app.container.database.downloadDao()
        val settings = app.container.settingsDataStore.current()
        val engine = app.container.ytDlpEngine
        val notifId = taskId.hashCode() and 0x7FFFFFFF

        val entity = dao.getById(taskId) ?: return Result.failure()
        val workDir = StorageUtils.getWorkDir(appContext, taskId)

        try {
            dao.updateProgress(
                id = taskId,
                status = DownloadStatus.PREPARING.name,
                progress = entity.progress,
                speedText = null,
                etaSeconds = 0L
            )
            setForeground(
                createForegroundInfo(
                    notifId = notifId,
                    title = entity.title,
                    text = appContext.getString(R.string.notif_preparing),
                    progress = 0,
                    indeterminate = true
                )
            )

            val spec = DownloadRequestSpec(
                url = entity.url,
                title = entity.title,
                uploader = entity.uploader,
                thumbnailUrl = entity.thumbnailUrl,
                durationSec = entity.durationSec,
                mediaType = entity.mediaTypeEnum,
                formatSelector = entity.formatSelector,
                outputExt = entity.outputExt,
                qualityLabel = entity.qualityLabel,
                audioBitrateKbps = entity.audioBitrateKbps,
                embedSubtitles = entity.embedSubtitles
            )

            // One ordered writer: a late progress write can no longer overwrite COMPLETED.
            val updates = Channel<Progress>(Channel.CONFLATED)
            val downloadedFile = coroutineScope {
                val writer = launch {
                    for (p in updates) {
                        val status = when {
                            p.processing -> DownloadStatus.MERGING
                            p.percent <= 0f -> DownloadStatus.PREPARING
                            else -> DownloadStatus.DOWNLOADING
                        }
                        dao.updateProgress(taskId, status.name, p.percent, p.speed, p.eta)
                        val text = listOfNotNull("${p.percent.toInt()}%", p.speed,
                            FormatUtils.formatEta(p.eta).ifBlank { null }).joinToString(" • ")
                        notificationManager.notify(notifId, buildNotification(
                            entity.title, text, p.percent.toInt(), p.processing || p.percent <= 0f))
                        delay(500)
                    }
                }
                try {
                    engine.download(spec, workDir, settings, taskId, entity.progress) { percent, eta, speed, processing ->
                        updates.trySend(Progress(percent, eta, speed, processing))
                    }
                } finally {
                    updates.close()
                    writer.join()
                }
            }

            val finalExt = downloadedFile.extension.ifBlank { entity.outputExt }
            val fileSize = downloadedFile.length()
            val (publishedPath, _) = StorageUtils.publishToPublicStorage(
                context = appContext,
                sourceFile = downloadedFile,
                desiredDisplayName = entity.title,
                mediaType = entity.mediaTypeEnum,
                ext = finalExt
            )

            dao.markCompleted(
                id = taskId,
                status = DownloadStatus.COMPLETED.name,
                filePath = publishedPath,
                fileSizeBytes = fileSize,
                outputExt = finalExt,
                completedAt = System.currentTimeMillis()
            )
            notifyFinished(notifId + 1, entity.title, appContext.getString(R.string.notif_completed))
            return Result.success()
        } catch (_: YoutubeDL.CanceledException) {
            if (!isPausedOrResumed(dao, taskId)) {
                dao.markStatusWithError(taskId, DownloadStatus.CANCELED.name, null)
                notifyFinished(notifId + 1, entity.title, appContext.getString(R.string.notif_canceled))
            }
            return Result.failure()
        } catch (e: CancellationException) {
            // Pause, cancel or a system stop (WorkManager restarts the latter and it resumes).
            engine.cancel(taskId)
            throw e
        } catch (e: Exception) {
            if (isPausedOrResumed(dao, taskId)) return Result.failure()
            val message = e.localizedMessage ?: "Download error"
            dao.markStatusWithError(taskId, DownloadStatus.FAILED.name, message)
            notifyFinished(notifId + 1, entity.title, "${appContext.getString(R.string.notif_failed)}: $message")
            return Result.failure()
        } finally {
            // Partial files survive pause and failure so the next run resumes them.
            if (dao.getById(taskId)?.statusEnum == DownloadStatus.COMPLETED) workDir.deleteRecursively()
        }
    }

    private data class Progress(val percent: Float, val eta: Long, val speed: String?, val processing: Boolean)

    private suspend fun isPausedOrResumed(dao: DownloadDao, id: String): Boolean =
        dao.getById(id)?.statusEnum.let { it == DownloadStatus.PAUSED || it == DownloadStatus.QUEUED }

    private fun createForegroundInfo(
        notifId: Int,
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean
    ): ForegroundInfo {
        val notification = buildNotification(title, text, progress, indeterminate)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notifId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notifId, notification)
        }
    }

    private fun buildNotification(
        title: String,
        text: String,
        progress: Int,
        indeterminate: Boolean
    ): Notification {
        val openIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(appContext, SnapMediaApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                appContext.getString(R.string.action_pause),
                DownloadActionReceiver.action(
                    appContext, DownloadActionReceiver.PAUSE, inputData.getString(KEY_TASK_ID).orEmpty()
                )
            )
            .setProgress(100, progress.coerceIn(0, 100), indeterminate)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun notifyFinished(notifId: Int, title: String, statusText: String) {
        val openIntent = PendingIntent.getActivity(
            appContext,
            0,
            Intent(appContext, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(appContext, SnapMediaApp.CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(title)
            .setContentText(statusText)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { notificationManager.notify(notifId, notification) }
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
    }
}
