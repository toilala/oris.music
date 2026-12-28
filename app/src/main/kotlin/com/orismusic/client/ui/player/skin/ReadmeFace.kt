package com.orismusic.client.ui.player.skin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.R
import com.orismusic.client.ui.player.PlayerInk
import com.orismusic.client.ui.theme.OrisIcons

/**
 * The face from the README.
 *
 * This is the player on the front page of the repository, rebuilt as a face of its own: the cover
 * edge to edge from the top of the screen and gone into the page by a little over half its height,
 * then a ladder of fixed rows rather than a column stacked from the bottom. Every row here is a
 * fraction of the screen's height read off that screenshot, so the page lands in the same place on
 * any phone instead of drifting with the text above it.
 *
 * The page under the art is the art: the cover's own picture, blurred and washed with its own
 * colour, so the light under the artwork is the light inside it and the art's foot has nowhere to
 * end. That is the difference between this face and a dark page with a picture on top.
 *
 * The Oris face is not this face: it keeps its own layout and stays in the picker as an option.
 */
@Composable
fun ReadmeFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val tone = rememberCoverTone(state.artUrl, state.previewArt)
    val page: Color = animateColorAsState(WashColour.page(tone.dominant), tween(700), label = "readme page").value
    val ink = Color.White
    SideEffect { PlayerInk.dark = false }

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val h = maxHeight
        val w = maxWidth
        // The margin the screenshot uses: 7.3% of the width, one rule for the title, the seek,
        // the times and the words.
        val side = w * 0.073f

        // 1. The page: the cover's own picture, blurred past recognition but never past its
        //    colour, so the half of the screen under the art is lit by the art.
        Box(Modifier.fillMaxSize().background(page))
        tone.picture?.let { picture ->
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.12f; scaleY = 1.12f }
                    .blur(120.dp),
            )
            Box(Modifier.fillMaxSize().background(page.copy(alpha = 0.56f)))
        }

        // 2. The cover: full width, from the very top, its rect ending at 45% of the height. Its
        //    foot dissolves over a long gradient into the page, which is made of the same picture,
        //    so there is no edge to see where the art stops.
        Box(
            Modifier.fillMaxWidth().height(h * 0.45f)
                .graphicsLayer { alpha = state.artworkAlpha() }
                .footOut(),
        ) {
            val preview = state.previewArt
            // The handover: the same art at a heavy blur rises in under the sharp copy as that
            // copy leaves, so the last strip of the picture gets softer rather than stopping.
            if (state.artUrl == null && preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().blur(96.dp).riseIn(),
                )
                Image(
                    bitmap = preview,
                    contentDescription = state.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().dissolve(),
                )
            } else {
                FaceCoverArt(state.artUrl, Modifier.fillMaxSize().blur(96.dp).riseIn(), null, 1200)
                FaceCoverArt(state.artUrl, Modifier.fillMaxSize().dissolve(), state.title, 1200)
            }
        }

        // 3. The darkening the words need, in the page's own colour rather than black, and a
        //    scrim at the top so the clock stays readable over a bright cover.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to Color.Black.copy(alpha = 0.30f),
                        0.10f to Color.Transparent,
                        0.34f to Color.Transparent,
                        0.52f to page.copy(alpha = 0.30f),
                        0.70f to page.copy(alpha = 0.44f),
                        1f to page.copy(alpha = 0.58f),
                    ),
                ),
            ),
        )

        // 4. The words and controls, each row at its own fraction of the height.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.549f).padding(start = side, end = side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                state.title,
                color = ink,
                fontSize = 24.sp,
                lineHeight = 29.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            RingedMark(state.onToggleLike, 28.dp) {
                Image(
                    painter = painterResource(
                        if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(15.dp),
                )
            }
        }

        Text(
            state.artist.ifBlank { "Unknown artist" },
            color = ink.copy(alpha = 0.74f),
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.589f)
                .padding(start = side, end = side).artistTap(state),
        )

        // 5. The seek: the played part simply ends, in a cap a hair taller than the bar. There is
        //    no dot riding on this face's line.
        SeekBand(
            position = { state.position() },
            duration = state.duration.coerceAtLeast(1L),
            onSeekTo = state.onSeekTo,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.626f).padding(start = side, end = side),
            bandHeight = 34.dp,
            thumbResting = 0f,
            draw = { fraction, _, _ ->
                val cy = size.height / 2f
                val bar = 3.dp.toPx()
                drawLine(ink.copy(alpha = 0.34f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                val x = size.width * fraction
                // The played part simply ends, rounded, at the height of the bar: no cap standing
                // up on it and no dot riding on it.
                if (x > 0.5f) drawLine(ink, Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
            },
        )

        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.656f).padding(start = side, end = side),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val at = state.position().coerceIn(0L, state.duration.coerceAtLeast(1L))
            Text(faceClock(at), color = ink.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Medium)
            Text(
                "-" + faceClock((state.duration - at).coerceAtLeast(0L)),
                color = ink.copy(alpha = 0.78f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        // 6. The transport: fat marks with no discs, the same weight as the title rather than
        //    hairlines drawn beside it.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.739f).padding(start = w * 0.17f, end = w * 0.17f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Press(state.onPrevious, enabled = state.canPrevious) { FatSkip(back = true, ink = ink) }
            Press(state.onPlayPause) { BarePlayKey(state.playing, ink) }
            Press(state.onNext, enabled = state.canNext) { FatSkip(back = false, ink = ink) }
        }

        // 7. Four marks, each inside a thin ring, gathered around the middle the way the
        //    screenshot has them.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.822f).padding(start = w * 0.18f, end = w * 0.18f),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RingedMark(state.onToggleLike, 34.dp) {
                Image(
                    painter = painterResource(
                        if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(17.dp),
                )
            }
            RingedMark(state.onOpenLyrics, 34.dp) {
                Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(17.dp))
            }
            RingedMark(state.onOpenQueue, 34.dp) {
                Image(
                    painter = painterResource(R.drawable.flagship_queue),
                    contentDescription = "Up next",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(17.dp),
                )
            }
            RingedMark(state.onOpenTray, 34.dp) {
                Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(17.dp))
            }
        }

        // 8. The hairline, with its dot at the left end, then the song's two lines under it: the
        //    one just sung dim above, the one being sung bright below.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.874f).padding(start = side, end = side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(3.dp).background(ink.copy(alpha = 0.55f), CircleShape))
            Box(Modifier.weight(1f).height(1.dp).background(ink.copy(alpha = 0.22f)))
        }

        Column(
            Modifier.fillMaxWidth().offset(y = h * 0.886f).padding(start = side, end = side)
                .navigationBarsPadding(),
        ) {
            val at = state.position() - state.lyricOffsetMs
            val lines = state.lyricLines
            val index = lines.indexOfLast { (it.timeMs ?: -1L) <= at }
            val sung = lines.getOrNull(index)?.text?.trim().orEmpty()
            val before = lines.getOrNull(index - 1)?.text?.trim().orEmpty()
            if (before.isNotEmpty()) {
                Text(
                    before,
                    color = ink.copy(alpha = 0.34f),
                    fontSize = 15.5.sp,
                    lineHeight = 32.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (sung.isNotEmpty()) {
                Text(
                    sung,
                    color = ink.copy(alpha = 0.97f),
                    fontSize = 15.5.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // The way out, over the picture: a chevron on the top left, quiet until it is wanted. Its
        // top comes from the app's own status bar inset, not a number of its own.
        Box(
            Modifier.statusBarsPadding().padding(start = 12.dp, top = 6.dp).size(48.dp),
            contentAlignment = Alignment.Center,
        ) {
            Press(state.onCollapse) {
                Icon(OrisIcons.KeyboardArrowDown, contentDescription = "Close", tint = ink, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/**
 * Erases the art towards its foot over a long, soft gradient so it ends in the page instead of on
 * a straight edge: a destination-in gradient multiplies what is already drawn by its own alpha,
 * which fades the picture itself rather than painting over it.
 */
private fun Modifier.dissolve(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black,
                    0.40f to Color.Black,
                    0.60f to Color.Black.copy(alpha = 0.72f),
                    0.75f to Color.Black.copy(alpha = 0.34f),
                    0.88f to Color.Black.copy(alpha = 0.06f),
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * The last of the handover: the whole cover block, sharp copy and blurred copy together, thins out
 * over its final eighth so neither of them ends on a straight edge against the page.
 */
private fun Modifier.footOut(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black,
                    0.92f to Color.Black,
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * The other half of the handover: the blurred copy of the art is invisible until the sharp copy
 * starts to leave, then takes over, so the two are never two layers butted together.
 */
private fun Modifier.riseIn(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Transparent,
                    0.38f to Color.Transparent,
                    0.58f to Color.Black.copy(alpha = 0.40f),
                    0.76f to Color.Black.copy(alpha = 0.82f),
                    0.88f to Color.Black,
                    1f to Color.Black,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** The play mark with nothing around it: a bare triangle, or the two bars of pause. */
@Composable
private fun BarePlayKey(playing: Boolean, ink: Color) {
    Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
        if (playing) {
            Canvas(Modifier.size(34.dp)) {
                // Chunkier than a hairline pair: the reference's pause reads as two blocks of ink.
                val bar = size.width * 0.42f
                drawRect(ink, topLeft = Offset(size.width * 0.05f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
                drawRect(ink, topLeft = Offset(size.width * 0.53f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
            }
        } else {
            Image(
                painter = painterResource(R.drawable.flagship_play),
                contentDescription = "Play",
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

/** Previous or next as the screenshot draws them: a filled triangle with a bar beside it. */
@Composable
private fun FatSkip(back: Boolean, ink: Color) {
    Canvas(Modifier.size(56.dp)) {
        val height = size.height * 0.86f
        val top = (size.height - height) / 2f
        val barW = size.width * 0.15f
        val barLeft = if (back) size.width * 0.10f else size.width * 0.75f
        drawRect(ink, topLeft = Offset(barLeft, top), size = androidx.compose.ui.geometry.Size(barW, height))
        val path = Path()
        val triangleLeft = if (back) size.width * 0.30f else size.width * 0.05f
        val triangleRight = if (back) size.width * 0.95f else size.width * 0.70f
        path.moveTo(if (back) triangleRight else triangleLeft, top)
        path.lineTo(if (back) triangleRight else triangleLeft, top + height)
        path.lineTo(if (back) triangleLeft else triangleRight, top + height / 2f)
        path.close()
        drawPath(path, ink)
    }
}

/** A mark inside a thin ring, on a 48dp target so the ring can stay as small as the reference. */
@Composable
private fun RingedMark(onClick: () -> Unit, ring: androidx.compose.ui.unit.Dp, content: @Composable () -> Unit) {
    Press(onClick) {
        Box(
            Modifier.size(ring).border(1.dp, Color.White.copy(alpha = 0.62f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}
