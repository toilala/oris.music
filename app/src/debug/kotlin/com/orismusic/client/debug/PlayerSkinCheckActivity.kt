package com.orismusic.client.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.orismusic.client.settings.PlayerSkin
import com.orismusic.client.ui.player.skin.PreviewCovers
import com.orismusic.client.ui.player.skin.PlayerFaceState
import com.orismusic.client.ui.player.skin.faceOrNull
import com.orismusic.client.ui.theme.OrisTheme

/** One player face full-screen from a fixed fake state, picked by --es skin <name>. */
class PlayerSkinCheckActivity : ComponentActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val skinName = intent.getStringExtra("skin") ?: "meridian"
        val skin = PlayerSkin.entries.firstOrNull { it.name.lowercase() == skinName } ?: PlayerSkin.Label
        setContent {
            OrisTheme {
                val covers = remember { PreviewCovers.all() }
                val faceState = remember {
                    PlayerFaceState(
                        title = "Slow Orbit",
                        artist = "Fields of June",
                        artUrl = null,
                        duration = 214_000L,
                        playing = true,
                        liked = true,
                        nextTitle = "Window Seat",
                        nextArtUrl = null,
                        position = { 68_000L },
                        onPlayPause = {}, onNext = {}, onPrevious = {}, onSeekTo = {},
                        onToggleLike = {}, onCollapse = {}, onOpenQueue = {}, onOpenLyrics = {},
                        onOpenTray = {}, onOpenChooser = {},
                        previewArt = covers[0],
                        previewArtNext = covers[1],
                        lyricLines = listOf(
                            com.orismusic.client.lyrics.LyricLine(58_000L, "Slow orbit, carry it along"),
                            com.orismusic.client.lyrics.LyricLine(66_000L, "round the corners of the sun"),
                            com.orismusic.client.lyrics.LyricLine(78_000L, "and the windows all stay dark"),
                        ),
                    )
                }
                faceOrNull(skin)?.invoke(faceState, Modifier.fillMaxSize())
            }
        }
    }
}
