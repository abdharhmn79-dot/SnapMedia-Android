package com.snapmedia.app.core.model

enum class MediaType {
    VIDEO,
    AUDIO
}

enum class DownloadStatus {
    QUEUED,
    PREPARING,
    DOWNLOADING,
    MERGING,
    PAUSED,
    COMPLETED,
    FAILED,
    CANCELED
}

enum class VideoQualityPreset(val maxHeight: Int?, val label: String, val badge: String) {
    BEST(null, "Best Available", "AUTO"),
    UHD_4K(2160, "2160p", "4K"),
    QHD_2K(1440, "1440p", "2K"),
    FHD_1080(1080, "1080p", "FHD"),
    HD_720(720, "720p", "HD"),
    SD_480(480, "480p", "SD"),
    SD_360(360, "360p", "LOW"),
    SD_240(240, "240p", "LOW"),
    SD_144(144, "144p", "DATA")
}

enum class AudioFormatPreset(
    val ytDlpExt: String,
    val label: String,
    val bitrateKbps: Int?,
    val mimeType: String
) {
    MP3_320("mp3", "MP3 320 kbps", 320, "audio/mpeg"),
    MP3_192("mp3", "MP3 192 kbps", 192, "audio/mpeg"),
    MP3_128("mp3", "MP3 128 kbps", 128, "audio/mpeg"),
    M4A_AAC("m4a", "M4A (AAC)", 192, "audio/mp4"),
    OPUS("opus", "OPUS", 160, "audio/opus"),
    FLAC("flac", "FLAC (Lossless)", null, "audio/flac"),
    WAV("wav", "WAV (Lossless)", null, "audio/wav")
}

data class FormatOption(
    val formatId: String,
    val ext: String,
    val resolutionLabel: String,
    val height: Int = 0,
    val width: Int = 0,
    val fps: Int = 0,
    val vcodec: String? = null,
    val acodec: String? = null,
    val fileSizeBytes: Long = 0L,
    val abrKbps: Double = 0.0,
    val tbrKbps: Double = 0.0,
    val note: String? = null,
    val sizeIsApprox: Boolean = false
) {
    val isVideoOnly: Boolean
        get() = vcodec != "none" && (
            (!vcodec.isNullOrBlank() && (acodec.isNullOrBlank() || acodec == "none")) ||
                (vcodec.isNullOrBlank() && acodec == "none" && height > 0))

    /** The "p" number sites show: the short side, so a 1080x1920 reel is 1080p. */
    val quality: Int
        get() = if (width > 0 && height > 0) minOf(width, height) else height

    val isAudioOnly: Boolean
        get() = (vcodec.isNullOrBlank() || vcodec == "none") && !acodec.isNullOrBlank() && acodec != "none"

    val isMuxed: Boolean
        get() = !vcodec.isNullOrBlank() && vcodec != "none" && !acodec.isNullOrBlank() && acodec != "none"
}

data class PlaylistEntry(
    val id: String,
    val url: String,
    val title: String,
    val uploader: String = "",
    val durationSec: Long = 0L,
    val thumbnailUrl: String? = null
)

data class MediaInfo(
    val id: String,
    val url: String,
    val title: String,
    val uploader: String = "",
    val durationSec: Long = 0L,
    val thumbnailUrl: String? = null,
    val extractor: String = "",
    val viewCount: Long = 0L,
    val isPlaylist: Boolean = false,
    val videoFormats: List<FormatOption> = emptyList(),
    val audioFormats: List<FormatOption> = emptyList(),
    val availableSubtitles: List<String> = emptyList(),
    val playlistEntries: List<PlaylistEntry> = emptyList()
)

data class DownloadRequestSpec(
    val url: String,
    val title: String,
    val uploader: String = "",
    val thumbnailUrl: String? = null,
    val durationSec: Long = 0L,
    val mediaType: MediaType,
    val formatSelector: String,
    val outputExt: String,
    val qualityLabel: String,
    val audioBitrateKbps: Int? = null,
    val embedSubtitles: Boolean = false,
    val sizeBytes: Long = 0L
)

data class PlatformShortcut(
    val id: String,
    val name: String,
    val url: String,
    val colorHex: Long,
    val badgeText: String
)

object DefaultPlatforms {
    val all: List<PlatformShortcut> = listOf(
        PlatformShortcut("youtube", "YouTube", "https://m.youtube.com", 0xFFFF0000, "YT"),
        PlatformShortcut("tiktok", "TikTok", "https://www.tiktok.com", 0xFF111111, "TT"),
        PlatformShortcut("instagram", "Instagram", "https://www.instagram.com", 0xFFE1306C, "IG"),
        PlatformShortcut("facebook", "Facebook", "https://m.facebook.com", 0xFF1877F2, "FB"),
        PlatformShortcut("x", "X / Twitter", "https://x.com", 0xFF14171A, "X"),
        PlatformShortcut("vimeo", "Vimeo", "https://vimeo.com", 0xFF1AB7EA, "VM"),
        PlatformShortcut("dailymotion", "Dailymotion", "https://www.dailymotion.com", 0xFF0066DC, "DM"),
        PlatformShortcut("soundcloud", "SoundCloud", "https://m.soundcloud.com", 0xFFFF5500, "SC"),
        PlatformShortcut("reddit", "Reddit", "https://www.reddit.com", 0xFFFF4500, "RD"),
        PlatformShortcut("pinterest", "Pinterest", "https://www.pinterest.com", 0xFFE60023, "PT"),
        PlatformShortcut("twitch", "Twitch", "https://m.twitch.tv", 0xFF9146FF, "TW"),
        PlatformShortcut("bilibili", "Bilibili", "https://m.bilibili.com", 0xFF00A1D6, "BL")
    )
}
