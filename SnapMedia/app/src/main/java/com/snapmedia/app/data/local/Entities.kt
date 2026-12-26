package com.snapmedia.app.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.core.model.MediaType

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val url: String,
    val title: String,
    val uploader: String = "",
    val thumbnailUrl: String? = null,
    val durationSec: Long = 0L,
    val mediaType: String = MediaType.VIDEO.name,
    val formatSelector: String,
    val outputExt: String = "mp4",
    val qualityLabel: String = "Best",
    val audioBitrateKbps: Int? = null,
    val embedSubtitles: Boolean = false,
    val status: String = DownloadStatus.QUEUED.name,
    val progress: Float = 0f,
    val speedText: String? = null,
    val etaSeconds: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val filePath: String? = null,
    val isInVault: Boolean = false,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    val statusEnum: DownloadStatus
        get() = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED)

    val mediaTypeEnum: MediaType
        get() = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.VIDEO)
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "downloadId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("downloadId")]
)
data class PlaylistItemCrossRef(
    val playlistId: Long,
    val downloadId: String,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithDownloads(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistItemCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "downloadId"
        )
    )
    val items: List<DownloadEntity>
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val isUrl: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val url: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis()
)
