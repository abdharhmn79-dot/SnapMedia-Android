package com.snapmedia.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {

    @Query("SELECT * FROM downloads WHERE isInVault = 0 ORDER BY createdAt DESC")
    fun observePublicDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE isInVault = 1 ORDER BY completedAt DESC, createdAt DESC")
    fun observeVaultDownloads(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DownloadEntity?

    @Query("SELECT * FROM downloads WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<DownloadEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DownloadEntity)

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            progress = :progress,
            speedText = :speedText,
            etaSeconds = :etaSeconds
        WHERE id = :id AND (status NOT IN ('PAUSED', 'CANCELED') OR :status = 'QUEUED')
        """
    )
    suspend fun updateProgress(
        id: String,
        status: String,
        progress: Float,
        speedText: String?,
        etaSeconds: Long
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            progress = 100,
            speedText = NULL,
            etaSeconds = 0,
            filePath = :filePath,
            fileSizeBytes = :fileSizeBytes,
            outputExt = :outputExt,
            errorMessage = NULL,
            completedAt = :completedAt
        WHERE id = :id
        """
    )
    suspend fun markCompleted(
        id: String,
        status: String,
        filePath: String,
        fileSizeBytes: Long,
        outputExt: String,
        completedAt: Long
    )

    @Query(
        """
        UPDATE downloads
        SET status = :status,
            speedText = NULL,
            etaSeconds = 0,
            errorMessage = :errorMessage
        WHERE id = :id
        """
    )
    suspend fun markStatusWithError(id: String, status: String, errorMessage: String?)

    @Query("UPDATE downloads SET isInVault = :inVault, filePath = :newPath WHERE id = :id")
    suspend fun updateVaultState(id: String, inVault: Boolean, newPath: String)

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM downloads WHERE status IN ('FAILED', 'CANCELED')")
    suspend fun clearFailed()
}

@Dao
interface PlaylistDao {

    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylistsWithDownloads(): Flow<List<PlaylistWithDownloads>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :playlistId")
    suspend fun renamePlaylist(playlistId: Long, newName: String)

    @Delete
    suspend fun deletePlaylist(playlist: PlaylistEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItemToPlaylist(crossRef: PlaylistItemCrossRef)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND downloadId = :downloadId")
    suspend fun removeItemFromPlaylist(playlistId: Long, downloadId: String)
}

@Dao
interface SearchHistoryDao {

    @Query("SELECT * FROM search_history ORDER BY timestamp DESC LIMIT 20")
    fun observeRecent(): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE query = :query")
    suspend fun deleteByQuery(query: String)

    @Query("DELETE FROM search_history")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE url = :url")
    suspend fun deleteByUrl(url: String)
}
