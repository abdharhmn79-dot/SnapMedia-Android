package com.snapmedia.app.ui.browser

import android.os.Bundle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.util.UrlUtils
import com.snapmedia.app.data.local.BookmarkEntity
import com.snapmedia.app.data.repository.DownloadRepository
import com.snapmedia.app.data.repository.LibraryRepository
import com.snapmedia.app.data.repository.MediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BrowserUiState(
    val currentUrl: String = "https://m.youtube.com",
    val addressInput: String = "https://m.youtube.com",
    val pageTitle: String = "",
    val pageProgress: Int = 0,
    val desktopMode: Boolean = false,
    val detectedMediaUrls: List<String> = emptyList(),
    val isExtracting: Boolean = false,
    val activeMediaInfo: MediaInfo? = null,
    val message: String? = null
)

class BrowserViewModel(
    private val mediaRepository: MediaRepository,
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowserUiState())
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks: StateFlow<List<BookmarkEntity>> = libraryRepository
        .observeBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun navigateTo(input: String) {
        val url = UrlUtils.normalizeBrowserInput(input)
        _uiState.update {
            it.copy(
                currentUrl = url,
                addressInput = url,
                detectedMediaUrls = emptyList()
            )
        }
    }

    fun onAddressChanged(value: String) {
        _uiState.update { it.copy(addressInput = value) }
    }

    fun onPageStarted(url: String) {
        _uiState.update {
            it.copy(
                currentUrl = url,
                addressInput = url,
                detectedMediaUrls = emptyList()
            )
        }
    }

    fun onUrlChanged(url: String) {
        _uiState.update { it.copy(currentUrl = url, addressInput = url) }
    }

    /** WebView history, kept while the user visits other tabs. */
    val webState = Bundle()

    fun onPageTitle(title: String) {
        _uiState.update { it.copy(pageTitle = title) }
    }

    fun onProgress(progress: Int) {
        _uiState.update { it.copy(pageProgress = progress) }
    }

    fun onMediaSniffed(url: String) {
        _uiState.update { state ->
            if (url in state.detectedMediaUrls || state.detectedMediaUrls.size >= 15) {
                state
            } else {
                state.copy(detectedMediaUrls = state.detectedMediaUrls + url)
            }
        }
    }

    fun toggleDesktopMode() {
        _uiState.update { it.copy(desktopMode = !it.desktopMode) }
    }

    fun saveCurrentBookmark() {
        val state = _uiState.value
        viewModelScope.launch {
            libraryRepository.addBookmark(state.currentUrl, state.pageTitle)
            _uiState.update { it.copy(message = "Bookmark saved") }
        }
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { libraryRepository.removeBookmark(url) }
    }

    fun extractUrl(url: String = _uiState.value.currentUrl) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExtracting = true, message = null) }
            mediaRepository.inspectUrl(url)
                .onSuccess { info ->
                    _uiState.update { it.copy(isExtracting = false, activeMediaInfo = info) }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isExtracting = false,
                            message = err.localizedMessage ?: "No downloadable media found"
                        )
                    }
                }
        }
    }

    fun enqueueSingle(spec: DownloadRequestSpec) {
        viewModelScope.launch {
            downloadRepository.enqueue(spec)
            _uiState.update { it.copy(message = "Added to Downloads") }
        }
    }

    fun enqueueBatch(specs: List<DownloadRequestSpec>) {
        viewModelScope.launch {
            specs.forEach { downloadRepository.enqueue(it) }
            _uiState.update { it.copy(message = "Queued ${specs.size} items") }
        }
    }

    fun dismissMediaInfo() {
        _uiState.update { it.copy(activeMediaInfo = null) }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(message = null) }
    }

    class Factory(
        private val mediaRepository: MediaRepository,
        private val downloadRepository: DownloadRepository,
        private val libraryRepository: LibraryRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BrowserViewModel(mediaRepository, downloadRepository, libraryRepository) as T
        }
    }
}
