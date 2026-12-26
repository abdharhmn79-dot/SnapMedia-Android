package com.snapmedia.app

import com.snapmedia.app.core.model.VideoQualityPreset
import com.snapmedia.app.core.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", FormatUtils.formatDuration(0))
        assertEquals("01:05", FormatUtils.formatDuration(65))
        assertEquals("1:02:03", FormatUtils.formatDuration(3723))
    }

    @Test
    fun formatBytes_scalesUnits() {
        assertEquals("—", FormatUtils.formatBytes(0))
        assertEquals("1.0 KB", FormatUtils.formatBytes(1024))
        assertEquals("2.0 MB", FormatUtils.formatBytes(2L * 1024L * 1024L))
    }

    @Test
    fun sanitizeFileName_removesIllegalChars() {
        val cleaned = FormatUtils.sanitizeFileName("""My/Video:Title*?"<>|  2026.""")
        assertFalse(cleaned.contains("/"))
        assertFalse(cleaned.contains(":"))
        assertFalse(cleaned.contains("?"))
        assertFalse(cleaned.endsWith("."))
    }

    @Test
    fun buildVideoFormatSelector_respectsHeightPreset() {
        val hd = FormatUtils.buildVideoFormatSelector(VideoQualityPreset.HD_720)
        assertTrue(hd.contains("height<=720"))
    }

    @Test
    fun parseSpeedFromLogLine_extractsSpeed() {
        val line = "[download]  42.3% of  15.20MiB at  3.45MiB/s ETA 00:02"
        assertEquals("3.45MiB/s", FormatUtils.parseSpeedFromLogLine(line))
    }
}
