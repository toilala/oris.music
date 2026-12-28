package com.orismusic.client.playback

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

/**
 * Brings the media session back after the phone restarts.
 *
 * The queue and its position were already being saved and restored by the service; what was
 * missing was anything to start the service again, so the notification and the media card only
 * came back once the app had been opened by hand. This starts the service at boot when the queue
 * is set to persist, and the service's own restore puts the same song at the same place, paused.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!com.orismusic.client.settings.PlaybackPreferences(context).persistentQueue) return
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, OrisMediaService::class.java),
            )
        }
    }
}
