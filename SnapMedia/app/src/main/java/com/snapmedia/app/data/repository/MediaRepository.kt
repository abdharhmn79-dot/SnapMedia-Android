package com.snapmedia.app.data.repository

import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.PlaylistEntry
import com.snapmedia.app.core.ytdlp.YtDlpEngine

class MediaRepository(private val ytDlpEngine: YtDlpEngine) {

    suspend fun inspectUrl(url: String): Result<MediaInfo> = runCatching {
        ytDlpEngine.inspectUrl(url)
    }

    suspend fun search(query: String, limit: Int = 20): Result<List<PlaylistEntry>> = runCatching {
        ytDlpEngine.search(query, limit)
    }

    suspend fun getEngineVersion(): String = ytDlpEngine.getVersion()

    suspend fun updateEngine(nightly: Boolean): Result<String> = runCatching {
        ytDlpEngine.update(nightly)
    }
}
