package com.snapmedia.app.ui.vault

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.data.preferences.SettingsDataStore
import com.snapmedia.app.data.repository.DownloadRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VaultUiState(
    val isUnlocked: Boolean = false,
    val isPinConfigured: Boolean = false,
    val errorText: String? = null
)

class VaultViewModel(
    private val downloadRepository: DownloadRepository,
    private val settingsDataStore: SettingsDataStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(VaultUiState())
    val uiState: StateFlow<VaultUiState> = _uiState.asStateFlow()

    val vaultItems: StateFlow<List<DownloadEntity>> = downloadRepository
        .observeVaultDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch {
            val s = settingsDataStore.current()
            _uiState.update { it.copy(isPinConfigured = s.isVaultPinConfigured) }
        }
    }

    fun submitPin(pin: String) {
        viewModelScope.launch {
            val state = _uiState.value
            if (!state.isPinConfigured) {
                settingsDataStore.setVaultPin(pin)
                _uiState.update {
                    it.copy(isPinConfigured = true, isUnlocked = true, errorText = null)
                }
            } else {
                val ok = settingsDataStore.verifyVaultPin(pin)
                if (ok) {
                    _uiState.update { it.copy(isUnlocked = true, errorText = null) }
                } else {
                    _uiState.update { it.copy(errorText = "Incorrect PIN") }
                }
            }
        }
    }

    fun restoreToLibrary(id: String) {
        viewModelScope.launch {
            downloadRepository.restoreFromVault(id)
        }
    }

    fun deleteFromVault(id: String) {
        viewModelScope.launch {
            downloadRepository.delete(id, deleteFile = true)
        }
    }

    class Factory(
        private val downloadRepository: DownloadRepository,
        private val settingsDataStore: SettingsDataStore
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VaultViewModel(downloadRepository, settingsDataStore) as T
        }
    }
}
