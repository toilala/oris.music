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
        // The settings move an install onto the build's default face whenever the stored target is
        // not that default, which on a fresh runner is every launch: the frame then shows the
        // default whatever was asked for. So the stored target is set to the default and the stored
        // face to the one this frame wants, which is the state a person would be in after picking
        // that face by hand.
        getSharedPreferences("player", android.content.Context.MODE_PRIVATE).edit()
            .putString("skin_forced_target", PlayerSkin.Sleeve.name)
            .putString("skin", skin.name)
            .apply()
        PlayerSettings.skin = skin
        setContent {
            OrisTheme {
                // OrisTheme reads the saved settings when it composes, so the extras go on after it
                // has, never before: set in onCreate they were read back to their saved values.
                LaunchedEffect(Unit) { applySeek(intent) }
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

/** The seek's own two settings, so a frame can show each state without a finger on the glass. */
private fun applySeek(intent: android.content.Intent) {
    intent.getStringExtra("seekWeight")?.let { name ->
        SeekWeight.entries.firstOrNull { it.name.equals(name, true) }?.let { PlayerSettings.seekWeight = it }
    }
    intent.getStringExtra("seekThumb")?.let { name ->
        SeekThumb.entries.firstOrNull { it.name.equals(name, true) }?.let { PlayerSettings.seekThumb = it }
    }
}
