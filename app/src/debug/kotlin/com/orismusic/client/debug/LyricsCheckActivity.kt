package com.orismusic.client.debug

import android.content.*
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

/** Metadata-only lyrics check: deliberately never prepares/resolves streamed audio. */
@AndroidEntryPoint
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class LyricsCheckActivity : ComponentActivity() {
    @Inject lateinit var database: MusicDatabase
    private var playerConnection: PlayerConnection? = null
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val local = binder as OrisMediaService.MusicBinder
            // --ez plain true serves a long untimed document from the fixture map, so the runtime
            // check can exercise plain-lyrics scrolling without waiting on a provider that
            // happens to return unsynced lyrics for one song today.
            val plain = intent.getBooleanExtra("plain", false)
            if (plain) {
                com.orismusic.client.lyrics.LyricsRepository.fixtures[PLAIN_ID] = plainFixture()
            }
            val mediaId = if (plain) PLAIN_ID else "wXTJBr9tt8Q"
            val title = if (plain) "Runtime plain lyrics" else "Yesterday"
            val artist = if (plain) "Fixture Artist" else "The Beatles"
            val album = if (plain) "Fixture" else "Help!"
            local.service.player.setMediaItem(MediaItem.Builder().setUri("file:///metadata-only-not-prepared.wav").setMediaId(mediaId)
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).setAlbumTitle(album).build()).build())
            val connection = PlayerConnection(this@LyricsCheckActivity, local, database, lifecycleScope)
            playerConnection = connection
            setContent { OrisTheme { LyricsPane(connection, onClose = { finishAndRemoveTask() }) } }
        }
        override fun onServiceDisconnected(name: ComponentName?) {}
    }
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        // Runs with Android ICU, not the desktop JVM regex engine.
        check(com.orismusic.client.lyrics.readLrc("[00:01.00]{agent:1}Hello {bg}world").single().text == "Hello world")
        android.util.Log.i("OrisLyrics", "Android LRC parser regression passed")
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

    private companion object {
        const val PLAIN_ID = "runtime-plain-lyrics"

        /** Sixty untimed lines: long enough to scroll well past one screen, and every line
         *  says which one it is so a screenshot proves which part of the list is showing. */
        fun plainFixture(): com.orismusic.client.lyrics.LyricsDocument {
            val lines = (1..60).map { n ->
                com.orismusic.client.lyrics.LyricLine(
                    null,
                    "Plain line $n of sixty, written long enough to wrap on a phone screen so the list has real height.",
                )
            }
            return com.orismusic.client.lyrics.LyricsDocument(
                "Fixture",
                lines,
                listOf(com.orismusic.client.lyrics.LyricCredit("Untimed layout fixture, not live lyrics", "")),
            )
        }
    }
}
