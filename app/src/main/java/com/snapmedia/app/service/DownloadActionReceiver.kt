package com.snapmedia.app.service

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.snapmedia.app.R
import com.snapmedia.app.SnapMediaApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Pause and resume buttons on the download notification. */
class DownloadActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val repository = (context.applicationContext as SnapMediaApp).container.downloadRepository
        val manager = NotificationManagerCompat.from(context)
        val pausedId = id.hashCode() and 0x0FFFFFFF or 0x40000000
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (intent.action == PAUSE) {
                    repository.pause(id)
                    val notification = NotificationCompat.Builder(context, SnapMediaApp.CHANNEL_DOWNLOADS)
                        .setSmallIcon(android.R.drawable.ic_media_pause)
                        .setContentTitle(repository.getById(id)?.title)
                        .addAction(0, context.getString(R.string.action_resume), action(context, RESUME, id))
                        .build()
                    // Throws when the notification permission is denied.
                    runCatching { manager.notify(pausedId, notification) }
                } else {
                    manager.cancel(pausedId)
                    repository.resume(id)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val PAUSE = "com.snapmedia.app.PAUSE"
        const val RESUME = "com.snapmedia.app.RESUME"
        private const val EXTRA_ID = "task_id"

        fun action(context: Context, action: String, id: String): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                id.hashCode(),
                Intent(context, DownloadActionReceiver::class.java).setAction(action).putExtra(EXTRA_ID, id),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
    }
}
