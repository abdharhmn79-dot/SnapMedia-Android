package com.snapmedia.app.ui.downloads

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.data.local.PlaylistWithDownloads
import com.snapmedia.app.data.repository.DownloadRepository
import com.snapmedia.app.data.repository.LibraryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DownloadsUiState(
    val active: List<DownloadEntity> = emptyList(),
    val completed: List<DownloadEntity> = emptyList(),
    val failed: List<DownloadEntity> = emptyList(),
    val selectedTab: Int = 0
)

class DownloadsViewModel(
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val selectedTab = MutableStateFlow(0)

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadRepository.observePublicDownloads(),
        selectedTab
    ) { items, tab ->
        val active = items.filter {
            it.statusEnum in setOf(
                DownloadStatus.QUEUED,
                DownloadStatus.PREPARING,
                DownloadStatus.DOWNLOADING,
                DownloadStatus.MERGING,
                DownloadStatus.PAUSED
            )
        }
        val completed = items.filter { it.statusEnum == DownloadStatus.COMPLETED }
        val failed = items.filter {
            it.statusEnum == DownloadStatus.FAILED || it.statusEnum == DownloadStatus.CANCELED
        }
        DownloadsUiState(
            active = active,
            completed = completed,
            failed = failed,
            selectedTab = tab
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DownloadsUiState())

    val playlists: StateFlow<List<PlaylistWithDownloads>> = libraryRepository
        .observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(index: Int) {
        selectedTab.value = index
    }

    fun pause(taskId: String) {
        viewModelScope.launch { downloadRepository.pause(taskId) }
    }

    fun resume(taskId: String) {
        viewModelScope.launch { downloadRepository.resume(taskId) }
    }

    fun cancel(taskId: String) {
        viewModelScope.launch { downloadRepository.cancel(taskId) }
    }

    fun retry(taskId: String) {
        viewModelScope.launch { downloadRepository.retry(taskId) }
    }

    fun delete(taskId: String, deleteFile: Boolean) {
        viewModelScope.launch { downloadRepository.delete(taskId, deleteFile) }
    }

    fun clearFailed() {
        viewModelScope.launch { downloadRepository.clearFailed() }
    }

    fun moveToVault(taskId: String) {
        viewModelScope.launch { downloadRepository.moveToVault(taskId) }
    }

    fun addToPlaylist(playlistId: Long, downloadId: String) {
        viewModelScope.launch { libraryRepository.addItemToPlaylist(playlistId, downloadId) }
    }

    class Factory(
        private val downloadRepository: DownloadRepository,
        private val libraryRepository: LibraryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DownloadsViewModel(downloadRepository, libraryRepository) as T
        }
    }
}
