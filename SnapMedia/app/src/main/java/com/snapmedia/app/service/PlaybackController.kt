package com.snapmedia.app.service

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.snapmedia.app.core.util.StorageUtils
import com.snapmedia.app.data.local.DownloadEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MiniPlayerState(
    val activeItem: DownloadEntity? = null,
    val isPlaying: Boolean = false,
    val isVisible: Boolean = false
)

class PlaybackController(private val context: Context) {

    private val _miniState = MutableStateFlow(MiniPlayerState())
    val miniState: StateFlow<MiniPlayerState> = _miniState.asStateFlow()

    private var controller: MediaController? = null
    private var pendingItem: DownloadEntity? = null

    private fun ensureController(onReady: (MediaController) -> Unit) {
        controller?.let {
            onReady(it)
            return
        }
        val sessionToken = SessionToken(
            context,
            ComponentName(context, AudioPlaybackService::class.java)
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.getOrNull()?.let { mc ->
                    controller = mc
                    mc.addListener(object : Player.Listener {
                        override fun onIsPlayingChanged(isPlaying: Boolean) {
                            _miniState.update { it.copy(isPlaying = isPlaying) }
                        }
                    })
                    onReady(mc)
                }
            },
            MoreExecutors.directExecutor()
        )
    }

    fun playAudioInBackground(item: DownloadEntity) {
        val path = item.filePath ?: return
        pendingItem = item
        _miniState.value = MiniPlayerState(
            activeItem = item,
            isPlaying = true,
            isVisible = true
        )
        ensureController { mc ->
            val uri = StorageUtils.toPlayableUri(context, path)
            val metadata = MediaMetadata.Builder()
                .setTitle(item.title)
                .setArtist(item.uploader.ifBlank { "SnapMedia" })
                .setArtworkUri(item.thumbnailUrl?.let { runCatching { Uri.parse(it) }.getOrNull() })
                .build()
            val mediaItem = MediaItem.Builder()
                .setUri(uri)
                .setMediaId(item.id)
                .setMediaMetadata(metadata)
                .build()
            mc.setMediaItem(mediaItem)
            mc.prepare()
            mc.play()
        }
    }

    fun togglePlayPause() {
        controller?.let { mc ->
            if (mc.isPlaying) mc.pause() else mc.play()
        } ?: pendingItem?.let { playAudioInBackground(it) }
    }

    fun stopAndDismiss() {
        controller?.stop()
        controller?.clearMediaItems()
        pendingItem = null
        _miniState.value = MiniPlayerState()
    }
}
