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
    // Every variant the site offers, smallest first; identical-looking ones are merged.
    val videos = remember(mediaInfo) {
        mediaInfo.videoFormats
            .sortedWith(compareBy<FormatOption> { it.quality }.thenBy { SizeEstimator.video(mediaInfo, it) })
            .distinctBy {
                val size = SizeEstimator.video(mediaInfo, it)
                if (size > 0) "${it.quality}-${size / 104858}" else it.formatId
            }
    }
    var embedSubtitles by remember { mutableStateOf(false) }
    val unknown = stringResource(R.string.size_unknown)
    val muxedText = stringResource(R.string.video_audio)
    val mergeText = stringResource(R.string.video_best_audio)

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

        fun spec(type: MediaType, selector: String, ext: String, label: String, size: Long) =
            DownloadRequestSpec(
                url = mediaInfo.url,
                title = mediaInfo.title,
                uploader = mediaInfo.uploader,
                thumbnailUrl = mediaInfo.thumbnailUrl,
                durationSec = mediaInfo.durationSec,
                mediaType = type,
                formatSelector = selector,
                outputExt = ext,
                qualityLabel = label,
                embedSubtitles = type == MediaType.VIDEO && embedSubtitles,
                sizeBytes = size
            )
        val videoColor = MaterialTheme.colorScheme.primary
        val audioColor = MaterialTheme.colorScheme.secondary

        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item { SectionTitle(stringResource(R.string.tab_audio), audioColor) }
            items(AudioFormatPreset.entries.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { preset ->
                        val size = SizeEstimator.audio(mediaInfo, preset)
                        FormatCard(preset.label, SizeEstimator.label(size, unknown), audioColor, Modifier.weight(1f)) {
                            onDownload(
                                spec(MediaType.AUDIO, FormatUtils.buildAudioFormatSelector(),
                                    preset.ytDlpExt, preset.label, size)
                                    .copy(audioBitrateKbps = preset.bitrateKbps)
                            )
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
            item { SectionTitle(stringResource(R.string.tab_video), videoColor) }
            if (videos.isEmpty()) {
                // The site listed no formats: offer the fixed presets instead.
                items(VideoQualityPreset.entries) { preset ->
                    val size = SizeEstimator.preset(mediaInfo, preset)
                    FormatCard(preset.label, SizeEstimator.label(size, unknown), videoColor, Modifier.fillMaxWidth()) {
                        onDownload(spec(MediaType.VIDEO, FormatUtils.buildVideoFormatSelector(preset),
                            "mp4", preset.label, size))
                    }
                }
            }
            items(videos.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { fmt ->
                        val size = SizeEstimator.video(mediaInfo, fmt)
                        val title = fmt.resolutionLabel + if (fmt.quality >= 1080) "  HD" else ""
                        FormatCard(title, SizeEstimator.label(size, unknown, SizeEstimator.isExact(fmt)),
                            videoColor, Modifier.weight(1f)) {
                            onDownload(spec(MediaType.VIDEO,
                                FormatUtils.buildSpecificVideoSelector(fmt.formatId, fmt.isVideoOnly),
                                "mp4", fmt.resolutionLabel, size))
                        }
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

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
}

@Composable
private fun SectionTitle(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = color,
        modifier = Modifier.padding(top = 4.dp)
    )
}

/** One tap on a card starts that download. */
@Composable
private fun FormatCard(
    title: String,
    size: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.1f))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(size, style = MaterialTheme.typography.bodySmall, color = accent)
        }
        Icon(Icons.Default.Download, contentDescription = stringResource(R.string.start_download), tint = accent)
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
                .weight(1f, fill = false),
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

/** Second line "video X + audio Y" under rows whose total is made of two streams. */
@Composable
private fun breakdown(info: MediaInfo, format: FormatOption?): String {
    val stream = format ?: return ""
    val (video, audio) = SizeEstimator.parts(info, stream)
    if (audio <= 0) return ""
    return "\n" + stringResource(
        R.string.size_breakdown,
        SizeEstimator.label(video, "", stream.fileSizeBytes > 0 && !stream.sizeIsApprox),
        SizeEstimator.label(audio, "")
    )
}

@Composable
private fun SelectableFormatRow(
    title: String,
    subtitle: String,
    size: String,
    accent: androidx.compose.ui.graphics.Color,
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
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = size,
                    style = MaterialTheme.typography.labelLarge,
                    color = accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
