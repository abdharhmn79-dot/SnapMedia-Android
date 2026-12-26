package com.snapmedia.app.data.repository

import android.content.Context
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.core.ytdlp.YtDlpEngine
import com.snapmedia.app.data.local.DownloadDao
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.data.preferences.SettingsDataStore
import com.snapmedia.app.service.DownloadScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.UUID

class DownloadRepository(
    private val context: Context,
    private val downloadDao: DownloadDao,
    private val settingsDataStore: SettingsDataStore,
    private val ytDlpEngine: YtDlpEngine,
    private val scheduler: DownloadScheduler
) {

    fun observePublicDownloads(): Flow<List<DownloadEntity>> = downloadDao.observePublicDownloads()

    fun observeVaultDownloads(): Flow<List<DownloadEntity>> = downloadDao.observeVaultDownloads()

    fun observeById(id: String): Flow<DownloadEntity?> = downloadDao.observeById(id)

    suspend fun getById(id: String): DownloadEntity? = downloadDao.getById(id)

    suspend fun enqueue(spec: DownloadRequestSpec): String {
        val taskId = UUID.randomUUID().toString()
        val entity = DownloadEntity(
            id = taskId,
            url = spec.url,
            title = spec.title,
            uploader = spec.uploader,
            thumbnailUrl = spec.thumbnailUrl,
            durationSec = spec.durationSec,
            mediaType = spec.mediaType.name,
            formatSelector = spec.formatSelector,
            outputExt = spec.outputExt,
            qualityLabel = spec.qualityLabel,
            audioBitrateKbps = spec.audioBitrateKbps,
            embedSubtitles = spec.embedSubtitles,
            fileSizeBytes = spec.sizeBytes,
            status = DownloadStatus.QUEUED.name
        )
        downloadDao.upsert(entity)
        val settings = settingsDataStore.current()
        scheduler.enqueue(taskId, wifiOnly = settings.wifiOnly)
        return taskId
    }

    suspend fun cancel(taskId: String) {
        ytDlpEngine.cancel(taskId)
        scheduler.cancel(taskId)
        downloadDao.markStatusWithError(taskId, DownloadStatus.CANCELED.name, null)
        StorageUtils.getWorkDir(context, taskId).deleteRecursively()
    }

    /** Status is written first so the stopping worker keeps the partial files. */
    suspend fun pause(taskId: String) {
        downloadDao.markStatusWithError(taskId, DownloadStatus.PAUSED.name, null)
        ytDlpEngine.cancel(taskId)
        scheduler.cancel(taskId)
    }

    suspend fun resume(taskId: String) {
        val existing = downloadDao.getById(taskId) ?: return
        if (existing.statusEnum != DownloadStatus.PAUSED) return
        // Keeps the progress; yt-dlp continues from the .part files.
        downloadDao.updateProgress(taskId, DownloadStatus.QUEUED.name, existing.progress, null, 0L)
        scheduler.enqueue(taskId, wifiOnly = settingsDataStore.current().wifiOnly)
    }

    suspend fun retry(taskId: String) {
        val existing = downloadDao.getById(taskId) ?: return
        downloadDao.updateProgress(
            id = taskId,
            status = DownloadStatus.QUEUED.name,
            progress = 0f,
            speedText = null,
            etaSeconds = 0L
        )
        val settings = settingsDataStore.current()
        scheduler.enqueue(existing.id, wifiOnly = settings.wifiOnly)
    }

    suspend fun delete(taskId: String, deleteFile: Boolean) = withContext(Dispatchers.IO) {
        val existing = downloadDao.getById(taskId)
        ytDlpEngine.cancel(taskId)
        scheduler.cancel(taskId)
        if (deleteFile) {
            StorageUtils.deleteStoredMedia(context, existing?.filePath)
        }
        StorageUtils.getWorkDir(context, taskId).deleteRecursively()
        downloadDao.deleteById(taskId)
    }

    suspend fun clearFailed() {
        downloadDao.clearFailed()
    }

    suspend fun moveToVault(taskId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = downloadDao.getById(taskId) ?: error("Download not found")
            val currentPath = entity.filePath ?: error("File path missing")
            val vaultFile = StorageUtils.moveToVault(
                context = context,
                currentPathOrUri = currentPath,
                fileName = "${entity.title}.${entity.outputExt}"
            )
            downloadDao.updateVaultState(taskId, inVault = true, newPath = vaultFile.absolutePath)
        }
    }

    suspend fun restoreFromVault(taskId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val entity = downloadDao.getById(taskId) ?: error("Download not found")
            val vaultPath = entity.filePath ?: error("Vault file missing")
            val (publishedPath, _) = StorageUtils.restoreFromVault(
                context = context,
                vaultFilePath = vaultPath,
                displayName = entity.title,
                mediaType = entity.mediaTypeEnum,
                ext = entity.outputExt
            )
            downloadDao.updateVaultState(taskId, inVault = false, newPath = publishedPath)
        }
    }
}
