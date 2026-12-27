package com.snapmedia.app.core.ytdlp

import com.snapmedia.app.core.model.FormatOption
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.PlaylistEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

object YtDlpJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun parseSingleInfo(rawJson: String, fallbackUrl: String): MediaInfo {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val type = root.stringOrNull("_type")
        val entries = root["entries"]?.takeIf { it is JsonArray }?.jsonArray

        if (type == "playlist" || (!entries.isNullOrEmpty() && root["formats"] == null)) {
            val playlistEntries = entries.orEmpty().mapNotNull { entryEl ->
                runCatching { parsePlaylistEntry(entryEl.jsonObject, fallbackUrl) }.getOrNull()
            }
            val firstThumb = root.stringOrNull("thumbnail")
                ?: playlistEntries.firstOrNull { !it.thumbnailUrl.isNullOrBlank() }?.thumbnailUrl
            return MediaInfo(
                id = root.stringOrNull("id") ?: fallbackUrl.hashCode().toString(),
                url = root.stringOrNull("webpage_url") ?: fallbackUrl,
                title = root.stringOrNull("title") ?: "Playlist (${playlistEntries.size})",
                uploader = root.stringOrNull("uploader") ?: root.stringOrNull("channel") ?: "",
                durationSec = playlistEntries.sumOf { it.durationSec },
                thumbnailUrl = firstThumb,
                extractor = root.stringOrNull("extractor_key") ?: root.stringOrNull("extractor") ?: "",
                isPlaylist = true,
                playlistEntries = playlistEntries
            )
        }

        val allFormats = root["formats"]
            ?.takeIf { it is JsonArray }
            ?.jsonArray
            .orEmpty()
            .mapNotNull { el -> runCatching { parseFormat(el.jsonObject) }.getOrNull() }

        val videoFormats = allFormats
            // Some sites (Facebook) omit the codec, and their "sd"/"hd" files omit the size too.
            .filter {
                it.vcodec != "none" && !it.isAudioOnly && it.ext != "mhtml" &&
                    (it.height > 0 || it.formatId == "sd" || it.formatId == "hd")
            }
            .sortedWith(compareByDescending<FormatOption> { it.height }.thenByDescending { it.fps }.thenByDescending { it.tbrKbps })
            .distinctBy { "${it.height}-${it.ext}-${it.fps}-${it.tbrKbps.toInt()}-${it.fileSizeBytes}" }

        val audioFormats = allFormats
            .filter { it.isAudioOnly }
            .sortedByDescending { it.abrKbps }
            .distinctBy { "${it.ext}-${it.abrKbps.toInt()}" }

        val subtitleKeys = buildSet {
            root["subtitles"]?.takeIf { it is JsonObject }?.jsonObject?.keys?.let { addAll(it) }
            root["automatic_captions"]?.takeIf { it is JsonObject }?.jsonObject?.keys?.take(20)?.let { addAll(it) }
        }.toList().sorted()

        return MediaInfo(
            id = root.stringOrNull("id") ?: fallbackUrl.hashCode().toString(),
            url = root.stringOrNull("webpage_url") ?: fallbackUrl,
            title = root.stringOrNull("title") ?: root.stringOrNull("fulltitle") ?: "Untitled Media",
            uploader = root.stringOrNull("uploader") ?: root.stringOrNull("channel") ?: "",
            durationSec = root.longOrNull("duration") ?: 0L,
            thumbnailUrl = root.stringOrNull("thumbnail"),
            extractor = root.stringOrNull("extractor_key") ?: root.stringOrNull("extractor") ?: "",
            viewCount = root.longOrNull("view_count") ?: 0L,
            isPlaylist = false,
            videoFormats = videoFormats,
            audioFormats = audioFormats,
            availableSubtitles = subtitleKeys
        )
    }

    fun parseSearchResults(rawJson: String): List<PlaylistEntry> {
        val root = json.parseToJsonElement(rawJson).jsonObject
        val entries = root["entries"]?.takeIf { it is JsonArray }?.jsonArray ?: return emptyList()
        return entries.mapNotNull { el ->
            runCatching { parsePlaylistEntry(el.jsonObject, "") }.getOrNull()
        }
    }

    private fun parsePlaylistEntry(obj: JsonObject, fallbackUrl: String): PlaylistEntry? {
        val id = obj.stringOrNull("id") ?: return null
        val rawUrl = obj.stringOrNull("webpage_url")
            ?: obj.stringOrNull("url")
            ?: ""
        val resolvedUrl = when {
            rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
            id.length == 11 -> "https://www.youtube.com/watch?v=$id"
            else -> rawUrl
        }
        val thumb = obj.stringOrNull("thumbnail")
            ?: obj["thumbnails"]?.takeIf { it is JsonArray }?.jsonArray
                ?.lastOrNull()
                ?.let { runCatching { it.jsonObject.stringOrNull("url") }.getOrNull() }

        return PlaylistEntry(
            id = id,
            url = resolvedUrl,
            title = obj.stringOrNull("title") ?: "Video $id",
            uploader = obj.stringOrNull("uploader") ?: obj.stringOrNull("channel") ?: "",
            durationSec = obj.longOrNull("duration") ?: 0L,
            thumbnailUrl = thumb
        )
    }

    private fun parseFormat(obj: JsonObject): FormatOption? {
        val formatId = obj.stringOrNull("format_id") ?: return null
        val ext = obj.stringOrNull("ext") ?: "mp4"
        val height = obj.intOrNull("height") ?: 0
        val width = obj.intOrNull("width") ?: 0
        val fps = obj.doubleOrNull("fps")?.toInt() ?: 0
        val vcodec = obj.stringOrNull("vcodec")
        val acodec = obj.stringOrNull("acodec")
        val fileSize = obj.longOrNull("filesize") ?: obj.longOrNull("filesize_approx") ?: 0L
        val abr = obj.doubleOrNull("abr") ?: 0.0
        val tbr = obj.doubleOrNull("tbr") ?: 0.0
        val note = obj.stringOrNull("format_note")
        val side = if (width > 0 && height > 0) minOf(width, height) else height
        val resolution = when {
            side > 0 && fps >= 50 -> "${side}p${fps}"
            side > 0 -> "${side}p"
            formatId == "sd" || formatId == "hd" -> formatId.uppercase()
            abr > 0 -> "${abr.toInt()} kbps"
            !note.isNullOrBlank() -> note
            else -> formatId
        }
        return FormatOption(
            formatId = formatId,
            ext = ext,
            resolutionLabel = resolution,
            height = height,
            width = width,
            fps = fps,
            vcodec = vcodec,
            acodec = acodec,
            fileSizeBytes = fileSize,
            abrKbps = abr,
            tbrKbps = tbr,
            note = note,
            sizeIsApprox = obj.longOrNull("filesize") == null
        )
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el: JsonElement = this[key] ?: return null
        return runCatching { el.jsonPrimitive.content }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.longOrNull(key: String): Long? {
        val el = this[key] ?: return null
        return runCatching { el.jsonPrimitive.longOrNull ?: el.jsonPrimitive.doubleOrNull?.toLong() }.getOrNull()
    }

    private fun JsonObject.intOrNull(key: String): Int? {
        val el = this[key] ?: return null
        return runCatching { el.jsonPrimitive.intOrNull ?: el.jsonPrimitive.doubleOrNull?.toInt() }.getOrNull()
    }

    private fun JsonObject.doubleOrNull(key: String): Double? {
        val el = this[key] ?: return null
        return runCatching { el.jsonPrimitive.doubleOrNull }.getOrNull()
    }
}
