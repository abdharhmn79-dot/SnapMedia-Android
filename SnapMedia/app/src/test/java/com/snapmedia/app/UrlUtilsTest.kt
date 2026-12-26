package com.snapmedia.app

import com.snapmedia.app.core.util.UrlUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun extractFirstUrl_fromSharedText() {
        val text = "Watch this cool video: https://youtu.be/dQw4w9WgXcQ."
        assertEquals("https://youtu.be/dQw4w9WgXcQ", UrlUtils.extractFirstUrl(text))
    }

    @Test
    fun extractFirstUrl_returnsNullWhenMissing() {
        assertNull(UrlUtils.extractFirstUrl("just plain search query"))
    }

    @Test
    fun extractAllUrls_parsesMultilineUnique() {
        val raw = """
            https://example.com/a
            not a link
            https://example.com/b
            https://example.com/a
        """.trimIndent()
        assertEquals(listOf("https://example.com/a", "https://example.com/b"), UrlUtils.extractAllUrls(raw))
    }

    @Test
    fun isDirectMediaUrl_detectsVideoAndAudio() {
        assertTrue(UrlUtils.isDirectMediaUrl("https://cdn.example.com/movie.mp4?token=123"))
        assertTrue(UrlUtils.isDirectMediaUrl("https://cdn.example.com/playlist.m3u8"))
        assertTrue(UrlUtils.isDirectMediaUrl("https://cdn.example.com/track.mp3"))
        assertFalse(UrlUtils.isDirectMediaUrl("https://example.com/watch?v=123"))
    }

    @Test
    fun isBlockedAdHost_matchesSubdomains() {
        assertTrue(UrlUtils.isBlockedAdHost("https://pagead2.googlesyndication.com/pagead/js"))
        assertFalse(UrlUtils.isBlockedAdHost("https://www.youtube.com/watch?v=123"))
    }

    @Test
    fun detectPlatformName_identifiesCommonSites() {
        assertEquals("YouTube", UrlUtils.detectPlatformName("https://m.youtube.com/watch?v=abc"))
        assertEquals("TikTok", UrlUtils.detectPlatformName("https://www.tiktok.com/@user/video/1"))
        assertEquals("Instagram", UrlUtils.detectPlatformName("https://www.instagram.com/reel/abc/"))
        assertEquals("Facebook", UrlUtils.detectPlatformName("https://fb.watch/xyz"))
    }
}
