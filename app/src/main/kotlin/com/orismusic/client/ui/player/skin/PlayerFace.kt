package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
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
    // The artist the song is credited to, and the way to their page. Absent on the chooser's
    // previews, where there is nobody to open; present in the player so the name is not a dead tap.
    val artistId: String? = null,
    val onOpenArtist: (String, String) -> Unit = { _, _ -> },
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
    // How visible the page's own cover is while the sheet opens and closes. The flying cover is
    // the one in the air, so the face steps its copy aside for the length of the flight and takes
    // it back on the frame the flight lands: two copies of the same art a few pixels apart is the
    // tell that the cover is not one object.
    val artworkAlpha: () -> Float = { 1f },
    // The song's own video loop, drawn by the face inside its own cover box, so the picture moves
    // where the picture already is instead of the player painting over the controls. Null when the
    // setting is off or the song has no video that resolves.
    val coverVideo: (@Composable (Modifier) -> Unit)? = null,
)

/**
 * The face's own page pull: down closes the player, up opens the words. Label and Poster carry
 * their own copy of this because their pull moves their artwork; a face that draws no pull of its
 * own was left with a page where the one gesture every player has did nothing, so the face takes
 * this one. It claims a drag only once it is clearly vertical, so the seek bar, the volume grip
 * and the cover keep their own gestures, and a tap never reaches it.
 */
fun Modifier.facePull(state: PlayerFaceState): Modifier = this.pointerInput(Unit) {
    val commitPx = 40.dp.toPx()
    val flingPx = 600.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var vertical = false
        var horizontal = false
        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ ->
            val dy = change.position.y - change.previousPosition.y
            val dx = change.position.x - change.previousPosition.x
            if (kotlin.math.abs(dy) > kotlin.math.abs(dx) * 1.4f) {
                vertical = true
                change.consume()
            } else {
                horizontal = true
            }
        }
        if (slop == null || !vertical || horizontal) return@awaitEachGesture
        var pulled = 0f
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(slop)
        drag(slop.id) { change ->
            change.consume()
            tracker.addPointerInputChange(change)
            pulled += change.position.y - change.previousPosition.y
        }
        val velocity = tracker.calculateVelocity().y
        val quick = kotlin.math.abs(velocity) > flingPx && kotlin.math.abs(pulled) > 8.dp.toPx() && (pulled > 0f) == (velocity > 0f)
        if (pulled > commitPx || (pulled > 0f && quick)) state.onCollapse()
        else if (pulled < -commitPx || (pulled < 0f && quick)) state.onOpenLyrics()
    }
}

/**
 * The artist line on a face is a way into the artist, not a label: a tap opens the artist's page
 * when the song names one. A song without an artist id keeps plain text, so nothing looks tappable
 * and then does nothing.
 */
fun Modifier.artistTap(state: PlayerFaceState): Modifier {
    val id = state.artistId ?: return this
    return clickable { state.onOpenArtist(id, state.artist) }
}

/** The face a skin draws, or null while a skin is still being built (it falls back to Oris). */
fun faceOrNull(skin: PlayerSkin): (@Composable (PlayerFaceState, Modifier) -> Unit)? =
    when (skin) {
        PlayerSkin.Sleeve -> { s, m -> SleeveFace(s, m) }
        PlayerSkin.Oris -> { s, m -> OrisFace(s, m) }
        PlayerSkin.Label -> { s, m -> LabelFace(s, m) }
        PlayerSkin.Poster -> { s, m -> BookFace(s, m) }
        PlayerSkin.Type -> { s, m -> TypeFace(s, m) }
        PlayerSkin.Wash -> { s, m -> WashFace(s, m) }
        PlayerSkin.Metrolist -> { s, m -> TapeFace(s, m) }
        PlayerSkin.LastWave -> { s, m -> LastWaveFace(s, m) }
        PlayerSkin.Tiles -> { s, m -> TilesFace(s, m) }
    }

/** Whether a face has options of its own, so the chooser never offers an Edit that opens nothing. */
fun faceHasOptions(skin: PlayerSkin): Boolean = when (skin) {
    PlayerSkin.Sleeve -> false
    PlayerSkin.Oris, PlayerSkin.Label -> true
    PlayerSkin.Poster, PlayerSkin.Type -> false
    PlayerSkin.Wash -> true
    PlayerSkin.Metrolist -> false
    PlayerSkin.LastWave -> true
    PlayerSkin.Tiles -> false
}

/** A short line about the look, shown under its name in the chooser. */
fun skinTagline(skin: PlayerSkin): String = when (skin) {
    PlayerSkin.Sleeve -> "The cover's own light, with the controls on it"
    PlayerSkin.Oris -> "The Oris face you know"
    PlayerSkin.Label -> "The whole face is the record label"
    PlayerSkin.Poster -> "The song as a page in a book"
    PlayerSkin.Type -> "The words are the face"
    PlayerSkin.Wash -> "The cover's colours wash the page"
    PlayerSkin.Metrolist -> "The song as a cassette, reels and keys"
    PlayerSkin.LastWave -> "The cover fills the top and fades into the page"
    PlayerSkin.Tiles -> "Three pills, one split capsule"
}
