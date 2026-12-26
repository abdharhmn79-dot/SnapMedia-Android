package com.snapmedia.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.core.model.PlaylistEntry
import com.snapmedia.app.core.util.FormatUtils
import com.snapmedia.app.core.util.UrlUtils
import com.snapmedia.app.data.local.SearchHistoryEntity
import com.snapmedia.app.data.preferences.SettingsDataStore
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

data class HomeUiState(
    val input: String = "",
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val errorMessage: String? = null,
    val searchResults: List<PlaylistEntry> = emptyList(),
    val clipboardUrl: String? = null,
    val activeMediaInfo: MediaInfo? = null,
    val showBatchDialog: Boolean = false,
    val snackMessage: String? = null
)

class HomeViewModel(
    private val mediaRepository: MediaRepository,
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    val recentSearches: StateFlow<List<SearchHistoryEntity>> = libraryRepository
        .observeSearchHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastDismissedClipboard: String? = null

    fun onInputChanged(value: String) {
        _uiState.update { it.copy(input = value, errorMessage = null) }
    }

    fun onClipboardDetected(url: String) {
        if (url != lastDismissedClipboard) {
            _uiState.update { it.copy(clipboardUrl = url) }
        }
    }

    fun dismissClipboard() {
        lastDismissedClipboard = _uiState.value.clipboardUrl
        _uiState.update { it.copy(clipboardUrl = null) }
    }

    fun submitInput(rawInput: String = _uiState.value.input) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return
        val extractedUrl = UrlUtils.extractFirstUrl(trimmed)
        if (extractedUrl != null) {
            inspectUrl(extractedUrl)
        } else {
            searchQuery(trimmed)
        }
    }

    fun inspectUrl(url: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    input = url,
                    isLoading = true,
                    loadingMessage = "Analyzing media info…",
                    errorMessage = null,
                    clipboardUrl = null
                )
            }
            libraryRepository.addSearchHistory(url, isUrl = true)
            mediaRepository.inspectUrl(url)
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(isLoading = false, activeMediaInfo = info)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Failed to extract media info"
                        )
                    }
                }
        }
    }

    fun searchQuery(query: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    input = query,
                    isLoading = true,
                    loadingMessage = "Searching…",
                    errorMessage = null
                )
            }
            libraryRepository.addSearchHistory(query, isUrl = false)
            mediaRepository.search(query)
                .onSuccess { results ->
                    _uiState.update {
                        it.copy(isLoading = false, searchResults = results)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.localizedMessage ?: "Search failed"
                        )
                    }
                }
        }
    }

    fun enqueueSingle(spec: DownloadRequestSpec) {
        viewModelScope.launch {
            downloadRepository.enqueue(spec)
            _uiState.update { it.copy(snackMessage = "Added to Downloads: ${spec.title}") }
        }
    }

    fun enqueueBatch(specs: List<DownloadRequestSpec>) {
        viewModelScope.launch {
            specs.forEach { downloadRepository.enqueue(it) }
            _uiState.update { it.copy(snackMessage = "Queued ${specs.size} items") }
        }
    }

    fun enqueueBatchUrls(rawText: String) {
        val urls = UrlUtils.extractAllUrls(rawText)
        if (urls.isEmpty()) {
            _uiState.update { it.copy(showBatchDialog = false, errorMessage = "No valid URLs found") }
            return
        }
        viewModelScope.launch {
            val settings = settingsDataStore.current()
            val selector = FormatUtils.buildVideoFormatSelector(settings.defaultVideoQuality)
            urls.forEachIndexed { index, url ->
                downloadRepository.enqueue(
                    DownloadRequestSpec(
                        url = url,
                        title = "${UrlUtils.detectPlatformName(url)} Video #${index + 1}",
                        mediaType = MediaType.VIDEO,
                        formatSelector = selector,
                        outputExt = "mp4",
                        qualityLabel = settings.defaultVideoQuality.label
                    )
                )
            }
            _uiState.update {
                it.copy(
                    showBatchDialog = false,
                    snackMessage = "Queued ${urls.size} URLs"
                )
            }
        }
    }

    fun setBatchDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showBatchDialog = visible) }
    }

    fun dismissMediaInfo() {
        _uiState.update { it.copy(activeMediaInfo = null) }
    }

    fun clearHistory() {
        viewModelScope.launch { libraryRepository.clearSearchHistory() }
    }

    fun consumeSnack() {
        _uiState.update { it.copy(snackMessage = null) }
    }

    class Factory(
        private val mediaRepository: MediaRepository,
        private val downloadRepository: DownloadRepository,
        private val libraryRepository: LibraryRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(mediaRepository, downloadRepository, libraryRepository, settingsDataStore) as T
        }
    }
}
