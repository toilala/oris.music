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
    // The album, drawn as the caption line under the cover on faces that carry one.
    val album: String? = null,
    val artUrl: String?,
    val duration: Long,
    val playing: Boolean,
    val liked: Boolean,
    val nextTitle: String?,
    val nextArtUrl: String?,
    // Codec and rate as the player reports them, drawn as the face's format badge.
    val badgeText: String? = null,
    // Read in draw or animation loops; keeps a moving seek bar off the recompose path.
    val position: () -> Long,
    val onPlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onToggleLike: () -> Unit,
    // Marks the face's like button as the heart's home; the default player owns the overlay.
    val likeTargetModifier: Modifier = Modifier,
    val onCollapse: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenTray: () -> Unit,
    val onOpenChooser: () -> Unit,
    // Starts a radio from the song playing, so a face can offer radio without the tray.
    val onStartRadio: () -> Unit = {},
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
    // The song's synced lines and the user's timing offset, for faces that show them in place.
    val lyricLines: List<com.orismusic.client.lyrics.LyricLine> = emptyList(),
    val lyricOffsetMs: Long = 0L,
)

/** The face a skin draws, or null while a skin is still being built (it falls back to Oris). */
fun faceOrNull(skin: PlayerSkin): (@Composable (PlayerFaceState, Modifier) -> Unit)? =
    when (skin) {
        PlayerSkin.Oris -> null
        PlayerSkin.Label -> { s, m -> LabelFace(s, m) }
        PlayerSkin.Poster -> { s, m -> PosterFace(s, m) }
        PlayerSkin.Type -> { s, m -> TypeFace(s, m) }
        PlayerSkin.Wash -> { s, m -> WashFace(s, m) }
    }

/** Whether a face has options of its own, so the chooser never offers an Edit that opens nothing. */
fun faceHasOptions(skin: PlayerSkin): Boolean = when (skin) {
    PlayerSkin.Oris, PlayerSkin.Label -> true
    PlayerSkin.Poster, PlayerSkin.Type -> false
    PlayerSkin.Wash -> true
}

/** A short line about the look, shown under its name in the chooser. */
fun skinTagline(skin: PlayerSkin): String = when (skin) {
    PlayerSkin.Oris -> "The Oris face you know"
    PlayerSkin.Label -> "The whole face is the record label"
    PlayerSkin.Poster -> "Big words over the artwork"
    PlayerSkin.Type -> "The words are the face"
    PlayerSkin.Wash -> "The cover's colours wash the page"
}
