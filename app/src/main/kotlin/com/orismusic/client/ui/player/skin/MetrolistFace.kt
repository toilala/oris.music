/*
 * The tape face: the player as a cassette, and the cassette is the page.
 *
 * The object carries everything. The J-card in the lid holds the picture at the size a sleeve gets
 * and prints the words under it; the two reels in the window are the position, the left pack giving
 * tape to the right as the song plays and the hubs turning only while the music moves; the counter
 * beside them is the time; the three keys along the deck's bottom edge are the transport, and the
 * four things a player is for are printed on the shell beside them. Nothing sits above the object
 * with a generic bar under it.
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.utils.formatTime

// The shell, its window, the paper of the J-card, and the tape wound on the reels.
private val Shell = Color(0xFF26252C)
private val Window = Color(0xFF0B0B0E)
private val Card = Color(0xFFF3EDE2)
private val CardInk = Color(0xFF17161A)
private val Tape = Color(0xFF4A362B)
private val Hub = Color(0xFF9A958A)
private val Loud = Color(0xFFC6321B)
private val Mono = FontFamily.Monospace

/** The player as a cassette, filling the page the way a sleeve fills it on the Oris face. */
@Composable
fun TapeFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(Shell).facePull(state)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 46.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("SIDE A", color = Card.copy(alpha = 0.75f), fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 3.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "EJECT",
                color = Card.copy(alpha = 0.75f),
                fontFamily = Mono,
                fontSize = 10.sp,
                letterSpacing = 2.sp,
                modifier = Modifier.pressClickable({ state.onCollapse() }, 0.94f),
            )
        }

        // The lid: the card, with the picture at the size a sleeve gets and the words printed
        // under it on the same paper.
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Card).padding(10.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(2.dp))) {
                    if (state.previewArt != null) {
                        Image(state.previewArt, state.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    } else {
                        AsyncImage(
                            model = state.artUrl,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    state.title,
                    color = CardInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.artist,
                        color = CardInk.copy(alpha = 0.66f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false).artistTap(state),
                    )
                    Spacer(Modifier.weight(1f))
                    Text("C-60", color = CardInk.copy(alpha = 0.45f), fontFamily = Mono, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
            }
        }

        // The window: the reels are the position, the counter is the time.
        Box(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 18.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(6.dp)).background(Window)
                // The window is the seek: a finger across the reels moves the tape, which is the
                // one place a person would reach for. The counter above is the only place the time
                // is printed, so the tape states its position once.
                .pointerInput(state.duration) {
                    var fraction: Float? = null
                    detectHorizontalDragGestures(
                        onDragStart = { at -> fraction = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
                        onDragEnd = {
                            fraction?.let { f -> state.onSeekTo((f * state.duration.coerceAtLeast(1L)).toLong()) }
                            fraction = null
                        },
                        onDragCancel = { fraction = null },
                    ) { change, _ ->
                        change.consume()
                        fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(state.duration) {
                    detectTapGestures { at ->
                        val f = (at.x / size.width.toFloat()).coerceIn(0f, 1f)
                        state.onSeekTo((f * state.duration.coerceAtLeast(1L)).toLong())
                    }
                },
        ) {
            Reels(state, Modifier.fillMaxSize())
            Text(
                formatTime(state.position()) + " / " + formatTime(state.duration),
                color = Card.copy(alpha = 0.55f),
                fontFamily = Mono,
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp),
            )
        }

        // The deck's own edge: the three keys, then the four words the player is for.
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp)) {
            FaceTransport(state, Card) { m -> TapeKeys(state, m) }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 54.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                FootWord(if (state.liked) "LIKED" else "LIKE", state.likeTargetModifier, { state.onToggleLike() })
                FootWord("WORDS", Modifier, { state.onOpenLyrics() })
                FootWord("QUEUE", Modifier, { state.onOpenQueue() })
                FootWord("MORE", Modifier, { state.onOpenTray() })
            }
        }
    }
}

/** The two reels. The left pack gives tape to the right one as the song plays, and the hubs turn
 *  only while the music does, so the machine is never lying about what is happening. */
@Composable
private fun Reels(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val duration = state.duration.coerceAtLeast(1L)
        val progress = (state.position().toFloat() / duration).coerceIn(0f, 1f)
        val middleY = size.height * 0.44f
        val radius = kotlin.math.min(size.height * 0.46f, size.width * 0.30f)
        val leftX = size.width * 0.28f
        val rightX = size.width * 0.72f
        val full = radius * 0.92f
        val empty = radius * 0.44f
        val leftPack = full + (empty - full) * progress
        val rightPack = empty + (full - empty) * progress
        // The tape runs from the rim of one pack to the rim of the other, so it starts and ends
        // exactly where the tape would touch each roll.
        val tapeY = middleY - kotlin.math.min(leftPack, rightPack) * 0.42f
        val dy = tapeY - middleY
        val leftEdge = leftX + kotlin.math.sqrt((leftPack * leftPack - dy * dy).coerceAtLeast(0f))
        val rightEdge = rightX - kotlin.math.sqrt((rightPack * rightPack - dy * dy).coerceAtLeast(0f))
        drawLine(Tape, Offset(leftEdge, tapeY), Offset(rightEdge, tapeY), strokeWidth = 4.dp.toPx())
        listOf(leftX to leftPack, rightX to rightPack).forEachIndexed { index, pack ->
            val (cx, packRadius) = pack
            val centre = Offset(cx, middleY)
            drawCircle(Tape, packRadius, centre)
            // A lit edge on the top of each roll, so a dark pack still reads as wound tape.
            drawCircle(Color.White.copy(alpha = 0.10f), packRadius, centre, style = Stroke(1.5.dp.toPx()))
            // The hub turns with the tape: three turns over the song, the two hubs opposite ways.
            val turn = progress * 360f * 3f * (if (index == 0) 1f else -1f)
            rotate(turn, centre) {
                drawCircle(Window, radius * 0.26f, centre)
                drawCircle(Hub, radius * 0.26f, centre, style = Stroke(2.dp.toPx()))
                repeat(6) { tooth ->
                    rotate(tooth * 60f, centre) {
                        drawRoundRect(
                            Hub,
                            topLeft = Offset(centre.x - radius * 0.04f, centre.y - radius * 0.26f),
                            size = Size(radius * 0.08f, radius * 0.09f),
                            cornerRadius = CornerRadius(1.5.dp.toPx()),
                        )
                    }
                }
                drawCircle(Hub.copy(alpha = 0.65f), radius * 0.06f, centre)
            }
        }
    }
}

/** The three keys along the cassette's edge: rewind, play, fast forward. */
@Composable
private fun TapeKeys(state: PlayerFaceState, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        TapeKey(Card.copy(alpha = 0.16f), { state.onPrevious() }) {
            Text("\u25C0\u25C0", color = Card, fontSize = 13.sp, fontFamily = Mono)
        }
        TapeKey(Card, { state.onPlayPause() }) {
            Text(
                if (state.playing) "PAUSE" else "PLAY",
                color = CardInk, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp,
            )
        }
        TapeKey(Card.copy(alpha = 0.16f), { state.onNext() }) {
            Text("\u25B6\u25B6", color = Card, fontSize = 13.sp, fontFamily = Mono)
        }
    }
}

@Composable
private fun RowScope.TapeKey(fill: Color, onPress: () -> Unit, glyph: @Composable () -> Unit) {
    Box(
        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(6.dp)).background(fill).pressClickable(onPress, 0.94f),
        contentAlignment = Alignment.Center,
    ) { glyph() }
}

@Composable
private fun FootWord(label: String, extra: Modifier, onPress: () -> Unit) {
    Text(
        label,
        color = Card.copy(alpha = 0.6f),
        fontFamily = Mono,
        fontSize = 10.sp,
        letterSpacing = 1.5.sp,
        modifier = extra.pressClickable(onPress, 0.94f),
    )
}
