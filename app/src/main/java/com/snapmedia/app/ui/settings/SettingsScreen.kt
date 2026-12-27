package com.snapmedia.app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.snapmedia.app.BuildConfig
import com.snapmedia.app.R
import com.snapmedia.app.core.model.AppSettings
import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.ThemeMode
import com.snapmedia.app.core.model.VideoQualityPreset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var customArgsDraft by remember(settings.customYtDlpArgs) { mutableStateOf(settings.customYtDlpArgs) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(stringResource(R.string.nav_settings), fontWeight = FontWeight.Bold) }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Appearance
            item {
                SettingsSection(title = stringResource(R.string.settings_appearance)) {
                    Text(stringResource(R.string.settings_theme), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                            ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                            ThemeMode.DARK -> stringResource(R.string.theme_dark)
                                        }
                                    )
                                }
                            )
                        }
                    }
                    SwitchSettingRow(
                        label = stringResource(R.string.settings_dynamic_color),
                        checked = settings.dynamicColor,
                        onCheckedChange = viewModel::setDynamicColor
                    )
                }
            }

            // Downloads
            item {
                SettingsSection(title = stringResource(R.string.settings_downloads)) {
                    Text(stringResource(R.string.settings_default_video), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            VideoQualityPreset.BEST,
                            VideoQualityPreset.UHD_4K,
                            VideoQualityPreset.FHD_1080,
                            VideoQualityPreset.HD_720,
                            VideoQualityPreset.SD_480
                        ).forEach { preset ->
                            FilterChip(
                                selected = settings.defaultVideoQuality == preset,
                                onClick = { viewModel.setDefaultVideo(preset) },
                                label = { Text(preset.badge) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(stringResource(R.string.settings_default_audio), style = MaterialTheme.typography.labelMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AudioFormatPreset.MP3_320,
                            AudioFormatPreset.MP3_192,
                            AudioFormatPreset.M4A_AAC,
                            AudioFormatPreset.FLAC
                        ).forEach { preset ->
                            FilterChip(
                                selected = settings.defaultAudioFormat == preset,
                                onClick = { viewModel.setDefaultAudio(preset) },
                                label = { Text(preset.ytDlpExt.uppercase()) }
                            )
                        }
                    }

                    SwitchSettingRow(
                        label = stringResource(R.string.settings_wifi_only),
                        checked = settings.wifiOnly,
                        onCheckedChange = viewModel::setWifiOnly
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.settings_aria2c),
                        checked = settings.useAria2c,
                        onCheckedChange = viewModel::setUseAria2c
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.settings_embed_thumb),
                        checked = settings.embedThumbnail,
                        onCheckedChange = viewModel::setEmbedThumbnail
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.settings_embed_meta),
                        checked = settings.embedMetadata,
                        onCheckedChange = viewModel::setEmbedMetadata
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.embed_subtitles),
                        checked = settings.autoDownloadSubtitles,
                        onCheckedChange = viewModel::setAutoSubtitles
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.settings_clipboard_monitor),
                        checked = settings.clipboardMonitor,
                        onCheckedChange = viewModel::setClipboardMonitor
                    )
                    SwitchSettingRow(
                        label = stringResource(R.string.ad_blocker),
                        checked = settings.browserAdBlocker,
                        onCheckedChange = viewModel::setBrowserAdBlocker
                    )

                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = customArgsDraft,
                        onValueChange = { customArgsDraft = it },
                        label = { Text(stringResource(R.string.settings_custom_args)) },
                        placeholder = { Text("--cookies-from-browser chrome") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { viewModel.setCustomArgs(customArgsDraft) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.save))
                    }
                }
            }

            // Extraction Engine (yt-dlp)
            item {
                SettingsSection(title = stringResource(R.string.settings_engine)) {
                    Text(
                        text = stringResource(R.string.settings_ytdlp_version, state.ytDlpVersion),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.isUpdatingEngine) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.updateYtDlp(nightly = false) },
                            enabled = !state.isUpdatingEngine,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.SystemUpdate, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_update_stable))
                        }
                        OutlinedButton(
                            onClick = { viewModel.updateYtDlp(nightly = true) },
                            enabled = !state.isUpdatingEngine,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.settings_update_nightly))
                        }
                    }
                }
            }

            // Privacy & Storage
            item {
                SettingsSection(title = stringResource(R.string.settings_privacy)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.clearCache() }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_clear_cache), style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.resetVaultPin() }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LockReset, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(stringResource(R.string.settings_reset_pin), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // About
            item {
                SettingsSection(title = stringResource(R.string.settings_about)) {
                    Text(
                        text = "SnapMedia v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.settings_about_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SwitchSettingRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
