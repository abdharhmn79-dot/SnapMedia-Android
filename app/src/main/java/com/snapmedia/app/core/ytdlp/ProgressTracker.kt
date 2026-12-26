package com.snapmedia.app.core.ytdlp

/** Turns raw yt-dlp / aria2c output into one monotonic 0..100 value. */
class ProgressTracker(private var parts: Int = 1, start: Float = 0f) {
    var percent = start
        private set
    var speed: String? = null
        private set
    var isProcessing = false
        private set
    private var part = 0

    fun onLine(line: String) {
        FORMATS.find(line)?.let { parts = it.groupValues[1].count { c -> c == '+' } + 1 }
        if (line.startsWith("[download] Destination:")) {
            // Subtitle and thumbnail files are not media streams.
            if (SIDE_FILES.none { line.endsWith(it) }) part++
            return
        }
        // On resume a finished stream is skipped without a "Destination" line.
        if (line.endsWith("has already been downloaded")) {
            part++
            return
        }
        if (POST.any { line.startsWith(it) }) {
            isProcessing = true
            speed = null
            percent = maxOf(percent, 97f)
            return
        }
        val match = NATIVE.find(line) ?: ARIA.find(line) ?: return
        val value = match.groupValues[1].toFloatOrNull() ?: return
        speed = SPEED.find(line)?.let { it.groupValues[1].ifEmpty { it.groupValues[2] + "/s" } }
        val index = (part - 1).coerceIn(0, parts - 1)
        percent = maxOf(percent, (index + value / 100f) / parts * 95f)
    }

    private companion object {
        val FORMATS = Regex("""Downloading \d+ format\(s\): (\S+)""")
        val NATIVE = Regex("""^\[download]\s+([\d.]+)%""")
        val ARIA = Regex("""\[#\w+ .*?\((\d+)%\)""")
        val SPEED = Regex("""at\s+([\d.]+\s*[KMG]?i?B/s)|DL:([\d.]+[KMG]?i?B)""")
        val SIDE_FILES = listOf(".vtt", ".srt", ".ass", ".jpg", ".png", ".webp")
        val POST = listOf("[Merger]", "[ExtractAudio]", "[EmbedSubtitle]", "[EmbedThumbnail]", "[Metadata]", "[VideoRemuxer]", "[Fixup")
    }
}
