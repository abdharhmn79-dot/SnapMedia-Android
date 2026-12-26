package com.snapmedia.app.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.ThemeMode
import com.snapmedia.app.core.model.VideoQualityPreset
import com.snapmedia.app.core.util.FormatUtils
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.data.preferences.SettingsDataStore
import com.snapmedia.app.data.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val ytDlpVersion: String = "checking…",
    val isUpdatingEngine: Boolean = false,
    val statusMessage: String? = null
)

class SettingsViewModel(
    private val context: Context,
    private val settingsDataStore: SettingsDataStore,
    private val mediaRepository: MediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val ver = mediaRepository.getEngineVersion()
            _uiState.update { it.copy(ytDlpVersion = ver) }
        }
    }

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setDynamicColor(enabled) }
    fun setDefaultVideo(preset: VideoQualityPreset) = viewModelScope.launch { settingsDataStore.setDefaultVideoQuality(preset) }
    fun setDefaultAudio(preset: AudioFormatPreset) = viewModelScope.launch { settingsDataStore.setDefaultAudioFormat(preset) }
    fun setWifiOnly(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setWifiOnly(enabled) }
    fun setUseAria2c(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setUseAria2c(enabled) }
    fun setEmbedThumbnail(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setEmbedThumbnail(enabled) }
    fun setEmbedMetadata(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setEmbedMetadata(enabled) }
    fun setAutoSubtitles(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setAutoSubtitles(enabled) }
    fun setClipboardMonitor(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setClipboardMonitor(enabled) }
    fun setBrowserAdBlocker(enabled: Boolean) = viewModelScope.launch { settingsDataStore.setBrowserAdBlocker(enabled) }
    fun setCustomArgs(args: String) = viewModelScope.launch {
        settingsDataStore.setCustomYtDlpArgs(args)
        _uiState.update { it.copy(statusMessage = "Custom arguments saved") }
    }

    fun updateYtDlp(nightly: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUpdatingEngine = true, statusMessage = null) }
            mediaRepository.updateEngine(nightly)
                .onSuccess { msg ->
                    val ver = mediaRepository.getEngineVersion()
                    _uiState.update {
                        it.copy(isUpdatingEngine = false, ytDlpVersion = ver, statusMessage = msg)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isUpdatingEngine = false,
                            statusMessage = err.localizedMessage ?: "Update failed"
                        )
                    }
                }
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            val freed = withContext(Dispatchers.IO) { StorageUtils.clearWorkCache(context) }
            _uiState.update {
                it.copy(statusMessage = "Cleared ${FormatUtils.formatBytes(freed)}")
            }
        }
    }

    fun resetVaultPin() {
        viewModelScope.launch {
            settingsDataStore.clearVaultPin()
            _uiState.update { it.copy(statusMessage = "Vault PIN reset") }
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    class Factory(
        private val context: Context,
        private val settingsDataStore: SettingsDataStore,
        private val mediaRepository: MediaRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(context.applicationContext, settingsDataStore, mediaRepository) as T
        }
    }
}
