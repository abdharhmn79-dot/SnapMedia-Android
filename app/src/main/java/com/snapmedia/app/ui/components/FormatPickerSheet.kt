package com.snapmedia.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.snapmedia.app.R
import com.snapmedia.app.core.model.AudioFormatPreset
import com.snapmedia.app.core.model.DownloadRequestSpec
import com.snapmedia.app.core.model.FormatOption
import com.snapmedia.app.core.model.MediaInfo
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.core.model.VideoQualityPreset
import com.snapmedia.app.core.util.FormatUtils
import com.snapmedia.app.core.util.SizeEstimator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormatPickerSheet(
    mediaInfo: MediaInfo,
    defaultVideoQuality: VideoQualityPreset,
    defaultAudioFormat: AudioFormatPreset,
    onDismiss: () -> Unit,
    onDownloadSingle: (DownloadRequestSpec) -> Unit,
    onDownloadBatch: (List<DownloadRequestSpec>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        if (mediaInfo.isPlaylist && mediaInfo.playlistEntries.isNotEmpty()) {
            PlaylistPickerContent(
                mediaInfo = mediaInfo,
                defaultVideoQuality = defaultVideoQuality,
                defaultAudioFormat = defaultAudioFormat,
                onDownloadBatch = { specs ->
                    onDownloadBatch(specs)
                    onDismiss()
                }
            )
        } else {
            SingleMediaPickerContent(
                mediaInfo = mediaInfo,
                defaultVideoQuality = defaultVideoQuality,
                defaultAudioFormat = defaultAudioFormat,
                onDownload = { spec ->
                    onDownloadSingle(spec)
                    onDismiss()
                }
            )
        }
    }
}

@Composable
private fun SingleMediaPickerContent(
    mediaInfo: MediaInfo,
    defaultVideoQuality: VideoQualityPreset,
    defaultAudioFormat: AudioFormatPreset,
    onDownload: (DownloadRequestSpec) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Video, 1 = Audio
    var selectedPreset by remember { mutableStateOf(defaultVideoQuality) }
    var selectedSpecificFormat by remember { mutableStateOf<FormatOption?>(null) }
    var selectedAudio by remember { mutableStateOf(defaultAudioFormat) }
    var embedSubtitles by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        // Preview header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = mediaInfo.thumbnailUrl,
                contentDescription = mediaInfo.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 112.dp, height = 66.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = mediaInfo.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = buildString {
                        if (mediaInfo.uploader.isNotBlank()) append(mediaInfo.uploader)
                        if (mediaInfo.durationSec > 0) {
                            if (isNotEmpty()) append(" • ")
                            append(FormatUtils.formatDuration(mediaInfo.durationSec))
                        }
                        if (mediaInfo.extractor.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(mediaInfo.extractor)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        TabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(stringResource(R.string.tab_video)) },
                icon = { Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(stringResource(R.string.tab_audio)) },
                icon = { Icon(Icons.Default.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 310.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selectedTab == 0) {
                items(VideoQualityPreset.entries) { preset ->
                    val isSelected = selectedSpecificFormat == null && selectedPreset == preset
                    SelectableFormatRow(
                        title = preset.label,
                        subtitle = "MP4 • " + SizeEstimator.label(SizeEstimator.preset(mediaInfo, preset)),
                        badge = preset.badge,
                        selected = isSelected,
                        onClick = {
                            selectedSpecificFormat = null
                            selectedPreset = preset
                        }
                    )
                }
                if (mediaInfo.videoFormats.isNotEmpty()) {
                    item {
                        Text(
                            text = "Exact Source Streams",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(mediaInfo.videoFormats.take(12), key = { it.formatId }) { fmt ->
                        val isSelected = selectedSpecificFormat?.formatId == fmt.formatId
                        SelectableFormatRow(
                            title = "${fmt.resolutionLabel} (${fmt.ext.uppercase()})",
                            subtitle = buildString {
                                append(if (fmt.isMuxed) "Video+Audio" else "Video + Best Audio")
                                append(" • " + SizeEstimator.label(SizeEstimator.video(mediaInfo, fmt)))
                            },
                            badge = if (fmt.height >= 1080) "HD" else fmt.ext.uppercase(),
                            selected = isSelected,
                            onClick = { selectedSpecificFormat = fmt }
                        )
                    }
                }
            } else {
                items(AudioFormatPreset.entries) { preset ->
                    SelectableFormatRow(
                        title = preset.label,
                        subtitle = SizeEstimator.label(SizeEstimator.audio(mediaInfo, preset)),
                        badge = preset.ytDlpExt.uppercase(),
                        selected = selectedAudio == preset,
                        onClick = { selectedAudio = preset }
                    )
                }
            }
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { embedSubtitles = !embedSubtitles }
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = embedSubtitles, onCheckedChange = { embedSubtitles = it })
                Text(
                    text = stringResource(R.string.embed_subtitles),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                val spec = if (selectedTab == 1) {
                    DownloadRequestSpec(
                        url = mediaInfo.url,
                        title = mediaInfo.title,
                        uploader = mediaInfo.uploader,
                        thumbnailUrl = mediaInfo.thumbnailUrl,
                        durationSec = mediaInfo.durationSec,
                        mediaType = MediaType.AUDIO,
                        formatSelector = FormatUtils.buildAudioFormatSelector(),
                        outputExt = selectedAudio.ytDlpExt,
                        qualityLabel = selectedAudio.label,
                        audioBitrateKbps = selectedAudio.bitrateKbps,
                        embedSubtitles = false,
                        sizeBytes = SizeEstimator.audio(mediaInfo, selectedAudio)
                    )
                } else {
                    val exact = selectedSpecificFormat
                    val selector = if (exact != null) {
                        FormatUtils.buildSpecificVideoSelector(exact.formatId, exact.isVideoOnly)
                    } else {
                        FormatUtils.buildVideoFormatSelector(selectedPreset)
                    }
                    DownloadRequestSpec(
                        url = mediaInfo.url,
                        title = mediaInfo.title,
                        uploader = mediaInfo.uploader,
                        thumbnailUrl = mediaInfo.thumbnailUrl,
                        durationSec = mediaInfo.durationSec,
                        mediaType = MediaType.VIDEO,
                        formatSelector = selector,
                        outputExt = "mp4",
                        qualityLabel = exact?.resolutionLabel ?: selectedPreset.label,
                        embedSubtitles = embedSubtitles,
                        sizeBytes = exact?.let { SizeEstimator.video(mediaInfo, it) }
                            ?: SizeEstimator.preset(mediaInfo, selectedPreset)
                    )
                }
                onDownload(spec)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.Download, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.start_download), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PlaylistPickerContent(
    mediaInfo: MediaInfo,
    defaultVideoQuality: VideoQualityPreset,
    defaultAudioFormat: AudioFormatPreset,
    onDownloadBatch: (List<DownloadRequestSpec>) -> Unit
) {
    val selectedMap = remember(mediaInfo.id) {
        mutableStateMapOf<String, Boolean>().apply {
            mediaInfo.playlistEntries.forEach { put(it.id, true) }
        }
    }
    var asAudio by remember { mutableStateOf(false) }

    val selectedCount = selectedMap.values.count { it }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(
            text = mediaInfo.title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        val allSelected = selectedCount == mediaInfo.playlistEntries.size
                        mediaInfo.playlistEntries.forEach { selectedMap[it.id] = !allSelected }
                    }
                ) {
                    Text(stringResource(R.string.select_all))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (asAudio) defaultAudioFormat.label else defaultVideoQuality.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { asAudio = !asAudio }
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 320.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(mediaInfo.playlistEntries, key = { it.id }) { entry ->
                val checked = selectedMap[entry.id] == true
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedMap[entry.id] = !checked }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { selectedMap[entry.id] = it }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (entry.durationSec > 0) {
                            Text(
                                text = FormatUtils.formatDuration(entry.durationSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                val specs = mediaInfo.playlistEntries
                    .filter { selectedMap[it.id] == true }
                    .map { entry ->
                        if (asAudio) {
                            DownloadRequestSpec(
                                url = entry.url,
                                title = entry.title,
                                uploader = entry.uploader,
                                thumbnailUrl = entry.thumbnailUrl,
                                durationSec = entry.durationSec,
                                mediaType = MediaType.AUDIO,
                                formatSelector = FormatUtils.buildAudioFormatSelector(),
                                outputExt = defaultAudioFormat.ytDlpExt,
                                qualityLabel = defaultAudioFormat.label,
                                audioBitrateKbps = defaultAudioFormat.bitrateKbps
                            )
                        } else {
                            DownloadRequestSpec(
                                url = entry.url,
                                title = entry.title,
                                uploader = entry.uploader,
                                thumbnailUrl = entry.thumbnailUrl,
                                durationSec = entry.durationSec,
                                mediaType = MediaType.VIDEO,
                                formatSelector = FormatUtils.buildVideoFormatSelector(defaultVideoQuality),
                                outputExt = "mp4",
                                qualityLabel = defaultVideoQuality.label
                            )
                        }
                    }
                onDownloadBatch(specs)
            },
            enabled = selectedCount > 0,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.start_selected_download, selectedCount))
        }
    }
}

@Composable
private fun SelectableFormatRow(
    title: String,
    subtitle: String,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = selected, onClick = onClick)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
