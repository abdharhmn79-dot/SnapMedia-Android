package com.snapmedia.app.ui.player

import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.snapmedia.app.R
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.data.local.DownloadEntity

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    item: DownloadEntity,
    onBack: () -> Unit,
    onSetVideoActive: (Boolean) -> Unit,
    onRequestPip: () -> Unit
) {
    val context = LocalContext.current
    val path = item.filePath ?: return
    val isVideo = item.mediaTypeEnum == MediaType.VIDEO

    var speed by remember { mutableFloatStateOf(1.0f) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var isLooping by remember { mutableStateOf(false) }

    val exoPlayer = remember(path) {
        ExoPlayer.Builder(context).build().apply {
            val uri = StorageUtils.toPlayableUri(context, path)
            setMediaItem(MediaItem.fromUri(uri))
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(isVideo) {
        onSetVideoActive(isVideo)
    }

    DisposableEffect(Unit) {
        onDispose {
            onSetVideoActive(false)
            exoPlayer.release()
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black.copy(alpha = 0.7f),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(
                        text = item.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium
                    )
                },
                actions = {
                    if (isVideo) {
                        IconButton(onClick = onRequestPip) {
                            Icon(Icons.Default.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip))
                        }
                    }
                    IconButton(onClick = {
                        StorageUtils.shareMedia(context, path, item.title, item.outputExt, !isVideo)
                    }) {
                        Icon(Icons.Default.Share, contentDescription = stringResource(R.string.action_share))
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(padding)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            player = exoPlayer
                            useController = true
                            setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                        }
                    }
                )
            }

            // Extra SnapTube-style quick controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF12141A))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                }) {
                    Icon(Icons.Default.Replay10, contentDescription = "-10s", tint = Color.White)
                }

                Box {
                    AssistChip(
                        onClick = { speedMenuOpen = true },
                        label = { Text("${speed}x", color = Color.White) },
                        leadingIcon = {
                            Icon(Icons.Default.Speed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        shape = RoundedCornerShape(10.dp)
                    )
                    DropdownMenu(expanded = speedMenuOpen, onDismissRequest = { speedMenuOpen = false }) {
                        listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { value ->
                            DropdownMenuItem(
                                text = { Text("${value}x") },
                                onClick = {
                                    speed = value
                                    exoPlayer.setPlaybackSpeed(value)
                                    speedMenuOpen = false
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = {
                    isLooping = !isLooping
                    exoPlayer.repeatMode = if (isLooping) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                }) {
                    Icon(
                        Icons.Default.Repeat,
                        contentDescription = stringResource(R.string.player_loop),
                        tint = if (isLooping) MaterialTheme.colorScheme.primary else Color.White
                    )
                }

                IconButton(onClick = {
                    val target = exoPlayer.currentPosition + 10_000L
                    exoPlayer.seekTo(target.coerceAtMost(exoPlayer.duration.coerceAtLeast(0L)))
                }) {
                    Icon(Icons.Default.Forward10, contentDescription = "+10s", tint = Color.White)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
