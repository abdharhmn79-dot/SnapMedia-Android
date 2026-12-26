package com.snapmedia.app.core.util

import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.FormatOption
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.VideoQualityPreset

/** Expected download sizes in bytes; 0 means the site gives nothing to estimate from. */
object SizeEstimator {
    private fun fromRate(kbps: Double, seconds: Long): Long = (kbps * 125 * seconds).toLong()

    private fun stream(f: FormatOption, seconds: Long): Long =
        if (f.fileSizeBytes > 0) f.fileSizeBytes
        else fromRate(if (f.tbrKbps > 0) f.tbrKbps else f.abrKbps, seconds)

    fun video(info: MediaInfo, f: FormatOption): Long {
        val own = stream(f, info.durationSec)
        if (own <= 0 || !f.isVideoOnly) return own
        val audio = info.audioFormats.firstOrNull()?.let { stream(it, info.durationSec) } ?: 0L
        return own + audio
    }

    fun preset(info: MediaInfo, preset: VideoQualityPreset): Long {
        val fit = info.videoFormats.filter { preset.maxHeight == null || it.height <= preset.maxHeight }
        val top = fit.maxOfOrNull { it.height } ?: return 0L
        val best = fit.filter { it.height == top }
        return video(info, best.firstOrNull { it.ext == "mp4" } ?: best.first())
    }

    fun audio(info: MediaInfo, preset: AudioFormatPreset): Long {
        val kbps = preset.bitrateKbps ?: if (preset == AudioFormatPreset.WAV) 1411 else 900
        return fromRate(kbps.toDouble(), info.durationSec)
    }

    fun label(bytes: Long): String =
        if (bytes > 0) "≈ " + FormatUtils.formatBytes(bytes) else "—"
}
