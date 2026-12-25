/*
 * The tape face: the player as a cassette.
 *
 * The idea is the tape itself, not a cover with the furniture moved. The song is a cassette in the
 * deck: the J-card carries the picture and the words, the two reels carry the position, and the
 * keys along the bottom carry the transport. The reels are the point: the left pack gives tape to
 * the right one as the song plays, the hubs turn only while the music moves, and a drag on the
 * tape line seeks. Nothing on this page is a decoration of a cover; the object is the machine.
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.ui.components.pressClickable

// The deck's page, the cassette shell, and the paper of its J-card.
private val Deck = Color(0xFF121116)
private val Shell = Color(0xFF26252C)
private val ShellEdge = Color(0xFF3B3944)
private val Window = Color(0xFF0C0C10)
private val Card = Color(0xFFF3EDE2)
private val CardInk = Color(0xFF17161A)
private val Tape = Color(0xFF3B2B22)
private val Hub = Color(0xFF8E8A80)
private val Mono = FontFamily.Monospace

/** The player as a cassette: J-card, two reels, and the keys. */
@Composable
fun TapeFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Deck).facePull(state)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(top = 46.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "SIDE A",
                    color = Card.copy(alpha = 0.8f),
                    fontFamily = Mono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 3.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "EJECT",
                    color = Card.copy(alpha = 0.8f),
                    fontFamily = Mono,
                    fontSize = 10.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.pressClickable({ state.onCollapse() }, 0.94f),
                )
            }

            Cassette(state, Modifier.fillMaxWidth())

            Spacer(Modifier.height(20.dp))
            FaceSeek(state, Card, timeAlpha = 0.8f)
            Spacer(Modifier.height(8.dp))
            FaceTransport(state, Card) { m -> TapeKeys(state, m) }
            Spacer(Modifier.height(14.dp))
            TapeFoot(state)
            Spacer(Modifier.height(18.dp))
        }
    }
}

/** The cassette: the card in the lid, the two reels under it, and the tape between them. */
@Composable
private fun Cassette(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Box(
        modifier.height(300.dp).clip(RoundedCornerShape(16.dp)).background(Shell)
            .padding(12.dp),
    ) {
        Column(Modifier.fillMaxSize()) {
            // The J-card: the picture, then the words printed on the same card.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Card)
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(62.dp).clip(RoundedCornerShape(4.dp))) {
                    if (state.previewArt != null) {
                        Image(
                            state.previewArt,
                            state.title,
                            Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        AsyncImage(
                            model = state.artUrl,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.title,
                        color = CardInk,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        state.artist,
                        color = CardInk.copy(alpha = 0.68f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.artistTap(state),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            // The window: two packs of tape, the hubs, and the line the tape runs along.
            Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(8.dp)).background(Window)) {
                Reels(state, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("C-60", color = Card.copy(alpha = 0.55f), fontFamily = Mono, fontSize = 9.sp, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                Text(
                    if (state.badgeText != null) state.badgeText else "TYPE I  NORMAL",
                    color = Card.copy(alpha = 0.55f), fontFamily = Mono, fontSize = 9.sp, letterSpacing = 1.5.sp,
                )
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
        val middleY = size.height * 0.5f
        val radius = size.minDimension * 0.5f
        val leftX = size.width * 0.27f
        val rightX = size.width * 0.73f
        val full = radius * 0.86f
        val empty = radius * 0.46f
        val leftPack = full + (empty - full) * progress
        val rightPack = empty + (full - empty) * progress
        // The tape runs from one pack to the other along the bottom of the window.
        val tapeY = middleY + radius * 0.52f
        drawLine(
            Tape.copy(alpha = 0.9f),
            Offset(leftX - leftPack * 0.7f, tapeY),
            Offset(rightX + rightPack * 0.7f, tapeY),
            strokeWidth = 5.dp.toPx(),
        )
        listOf(leftX to leftPack, rightX to rightPack).forEachIndexed { index, pack ->
            val (cx, packRadius) = pack
            val centre = Offset(cx, middleY)
            drawCircle(Tape, packRadius, centre)
            drawCircle(Tape.copy(alpha = 0.55f), packRadius, centre, style = Stroke(1.5.dp.toPx()))
            // The hub turns with the tape: a quarter turn for every tenth of the song, so a slow
            // song and a fast one both read as the same machine.
            val turn = progress * 360f * (if (index == 0) 3f else -3f)
            rotate(turn, centre) {
                drawCircle(Window, radius * 0.30f, centre)
                drawCircle(Hub, radius * 0.30f, centre, style = Stroke(2.dp.toPx()))
                repeat(6) { tooth ->
                    rotate(tooth * 60f, centre) {
                        drawRoundRect(
                            Hub,
                            topLeft = Offset(centre.x - radius * 0.045f, centre.y - radius * 0.30f),
                            size = Size(radius * 0.09f, radius * 0.10f),
                            cornerRadius = CornerRadius(1.5.dp.toPx()),
                        )
                    }
                }
                drawCircle(Hub.copy(alpha = 0.7f), radius * 0.07f, centre)
            }
        }
    }
}

/** The three keys along the cassette's edge: rewind, play, fast forward. */
@Composable
private fun TapeKeys(state: PlayerFaceState, modifier: Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TapeKey(ShellEdge, Card, { state.onPrevious() }) {
            Text("\u25C0\u25C0", color = Card, fontSize = 13.sp, fontFamily = Mono)
        }
        TapeKey(Card, CardInk, { state.onPlayPause() }) {
            Text(
                if (state.playing) "PAUSE" else "PLAY",
                color = CardInk, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.5.sp,
            )
        }
        TapeKey(ShellEdge, Card, { state.onNext() }) {
            Text("\u25B6\u25B6", color = Card, fontSize = 13.sp, fontFamily = Mono)
        }
    }
}

@Composable
private fun RowScope.TapeKey(
    fill: Color,
    ink: Color,
    onPress: () -> Unit,
    glyph: @Composable () -> Unit,
) {
    Box(
        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(6.dp)).background(fill)
            .pressClickable(onPress, 0.94f),
        contentAlignment = Alignment.Center,
    ) {
        glyph()
    }
}

/** The four things the player is for, printed along the bottom of the deck. */
@Composable
private fun TapeFoot(state: PlayerFaceState) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FootWord(if (state.liked) "LIKED" else "LIKE", state.likeTargetModifier, { state.onToggleLike() })
        FootWord("WORDS", Modifier, { state.onOpenLyrics() })
        FootWord("QUEUE", Modifier, { state.onOpenQueue() })
        FootWord("MORE", Modifier, { state.onOpenTray() })
    }
}

@Composable
private fun FootWord(label: String, extra: Modifier, onPress: () -> Unit) {
    Text(
        label,
        color = Card.copy(alpha = 0.62f),
        fontFamily = Mono,
        fontSize = 10.sp,
        letterSpacing = 1.5.sp,
        modifier = extra.pressClickable(onPress, 0.94f),
    )
}
