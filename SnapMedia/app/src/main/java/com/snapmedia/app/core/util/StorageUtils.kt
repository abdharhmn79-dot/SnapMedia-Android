package com.snapmedia.app.core.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.snapmedia.app.core.model.MediaType
import java.io.File

object StorageUtils {

    private const val SUBFOLDER = "SnapMedia"

    fun getWorkDir(context: Context, taskId: String): File {
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        return File(root, "work/$taskId").apply { mkdirs() }
    }

    fun getVaultDir(context: Context): File {
        return File(context.filesDir, "vault").apply { mkdirs() }
    }

    fun clearWorkCache(context: Context): Long {
        val root = context.getExternalFilesDir(null) ?: context.filesDir
        val workDir = File(root, "work")
        val bytes = calculateFolderSize(workDir)
        workDir.deleteRecursively()
        workDir.mkdirs()
        return bytes
    }

    fun calculateFolderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    /**
     * Publishes a downloaded file from private work storage into public Downloads/Music
     * using Scoped Storage MediaStore (API 29+) or legacy public directory (API 24-28).
     */
    fun publishToPublicStorage(
        context: Context,
        sourceFile: File,
        desiredDisplayName: String,
        mediaType: MediaType,
        ext: String
    ): Pair<String, Uri> {
        val mimeType = FormatUtils.guessMimeType(ext, mediaType == MediaType.AUDIO)
        val safeBase = FormatUtils.sanitizeFileName(desiredDisplayName.substringBeforeLast('.'))
        val fileName = "$safeBase.$ext"

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (mediaType == MediaType.AUDIO) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val relativePath = if (mediaType == MediaType.AUDIO) {
                "${Environment.DIRECTORY_MUSIC}/$SUBFOLDER"
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/$SUBFOLDER"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(collection, values)
                ?: throw IllegalStateException("Failed to create MediaStore entry for $fileName")

            try {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input -> input.copyTo(out) }
                } ?: throw IllegalStateException("Failed to open output stream for $uri")

                val doneValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                resolver.update(uri, doneValues, null, null)
                sourceFile.delete()
                uri.toString() to uri
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
        } else {
            val baseDir = if (mediaType == MediaType.AUDIO) {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
            } else {
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            }
            val targetDir = File(baseDir, SUBFOLDER).apply { mkdirs() }
            val destFile = uniqueFile(targetDir, safeBase, ext)
            sourceFile.inputStream().use { input ->
                destFile.outputStream().use { out -> input.copyTo(out) }
            }
            sourceFile.delete()
            MediaScannerConnection.scanFile(
                context,
                arrayOf(destFile.absolutePath),
                arrayOf(mimeType),
                null
            )
            destFile.absolutePath to Uri.fromFile(destFile)
        }
    }

    fun moveToVault(context: Context, currentPathOrUri: String, fileName: String): File {
        val vaultDir = getVaultDir(context)
        val ext = fileName.substringAfterLast('.', "mp4")
        val base = FormatUtils.sanitizeFileName(fileName.substringBeforeLast('.'))
        val target = uniqueFile(vaultDir, base, ext)

        val uri = toPlayableUri(context, currentPathOrUri)
        if (uri.scheme == "content") {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("Cannot read file for Vault move")
            context.contentResolver.delete(uri, null, null)
        } else {
            val src = File(currentPathOrUri)
            src.inputStream().use { input ->
                target.outputStream().use { out -> input.copyTo(out) }
            }
            src.delete()
        }
        return target
    }

    fun restoreFromVault(
        context: Context,
        vaultFilePath: String,
        displayName: String,
        mediaType: MediaType,
        ext: String
    ): Pair<String, Uri> {
        val vaultFile = File(vaultFilePath)
        require(vaultFile.exists()) { "Vault file no longer exists" }
        return publishToPublicStorage(context, vaultFile, displayName, mediaType, ext)
    }

    fun deleteStoredMedia(context: Context, pathOrUri: String?): Boolean {
        if (pathOrUri.isNullOrBlank()) return false
        return runCatching {
            if (pathOrUri.startsWith("content://")) {
                context.contentResolver.delete(Uri.parse(pathOrUri), null, null) > 0
            } else {
                File(pathOrUri).delete()
            }
        }.getOrDefault(false)
    }

    fun toPlayableUri(context: Context, pathOrUri: String): Uri {
        return when {
            pathOrUri.startsWith("content://") -> Uri.parse(pathOrUri)
            pathOrUri.startsWith("http://") || pathOrUri.startsWith("https://") -> Uri.parse(pathOrUri)
            else -> {
                val file = File(pathOrUri)
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }.getOrElse { Uri.fromFile(file) }
            }
        }
    }

    fun shareMedia(context: Context, pathOrUri: String, title: String, ext: String, isAudio: Boolean) {
        val uri = toPlayableUri(context, pathOrUri)
        val mime = FormatUtils.guessMimeType(ext, isAudio)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    private fun uniqueFile(dir: File, baseName: String, ext: String): File {
        var candidate = File(dir, "$baseName.$ext")
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${baseName}_($counter).$ext")
            counter++
        }
        return candidate
    }
}
