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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.luminance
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
    // A cream cover makes a cream page, and white type on it disappears. The ink follows the page,
    // and so does the play key: a white disc on a pale page is not a loud key, it is a hole.
    // The ink is picked by contrast against the page itself, not by how pale the page looks: the two
    // candidates are white and near-black, and whichever carries the higher ratio on this colour
    // wins. On a mid-tone page neither is comfortable, so the glass discs carry a little more of it.
    val pageL = page.luminance()
    val whiteContrast = 1.05f / (pageL + 0.05f)
    val darkContrast = (pageL + 0.05f) / 0.056f
    val lightPage = darkContrast > whiteContrast
    val ink = if (lightPage) Color(0xFF16151C) else Color.White
    val key = if (lightPage) Color(0xFF16151C) else Color.White
    // The back and more discs sit on the art, not on the page, so their ink is chosen against the
    // cover's own top band. On a pale page over a cover with a dark header, page ink draws them
    // black on black and they disappear.
    val artTop = field.top?.luminance() ?: pageL
    val discInk = if ((artTop + 0.05f) / 0.056f > 1.05f / (artTop + 0.05f)) Color(0xFF16151C) else Color.White
    SideEffect { PlayerInk.dark = lightPage }
    val bleed = PlayerSettings.sleeveBleed

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val side = 22.dp
        // Read here, in the constraints scope: inside the column the implicit receiver is the
        // column's own, and the width is no longer reachable by name.
        val heroSide = maxWidth

        // The page: the cover's own colours, drifting. Everything below the art is this page.
        PlayerFieldSurface(field, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
            // 1. The hero. The art runs to the very top edge, under the status bar, and melts into
            //    the page colour at its foot, so the screen is one surface rather than a picture in
            //    a box. It takes whatever height is left over, so a short screen shortens the hero
            //    instead of opening a gap under it.
            // The hero is the cover's own shape: full width, no margins, anchored at the top, so a
            // square cover is exactly as tall as the screen is wide and nothing is cropped. A cover
            // that is not square is contained by its width and the page colour fills the rest.
            Box(Modifier.fillMaxWidth().height(heroSide).clipToBounds()) {
                Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.artworkAlpha() }) {
                    // The art is the top of the page, and its foot is not an edge. The picture fades
                    // itself out over its last stretch, so what shows through under it is the very
                    // same field that carries the rest of the screen. Nothing is laid over the
                    // art's foot: a flat page colour on top can only ever meet the field at a line,
                    // and that line is the seam.
                    SleeveArt(state, Modifier.fillMaxSize().sleeveDissolve())
                }
                // The status bar's own shade, so the clock stays readable over a bright cover.
                Box(
                    Modifier.fillMaxWidth().height(120.dp).background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(0f to Color.Black.copy(alpha = 0.34f), 1f to Color.Transparent),
                        ),
                    ),
                )
                // 3. Back and more are glass discs on the art, with their own fill, so they read
                //    against any picture instead of being bare marks drawn over it.
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 12.dp, end = 12.dp, top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    GlassDisc(state.onCollapse, "Close", discInk) {
                        Icon(OrisIcons.KeyboardArrowDown, contentDescription = "Close", tint = discInk, modifier = Modifier.size(24.dp))
                    }
                    GlassDisc(state.onOpenTray, "More", discInk) {
                        Icon(OrisIcons.MoreVert, contentDescription = "More", tint = discInk, modifier = Modifier.size(24.dp))
                    }
                }
            }

            // 2. The words, the seek and the controls are one column, and the room the cover leaves
            //    is shared above and below it rather than dropped into the middle of it.
            Column(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.Center,
            ) {
            Column(Modifier.fillMaxWidth().padding(start = side, end = side)) {
                val at = state.position() - state.lyricOffsetMs
                val lines = state.lyricLines
                val index = lines.indexOfLast { (it.timeMs ?: -1L) <= at }
                val sung = lines.getOrNull(index)?.text?.trim().orEmpty()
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
                        color = ink.copy(alpha = 0.90f),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        state.title,
                        color = ink,
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.9).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    state.artist.ifBlank { "Unknown artist" },
                    color = ink.copy(alpha = 0.70f),
                    fontSize = 16.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().artistTap(state),
                )
            }

            // 4. The seek: a real track with weight and a thumb with an edge, directly under the
            //    words so nothing floats between them.
            Spacer(Modifier.height(16.dp))
            SeekBand(
                position = { state.position() },
                duration = state.duration.coerceAtLeast(1L),
                onSeekTo = state.onSeekTo,
                modifier = Modifier.fillMaxWidth().padding(start = side, end = side),
                bandHeight = 38.dp,
                thumbResting = 11f,
                draw = { fraction, thumb, _ ->
                    val cy = size.height / 2f
                    val bar = 8.dp.toPx()
                    drawLine(ink.copy(alpha = 0.26f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                    val x = size.width * fraction
                    if (x > 0.5f) drawLine(ink, Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
                    if (thumb > 0.5f) {
                        val r = thumb.dp.toPx()
                        drawCircle(ink, r, Offset(x.coerceIn(r, size.width - r), cy))
                    }
                },
            )
            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, top = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val now = state.position().coerceIn(0L, state.duration.coerceAtLeast(1L))
                Text(faceClock(now), color = ink.copy(alpha = 0.66f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                Text(
                    "-" + faceClock((state.duration - now).coerceAtLeast(0L)),
                    color = ink.copy(alpha = 0.66f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // 5. The transport: circles, one big white play in the middle of a row of dark glass
            //    ones. Nothing hairline, nothing pointy.
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = side + 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                GlassDisc(state.onPrevious, "Previous", ink, size = 44, enabled = state.canPrevious) {
                    SleeveSkip(back = true, ink = ink)
                }
                Press(state.onPlayPause) {
                    Box(Modifier.size(92.dp).clip(CircleShape).background(key), contentAlignment = Alignment.Center) {
                        SleevePlay(state.playing, page)
                    }
                }
                GlassDisc(state.onNext, "Next", ink, size = 44, enabled = state.canNext) {
                    SleeveSkip(back = false, ink = ink)
                }
            }

            // 6. The foot: the same glass family, smaller, clear of the navigation bar.
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(start = side, end = side, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassDisc(state.onToggleLike, if (state.liked) "Liked" else "Like", ink, size = 44) {
                    Image(
                        painter = painterResource(
                            if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                        ),
                        contentDescription = if (state.liked) "Liked" else "Like",
                        colorFilter = ColorFilter.tint(ink),
                        modifier = Modifier.size(22.dp),
                    )
                }
                GlassDisc(state.onOpenLyrics, "Lyrics", ink, size = 44) { FootMark(FootMarkKind.LYRICS, ink, page, 22) }
                GlassDisc(state.onOpenQueue, "Up next", ink, size = 44) { FootMark(FootMarkKind.QUEUE, ink, page, 22) }
            }
            }
        }
    }
}

/**
 * A round glass button: a translucent fill of its own so the mark reads against any picture, and
 * the same shape everywhere, which is what makes the controls one family rather than a set of marks.
 */
@Composable
private fun GlassDisc(
    onClick: () -> Unit,
    label: String,
    ink: Color,
    size: Int = 44,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Press(onClick, enabled = enabled) {
        Box(
            Modifier.size(size.dp).clip(CircleShape)
                .background(
                    if (enabled) ink.copy(alpha = 0.17f) else ink.copy(alpha = 0.06f),
                ),
            contentAlignment = Alignment.Center,
        ) { content() }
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
                    0.34f to Color.Black.copy(alpha = 0.90f),
                    0.46f to Color.Black.copy(alpha = 0.62f),
                    0.56f to Color.Black.copy(alpha = 0.36f),
                    0.64f to Color.Black.copy(alpha = 0.18f),
                    0.72f to Color.Black.copy(alpha = 0.05f),
                    0.78f to Color.Transparent,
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
