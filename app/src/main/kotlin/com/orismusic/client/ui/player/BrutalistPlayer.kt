package com.orismusic.client.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.utils.formatTime

private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFC6321B)

/**
 * The player in the brutalist language.
 *
 * No artwork, no wash, no glass. The song is set as a page: its title at the largest size the
 * app has, the artist under it in small caps, the position and the length as big monospaced
 * numerals either side of a seek you can drag, and the transport as words rather than glyphs.
 *
 * The page is not a poster. The title comes up on the page when the song changes, the red
 * progress fills rather than jumping, the words press under the finger, and the red rule under
 * the header carries the song's progress while it plays. Everything here can be used by someone
 * who has never seen the language: the seek drags, the transport words are words, and the four
 * things a player is for (the words, what is next, a like, the rest of the menu) are named along
 * the bottom instead of hidden behind a gesture.
 */
@Composable
fun BrutalistPlayer(
    title: String,
    artist: String,
    // The song's picture, carried as a plate on the page. Type alone asked a person to read the
    // name to know what was playing.
    art: String? = null,
    position: Long,
    duration: Long,
    playing: Boolean,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    liked: Boolean = false,
    onToggleLike: () -> Unit = {},
    onOpenLyrics: () -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onOpenMenu: () -> Unit = {},
) {
    val span = duration.coerceAtLeast(1L)
    val live = (position.toFloat() / span).coerceIn(0f, 1f)
    // The finger's own fraction while it is down, the song's own while it is not. A drag never
    // fights the playhead, and the playhead glides instead of stepping on every position tick.
    var dragFraction by remember { mutableStateOf<Float?>(null) }
    val played by animateFloatAsState(
        if (dragFraction != null) dragFraction!! else live,
        if (dragFraction != null) androidx.compose.animation.core.snap() else OrisMotion.quick(),
        label = "brutalist seek",
    )
    Column(modifier.fillMaxSize().navigationBarsPadding().background(PAPER)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "NOW PLAYING", color = INK, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, letterSpacing = 3.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "CLOSE", color = INK, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                letterSpacing = 2.sp, modifier = Modifier.pressClickable({ onCollapse() }, 0.94f),
            )
        }
        // The header rule doubles as the song's progress: a red line that fills across the page,
        // so the page is never still while music is playing.
        Box(Modifier.fillMaxWidth().height(1.dp).background(INK)) {
            Box(Modifier.fillMaxWidth(played).height(1.dp).background(LOUD))
        }
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
            // The page carries the song's picture as a plate, the way a printed page carries an
            // illustration: framed, with the type under it. Type alone asks a person to read the
            // song's name to know what is playing; a plate lets them see it.
            if (!art.isNullOrBlank()) {
                com.orismusic.client.ui.components.Artwork(
                    art, Modifier.size(84.dp).border(1.dp, INK), RectangleShape, title, px = 320,
                )
                Spacer(Modifier.height(16.dp))
            }
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (slideInVertically(OrisMotion.quick()) { h -> h / 3 } + fadeIn(OrisMotion.quick()))
                        .togetherWith(slideOutVertically(OrisMotion.micro()) { h -> -h / 3 } + fadeOut(OrisMotion.micro()))
                },
                label = "brutalist title",
            ) { t ->
                Text(
                    t, color = INK, fontWeight = FontWeight.Black, fontSize = 44.sp,
                    lineHeight = 48.sp,
                    letterSpacing = (-1.5).sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                artist.uppercase(), color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, letterSpacing = 2.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        // The seek is a hairline with the numbers at each end, and the numbers are the biggest
        // thing on the row because in this language the numbers do the work. It drags and it
        // takes a tap, because a seek that only shows where you are is not a seek.
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Box(
                Modifier.fillMaxWidth().height(34.dp)
                    .pointerInput(span) {
                        detectTapGestures { offset ->
                            val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            onSeekTo((f * span).toLong())
                        }
                    }
                    .pointerInput(span) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            },
                            onDragEnd = {
                                dragFraction?.let { f -> onSeekTo((f * span).toLong()) }
                                dragFraction = null
                            },
                            onDragCancel = { dragFraction = null },
                            onHorizontalDrag = { change, delta ->
                                change.consume()
                                val w = size.width.toFloat().coerceAtLeast(1f)
                                dragFraction = ((dragFraction ?: 0f) + delta / w).coerceIn(0f, 1f)
                            },
                        )
                    },
            ) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.dp).background(INK))
                // The played part, with the grip at its head: a red square where the song is, so
                // the line reads as something you can take hold of rather than a divider.
                Box(
                    Modifier.align(Alignment.CenterStart)
                        .fillMaxWidth(played)
                        .height(3.dp).background(LOUD),
                ) {
                    Box(Modifier.align(Alignment.CenterEnd).size(10.dp).background(LOUD))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatTime(position), color = INK, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold, fontSize = 20.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatTime(duration), color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 20.sp,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Control("PREV", INK) { onPrevious() }
            Control(if (playing) "PAUSE" else "PLAY", LOUD, size = 18) { onPlayPause() }
            Control("NEXT", INK) { onNext() }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(1.dp).background(INK.copy(alpha = 0.35f)))
        // The four things a player is for, named. Not glyphs, not gestures: words along the foot
        // of the page, where a hand already is.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 6.dp, bottom = 30.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Foot("LYRICS", false) { onOpenLyrics() }
            Foot("QUEUE", false) { onOpenQueue() }
            Foot(if (liked) "LIKED" else "LIKE", liked) { onToggleLike() }
            Foot("MORE", false) { onOpenMenu() }
        }
    }
}

@Composable
private fun Control(label: String, colour: Color, size: Int = 16, onClick: () -> Unit) {
    Box(Modifier.pressClickable(onClick, 0.92f).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(
            label, color = colour, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = size.sp, letterSpacing = 2.sp,
        )
    }
}

@Composable
private fun Foot(label: String, active: Boolean, onClick: () -> Unit) {
    Box(Modifier.pressClickable(onClick, 0.92f).padding(horizontal = 4.dp, vertical = 12.dp)) {
        Text(
            label, color = if (active) LOUD else INK, fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            fontSize = 12.sp, letterSpacing = 2.sp,
        )
    }
}
