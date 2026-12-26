package com.snapmedia.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.snapmedia.app.core.model.AppSettings
import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.ThemeMode
import com.snapmedia.app.core.model.VideoQualityPreset
import com.snapmedia.app.core.util.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "snapmedia_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val DEFAULT_VIDEO = stringPreferencesKey("default_video_quality")
        val DEFAULT_AUDIO = stringPreferencesKey("default_audio_format")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val USE_ARIA2C = booleanPreferencesKey("use_aria2c")
        val EMBED_THUMB = booleanPreferencesKey("embed_thumbnail")
        val EMBED_META = booleanPreferencesKey("embed_metadata")
        val AUTO_SUBS = booleanPreferencesKey("auto_subtitles")
        val CLIPBOARD_MONITOR = booleanPreferencesKey("clipboard_monitor")
        val BROWSER_AD_BLOCKER = booleanPreferencesKey("browser_ad_blocker")
        val CUSTOM_ARGS = stringPreferencesKey("custom_ytdlp_args")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]
                ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            defaultVideoQuality = prefs[Keys.DEFAULT_VIDEO]
                ?.let { runCatching { VideoQualityPreset.valueOf(it) }.getOrNull() }
                ?: VideoQualityPreset.FHD_1080,
            defaultAudioFormat = prefs[Keys.DEFAULT_AUDIO]
                ?.let { runCatching { AudioFormatPreset.valueOf(it) }.getOrNull() }
                ?: AudioFormatPreset.MP3_192,
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            useAria2c = prefs[Keys.USE_ARIA2C] ?: true,
            embedThumbnail = prefs[Keys.EMBED_THUMB] ?: true,
            embedMetadata = prefs[Keys.EMBED_META] ?: true,
            autoDownloadSubtitles = prefs[Keys.AUTO_SUBS] ?: false,
            clipboardMonitor = prefs[Keys.CLIPBOARD_MONITOR] ?: true,
            browserAdBlocker = prefs[Keys.BROWSER_AD_BLOCKER] ?: true,
            customYtDlpArgs = prefs[Keys.CUSTOM_ARGS] ?: "",
            vaultPinHash = prefs[Keys.VAULT_PIN_HASH],
            vaultPinSalt = prefs[Keys.VAULT_PIN_SALT]
        )
    }

    suspend fun current(): AppSettings = settingsFlow.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setDefaultVideoQuality(preset: VideoQualityPreset) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_VIDEO] = preset.name }
    }

    suspend fun setDefaultAudioFormat(preset: AudioFormatPreset) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_AUDIO] = preset.name }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setUseAria2c(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.USE_ARIA2C] = enabled }
    }

    suspend fun setEmbedThumbnail(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.EMBED_THUMB] = enabled }
    }

    suspend fun setEmbedMetadata(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.EMBED_META] = enabled }
    }

    suspend fun setAutoSubtitles(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_SUBS] = enabled }
    }

    suspend fun setClipboardMonitor(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.CLIPBOARD_MONITOR] = enabled }
    }

    suspend fun setBrowserAdBlocker(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BROWSER_AD_BLOCKER] = enabled }
    }

    suspend fun setCustomYtDlpArgs(args: String) {
        context.settingsDataStore.edit { it[Keys.CUSTOM_ARGS] = args.trim() }
    }

    suspend fun setVaultPin(pin: String) {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin(pin, salt)
        context.settingsDataStore.edit {
            it[Keys.VAULT_PIN_SALT] = salt
            it[Keys.VAULT_PIN_HASH] = hash
        }
    }

    suspend fun clearVaultPin() {
        context.settingsDataStore.edit {
            it.remove(Keys.VAULT_PIN_SALT)
            it.remove(Keys.VAULT_PIN_HASH)
        }
    }

    suspend fun verifyVaultPin(pin: String): Boolean {
        val s = current()
        val hash = s.vaultPinHash ?: return false
        val salt = s.vaultPinSalt ?: return false
        return SecurityUtils.verifyPin(pin, hash, salt)
    }
}
