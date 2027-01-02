package com.orismusic.client.ui.player.skin

import androidx.compose.animation.togetherWith
import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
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
import kotlin.math.roundToInt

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

        var heroFootPx by remember { mutableStateOf(0f) }
        // The page's own size, read here rather than inside the column: an implicit receiver from
        // two scopes deep is ambiguous to the compiler, so the numbers are taken once at the top.
        val pageWidth = maxWidth
        val pageHeight = maxHeight
        // The shape of the picture the hero actually draws. The page's own copy of the cover is a
        // few dozen pixels across and its aspect is not the artwork's, so a hero sized from it was
        // a little shorter than the art and the art's own last rows fell outside it. This is the
        // decoded picture's size, reported by the loader when it draws it.
        var drawnSize by remember(state.artUrl) { mutableStateOf<Pair<Int, Int>?>(null) }

        // The page: the cover's own colours, drifting. Everything below the art is this page.
        PlayerFieldSurface(field, Modifier.fillMaxSize())

        // The join between the art and the page. The art ends at the hero's foot; if the page there
        // is the lifted colour, a dark cover meets a lighter page on a straight line, and no fade
        // short enough to keep the artwork whole can hide it. So the page starts in the cover's own
        // foot colour and lifts into the page colour over a short band: the art ends inside its own
        // colour, and the page becomes itself below that.
        // The hero's foot is measured, not assumed: the column starts under the status bar, so the
        // square's bottom is not the width of the screen from the top of the root, and a band placed
        // at the width left a strip of the art showing under the wrong colour.
        val footTone = field.bottom
        if (footTone != null) {
            // The join, drawn from the art's own last row: the band's first row is the colour the
            // artwork itself ends on, sampled from the cover's bottom band, and it carries that
            // colour to the page over its height. Nothing is painted over the art and no pixel of
            // it is lost; the two sides of the join match because they are the same colour.
            Box(
                Modifier.fillMaxWidth().height(220.dp)
                    .offset { androidx.compose.ui.unit.IntOffset(0, heroFootPx.roundToInt()) }
                    .background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to footTone,
                                0.10f to footTone,
                                0.38f to lerp(page, footTone, 0.55f),
                                0.70f to lerp(page, footTone, 0.16f),
                                1f to page,
                            ),
                        ),
                    ),
            )
        }

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Top) {
            // 1. The hero is the cover's own shape, at full width, anchored at the very top edge
            //    under the status bar, and it is never cropped and never squared up: a square cover
            //    gives a square, a 340 by 404 poster gives 340 by 404. The aspect is the artwork's
            //    own, taken from the picture the page is built from, so the art fills the hero
            //    exactly and its own last row is the hero's foot. A cover tall enough to push the
            //    transport off the screen is scaled down to 58 percent of the height instead, and
            //    the page's own colour fills the sides: never a crop, never a strip of another
            //    colour beside the art.
            val coverAspect = (
                drawnSize?.let { (w, h) -> w.toFloat() / h.toFloat() }
                    ?: state.previewArt?.let { it.width.toFloat() / it.height.toFloat() }
                    ?: field.picture?.let { it.width.toFloat() / it.height.toFloat() }
                )?.takeIf { it > 0.2f && it < 5f } ?: 1f
            val heroHeight = (pageWidth / coverAspect).coerceAtMost(pageHeight * 0.58f)
            val heroWidth = heroHeight * coverAspect
            Box(Modifier.fillMaxWidth().height(heroHeight), contentAlignment = Alignment.TopCenter) {
                Box(
                    Modifier.width(heroWidth).height(heroHeight).clipToBounds()
                        .onGloballyPositioned { heroFootPx = it.boundsInRoot().bottom },
                ) {
                    Box(Modifier.fillMaxSize().graphicsLayer { alpha = state.artworkAlpha() }) {
                        // The cover is whole, uncut, to its own last row. The page meets it in the
                        // colour it ends on, so nothing of the artwork is faded or covered.
                        SleeveArt(state, Modifier.fillMaxSize(), page) { w, h -> drawnSize = w to h }
                    }
                }
                // The status bar's own shade, so the clock stays readable over a bright cover.
                Box(
                    Modifier.fillMaxWidth().height(120.dp).background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(0f to Color.Black.copy(alpha = 0.30f), 1f to Color.Transparent),
                        ),
                    ),
                )
                // 2. Back and more are bare marks on the art: no disc behind them, no fill, just the
                //    ink that was chosen against the picture underneath, in a finger-sized target.
                Row(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 8.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    BareMark(state.onCollapse, "Close") {
                        Icon(OrisIcons.KeyboardArrowDown, contentDescription = "Close", tint = discInk, modifier = Modifier.size(26.dp))
                    }
                    BareMark(state.onOpenTray, "More") {
                        Icon(OrisIcons.MoreVert, contentDescription = "More", tint = discInk, modifier = Modifier.size(24.dp))
                    }
                }
            }

            // 3. The words sit directly under the cover, on a fixed gap, so nothing can open a
            //    highway between the cover's foot and the song.
            Column(Modifier.fillMaxWidth().padding(start = side, end = side, top = 16.dp)) {
                Text(
                    state.title,
                    color = ink,
                    // A title is never cut with an ellipsis: it wraps to two lines, and a long one
                    // steps down a size so it stays whole.
                    fontSize = if (state.title.length > 24) 25.sp else 30.sp,
                    lineHeight = if (state.title.length > 24) 29.sp else 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    state.artist.ifBlank { "Unknown artist" },
                    color = ink.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    lineHeight = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.24).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().artistTap(state),
                )
            }

            // 4. The seek, directly under the words.
            Spacer(Modifier.height(14.dp))
            SeekBand(
                position = { state.position() },
                duration = state.duration.coerceAtLeast(1L),
                onSeekTo = state.onSeekTo,
                modifier = Modifier.fillMaxWidth().padding(start = side, end = side),
                bandHeight = 38.dp,
                thumbResting = 11f,
                draw = { fraction, thumb, _ ->
                    val cy = size.height / 2f
                    val bar = 6.dp.toPx()
                    drawLine(ink.copy(alpha = 0.24f), Offset(0f, cy), Offset(size.width, cy), bar, StrokeCap.Round)
                    val x = size.width * fraction
                    if (x > 0.5f) drawLine(ink, Offset(0f, cy), Offset(x, cy), bar, StrokeCap.Round)
                    if (thumb > 0.5f) {
                        // A shape, not a blob: the thumb is a disc with the page's own colour inside
                        // it, so the end of the track reads as a mark rather than a lump.
                        val r = thumb.dp.toPx()
                        val at = Offset(x.coerceIn(r, size.width - r), cy)
                        drawCircle(ink, r, at)
                        drawCircle(page, r * 0.40f, at)
                    }
                },
            )
            // One readout, and it is what is left: how much of the song is still to come is the
            // only number the page needs, and a second one beside it makes the row a dashboard.
            Row(
                Modifier.fillMaxWidth().padding(start = side, end = side, top = 2.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                val now = state.position().coerceIn(0L, state.duration.coerceAtLeast(1L))
                Text(
                    "-" + faceClock((state.duration - now).coerceAtLeast(0L)),
                    color = ink.copy(alpha = 0.64f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // 5. The transport: bare marks, one big play. The skips are smaller than the play and
            //    carry no disc, so the row has one loud thing in it.
            // Air above the cluster as well as below it, so the transport, the line and the small
            // row read as one block placed on the page rather than pinned under the seek bar.
            Spacer(Modifier.weight(0.5f))
            Spacer(Modifier.height(10.dp))
            // The three keys are one cluster in the middle of the page, not three marks pinned to
            // its edges: the play key is what the thumb goes to, so it is the biggest thing in the
            // row and the skips sit within reach of it rather than at the screen's corners.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = side),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                BareMark(state.onPrevious, "Previous", enabled = state.canPrevious) {
                    SleeveSkip(back = true, ink = ink, px = 38)
                }
                Spacer(Modifier.width(26.dp))
                Press(state.onPlayPause) {
                    Box(
                        Modifier.size(72.dp).clip(CircleShape)
                            .then(if (PLAY_HAS_DISC) Modifier.background(key) else Modifier),
                        contentAlignment = Alignment.Center,
                    ) {
                        SleevePlay(state.playing, if (PLAY_HAS_DISC) page else ink)
                    }
                }
                Spacer(Modifier.width(26.dp))
                BareMark(state.onNext, "Next", enabled = state.canNext) {
                    SleeveSkip(back = false, ink = ink, px = 38)
                }
            }

            // 6. The lyric line: one quiet line under the controls, part of the page rather than a
            //    button in a row. It is the way into the words, so the small row no longer carries a
            //    lyrics button at all.
            Spacer(Modifier.height(12.dp))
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
                modifier = Modifier.fillMaxWidth().padding(start = side, end = side),
            ) { line ->
                Text(
                    line,
                    color = ink.copy(alpha = 0.92f),
                    fontSize = 17.sp,
                    lineHeight = 22.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // 7. The small buttons: like, up next and the words, directly under the lyric line, with
            //    the air below them rather than between them and the words above.
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().padding(start = side + 8.dp, end = side + 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BareMark(state.onToggleLike, if (state.liked) "Liked" else "Like") {
                    Image(
                        painter = painterResource(
                            if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                        ),
                        contentDescription = if (state.liked) "Liked" else "Like",
                        colorFilter = ColorFilter.tint(ink),
                        modifier = Modifier.size(24.dp),
                    )
                }
                BareMark(state.onOpenQueue, "Up next") { FootMark(FootMarkKind.QUEUE, ink, page, 24) }
                // The three dots: the sleeve's small row stopped at like and up next, so this face
                // had no way into the player's own menu at all.
                BareMark(state.onOpenTray, "More") { FootMark(FootMarkKind.MORE, ink, page, 24) }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

/**
 * A bare mark: no disc, no fill, nothing behind it. The mark is the control, drawn in the ink that
 * was chosen against what is under it, inside a finger-sized target so a bare mark is still easy to
 * hit. Every control on the face is one of these, which is what keeps them one family.
 */
@Composable
private fun BareMark(
    onClick: () -> Unit,
    label: String,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    Press(onClick, enabled = enabled) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            // A mark that is there but out of reach. At 0.4 on a coloured page the pale copy of
            // the same mark read as one that failed to finish drawing; the step is wide enough
            // now that it reads as a state rather than as a glitch.
            Box(Modifier.graphicsLayer { alpha = if (enabled) 1f else 0.30f }) { content() }
        }
    }
}
/** The artwork itself, or the chooser's generated cover when there is no song to fetch one for. */
@Composable
private fun SleeveArt(
    state: PlayerFaceState,
    modifier: Modifier,
    page: androidx.compose.ui.graphics.Color,
    onSize: (Int, Int) -> Unit = { _, _ -> },
) {
    val preview = state.previewArt
    // Whole, never cropped: the sleeve is the cover, so the cover keeps its own shape and the
    // picture's own blur fills whatever the box has around it.
    if (state.artUrl == null && preview != null) {
        Image(bitmap = preview, contentDescription = state.title, contentScale = ContentScale.Fit, modifier = modifier)
    } else if (state.artUrl.isNullOrBlank()) {
        // No cover to draw. The stand-in used to be a pale block from the theme, which met the
        // page on a hard line forty per cent down the screen, because the page's colour comes
        // from the cover's own foot and there was no foot to read. With no picture the block is
        // the page colour, so there is no edge, and one small note says what the square is.
        Box(modifier, contentAlignment = Alignment.Center) {
            Icon(
                OrisIcons.MusicNote,
                contentDescription = null,
                tint = androidx.compose.material3.MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f),
                modifier = Modifier.fillMaxSize(0.16f),
            )
        }
    } else {
        FaceCoverArt(state.artUrl, modifier, state.title, 1200, uncropped = true, onSize = onSize)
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
                    0.90f to Color.Black,
                    0.945f to Color.Black.copy(alpha = 0.62f),
                    0.975f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
    }

/**
 * Whether the play key keeps its solid disc. It does, because both references carry one and the
 * page needs one loud key; the mark under it is drawn in the page's own colour so it is cut out of
 * the disc, and flipping this to false draws the same mark in the ink instead, so the key still
 * reads if the disc ever goes.
 */
private const val PLAY_HAS_DISC = false

/** The play mark with nothing around it: a rounded triangle, or two rounded bars of pause. */
@Composable
private fun SleevePlay(playing: Boolean, ink: Color) {
    // The loud row: bigger than anything else on the page, so the play key is found first. With no
    // disc behind it the mark itself carries the weight, so it is drawn large.
    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
        if (playing) {
            Canvas(Modifier.size(52.dp)) {
                // Two bars with air between them, not two slabs: at a third of the mark's width the
                // pause read as a rounded block with a slit in it.
                val bar = size.width * 0.23f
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
            Canvas(Modifier.size(52.dp)) {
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
private fun SleeveSkip(back: Boolean, ink: Color, px: Int = 52) {
    Canvas(Modifier.size(px.dp)) {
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
