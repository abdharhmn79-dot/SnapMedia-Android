package com.snapmedia.app.core.util

import java.util.Locale

object UrlUtils {

    private val urlRegex = Regex(
        pattern = """https?://[^\s<>"{}|\\^`\[\]]+""",
        option = RegexOption.IGNORE_CASE
    )

    private val directMediaExtensions = setOf(
        "mp4", "m4v", "webm", "mkv", "mov", "avi", "flv", "ts",
        "m3u8", "mpd",
        "mp3", "m4a", "aac", "ogg", "opus", "flac", "wav"
    )

    private val blockedAdHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "ads.youtube.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "taboola.com",
        "outbrain.com",
        "adnxs.com",
        "adsrvr.org",
        "exoclick.com",
        "juicyads.com",
        "onclickads.net"
    )

    fun isLikelyUrl(input: String): Boolean {
        val trimmed = input.trim()
        return (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)) &&
            trimmed.contains(".")
    }

    fun extractFirstUrl(text: String?): String? {
        if (text.isNullOrBlank()) return null
        return urlRegex.find(text)?.value?.trimEnd('.', ',', ';', ')', ']')
    }

    fun extractAllUrls(text: String): List<String> {
        return text.lineSequence()
            .map { extractFirstUrl(it.trim()) }
            .filterNotNull()
            .distinct()
            .toList()
    }

    fun isDirectMediaUrl(url: String): Boolean {
        val cleanPath = url.substringBefore('?').substringBefore('#').lowercase(Locale.US)
        val ext = cleanPath.substringAfterLast('.', "")
        return ext in directMediaExtensions
    }

    fun isVideoPageCandidate(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        return listOf(
            "youtube.com/watch", "youtu.be/", "youtube.com/shorts/",
            "tiktok.com/", "instagram.com/reel/", "instagram.com/p/",
            "facebook.com/watch", "facebook.com/reel/", "fb.watch/",
            "facebook.com/share/", "/videos/", "facebook.com/story.php",
            "x.com/", "twitter.com/",
            "vimeo.com/", "dailymotion.com/video/",
            "soundcloud.com/", "reddit.com/r/", "twitch.tv/"
        ).any { lower.contains(it) }
    }

    /** Home and feed pages hold no single video (yt-dlp names YouTube's "recommended"). */
    fun isFeedPage(url: String): Boolean {
        val rest = url.substringAfter("://").substringBefore('#')
        val host = rest.substringBefore('/').substringBefore('?').lowercase(Locale.US)
            .removePrefix("www.").removePrefix("m.")
        if (host !in setOf("youtube.com", "facebook.com", "instagram.com", "tiktok.com")) return false
        val path = rest.substringAfter('/', "")
        return path.isEmpty() || path.startsWith("?") || path.startsWith("feed")
    }

    fun isBlockedAdHost(url: String): Boolean {
        val host = url.substringAfter("://", "")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase(Locale.US)
        if (host.isBlank()) return false
        return blockedAdHosts.any { blocked -> host == blocked || host.endsWith(".$blocked") }
    }

    fun detectPlatformName(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains("youtube.com") || lower.contains("youtu.be") -> "YouTube"
            lower.contains("tiktok.com") -> "TikTok"
            lower.contains("instagram.com") -> "Instagram"
            lower.contains("facebook.com") || lower.contains("fb.watch") -> "Facebook"
            lower.contains("x.com") || lower.contains("twitter.com") -> "X"
            lower.contains("vimeo.com") -> "Vimeo"
            lower.contains("dailymotion.com") -> "Dailymotion"
            lower.contains("soundcloud.com") -> "SoundCloud"
            lower.contains("reddit.com") -> "Reddit"
            lower.contains("pinterest.com") || lower.contains("pin.it") -> "Pinterest"
            lower.contains("twitch.tv") -> "Twitch"
            lower.contains("bilibili.com") -> "Bilibili"
            else -> "Web"
        }
    }

    fun normalizeBrowserInput(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return "https://m.youtube.com"
        if (isLikelyUrl(trimmed)) return trimmed
        if (!trimmed.contains(" ") && trimmed.contains(".")) {
            return "https://$trimmed"
        }
        val encoded = java.net.URLEncoder.encode(trimmed, "UTF-8")
        return "https://duckduckgo.com/?q=$encoded"
    }
}
