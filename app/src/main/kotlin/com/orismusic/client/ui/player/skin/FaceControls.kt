package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.orismusic.client.ui.theme.OrisIcons

/**
 * The one control grammar every face uses.
 *
 * It lives here rather than on a face because two faces that draw the same three keys two ways
 * look like two apps. A glyph with a 48dp target and no box around it, and one key that is
 * obviously the main one: the play key is the only solid object on the page, and it morphs its
 * own corner on the press, which is the shape-morph behaviour the expressive samples give a
 * button group, spent here on the one control that matters most.
 */

/** A 48dp target around a glyph, with the press spring the rest of the player uses. */
@Composable
internal fun Press(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (down) PlayerMotion.PressScale else 1f,
        PlayerMotion.Press,
        label = "press",
    )
    Box(
        Modifier.size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else PlayerMotion.DisabledAlpha }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        down = true
                        tryAwaitRelease()
                        down = false
                    },
                ) { onClick() }
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}

/**
 * Previous, play, next: two quiet glyphs either side of one solid key. `page` is the colour the
 * key's glyph is cut out of, so the play mark reads as a hole in the key rather than a shape
 * drawn on it.
 */
@Composable
internal fun FaceTransport(state: PlayerFaceState, ink: Color, page: Color) {
    var pressed by remember { mutableStateOf(false) }
    val squash by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        PlayerMotion.Press,
        label = "play squash",
    )
    val corner by animateFloatAsState(
        if (pressed) 34f else 50f,
        PlayerMotion.Press,
        label = "play corner",
    )
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Press(state.onPrevious, enabled = state.canPrevious) {
            Icon(OrisIcons.SkipPrevious, contentDescription = "Previous", tint = ink, modifier = Modifier.size(38.dp))
        }
        Box(
            Modifier.size(78.dp)
                .graphicsLayer { scaleX = squash; scaleY = squash }
                .clip(RoundedCornerShape(percent = corner.toInt()))
                .background(ink)
                .pointerInput(state.playing) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                    ) { state.onPlayPause() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (state.playing) OrisIcons.Pause else OrisIcons.PlayArrow,
                contentDescription = if (state.playing) "Pause" else "Play",
                tint = page,
                modifier = Modifier.size(34.dp),
            )
        }
        Press(state.onNext, enabled = state.canNext) {
            Icon(OrisIcons.SkipNext, contentDescription = "Next", tint = ink, modifier = Modifier.size(38.dp))
        }
    }
}

/** Like, words, up next, more: four quiet marks, evenly spaced, no boxes. */
@Composable
internal fun FaceFoot(state: PlayerFaceState, ink: Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Press(state.onToggleLike) {
            Icon(
                if (state.liked) OrisIcons.Favorite else OrisIcons.FavoriteBorder,
                contentDescription = if (state.liked) "Liked" else "Like",
                tint = ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Press(state.onOpenLyrics) {
            Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(24.dp))
        }
        Press(state.onOpenQueue) {
            Icon(OrisIcons.QueueMusic, contentDescription = "Up next", tint = ink, modifier = Modifier.size(24.dp))
        }
        Press(state.onOpenTray) {
            Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(24.dp))
        }
    }
}
