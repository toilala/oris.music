package com.orismusic.client.debug

import android.content.*
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import com.orismusic.client.di.MusicDatabase
import com.orismusic.client.playback.OrisMediaService
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.ui.player.LyricsPane
import com.orismusic.client.ui.theme.OrisTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/** The player's own embedded lyrics pane: metadata only, same real providers.
 * This is the exact composable the player screen renders, edge-fade layer included.
 * The backdrop follows the active theme so light and dark captures judge real contrast. */
@AndroidEntryPoint
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class EmbeddedLyricsCheckActivity : ComponentActivity() {
    @Inject lateinit var database: MusicDatabase
    private var playerConnection: PlayerConnection? = null
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val local = binder as OrisMediaService.MusicBinder
            // The lights-out check captures the tint background by relaunching with an extra;
            // the probe cover gives the backdrop a real colour to pick up.
            val tintProbe = intent?.getStringExtra("blackout_background") == "CoverTint"
            if (tintProbe) {
                // OrisTheme lazily runs PlayerSettings.init on first composition, which reloads
                // the stored choice; init first so this probe assignment is the one that sticks.
                com.orismusic.client.settings.PlayerSettings.init(this@EmbeddedLyricsCheckActivity)
                com.orismusic.client.settings.PlayerSettings.blackoutBackground =
                    com.orismusic.client.settings.BlackoutBackground.CoverTint
            }
            val songMeta = MediaMetadata.Builder().setTitle("Yesterday").setArtist("The Beatles").setAlbumTitle("Help!")
            if (tintProbe) songMeta.setArtworkUri(android.net.Uri.parse("android.resource://" + packageName + "/" + com.orismusic.client.R.drawable.tint_probe_cover))
            local.service.player.setMediaItem(MediaItem.Builder().setUri("file:///metadata-only-not-prepared.wav").setMediaId("wXTJBr9tt8Q")
                .setMediaMetadata(songMeta.build()).build())
            val connection = PlayerConnection(this@EmbeddedLyricsCheckActivity, local, database, lifecycleScope)
            playerConnection = connection
            setContent {
                OrisTheme {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        val fakeMs = intent?.getLongExtra("fake_position_ms", -1L)?.takeIf { it >= 0 }
                        LyricsPane(connection, onClose = { finishAndRemoveTask() }, embedded = true, debugPositionMs = fakeMs,
                            startBlackout = intent?.getBooleanExtra("start_blackout", false) == true)
                    }
                }
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {}
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        startService(Intent(this, OrisMediaService::class.java))
        bound = bindService(Intent(this, OrisMediaService::class.java), connection, Context.BIND_AUTO_CREATE)
    }
    override fun onDestroy() {
        playerConnection?.dispose()
        if (bound) unbindService(connection)
        super.onDestroy()
    }
}
