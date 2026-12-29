package com.orismusic.client.ui.player.skin

import androidx.compose.animation.togetherWith
import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.navigationBarsPadding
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
    val field = rememberPlayerField(state.artUrl, state.previewArt)
    val page = field.page
    val ink = Color.White
    SideEffect { PlayerInk.dark = false }
    val bleed = PlayerSettings.sleeveBleed

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val side = maxWidth * 0.083f

        // The field, from the one definition the words page uses too.
        PlayerFieldSurface(field, Modifier.fillMaxSize())

        // The words' own scrim, in the page's own colour, so the type always has a floor to sit
        // on and the top of the artwork is never dimmed for no reason.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to Color.Black.copy(alpha = 0.20f),
                        0.10f to Color.Transparent,
                        0.55f to Color.Transparent,
                        0.74f to page.copy(alpha = 0.30f),
                        1f to page.copy(alpha = 0.62f),
                    ),
                ),
            ),
        )

        // Everything flows in one column. The page used to place each element at a fraction of the
        // screen's height, which is why closing one gap opened another: the gaps were the layout.
        // Here the cover takes whatever room is left over, so a short screen shrinks the cover and
        // no gap can grow, and every other row sits directly under the one above it.
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            verticalArrangement = Arrangement.Top,
        ) {
            // 1. The way out gets its own row on the field. Nothing is drawn over the artwork.
            Row(
                Modifier.fillMaxWidth().height(52.dp).padding(start = 12.dp, end = side),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Press(state.onCollapse) {
                    Icon(
                        OrisIcons.KeyboardArrowDown,
                        contentDescription = "Close",
                        tint = ink,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // 2. The cover, whole. The square is fitted inside the room that is left, never
            //    cropped and never stretched, and the same picture blurred fills the rest of the
            //    box, so the space around it is the artwork rather than a bare bar.
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f)
                    .padding(horizontal = if (bleed) 0.dp else side, vertical = 6.dp),
            ) {
                val artSide = minOf(maxWidth, maxHeight)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    field.picture?.let { picture ->
                        Image(
                            bitmap = picture,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().blur(60.dp),
                        )
                    }
                    // The page darkens away from the cover, so the cover is the centre of the
                    // screen rather than a picture on a flat band.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.radialGradient(
                                colorStops = arrayOf(0.40f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.58f)),
                            ),
                        ),
                    )
                    Box(
                        Modifier.size(artSide)
                            .shadow(
                                elevation = if (bleed) 0.dp else 26.dp,
                                shape = RoundedCornerShape(if (bleed) 0.dp else 9.dp),
                                clip = false,
                                ambientColor = Color.Black.copy(alpha = 0.42f),
                                spotColor = Color.Black.copy(alpha = 0.52f),
                            )
                            .clip(RoundedCornerShape(if (bleed) 0.dp else 9.dp))
                            .graphicsLayer { alpha = state.artworkAlpha() },
                    ) {
                        SleeveArt(state, Modifier.fillMaxSize())
                        val video = state.coverVideo
                        if (video != null) video(Modifier.fillMaxSize())
                    }
                }
            }

            // 3. The words: the song's line, the title, the artist, as one block directly under the
            //    cover. The line is the smallest thing in it, so it reads as part of the song's name
            //    rather than as a label sitting on its shoulder.
            val at = state.position() - state.lyricOffsetMs
            val lines = state.lyricLines
            val index = lines.indexOfLast { (it.timeMs ?: -1L) <= at }
            val sung = lines.getOrNull(index)?.text?.trim().orEmpty()
            Column(
                Modifier.fillMaxWidth().padding(start = side, end = side, top = 18.dp),
                verticalArrangement = Arrangement.Top,
            ) {
                // The line springs from one to the next rather than swapping: the page has one
                // moving thing on it, and it is the song.
                androidx.compose.animation.AnimatedContent(
                    targetState = sung,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(OrisMotion.quick()) +
                            androidx.compose.animation.slideInVertically(OrisMotion.quick()) { it / 3 })
                            .togetherWith(
                                androidx.compose.animation.fadeOut(OrisMotion.micro()) +
                                    androidx.compose.animation.slideOutVertically(OrisMotion.micro()) { -it / 3 },
                            )
                    },
                    label = "sleeve line",
                    modifier = Modifier.fillMaxWidth(),
                ) { line ->
                    Text(
                        line,
                        color = ink.copy(alpha = 0.78f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(9.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.title,
                        color = ink,
                        fontSize = 22.sp,
                        lineHeight = 26.sp,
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
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    state.artist.ifBlank { "Unknown artist" },
                    color = ink.copy(alpha = 0.72f),
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().artistTap(state),
                )
            }

            // 4. The seek: a real track, the played part in the page's ink, and a thumb he can see
            //    and grab. It sits directly under the words, with nothing between them.
            Spacer(Modifier.height(18.dp))
            SeekBand(
                position = { state.position() },
                duration = state.duration.coerceAtLeast(1L),
                onSeekTo = state.onSeekTo,
                modifier = Modifier.fillMaxWidth().padding(start = side, end = side),
                bandHeight = 34.dp,
                thumbResting = 9f,
                draw = { fraction, thumb, _ ->
                    val cy = size.height / 2f
                    val bar = 6.dp.toPx()
                    drawLine(ink.copy(alpha = 0.30f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                    val x = size.width * fraction
                    if (x > 0.5f) drawLine(ink, Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
                    if (thumb > 0.5f) drawCircle(ink, thumb.dp.toPx(), Offset(x.coerceIn(thumb.dp.toPx(), size.width - thumb.dp.toPx()), cy))
                },
            )

            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, top = 2.dp),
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

            // 5. The transport: the loud row on the page, heavier than the marks in the foot.
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = side * 1.6f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Press(state.onPrevious, enabled = state.canPrevious) { SleeveSkip(back = true, ink = ink) }
                Press(state.onPlayPause) { SleevePlay(state.playing, ink) }
                Press(state.onNext, enabled = state.canNext) { SleeveSkip(back = false, ink = ink) }
            }

            // 6. The foot: words, up next, and the one three-dots on this page.
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Press(state.onOpenLyrics) {
                    Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(24.dp))
                }
                Press(state.onOpenQueue) {
                    Image(
                        painter = painterResource(R.drawable.flagship_queue),
                        contentDescription = "Up next",
                        colorFilter = ColorFilter.tint(ink),
                        modifier = Modifier.size(24.dp),
                    )
                }
                Press(state.onOpenTray) {
                    Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(24.dp))
                }
            }
        }
    }
}
/** The artwork itself, or the chooser's generated cover when there is no song to fetch one for. */
@Composable
private fun SleeveArt(state: PlayerFaceState, modifier: Modifier) {
    val preview = state.previewArt
    // Whole, never cropped: the sleeve is the cover, so the cover keeps its own shape and the
    // picture's own blur fills whatever the box has around it.
    if (state.artUrl == null && preview != null) {
        Image(bitmap = preview, contentDescription = state.title, contentScale = ContentScale.Fit, modifier = modifier)
    } else {
        FaceCoverArt(state.artUrl, modifier, state.title, 1200, uncropped = true)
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

/** The play mark with nothing around it: a rounded triangle, or two rounded bars of pause. */
@Composable
private fun SleevePlay(playing: Boolean, ink: Color) {
    // The loud row: bigger than anything else on the page, so the play key is found first.
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        if (playing) {
            Canvas(Modifier.size(34.dp)) {
                val bar = size.width * 0.34f
                drawRoundRect(
                    ink,
                    topLeft = Offset(0f, 0f),
                    size = Size(bar, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(bar / 2f),
                )
                drawRoundRect(
                    ink,
                    topLeft = Offset(size.width - bar, 0f),
                    size = Size(bar, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(bar / 2f),
                )
            }
        } else {
            Canvas(Modifier.size(34.dp)) {
                val r = size.width * 0.16f
                val shape = Path().apply {
                    moveTo(r, 0f)
                    lineTo(size.width - r * 0.7f, size.height * 0.5f - r * 0.5f)
                    quadraticBezierTo(size.width, size.height * 0.5f, size.width - r * 0.7f, size.height * 0.5f + r * 0.5f)
                    lineTo(r, size.height)
                    quadraticBezierTo(0f, size.height * 0.5f, r, 0f)
                    close()
                }
                drawPath(shape, ink)
            }
        }
    }
}

/** Previous or next: a filled triangle with a bar beside it, every corner rounded. */
@Composable
private fun SleeveSkip(back: Boolean, ink: Color) {
    Canvas(Modifier.size(52.dp)) {
        val height = size.height * 0.78f
        val top = (size.height - height) / 2f
        val barW = size.width * 0.15f
        val barLeft = if (back) size.width * 0.12f else size.width * 0.73f
        drawRoundRect(
            ink,
            topLeft = Offset(barLeft, top),
            size = Size(barW, height),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW / 2f),
        )
        val path = Path()
        val triangleLeft = if (back) size.width * 0.31f else size.width * 0.06f
        val triangleRight = if (back) size.width * 0.94f else size.width * 0.69f
        path.moveTo(if (back) triangleRight else triangleLeft, top)
        path.lineTo(if (back) triangleRight else triangleLeft, top + height)
        path.lineTo(if (back) triangleLeft else triangleRight, top + height / 2f)
        path.close()
        drawPath(path, ink)
        // A round-join stroke over the filled shape rounds its point and its back corners.
        drawPath(
            path,
            ink,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = barW * 0.6f,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
                cap = StrokeCap.Round,
            ),
        )
    }
}
