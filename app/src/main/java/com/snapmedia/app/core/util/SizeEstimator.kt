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

    /** The audio stream merged into a video-only one; m4a first, like the format selector. */
    private fun mergedAudio(info: MediaInfo): Long {
        val best = info.audioFormats.firstOrNull { it.ext == "m4a" } ?: info.audioFormats.firstOrNull()
        val known = best?.let { stream(it, info.durationSec) } ?: 0L
        return if (known > 0) known else fromRate(128.0, info.durationSec)
    }

    /** Video bytes and the separate audio bytes (0 when the stream already has sound). */
    fun parts(info: MediaInfo, f: FormatOption): Pair<Long, Long> {
        val own = stream(f, info.durationSec)
        return own to (if (own > 0 && f.isVideoOnly) mergedAudio(info) else 0L)
    }

    /** Total download size: video plus audio. */
    fun video(info: MediaInfo, f: FormatOption): Long = parts(info, f).let { it.first + it.second }

    fun presetStream(info: MediaInfo, preset: VideoQualityPreset): FormatOption? {
        val fit = info.videoFormats.filter { preset.maxHeight == null || it.quality <= preset.maxHeight }
        val top = fit.maxOfOrNull { it.quality } ?: return null
        val best = fit.filter { it.quality == top }
        return best.firstOrNull { it.ext == "mp4" } ?: best.first()
    }

    fun preset(info: MediaInfo, preset: VideoQualityPreset): Long =
        presetStream(info, preset)?.let { video(info, it) } ?: 0L

    fun audio(info: MediaInfo, preset: AudioFormatPreset): Long {
        val kbps = preset.bitrateKbps ?: if (preset == AudioFormatPreset.WAV) 1411 else 900
        return fromRate(kbps.toDouble(), info.durationSec)
    }

    /** Exact only for a muxed stream whose size the site reported. */
    fun isExact(f: FormatOption): Boolean = f.fileSizeBytes > 0 && !f.sizeIsApprox && !f.isVideoOnly

    /** Wrapped in an LTR isolate so "~" and the unit stay in order in Arabic. */
    fun label(bytes: Long, unknown: String, exact: Boolean = false): String =
        if (bytes <= 0) unknown
        else "\u2066" + (if (exact) "" else "~") + FormatUtils.formatBytes(bytes) + "\u2069"
}
