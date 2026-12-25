/*
 * The book face: the player as a page in a book.
 *
 * Not a sleeve, not a turntable, not a tape. The song is a printed page: the picture is a plate
 * mounted on it, the title is set under the plate, the artist is the byline, and the position is
 * a bookmark ribbon hanging down the plate's edge, its tail the place in the song. The margin
 * rule under the plate is the seek and takes a drag; the times are printed beside it; the
 * transport is three printed marks at the foot of the page, beside the page number. Every control
 * lives on the page itself, which is the object here.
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.ui.components.pressClickable

private val Page = Color(0xFFF4EFE6)
private val PageInk = Color(0xFF1B1A18)
private val PageSoft = Color(0xFF5B564E)
private val Ribbon = Color(0xFFA63D2E)
private val RibbonFold = Color(0xFF7B2A20)
private val Serif = FontFamily.Serif
private val Mono = FontFamily.Monospace

/** The player as a printed page: plate, byline, ribbon, margin rule, foot. */
@Composable
fun BookFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().background(Page).facePull(state)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 48.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("PLATE I", color = PageSoft, fontFamily = Mono, fontSize = 9.sp, letterSpacing = 2.5.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "CLOSE",
                color = PageSoft,
                fontFamily = Mono,
                fontSize = 9.sp,
                letterSpacing = 2.sp,
                modifier = Modifier.pressClickable({ state.onCollapse() }, 0.94f),
            )
        }

        // The plate, with the ribbon down its edge: the tail of the ribbon is the place in the song.
        // The ribbon lives inside the plate's own box, so it is as tall as the plate and never
        // takes the height of the page, which would push everything else off it.
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().padding(end = 14.dp)) {
                Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(1.dp))) {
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
                    // The ribbon is drawn inside the plate's own bounds: matchParentSize takes no
                    // part in measuring, so a bookmark can never make the plate as tall as the page.
                    Ribbon(state, Modifier.matchParentSize())
                }
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().padding(end = 14.dp).height(1.dp).background(PageInk.copy(alpha = 0.35f)))
        }

        Spacer(Modifier.height(14.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            Text(
                state.title,
                color = PageInk,
                fontFamily = Serif,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.artist,
                    color = PageSoft,
                    fontFamily = Serif,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).artistTap(state),
                )
                Spacer(Modifier.weight(1f))
                if (!state.badgeText.isNullOrBlank()) {
                    Text(state.badgeText, color = PageSoft, fontFamily = Mono, fontSize = 9.sp, letterSpacing = 1.sp)
                }
            }
        }

        // The page's epigraph: the song's own opening line, set as a pull quote in the clear
        // between the byline and the margin rule, so the page carries the song's words and not
        // only its picture.
        val opening = state.lyricLines.firstOrNull { it.text.isNotBlank() }?.text
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (opening != null) {
                Text(
                    "\u201C" + opening + "\u201D",
                    color = PageInk.copy(alpha = 0.82f),
                    fontFamily = Serif,
                    fontSize = 17.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        // The margin rule: the seek, with its times printed beside it.
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            FaceSeek(state, PageInk, timeAlpha = 0.7f)
            Spacer(Modifier.height(6.dp))
            FaceTransport(state, PageInk) { m -> BookKeys(state, m) }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(bottom = 54.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FootWord(if (state.liked) "LIKED" else "LIKE", state.likeTargetModifier, { state.onToggleLike() })
                FootWord("WORDS", Modifier, { state.onOpenLyrics() })
                FootWord("QUEUE", Modifier, { state.onOpenQueue() })
                FootWord("MORE", Modifier, { state.onOpenTray() })
            }
        }
    }
}

/** The bookmark: it hangs from the head of the plate and its tail is how far the song has read. */
@Composable
private fun Ribbon(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val duration = state.duration.coerceAtLeast(1L)
        val progress = (state.position().toFloat() / duration).coerceIn(0f, 1f)
        val w = 7.dp.toPx()
        val x = size.width - w
        val tail = (size.height * progress).coerceIn(w * 2.4f, size.height - w * 1.6f)
        // A bookmark, not a bar: a narrow strip of cloth with a deep swallowtail, a darker fold
        // down its edge and a shadow on the page, so its shape says what it is.
        drawRect(Color.Black.copy(alpha = 0.18f), topLeft = Offset(x + 1.dp.toPx(), 0f), size = Size(w, tail + w * 1.5f))
        drawRect(Ribbon, topLeft = Offset(x, 0f), size = Size(w, tail))
        val notch = Path().apply {
            moveTo(x, tail)
            lineTo(x + w, tail)
            lineTo(x + w / 2f, tail + w * 1.5f)
            close()
        }
        drawPath(notch, Ribbon)
        drawLine(RibbonFold, Offset(x + w - 0.5f, 0f), Offset(x + w - 0.5f, tail), strokeWidth = 1.dp.toPx())
    }
}

@Composable
private fun BookKeys(state: PlayerFaceState, modifier: Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        KeyMark("\u25C0", "Previous", { state.onPrevious() })
        KeyMark(if (state.playing) "\u275A\u275A" else "\u25B6", if (state.playing) "Pause" else "Play", { state.onPlayPause() })
        KeyMark("\u25B6", "Next", { state.onNext() })
    }
}

@Composable
private fun KeyMark(glyph: String, label: String, onPress: () -> Unit) {
    Text(
        glyph,
        color = PageInk,
        fontSize = 18.sp,
        modifier = Modifier.semantics { contentDescription = label }.pressClickable(onPress, 0.92f),
    )
}

@Composable
private fun FootWord(label: String, extra: Modifier, onPress: () -> Unit) {
    Text(
        label,
        color = PageSoft,
        fontFamily = Mono,
        fontSize = 9.sp,
        letterSpacing = 1.5.sp,
        modifier = extra.pressClickable(onPress, 0.94f),
    )
}
