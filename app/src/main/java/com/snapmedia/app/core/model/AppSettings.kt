package com.snapmedia.app.core.model

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicColor: Boolean = false,
    val defaultVideoQuality: VideoQualityPreset = VideoQualityPreset.FHD_1080,
    val defaultAudioFormat: AudioFormatPreset = AudioFormatPreset.MP3_192,
    val wifiOnly: Boolean = false,
    val useAria2c: Boolean = true,
    val embedThumbnail: Boolean = true,
    val embedMetadata: Boolean = true,
    val autoDownloadSubtitles: Boolean = false,
    val clipboardMonitor: Boolean = true,
    val browserAdBlocker: Boolean = true,
    val customYtDlpArgs: String = "",
    val vaultPinHash: String? = null,
    val vaultPinSalt: String? = null
) {
    val isVaultPinConfigured: Boolean
        get() = !vaultPinHash.isNullOrBlank() && !vaultPinSalt.isNullOrBlank()
}
