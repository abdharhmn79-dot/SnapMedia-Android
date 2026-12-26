package com.snapmedia.app.core.ytdlp

import android.content.Context
import com.snapmedia.app.core.model.AppSettings
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.core.model.PlaylistEntry
import com.snapmedia.app.core.util.FormatUtils
import com.yausername.aria2c.Aria2c
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

class YtDlpEngine(private val appContext: Context) {

    private val initMutex = Mutex()
    @Volatile
    private var isInitialized = false
    @Volatile
    private var isAria2cAvailable = false

    suspend fun ensureInitialized() {
        if (isInitialized) return
        initMutex.withLock {
            if (isInitialized) return
            withContext(Dispatchers.IO) {
                YoutubeDL.getInstance().init(appContext)
                FFmpeg.getInstance().init(appContext)
                isAria2cAvailable = runCatching {
                    Aria2c.getInstance().init(appContext)
                    true
                }.getOrDefault(false)
                isInitialized = true
            }
        }
    }

    suspend fun getVersion(): String = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized()
            YoutubeDL.getInstance().version(appContext) ?: "unknown"
        }.getOrDefault("not initialized")
    }

    suspend fun update(nightly: Boolean): String = withContext(Dispatchers.IO) {
        ensureInitialized()
        val channel = if (nightly) {
            YoutubeDL.UpdateChannel.NIGHTLY
        } else {
            YoutubeDL.UpdateChannel.STABLE
        }
        val status = YoutubeDL.getInstance().updateYoutubeDL(appContext, channel)
        val ver = YoutubeDL.getInstance().version(appContext) ?: ""
        when (status) {
            YoutubeDL.UpdateStatus.DONE -> "Updated to $ver"
            YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "Already up to date ($ver)"
            null -> "Check finished ($ver)"
        }
    }

    suspend fun inspectUrl(url: String): MediaInfo = withContext(Dispatchers.IO) {
        ensureInitialized()
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--flat-playlist")
            addOption("--socket-timeout", "20")
        }
        val response = YoutubeDL.getInstance().execute(request = request)
        val raw = response.out.trim()
        require(raw.isNotEmpty()) { "No metadata returned for this URL" }
        YtDlpJsonParser.parseSingleInfo(raw, url)
    }

    suspend fun search(query: String, limit: Int = 20): List<PlaylistEntry> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val request = YoutubeDLRequest("ytsearch$limit:$query").apply {
            addOption("--dump-single-json")
            addOption("--flat-playlist")
            addOption("--no-warnings")
            addOption("--socket-timeout", "20")
        }
        val response = YoutubeDL.getInstance().execute(request = request)
        val raw = response.out.trim()
        if (raw.isEmpty()) return@withContext emptyList()
        YtDlpJsonParser.parseSearchResults(raw)
    }

    suspend fun download(
        spec: DownloadRequestSpec,
        workDir: File,
        settings: AppSettings,
        processId: String,
        onProgress: (percent: Float, etaSeconds: Long, speed: String?) -> Unit
    ): File = withContext(Dispatchers.IO) {
        ensureInitialized()
        val safeBase = FormatUtils.sanitizeFileName(spec.title)
        val outputTemplate = "${workDir.absolutePath}/$safeBase.%(ext)s"

        val request = YoutubeDLRequest(spec.url).apply {
            addOption("--no-mtime")
            addOption("--no-playlist")
            addOption("--newline")
            addOption("--progress")
            addOption("--retries", "5")
            addOption("--fragment-retries", "5")
            addOption("-o", outputTemplate)

            if (spec.mediaType == MediaType.AUDIO) {
                addOption("-f", FormatUtils.buildAudioFormatSelector())
                addOption("-x")
                addOption("--audio-format", spec.outputExt)
                spec.audioBitrateKbps?.let { kbps ->
                    addOption("--audio-quality", "${kbps}K")
                }
                if (settings.embedThumbnail) {
                    addOption("--embed-thumbnail")
                }
            } else {
                addOption("-f", spec.formatSelector)
                addOption("--merge-output-format", spec.outputExt.ifBlank { "mp4" })
            }

            if (settings.embedMetadata) {
                addOption("--embed-metadata")
            }

            if (spec.embedSubtitles || settings.autoDownloadSubtitles) {
                addOption("--write-subs")
                addOption("--write-auto-subs")
                addOption("--sub-langs", "ar,en")
                addOption("--embed-subs")
            }

            if (settings.useAria2c && isAria2cAvailable) {
                addOption("--downloader", "libaria2c.so")
                addOption("--downloader-args", "aria2c:-x 8 -k 1M -s 8")
            }

            // Append optional user-defined yt-dlp flags
            if (settings.customYtDlpArgs.isNotBlank()) {
                val tokens = settings.customYtDlpArgs.trim().split(Regex("\\s+"))
                var idx = 0
                while (idx < tokens.size) {
                    val token = tokens[idx]
                    val next = tokens.getOrNull(idx + 1)
                    if (token.startsWith("-") && next != null && !next.startsWith("-")) {
                        addOption(token, next)
                        idx += 2
                    } else {
                        addOption(token)
                        idx += 1
                    }
                }
            }
        }

        YoutubeDL.getInstance().execute(
            request = request,
            processId = processId,
            callback = { progress, etaInSeconds, line ->
                val speed = FormatUtils.parseSpeedFromLogLine(line)
                onProgress(progress.coerceIn(0f, 100f), etaInSeconds, speed)
            }
        )

        val ignoredExts = setOf("part", "ytdl", "temp", "jpg", "jpeg", "png", "webp", "vtt", "srt", "ass")
        val downloadedFile = workDir.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() !in ignoredExts }
            ?.maxByOrNull { it.length() }
            ?: throw IllegalStateException("Download finished but output file was not found")

        downloadedFile
    }

    fun cancel(processId: String): Boolean {
        return runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }.getOrDefault(false)
    }
}
