package com.snapmedia.app.di

import android.content.Context
import com.snapmedia.app.core.ytdlp.YtDlpEngine
import com.snapmedia.app.data.local.AppDatabase
import com.snapmedia.app.data.preferences.SettingsDataStore
import com.snapmedia.app.data.repository.DownloadRepository
import com.snapmedia.app.data.repository.LibraryRepository
import com.snapmedia.app.data.repository.MediaRepository
import com.snapmedia.app.service.DownloadScheduler
import com.snapmedia.app.service.PlaybackController

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: AppDatabase by lazy { AppDatabase.build(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val ytDlpEngine: YtDlpEngine by lazy { YtDlpEngine(appContext) }
    val downloadScheduler: DownloadScheduler by lazy { DownloadScheduler(appContext) }
    val playbackController: PlaybackController by lazy { PlaybackController(appContext) }

    val mediaRepository: MediaRepository by lazy {
        MediaRepository(ytDlpEngine)
    }

    val downloadRepository: DownloadRepository by lazy {
        DownloadRepository(
            context = appContext,
            downloadDao = database.downloadDao(),
            settingsDataStore = settingsDataStore,
            ytDlpEngine = ytDlpEngine,
            scheduler = downloadScheduler
        )
    }

    val libraryRepository: LibraryRepository by lazy {
        LibraryRepository(
            playlistDao = database.playlistDao(),
            searchHistoryDao = database.searchHistoryDao(),
            bookmarkDao = database.bookmarkDao()
        )
    }
}
