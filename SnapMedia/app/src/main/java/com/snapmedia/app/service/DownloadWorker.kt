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
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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
                progress = 0f,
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

            var lastUpdateMs = 0L
            val progressScope = CoroutineScope(Dispatchers.IO)

            val downloadedFile = engine.download(
                spec = spec,
                workDir = workDir,
                settings = settings,
                processId = taskId,
                onProgress = { percent, eta, speed ->
                    val now = System.currentTimeMillis()
                    if (now - lastUpdateMs >= 450L || percent >= 99.5f) {
                        lastUpdateMs = now
                        val status = if (percent >= 99.5f) {
                            DownloadStatus.MERGING
                        } else {
                            DownloadStatus.DOWNLOADING
                        }
                        val etaPart = FormatUtils.formatEta(eta)
                        val infoText = buildString {
                            append("${percent.toInt()}%")
                            if (!speed.isNullOrBlank()) append(" • $speed")
                            if (etaPart.isNotBlank()) append(" • $etaPart")
                        }
                        notificationManager.notify(
                            notifId,
                            buildNotification(
                                title = entity.title,
                                text = infoText,
                                progress = percent.toInt(),
                                indeterminate = false
                            )
                        )
                        progressScope.launch {
                            dao.updateProgress(
                                id = taskId,
                                status = status.name,
                                progress = percent,
                                speedText = speed,
                                etaSeconds = eta
                            )
                        }
                    }
                }
            )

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
            dao.markStatusWithError(taskId, DownloadStatus.CANCELED.name, null)
            notifyFinished(notifId + 1, entity.title, appContext.getString(R.string.notif_canceled))
            return Result.failure()
        } catch (_: CancellationException) {
            engine.cancel(taskId)
            dao.markStatusWithError(taskId, DownloadStatus.CANCELED.name, null)
            return Result.failure()
        } catch (e: Exception) {
            val message = e.localizedMessage ?: "Download error"
            dao.markStatusWithError(taskId, DownloadStatus.FAILED.name, message)
            notifyFinished(notifId + 1, entity.title, "${appContext.getString(R.string.notif_failed)}: $message")
            return Result.failure()
        } finally {
            workDir.deleteRecursively()
        }
    }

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
