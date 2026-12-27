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
import androidx.compose.foundation.layout.aspectRatio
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
import com.orismusic.client.ui.player.skin.drawFaceBars
import com.orismusic.client.ui.player.skin.drawFaceBlock
import com.orismusic.client.ui.player.skin.drawFaceCapsule
import com.orismusic.client.ui.player.skin.drawFaceLens
import com.orismusic.client.ui.player.skin.drawFaceLine
import com.orismusic.client.ui.player.skin.drawFaceSettle
import com.orismusic.client.ui.player.skin.drawFaceSquiggle
import com.orismusic.client.ui.player.skin.drawFaceStretch
import com.orismusic.client.ui.player.skin.drawFaceThicken
import com.orismusic.client.ui.player.skin.drawFaceWave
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
        // The plate: the cover whole, at the width of the page, printed edge to edge and closed
        // with a rule. This is the same answer the other two faces got, said in this language: the
        // artwork owns the top of the page instead of sitting on it as a thumbnail, and the page
        // below it stays paper so the rules and the type still read.
        if (!art.isNullOrBlank()) {
            com.orismusic.client.ui.components.Artwork(
                art, Modifier.fillMaxWidth().aspectRatio(1f), RectangleShape, title, px = 1200,
            )
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(INK))
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 16.dp)) {
            AnimatedContent(
                targetState = title,
                transitionSpec = {
                    (slideInVertically(OrisMotion.quick()) { h -> h / 3 } + fadeIn(OrisMotion.quick()))
                        .togetherWith(slideOutVertically(OrisMotion.micro()) { h -> -h / 3 } + fadeOut(OrisMotion.micro()))
                },
                label = "brutalist title",
            ) { t ->
                Text(
                    t, color = INK, fontWeight = FontWeight.Black, fontSize = 40.sp,
                    lineHeight = 44.sp,
                    letterSpacing = (-1.4).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                artist.uppercase(), color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        // The air that holds the page together: the plate and the type at the top, the working
        // parts at the foot, and nothing competing with the cover in between.
        Spacer(Modifier.weight(1f))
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
                // The same seek every face draws, in this page's ink and red, so the weight, the
                // thumb and the design he chose apply here as well instead of being ignored.
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    val f = played.coerceIn(0f, 1f)
                    when (com.orismusic.client.settings.PlayerSettings.faceSeekDesign) {
                        com.orismusic.client.settings.FaceSeekDesign.Line -> drawFaceLine(f, INK, LOUD, 0f)
                        com.orismusic.client.settings.FaceSeekDesign.Capsule -> drawFaceCapsule(f, INK, LOUD)
                        com.orismusic.client.settings.FaceSeekDesign.Wave -> drawFaceWave(f, INK, LOUD)
                        com.orismusic.client.settings.FaceSeekDesign.Stretch -> drawFaceStretch(f, INK, LOUD, dragFraction != null)
                        com.orismusic.client.settings.FaceSeekDesign.Thicken -> drawFaceThicken(f, INK, LOUD, dragFraction != null, 0f)
                        com.orismusic.client.settings.FaceSeekDesign.Bars -> drawFaceBars(f, INK, LOUD)
                        com.orismusic.client.settings.FaceSeekDesign.Squiggle -> drawFaceSquiggle(f, INK, LOUD, dragFraction != null)
                        com.orismusic.client.settings.FaceSeekDesign.Lens -> drawFaceLens(f, INK, LOUD)
                        com.orismusic.client.settings.FaceSeekDesign.Settle -> drawFaceSettle(f, INK, LOUD, dragFraction != null)
                        com.orismusic.client.settings.FaceSeekDesign.Block -> drawFaceBlock(f, INK, LOUD)
                    }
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
        // The one object on the page. In this language everything else is type and rules, so the
        // action is the single solid square: black while the music plays, the red when it is
        // stopped, with the mark cut out of it in paper. The eye lands on it before anything else.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 14.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Control("PREV", INK) { onPrevious() }
            PlayKey(playing) { onPlayPause() }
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

/** The page's only solid object: the play key, with its mark cut out of the paper. */
@Composable
private fun PlayKey(playing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(78.dp)
            .background(if (playing) INK else LOUD)
            .pressClickable(onClick, 0.94f),
        contentAlignment = Alignment.Center,
    ) {
        androidx.compose.foundation.Canvas(Modifier.size(30.dp)) {
            if (playing) {
                val bar = size.width * 0.26f
                drawRect(PAPER, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.18f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
                drawRect(PAPER, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.56f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
            } else {
                val mark = androidx.compose.ui.graphics.Path().apply {
                    moveTo(size.width * 0.24f, 0f)
                    lineTo(size.width, size.height * 0.5f)
                    lineTo(size.width * 0.24f, size.height)
                    close()
                }
                drawPath(mark, PAPER)
            }
        }
    }
}
