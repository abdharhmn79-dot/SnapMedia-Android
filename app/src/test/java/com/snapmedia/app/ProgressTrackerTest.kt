package com.snapmedia.app

import com.snapmedia.app.core.ytdlp.ProgressTracker
import org.junit.Assert.assertEquals
import org.junit.Test

class ProgressTrackerTest {
    @Test
    fun twoStreamsNeverGoBackwards() {
        val t = ProgressTracker()
        t.onLine("[info] abc: Downloading 1 format(s): 137+140")
        t.onLine("[download] Destination: a.f137.mp4")
        t.onLine("[download] 100% of 10MiB")
        assertEquals(47.5f, t.percent, 0.01f)
        t.onLine("[download] Destination: a.f140.m4a")
        t.onLine("[download]   0.0% of 1MiB")
        assertEquals(47.5f, t.percent, 0.01f)
        t.onLine("[Merger] Merging formats")
        assertEquals(97f, t.percent, 0.01f)
    }

    @Test
    fun readsAria2Lines() {
        val t = ProgressTracker()
        t.onLine("[#2089b0 5.0MiB/10MiB(50%) CN:8 DL:2.0MiB ETA:3s]")
        assertEquals(47.5f, t.percent, 0.01f)
        assertEquals("2.0MiB/s", t.speed)
    }
}
