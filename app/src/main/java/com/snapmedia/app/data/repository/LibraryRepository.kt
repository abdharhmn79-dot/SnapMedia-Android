package com.snapmedia.app.data.repository

import com.snapmedia.app.data.local.BookmarkDao
import com.snapmedia.app.data.local.BookmarkEntity
import com.snapmedia.app.data.local.PlaylistDao
import com.snapmedia.app.data.local.PlaylistEntity
import com.snapmedia.app.data.local.PlaylistItemCrossRef
import com.snapmedia.app.data.local.PlaylistWithDownloads
import com.snapmedia.app.data.local.SearchHistoryDao
import com.snapmedia.app.data.local.SearchHistoryEntity
import kotlinx.coroutines.flow.Flow

class LibraryRepository(
    private val playlistDao: PlaylistDao,
    private val searchHistoryDao: SearchHistoryDao,
    private val bookmarkDao: BookmarkDao
) {

    // Playlists
    fun observePlaylists(): Flow<List<PlaylistWithDownloads>> = playlistDao.observePlaylistsWithDownloads()

    suspend fun createPlaylist(name: String): Long {
        return playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun renamePlaylist(playlistId: Long, newName: String) {
        playlistDao.renamePlaylist(playlistId, newName.trim())
    }

    suspend fun deletePlaylist(playlist: PlaylistEntity) {
        playlistDao.deletePlaylist(playlist)
    }

    suspend fun addItemToPlaylist(playlistId: Long, downloadId: String) {
        playlistDao.addItemToPlaylist(PlaylistItemCrossRef(playlistId = playlistId, downloadId = downloadId))
    }

    suspend fun removeItemFromPlaylist(playlistId: Long, downloadId: String) {
        playlistDao.removeItemFromPlaylist(playlistId, downloadId)
    }

    // Search history
    fun observeSearchHistory(): Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecent()

    suspend fun addSearchHistory(query: String, isUrl: Boolean) {
        val cleaned = query.trim()
        if (cleaned.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = cleaned, isUrl = isUrl))
        }
    }

    suspend fun removeSearchHistory(query: String) {
        searchHistoryDao.deleteByQuery(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    // Bookmarks
    fun observeBookmarks(): Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()

    suspend fun addBookmark(url: String, title: String) {
        bookmarkDao.upsert(BookmarkEntity(url = url, title = title.ifBlank { url }))
    }

    suspend fun removeBookmark(url: String) {
        bookmarkDao.deleteByUrl(url)
    }
}
