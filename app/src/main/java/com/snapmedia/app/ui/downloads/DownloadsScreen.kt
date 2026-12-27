package com.snapmedia.app.ui.downloads

import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Pause
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.snapmedia.app.R
import com.snapmedia.app.core.model.DownloadStatus
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.core.util.FormatUtils
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.ui.components.DeleteDownloadDialog
import com.snapmedia.app.ui.components.EmptyStateView
import com.snapmedia.app.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    viewModel: DownloadsViewModel,
    onPlayMedia: (DownloadEntity) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var deleteTarget by remember { mutableStateOf<DownloadEntity?>(null) }
    var playlistTarget by remember { mutableStateOf<DownloadEntity?>(null) }

    val displayed = when (state.selectedTab) {
        0 -> state.active
        1 -> state.completed
        else -> state.failed
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.nav_downloads), fontWeight = FontWeight.Bold) },
                actions = {
                    if (state.selectedTab == 2 && state.failed.isNotEmpty()) {
                        IconButton(onClick = { viewModel.clearFailed() }) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear failed")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            TabRow(selectedTabIndex = state.selectedTab) {
                Tab(
                    selected = state.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text("${stringResource(R.string.downloads_active)} (${state.active.size})") }
                )
                Tab(
                    selected = state.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("${stringResource(R.string.downloads_completed)} (${state.completed.size})") }
                )
                Tab(
                    selected = state.selectedTab == 2,
                    onClick = { viewModel.selectTab(2) },
                    text = { Text("${stringResource(R.string.downloads_failed)} (${state.failed.size})") }
                )
            }

            if (displayed.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Default.Download,
                    title = stringResource(R.string.no_downloads),
                    subtitle = stringResource(R.string.no_downloads_subtitle),
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayed, key = { it.id }) { item ->
                        DownloadItemCard(
                            item = item,
                            onPlay = { onPlayMedia(item) },
                            onCancel = { viewModel.cancel(item.id) },
                            onPause = { viewModel.pause(item.id) },
                            onResume = { viewModel.resume(item.id) },
                            onRetry = { viewModel.retry(item.id) },
                            onShare = {
                                item.filePath?.let { path ->
                                    StorageUtils.shareMedia(
                                        context,
                                        path,
                                        item.title,
                                        item.outputExt,
                                        item.mediaTypeEnum == MediaType.AUDIO
                                    )
                                }
                            },
                            onDelete = { deleteTarget = item },
                            onMoveToVault = { viewModel.moveToVault(item.id) },
                            onAddToPlaylist = { playlistTarget = item }
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        DeleteDownloadDialog(
            title = target.title,
            onDismiss = { deleteTarget = null },
            onConfirm = { alsoFile ->
                viewModel.delete(target.id, alsoFile)
                deleteTarget = null
            }
        )
    }

    playlistTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistTarget = null },
            title = { Text(stringResource(R.string.action_add_playlist)) },
            text = {
                if (playlists.isEmpty()) {
                    Text("Create a playlist in the Library tab first.")
                } else {
                    Column {
                        playlists.forEach { pw ->
                            TextButton(
                                onClick = {
                                    viewModel.addToPlaylist(pw.playlist.id, target.id)
                                    playlistTarget = null
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(pw.playlist.name)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { playlistTarget = null }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
}

@Composable
private fun DownloadItemCard(
    item: DownloadEntity,
    onPlay: () -> Unit,
    onCancel: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    onMoveToVault: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    val status = item.statusEnum
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = status == DownloadStatus.COMPLETED) { onPlay() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!item.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 88.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                    )
                } else {
                    Icon(
                        imageVector = if (item.mediaTypeEnum == MediaType.AUDIO) Icons.Default.AudioFile
                        else Icons.Default.VideoFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(width = 88.dp, height = 56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(14.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadge(status = status)
                        Text(
                            text = "${item.qualityLabel} • ${item.outputExt.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (item.fileSizeBytes > 0) {
                            Text(
                                text = if (status == DownloadStatus.COMPLETED) FormatUtils.formatBytes(item.fileSizeBytes)
                                else FormatUtils.formatBytes((item.fileSizeBytes * item.progress / 100f).toLong()) +
                                    " / ≈ " + FormatUtils.formatBytes(item.fileSizeBytes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                when (status) {
                    DownloadStatus.QUEUED, DownloadStatus.PREPARING, DownloadStatus.DOWNLOADING, DownloadStatus.MERGING -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Default.Pause, contentDescription = stringResource(R.string.action_pause))
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Default.PlayArrow, contentDescription = stringResource(R.string.action_resume))
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_cancel))
                        }
                    }
                    DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.action_retry))
                        }
                        IconButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete))
                        }
                    }
                    DownloadStatus.COMPLETED -> {
                        IconButton(onClick = onPlay) {
                            Icon(
                                Icons.Default.PlayArrow,
                                contentDescription = stringResource(R.string.action_play),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Column {
                            IconButton(onClick = { menuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_share)) },
                                    leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                                    onClick = { menuExpanded = false; onShare() }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_add_playlist)) },
                                    leadingIcon = { Icon(Icons.Default.PlaylistAdd, contentDescription = null) },
                                    onClick = { menuExpanded = false; onAddToPlaylist() }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_lock_vault)) },
                                    leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                                    onClick = { menuExpanded = false; onMoveToVault() }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.action_delete)) },
                                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                    onClick = { menuExpanded = false; onDelete() }
                                )
                            }
                        }
                    }
                }
            }

            if (status == DownloadStatus.PREPARING || status == DownloadStatus.DOWNLOADING || status == DownloadStatus.MERGING || status == DownloadStatus.PAUSED) {
                Spacer(modifier = Modifier.height(8.dp))
                if (status != DownloadStatus.PAUSED && (status != DownloadStatus.DOWNLOADING || item.progress <= 0f)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else {
                    LinearProgressIndicator(
                        progress = { (item.progress / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${item.progress.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = listOfNotNull(
                            item.speedText?.takeIf { it.isNotBlank() },
                            FormatUtils.formatEta(item.etaSeconds).takeIf { it.isNotBlank() }?.let { "ETA $it" }
                        ).joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!item.errorMessage.isNullOrBlank() && status == DownloadStatus.FAILED) {
                var showError by remember { mutableStateOf(false) }
                if (showError) ErrorDialog(item.url + "\n\n" + item.errorMessage) { showError = false }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.errorMessage,
                    modifier = Modifier.clickable { showError = true },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Full failure log, selectable and copyable for bug reports. */
@Composable
private fun ErrorDialog(log: String, onClose: () -> Unit) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onClose,
        text = {
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(
                    text = log,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())
                )
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                clipboard.setText(androidx.compose.ui.text.AnnotatedString(log))
                onClose()
            }) { Text(stringResource(android.R.string.copy)) }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = onClose) {
                Text(stringResource(android.R.string.cancel))
            }
        }
    )
}
