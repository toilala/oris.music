package com.orismusic.client.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.PlayerSkin
import com.orismusic.client.settings.SeekThumb
import com.orismusic.client.settings.SeekWeight
import androidx.compose.ui.graphics.asImageBitmap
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
                // OrisTheme reads the saved settings when it composes, so the extras go on after it
                // has, never before: set in onCreate they were read back to their saved values.
                LaunchedEffect(Unit) { applySeek(intent) }
                // --ei art 3 shoots the sleeve that has type at its top edge, so a crop shows.
                val covers = remember { PreviewCovers.all() }
                val artIndex = intent.getIntExtra("art", 0).coerceIn(0, covers.lastIndex)
                // --es cover <path> shoots the face on a real cover pushed to the device, so a
                // frame can prove what a cover of the wrong shape does rather than a drawn one.
                val pushedCover = remember {
                    intent.getStringExtra("cover")?.let { path ->
                        runCatching {
                            android.graphics.BitmapFactory.decodeFile(path)?.let { bmp ->
                                bmp.asImageBitmap()
                            }
                        }.getOrNull()
                    }
                }
                val faceState = remember {
                    PlayerFaceState(
                        // A debug surface, not a song: the frame has to show a face with words in
                        // its slots, and a made-up title would be copy the app never ships.
                        title = "Preview",
                        artist = "",
                        artUrl = null,
                        duration = 214_000L,
                        playing = true,
                        liked = true,
                        nextTitle = null,
                        nextArtUrl = null,
                        position = { 68_000L },
                        onPlayPause = {}, onNext = {}, onPrevious = {}, onSeekTo = {},
                        onToggleLike = {}, onCollapse = {}, onOpenQueue = {}, onOpenLyrics = {},
                        onOpenTray = {}, onOpenChooser = {},
                        previewArt = pushedCover ?: covers[artIndex],
                        previewArtNext = covers[(artIndex + 1) % covers.size],
                        lyricLines = listOf(
                            // The label, not a lyric: this surface exists to show where the line
                            // sits, and it must not invent words to do it.
                            com.orismusic.client.lyrics.LyricLine(58_000L, "Lyric line long enough to need a second line on a narrow page"),
                        ),
                    )
                }
                faceOrNull(skin)?.invoke(faceState, Modifier.fillMaxSize())
            }
        }
    }
}

/** The seek's own two settings, so a frame can show each state without a finger on the glass. */
private fun applySeek(intent: android.content.Intent) {
    intent.getStringExtra("seekWeight")?.let { name ->
        SeekWeight.entries.firstOrNull { it.name.equals(name, true) }?.let { PlayerSettings.seekWeight = it }
    }
    intent.getStringExtra("seekThumb")?.let { name ->
        SeekThumb.entries.firstOrNull { it.name.equals(name, true) }?.let { PlayerSettings.seekThumb = it }
    }
}
