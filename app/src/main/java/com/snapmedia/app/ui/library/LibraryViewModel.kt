package com.snapmedia.app.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.data.local.PlaylistEntity
import com.snapmedia.app.data.local.PlaylistWithDownloads
import com.snapmedia.app.data.repository.DownloadRepository
import com.snapmedia.app.data.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val videos: List<DownloadEntity> = emptyList(),
    val audios: List<DownloadEntity> = emptyList(),
    val playlists: List<PlaylistWithDownloads> = emptyList(),
    val filterQuery: String = "",
    val selectedTab: Int = 0
)

class LibraryViewModel(
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val filterQuery = MutableStateFlow("")
    private val selectedTab = MutableStateFlow(0)

    val uiState: StateFlow<LibraryUiState> = combine(
        downloadRepository.observePublicDownloads(),
        libraryRepository.observePlaylists(),
        filterQuery,
        selectedTab
    ) { downloads, playlists, query, tab ->
        val completed = downloads.filter { it.statusEnum == DownloadStatus.COMPLETED }
        val filtered = if (query.isBlank()) completed else completed.filter {
            it.title.contains(query, ignoreCase = true) ||
                it.uploader.contains(query, ignoreCase = true)
        }
        LibraryUiState(
            videos = filtered.filter { it.mediaTypeEnum == MediaType.VIDEO },
            audios = filtered.filter { it.mediaTypeEnum == MediaType.AUDIO },
            playlists = playlists,
            filterQuery = query,
            selectedTab = tab
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    fun selectTab(tab: Int) {
        selectedTab.value = tab
    }

    fun onFilterChanged(query: String) {
        filterQuery.value = query
    }

    fun createPlaylist(name: String) {
        if (name.isNotBlank()) {
            viewModelScope.launch { libraryRepository.createPlaylist(name) }
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch { libraryRepository.deletePlaylist(playlist) }
    }

    fun removeFromPlaylist(playlistId: Long, downloadId: String) {
        viewModelScope.launch { libraryRepository.removeItemFromPlaylist(playlistId, downloadId) }
    }

    fun moveToVault(downloadId: String) {
        viewModelScope.launch { downloadRepository.moveToVault(downloadId) }
    }

    fun deleteDownload(downloadId: String, deleteFile: Boolean) {
        viewModelScope.launch { downloadRepository.delete(downloadId, deleteFile) }
    }

    class Factory(
        private val downloadRepository: DownloadRepository,
        private val libraryRepository: LibraryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LibraryViewModel(downloadRepository, libraryRepository) as T
        }
    }
}
