package com.orismusic.client.ui.player.skin

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import com.orismusic.client.settings.PlayerSkin

/**
 * Everything a player face needs, nothing it shouldn't touch. A face is the whole look of the
 * open player: artwork, words, seek, transport. Pages (lyrics, queue) and the tray sit above it
 * and stay shared, so a face never rebuilds them.
 */
@Stable
class PlayerFaceState(
    val title: String,
    val artist: String,
    val artUrl: String?,
    val duration: Long,
    val playing: Boolean,
    val liked: Boolean,
    val nextTitle: String?,
    val nextArtUrl: String?,
    // Read in draw or animation loops; keeps a moving seek bar off the recompose path.
    val position: () -> Long,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onToggleLike: () -> Unit,
    val onCollapse: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenTray: () -> Unit,
    val onOpenChooser: () -> Unit,
    // The live player and its transport facts, so skins can show the same transport as the
    // default player. Absent in the chooser's previews, which draw no transport.
    val player: androidx.media3.common.Player? = null,
    val canPrevious: Boolean = true,
    val canNext: Boolean = true,
    val repeatMode: Int = androidx.media3.common.Player.REPEAT_MODE_OFF,
    val onRepeat: () -> Unit = {},
    val queueOpen: Boolean = false,
    val ended: Boolean = false,
    // Only the chooser's previews set these: generated covers so previews need no network.
    val previewArt: ImageBitmap? = null,
    val previewArtNext: ImageBitmap? = null,
)

/** The face a skin draws, or null while a skin is still being built (it falls back to Oris). */
fun faceOrNull(skin: PlayerSkin): (@Composable (PlayerFaceState, Modifier) -> Unit)? =
    when (skin) {
        PlayerSkin.Oris -> null
        PlayerSkin.Meridian -> { s, m -> MeridianFace(s, m) }
        PlayerSkin.Ledger -> { s, m -> LedgerFace(s, m) }
        PlayerSkin.Stage -> { s, m -> StageFace(s, m) }
        PlayerSkin.Cd -> { s, m -> CdFace(s, m) }
        PlayerSkin.Tide -> { s, m -> TideFace(s, m) }
        PlayerSkin.Label -> { s, m -> LabelFace(s, m) }
        PlayerSkin.Verse -> { s, m -> VerseFace(s, m) }
        PlayerSkin.Sleeve -> { s, m -> SleeveFace(s, m) }
    }

/** A short line about the look, shown under its name in the chooser. */
fun skinTagline(skin: PlayerSkin): String = when (skin) {
    PlayerSkin.Oris -> "The Oris face you know"
    PlayerSkin.Meridian -> "Cover in orbit, progress as a ring"
    PlayerSkin.Ledger -> "Set in type, no artwork"
    PlayerSkin.Stage -> "The cover performs on black"
    PlayerSkin.Cd -> "A deck with its tray open"
    PlayerSkin.Tide -> "Made for landscape"
    PlayerSkin.Label -> "The whole face is the record label"
    PlayerSkin.Verse -> "The words are the player"
    PlayerSkin.Sleeve -> "The cover is the record sleeve"
}
