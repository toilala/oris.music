package com.orismusic.client.ui.player.skin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.R
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.player.PlayerInk
import com.orismusic.client.ui.theme.OrisIcons

/**
 * Sleeve: the cover's own light, with the controls on it.
 *
 * Every vertical position on this page is a fraction of the screen's height read off the measured
 * reference: the artwork's box, the title, the artist, the seek, the times, the transport and the
 * bottom row all land where the reference puts them, so the page holds its shape on any phone.
 *
 * The page is the cover's own colour, lit at the top and deepened at the foot, with the cover's
 * picture blurred underneath it. That is what stops the page being a flat panel with a picture
 * dropped on it: the light under the controls is the light inside the artwork.
 *
 * The artwork is drawn two ways, and the difference is a single setting while the choice is open:
 * inset, as the reference insets it, sitting in the field it lights; or edge to edge from the top
 * of the screen, its foot dissolving into the same picture. The type, the seek and the controls are
 * the same on both, so the two frames can be judged against each other.
 */
@Composable
fun SleeveFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val tone = rememberCoverTone(state.artUrl, state.previewArt)
    val page: Color = animateColorAsState(WashColour.page(tone.dominant), tween(700), label = "sleeve page").value
    val ink = Color.White
    SideEffect { PlayerInk.dark = false }
    val bleed = PlayerSettings.sleeveBleed

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val h = maxHeight
        val w = maxWidth
        // The reference's side margin for the artwork and for every line of type.
        val side = w * 0.083f

        // 1. The field. The cover's colour, not a grey slab: lifted at the top so the top of the
        //    page is the brightest part of it, deepened at the foot so the words have their ground.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to lerp(page, Color.White, 0.16f),
                        0.46f to page,
                        1f to lerp(page, Color.Black, 0.52f),
                    ),
                ),
            ),
        )
        // The picture itself, blurred past recognition but never past its colour, so the light
        // behind the words belongs to the artwork rather than to a colour picked off it.
        tone.picture?.let { picture ->
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.14f; scaleY = 1.14f }
                    .blur(110.dp),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf<Pair<Float, Color>>(
                            0f to page.copy(alpha = 0.30f),
                            0.44f to page.copy(alpha = 0.40f),
                            1f to page.copy(alpha = 0.62f),
                        ),
                    ),
                ),
            )
        }

        // 2. The artwork.
        if (bleed) {
            // Edge to edge from the top of the screen, ending in the page rather than on a line.
            Box(
                Modifier.fillMaxWidth().height(h * 0.52f)
                    .graphicsLayer { alpha = state.artworkAlpha() },
            ) {
                SleeveArt(state, Modifier.fillMaxSize().sleeveDissolve())
            }
        } else {
            // Inset, as the reference insets it: a square in the field it lights, small corners.
            Box(
                Modifier.fillMaxWidth().offset(y = h * 0.094f).padding(start = side, end = side)
                    .height(w - side * 2)
                    .shadow(
                        elevation = 26.dp,
                        shape = RoundedCornerShape(9.dp),
                        clip = false,
                        ambientColor = Color.Black.copy(alpha = 0.42f),
                        spotColor = Color.Black.copy(alpha = 0.52f),
                    )
                    .clip(RoundedCornerShape(9.dp))
                    .background(page)
                    .graphicsLayer { alpha = state.artworkAlpha() },
            ) {
                // Under the picture sits the picture's own colour, blurred, so the moment before a
                // cover loads is the page's light rather than an empty grey rectangle.
                tone.picture?.let { picture ->
                    Image(
                        bitmap = picture,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().blur(60.dp),
                    )
                }
                SleeveArt(state, Modifier.fillMaxSize())
            }
        }

        // A scrim only where the words are, in the page's own colour, so the top of the artwork is
        // untouched and the bottom of the page is still the artwork's.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to Color.Black.copy(alpha = 0.26f),
                        0.09f to Color.Transparent,
                        0.50f to Color.Transparent,
                        0.66f to page.copy(alpha = 0.22f),
                        1f to page.copy(alpha = 0.48f),
                    ),
                ),
            ),
        )

        // 3. The lyric line, one line, in the gap under the artwork. The reference has nothing
        //    here; he has asked for a lyric line twice, so it takes the empty band and moves
        //    nothing else on the page.
        val at = state.position() - state.lyricOffsetMs
        val lines = state.lyricLines
        val index = lines.indexOfLast { (it.timeMs ?: -1L) <= at }
        val sung = lines.getOrNull(index)?.text?.trim().orEmpty()
        if (sung.isNotEmpty()) {
            Text(
                sung,
                color = ink.copy(alpha = 0.78f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().offset(y = h * 0.505f)
                    .padding(start = side, end = side),
            )
        }

        // 4. The title row: the song, then the two marks the reference keeps beside it.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.543f).padding(start = side, end = side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                state.title,
                color = ink,
                fontSize = 21.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Press(state.onToggleLike) {
                Image(
                    painter = painterResource(
                        if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(17.dp),
                )
            }
            Press(state.onOpenTray) {
                Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(19.dp))
            }
        }

        Text(
            state.artist.ifBlank { "Unknown artist" },
            color = ink.copy(alpha = 0.72f),
            fontSize = 14.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.592f)
                .padding(start = side, end = side).artistTap(state),
        )

        // 5. The seek: full width, the played part a little heavier than the track.
        SeekBand(
            position = { state.position() },
            duration = state.duration.coerceAtLeast(1L),
            onSeekTo = state.onSeekTo,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.637f).padding(start = side, end = side),
            bandHeight = 34.dp,
            thumbResting = 0f,
            draw = { fraction, _, _ ->
                val cy = size.height / 2f
                val bar = 4.5.dp.toPx()
                drawLine(ink.copy(alpha = 0.30f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                val x = size.width * fraction
                if (x > 0.5f) drawLine(ink, Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
            },
        )

        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.658f).padding(start = side, end = side),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            val now = state.position().coerceIn(0L, state.duration.coerceAtLeast(1L))
            Text(faceClock(now), color = ink.copy(alpha = 0.70f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
            Text(
                "-" + faceClock((state.duration - now).coerceAtLeast(0L)),
                color = ink.copy(alpha = 0.70f),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        // 6. The transport, lighter than the old face's: bare marks, no discs, sized to the
        //    reference rather than to the edge of the screen.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.726f).padding(start = w * 0.19f, end = w * 0.19f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Press(state.onPrevious, enabled = state.canPrevious) { SleeveSkip(back = true, ink = ink) }
            Press(state.onPlayPause) { SleevePlay(state.playing, ink) }
            Press(state.onNext, enabled = state.canNext) { SleeveSkip(back = false, ink = ink) }
        }

        // 7. The volume, a thin line under the transport. It is on this face always: the reference
        //    has one and a face that hides a control behind a setting reads as one that lost it.
        run {
            SeekBand(
                position = { ((state.player?.volume ?: 1f) * 1000f).toLong() },
                duration = 1000L,
                onSeekTo = { state.player?.volume = it / 1000f },
                modifier = Modifier.fillMaxWidth().offset(y = h * 0.847f).padding(start = side, end = side),
                bandHeight = 30.dp,
                thumbResting = 0f,
                draw = { fraction, _, _ ->
                    val cy = size.height / 2f
                    val bar = 3.dp.toPx()
                    drawLine(ink.copy(alpha = 0.26f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                    val x = size.width * fraction
                    if (x > 0.5f) drawLine(ink.copy(alpha = 0.62f), Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
                },
            )
        }

        // 8. The bottom row: three marks, no rings, spread the way the reference spreads them.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.893f).padding(start = side, end = side),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Press(state.onOpenLyrics) {
                Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(25.dp))
            }
            Press(state.onStartRadio) {
                Icon(OrisIcons.Radio, contentDescription = "Radio", tint = ink, modifier = Modifier.size(25.dp))
            }
            Press(state.onOpenQueue) {
                Image(
                    painter = painterResource(R.drawable.flagship_queue),
                    contentDescription = "Up next",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(25.dp),
                )
            }
        }

        // The way out, over the picture, where every player puts it.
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

/** The artwork itself, or the chooser's generated cover when there is no song to fetch one for. */
@Composable
private fun SleeveArt(state: PlayerFaceState, modifier: Modifier) {
    val preview = state.previewArt
    if (state.artUrl == null && preview != null) {
        Image(bitmap = preview, contentDescription = state.title, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        FaceCoverArt(state.artUrl, modifier, state.title, 1200)
    }
}

/**
 * The edge-to-edge artwork ends in the page rather than on a straight line: a destination-in
 * gradient multiplies what is already drawn by its own alpha, which fades the picture itself
 * instead of painting a band over its foot.
 */
private fun Modifier.sleeveDissolve(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black,
                    0.62f to Color.Black,
                    0.74f to Color.Black.copy(alpha = 0.80f),
                    0.86f to Color.Black.copy(alpha = 0.38f),
                    0.95f to Color.Black.copy(alpha = 0.08f),
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/** The play mark with nothing around it: a bare triangle, or the two bars of pause. */
@Composable
private fun SleevePlay(playing: Boolean, ink: Color) {
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        if (playing) {
            Canvas(Modifier.size(28.dp)) {
                val bar = size.width * 0.42f
                drawRect(ink, topLeft = Offset(size.width * 0.05f, 0f), size = Size(bar, size.height))
                drawRect(ink, topLeft = Offset(size.width * 0.53f, 0f), size = Size(bar, size.height))
            }
        } else {
            Image(
                painter = painterResource(R.drawable.flagship_play),
                contentDescription = "Play",
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

/** Previous or next: a filled triangle with a bar beside it, lighter than the old face's. */
@Composable
private fun SleeveSkip(back: Boolean, ink: Color) {
    Canvas(Modifier.size(42.dp)) {
        val height = size.height * 0.80f
        val top = (size.height - height) / 2f
        val barW = size.width * 0.14f
        val barLeft = if (back) size.width * 0.12f else size.width * 0.74f
        drawRect(ink, topLeft = Offset(barLeft, top), size = Size(barW, height))
        val path = Path()
        val triangleLeft = if (back) size.width * 0.31f else size.width * 0.06f
        val triangleRight = if (back) size.width * 0.94f else size.width * 0.69f
        path.moveTo(if (back) triangleRight else triangleLeft, top)
        path.lineTo(if (back) triangleRight else triangleLeft, top + height)
        path.lineTo(if (back) triangleLeft else triangleRight, top + height / 2f)
        path.close()
        drawPath(path, ink)
    }
}
