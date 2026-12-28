package com.orismusic.client.playback

import android.content.ComponentName
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken

/**
 * Play or pause from the quick settings shade.
 *
 * The tile talks to the same media session the notification does, so a tap in the shade is the
 * same action as the notification's play key: no second player, no second state to drift. It reads
 * the session when the shade opens so the label and the icon are never a guess, and it shows the
 * app's own play mark rather than a stock glyph.
 */
class PlaybackTileService : TileService() {
    private var controller: MediaController? = null

    override fun onStartListening() {
        super.onStartListening()
        val token = SessionToken(this, ComponentName(this, OrisMediaService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        future.addListener(
            {
                controller = runCatching { future.get() }.getOrNull()
                controller?.addListener(object : androidx.media3.common.Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) = paint()
                    override fun onPlaybackStateChanged(playbackState: Int) = paint()
                })
                paint()
            },
            ContextCompat.getMainExecutor(this),
        )
    }

    override fun onStopListening() {
        controller?.release()
        controller = null
        super.onStopListening()
    }

    override fun onClick() {
        super.onClick()
        val player = controller
        if (player == null) {
            // No session yet: the honest answer is to open the app rather than fake a press.
            openApp()
            return
        }
        if (player.isPlaying) player.pause() else player.play()
        paint()
    }

    private fun paint() {
        val tile: Tile = qsTile ?: return
        val player = controller
        tile.state = when {
            player == null -> Tile.STATE_INACTIVE
            player.isPlaying -> Tile.STATE_ACTIVE
            player.playbackState == androidx.media3.common.Player.STATE_BUFFERING -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = "Oris"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                player == null -> "Open Oris"
                player.isPlaying -> "Playing"
                else -> "Paused"
            }
        }
        tile.updateTile()
    }

    private fun openApp() {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return
        intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        @Suppress("DEPRECATION")
        startActivityAndCollapse(intent)
    }
}
