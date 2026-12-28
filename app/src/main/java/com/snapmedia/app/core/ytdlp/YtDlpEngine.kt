package com.snapmedia.app.core.ytdlp

import android.content.Context
import com.snapmedia.app.R
import com.snapmedia.app.core.util.UrlUtils
import android.net.Uri
import android.webkit.CookieManager
import com.yausername.youtubedl_android.YoutubeDLException
import java.util.concurrent.atomic.AtomicInteger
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

    private val prefs = appContext.getSharedPreferences("engine", Context.MODE_PRIVATE)
    private val updateMutex = Mutex()
    private val running = AtomicInteger(0)

    /** The bundled yt-dlp ages quickly and sites (YouTube above all) then fail. */
    private suspend fun autoUpdate(force: Boolean = false): Boolean = updateMutex.withLock {
        val age = System.currentTimeMillis() - prefs.getLong("last_update", 0L)
        // Never replace yt-dlp while a process is using it; throttle forced retries too.
        if (running.get() > 0 || age < if (force) 600_000L else 86_400_000L) return@withLock false
        runCatching {
            YoutubeDL.getInstance().updateYoutubeDL(appContext, YoutubeDL.UpdateChannel.STABLE)
            prefs.edit().putLong("last_update", System.currentTimeMillis()).apply()
        }.isSuccess
    }

    private suspend fun <T> resilient(updateFirst: Boolean = true, block: () -> T): T {
        ensureInitialized()
        if (updateFirst) autoUpdate()
        suspend fun attempt(): T {
            updateMutex.withLock { running.incrementAndGet() }
            return try { block() } finally { running.decrementAndGet() }
        }
        return try {
            attempt()
        } catch (e: YoutubeDLException) {
            if (autoUpdate(force = true)) attempt() else throw e
        }
    }

    /** Hands the in-app browser session to yt-dlp (login-gated and bot-checked videos). */
    private fun <T> withCookies(url: String, request: YoutubeDLRequest, block: () -> T): T {
        var file: File? = null
        runCatching {
            val host = when (val h = Uri.parse(url).host.orEmpty().lowercase()) {
                "youtu.be" -> "youtube.com"
                "fb.watch" -> "facebook.com"
                "twitter.com", "mobile.twitter.com" -> "x.com"
                else -> h
            }
            val domain = listOf("youtube.com", "facebook.com", "instagram.com", "x.com", "tiktok.com")
                .firstOrNull { host == it || host.endsWith(".$it") } ?: return@runCatching
            val cookies = CookieManager.getInstance().getCookie("https://www.$domain") ?: return@runCatching
            val expiry = System.currentTimeMillis() / 1000 + 86_400
            file = File.createTempFile("cookies", ".txt", appContext.cacheDir).apply {
                writeText("# Netscape HTTP Cookie File\n" + cookies.split("; ").joinToString("") {
                    ".$domain\tTRUE\t/\tTRUE\t$expiry\t${it.substringBefore('=')}\t${it.substringAfter('=', "")}\n"
                })
            }
            request.addOption("--cookies", file!!.absolutePath)
        }
        return try { block() } finally { file?.delete() }
    }

    /** Metadata from the quality sheet, reused so a download does not read the page twice. */
    private fun infoFile(url: String) = File(appContext.cacheDir, "info_${url.hashCode()}.json")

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
        require(!UrlUtils.isFeedPage(url)) { appContext.getString(R.string.error_not_video) }
        ensureInitialized()
        val request = YoutubeDLRequest(url).apply {
            addOption("--dump-single-json")
            addOption("--no-warnings")
            addOption("--flat-playlist")
            addOption("--socket-timeout", "20")
        }
        val response = resilient {
            withCookies(url, request) { YoutubeDL.getInstance().execute(request = request) }
        }
        val raw = response.out.trim()
        require(raw.isNotEmpty()) { "No metadata returned for this URL" }
        YtDlpJsonParser.parseSingleInfo(raw, url).also { info ->
            if (!info.isPlaylist) runCatching { infoFile(info.url).writeText(raw) }
        }
    }

    suspend fun search(query: String, limit: Int = 20): List<PlaylistEntry> = withContext(Dispatchers.IO) {
        ensureInitialized()
        val request = YoutubeDLRequest("ytsearch$limit:$query").apply {
            addOption("--dump-single-json")
            addOption("--flat-playlist")
            addOption("--no-warnings")
            addOption("--socket-timeout", "20")
        }
        val response = resilient { YoutubeDL.getInstance().execute(request = request) }
        val raw = response.out.trim()
        if (raw.isEmpty()) return@withContext emptyList()
        YtDlpJsonParser.parseSearchResults(raw)
    }

    suspend fun download(
        spec: DownloadRequestSpec,
        workDir: File,
        settings: AppSettings,
        processId: String,
        startPercent: Float,
        onProgress: (percent: Float, etaSeconds: Long, speed: String?, processing: Boolean) -> Unit
    ): File = withContext(Dispatchers.IO) {
        require(!UrlUtils.isFeedPage(spec.url)) { appContext.getString(R.string.error_not_video) }
        ensureInitialized()
        val safeBase = FormatUtils.sanitizeFileName(spec.title)
        val outputTemplate = "${workDir.absolutePath}/$safeBase.%(ext)s"

        fun buildRequest(info: File?) = YoutubeDLRequest(spec.url).apply {
            info?.let { addOption("--load-info-json", it.absolutePath) }
            addOption("--continue")
            addOption("--part")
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

            addOption("--concurrent-fragments", "4")

            // aria2c is often rejected by YouTube (403), so it is used elsewhere only.
            val isYouTube = spec.url.contains("youtube.com") || spec.url.contains("youtu.be")
            if (settings.useAria2c && isAria2cAvailable && !isYouTube) {
                addOption("--downloader", "libaria2c.so")
                addOption("--downloader-args", "aria2c:-x 8 -k 1M -s 8 --summary-interval=1 --continue=true --auto-save-interval=1")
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

        val tracker = ProgressTracker(start = startPercent)
        fun execute(request: YoutubeDLRequest) = withCookies(spec.url, request) {
            YoutubeDL.getInstance().execute(
                request = request,
                processId = processId,
                callback = { _, eta, line ->
                    tracker.onLine(line.trim())
                    onProgress(tracker.percent, eta.coerceAtLeast(0L), tracker.speed, tracker.isProcessing)
                }
            )
        }

        // Media links expire, so saved metadata is only trusted for 30 minutes.
        val saved = infoFile(spec.url).takeIf {
            it.exists() && System.currentTimeMillis() - it.lastModified() < 30 * 60_000L
        }
        var done = false
        if (saved != null) {
            updateMutex.withLock { running.incrementAndGet() }
            try {
                execute(buildRequest(saved))
                done = true
            } catch (e: YoutubeDLException) {
                saved.delete() // fall back to reading the page again
            } finally {
                running.decrementAndGet()
            }
        }
        // No yt-dlp update before a download; a failure still forces one and retries.
        if (!done) resilient(updateFirst = false) { execute(buildRequest(null)) }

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
