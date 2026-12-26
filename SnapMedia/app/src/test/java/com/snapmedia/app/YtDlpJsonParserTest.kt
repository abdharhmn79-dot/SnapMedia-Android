package com.snapmedia.app

import com.snapmedia.app.core.ytdlp.YtDlpJsonParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpJsonParserTest {

    @Test
    fun parseSingleInfo_parsesVideoFormatsAndSubtitles() {
        val sample = """
            {
              "id": "abc123",
              "title": "Sample Video",
              "uploader": "Creator",
              "duration": 185,
              "webpage_url": "https://example.com/watch?v=abc123",
              "extractor_key": "Youtube",
              "thumbnail": "https://example.com/thumb.jpg",
              "formats": [
                {"format_id": "137", "ext": "mp4", "height": 1080, "fps": 30, "vcodec": "avc1", "acodec": "none", "filesize": 50000000},
                {"format_id": "18", "ext": "mp4", "height": 360, "fps": 30, "vcodec": "avc1", "acodec": "mp4a", "filesize": 12000000},
                {"format_id": "140", "ext": "m4a", "vcodec": "none", "acodec": "mp4a", "abr": 128}
              ],
              "subtitles": {"ar": [], "en": []}
            }
        """.trimIndent()

        val info = YtDlpJsonParser.parseSingleInfo(sample, "https://example.com/watch?v=abc123")
        assertFalse(info.isPlaylist)
        assertEquals("Sample Video", info.title)
        assertEquals(185L, info.durationSec)
        assertEquals(2, info.videoFormats.size)
        assertEquals("137", info.videoFormats.first().formatId)
        assertEquals(1, info.audioFormats.size)
        assertEquals(listOf("ar", "en"), info.availableSubtitles)
    }

    @Test
    fun parseSingleInfo_parsesPlaylistEntries() {
        val sample = """
            {
              "_type": "playlist",
              "id": "pl1",
              "title": "My Playlist",
              "entries": [
                {"id": "dQw4w9WgXcQ", "title": "Track 1", "duration": 212},
                {"id": "eQw4w9WgXcR", "title": "Track 2", "duration": 180}
              ]
            }
        """.trimIndent()

        val info = YtDlpJsonParser.parseSingleInfo(sample, "https://youtube.com/playlist?list=pl1")
        assertTrue(info.isPlaylist)
        assertEquals(2, info.playlistEntries.size)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", info.playlistEntries.first().url)
    }
}
