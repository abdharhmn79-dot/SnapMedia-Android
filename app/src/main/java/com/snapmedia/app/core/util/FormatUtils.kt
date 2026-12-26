package com.snapmedia.app.core.util

import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.VideoQualityPreset
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

object FormatUtils {

    private val illegalFileChars = Regex("""[\\/:*?"<>|\u0000-\u001F]""")
    private val whitespaceRegex = Regex("""\s+""")

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
    }

    fun formatDuration(seconds: Long): String {
        if (seconds <= 0L) return "00:00"
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, secs)
        }
    }

    fun formatEta(seconds: Long): String {
        if (seconds <= 0L) return ""
        return when {
            seconds < 60 -> "${seconds}s"
            seconds < 3600 -> "${seconds / 60}m ${seconds % 60}s"
            else -> "${seconds / 3600}h ${(seconds % 3600) / 60}m"
        }
    }

    fun sanitizeFileName(raw: String, maxLength: Int = 80): String {
        val cleaned = raw
            .replace(illegalFileChars, "_")
            .replace(whitespaceRegex, " ")
            .trim()
            .trim('.')
        if (cleaned.isBlank()) return "snapmedia_${System.currentTimeMillis()}"
        return cleaned.take(maxLength).trim()
    }

    fun buildVideoFormatSelector(preset: VideoQualityPreset): String {
        return when (val h = preset.maxHeight) {
            null -> "bestvideo[ext=mp4]+bestaudio[ext=m4a]/bestvideo+bestaudio/best[ext=mp4]/best"
            else -> "bestvideo[height<=${h}][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height<=${h}]+bestaudio/best[height<=${h}][ext=mp4]/best[height<=${h}]/best"
        }
    }

    fun buildSpecificVideoSelector(formatId: String, isVideoOnly: Boolean): String {
        return if (isVideoOnly) {
            "$formatId+bestaudio[ext=m4a]/$formatId+bestaudio/$formatId/best"
        } else {
            "$formatId/best"
        }
    }

    fun buildAudioFormatSelector(): String {
        return "bestaudio/best"
    }

    fun guessMimeType(ext: String, fallbackIsAudio: Boolean): String {
        return when (ext.lowercase(Locale.US)) {
            "mp4", "m4v" -> "video/mp4"
            "webm" -> if (fallbackIsAudio) "audio/webm" else "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "opus" -> "audio/opus"
            "ogg" -> "audio/ogg"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            else -> if (fallbackIsAudio) "audio/*" else "video/*"
        }
    }

    fun parseSpeedFromLogLine(line: String): String? {
        val regex = Regex("""at\s+([\d.]+\s*[KMGTP]?i?B/s)""", RegexOption.IGNORE_CASE)
        return regex.find(line)?.groupValues?.getOrNull(1)
    }

    fun defaultAudioPreset(ext: String): AudioFormatPreset {
        return AudioFormatPreset.entries.firstOrNull {
            it.ytDlpExt.equals(ext, ignoreCase = true)
        } ?: AudioFormatPreset.MP3_192
    }
}
