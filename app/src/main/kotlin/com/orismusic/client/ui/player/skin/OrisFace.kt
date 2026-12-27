package com.orismusic.client.ui.player.skin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.player.PlayerInk
import com.orismusic.client.ui.theme.OrisIcons
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

/**
 * The Oris face: the cover is the page.
 *
 * He asked for this twice and lost it both times. On Dec 23 he wanted a reference of his recreated
 * exactly, cover edge to edge with no card and no margin, its foot fading into the page, title then
 * artist inside the fade, and the page behind being the cover's own blur. On Dec 25 he asked for the
 * Oris player to go back to about v3.0.1, the Mochy layout with a horizontal button row and a single
 * lyric line. What shipped instead put the cover in a sleeve, which is the thumbnail he called tacky.
 *
 * So this face is those two asks joined, and the Material 3 Expressive research decides how the
 * controls behave rather than how they are decorated: one oversized primary control so the play key
 * is found before anything else (Jetcaster's contrast in button sizes), springs rather than
 * durations so a press can be interrupted and retargeted, and the artwork - not a frame - carrying
 * the screen the way YouTube Music's fullscreen cover art does since Dec 23.
 */
@Composable
fun OrisFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val tone = rememberCoverTone(state.artUrl, state.previewArt)
    // The page is the cover's own colour, eased rather than cut when the song changes.
    val page: Color = animateColorAsState(WashColour.page(tone.dominant), tween(700), label = "oris page").value
    // The words are white on a scrim, the way every fullscreen-art player does it: the cover can
    // be a bright photograph, so the ink cannot depend on what happens to be behind it.
    val ink = Color.White
    val soft = ink.copy(alpha = 0.78f)
    // Light system icons: the page is the cover's dark blur, not a pale surface.
    SideEffect { PlayerInk.dark = false }

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val w = maxWidth

        // 1. The page: the cover's own picture, blurred and darkened, so the part of the screen
        //    below the artwork still belongs to the artwork instead of being a slab of grey.
        Box(Modifier.fillMaxSize().background(page)) {
            val picture = tone.picture
            if (picture != null) {
                Image(
                    bitmap = picture,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                        .graphicsLayer { scaleX = 1.3f; scaleY = 1.3f }
                        .blur(64.dp),
                )
                Box(Modifier.fillMaxSize().background(page.copy(alpha = 0.62f)))
            }
        }

        // 2. The cover, the whole square, at the width of the screen. A square album cover drawn
        //    to a 9:19.5 screen cannot show itself: filling the height crops it to a third of its
        //    width, which on real art reads as a zoom into a corner. So the square gets the width
        //    it was made for and the page around it is the cover's own blurred self, which is what
        //    makes the artwork own the screen without cutting the composition up.
        Box(Modifier.fillMaxSize().statusBarsPadding()) {
            Cover(
                state,
                Modifier.fillMaxWidth().aspectRatio(1f).align(Alignment.TopCenter).footFade(page),
                px = 1200,
            )
        }

        // 2b. A scrim over the foot of the picture: it keeps the cover visible where it is the
        //     subject and hands the bottom third to the words, so nothing is read against a face.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.52f to Color.Black.copy(alpha = 0.55f),
                        0.62f to Color.Black.copy(alpha = 0.86f),
                        1f to Color.Black.copy(alpha = 0.94f),
                    ),
                ),
            ),
        )

        // 3. The words sit inside the fade, then the controls sit on the page below it.
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Spacer(Modifier.weight(1f))
            LyricLine(state, ink)
            Spacer(Modifier.height(10.dp))
            Text(
                state.title,
                color = ink,
                fontSize = if (w < 360.dp) 26.sp else 32.sp,
                lineHeight = if (w < 360.dp) 29.sp else 36.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                state.artist.ifBlank { "Unknown artist" },
                color = soft,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.artistTap(state),
            )
            Spacer(Modifier.height(22.dp))
            Seek(state, ink, soft)
            Spacer(Modifier.height(14.dp))
            Transport(state, ink, Color(0xFF101010))
            Spacer(Modifier.height(10.dp))
            Foot(state, ink)
        }

        // The way out, over the picture: a chevron on the top left, quiet until it is wanted.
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

/** The artwork itself, or the chooser's generated preview when there is no url to load. */
@Composable
private fun Cover(state: PlayerFaceState, modifier: Modifier, px: Int) {
    val preview = state.previewArt
    if (state.artUrl == null && preview != null) {
        Image(bitmap = preview, contentDescription = state.title, contentScale = ContentScale.Crop, modifier = modifier)
    } else {
        Artwork(
            state.artUrl,
            modifier,
            shape = RectangleShape,
            contentDescription = state.title,
            px = px,
        )
    }
}

/**
 * Erases the cover towards the bottom of the screen so it ends in the page rather than on an edge.
 * A destination-in gradient multiplies what is already drawn by its own alpha, which fades the
 * picture itself; drawing an opaque scrim instead would paint over the blur that the page is made of.
 */
private fun Modifier.footFade(page: Color): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black,
                    0.34f to Color.Black,
                    0.62f to Color.Black.copy(alpha = 0.86f),
                    0.78f to Color.Transparent,
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
        // A scrim over the top, because the art now runs under the status bar: without it the
        // clock and the battery sit black on whatever the cover happens to be up there.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black.copy(alpha = 0.62f),
                    0.10f to Color.Black.copy(alpha = 0.38f),
                    0.24f to Color.Transparent,
                ),
            ),
        )
    }

/** One line of the song, the way the v3.0.1 player carried it: present, never a wall of text. */
@Composable
private fun LyricLine(state: PlayerFaceState, ink: Color) {
    if (state.lyricLines.isEmpty()) return
    val at = state.position() - state.lyricOffsetMs
    val line = state.lyricLines.lastOrNull { (it.timeMs ?: -1L) <= at }?.text?.trim().orEmpty()
    if (line.isEmpty()) return
    Text(
        line,
        color = ink.copy(alpha = 0.86f),
        fontSize = 14.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The seek: a hairline that thickens under the finger, the times at each end in the app's own
 * mono numerals. It drags, it takes a tap, and it keeps the position in a local state while the
 * finger is down so the bar follows the hand rather than the player.
 */
@Composable
private fun Seek(state: PlayerFaceState, ink: Color, soft: Color) {
    val duration = state.duration.coerceAtLeast(1L)
    var pos by remember { mutableLongStateOf(state.position()) }
    var drag by remember { mutableFloatStateOf(-1f) }
    LaunchedEffect(state.playing, state.artUrl) {
        while (true) {
            if (drag < 0f) pos = state.position()
            delay(200)
        }
    }
    val fraction = if (drag >= 0f) drag else (pos.toFloat() / duration).coerceIn(0f, 1f)
    val shown = if (drag >= 0f) (drag * duration).roundToLong() else pos
    Column {
        Box(
            Modifier.fillMaxWidth().height(28.dp)
                .pointerInput(duration) {
                    detectTapGestures { offset ->
                        val f = (offset.x / size.width).coerceIn(0f, 1f)
                        drag = f
                        state.onSeekTo((f * duration).roundToLong())
                        drag = -1f
                    }
                }
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset -> drag = (offset.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = {
                            if (drag >= 0f) state.onSeekTo((drag * duration).roundToLong())
                            drag = -1f
                        },
                        onDragCancel = { drag = -1f },
                        onHorizontalDrag = { change, _ ->
                            drag = (change.position.x / size.width).coerceIn(0f, 1f)
                        },
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(ink.copy(alpha = 0.26f)))
            Box(Modifier.fillMaxWidth(fraction).height(3.dp).clip(CircleShape).background(ink))
        }
        Row(Modifier.fillMaxWidth()) {
            // Elapsed on the left, the whole song on the right: one convention, the same one the
            // vinyl face uses, so the two faces are not saying the same thing two ways.
            Text(time(shown), color = soft, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.weight(1f))
            Text(time(duration), color = soft, fontSize = 12.sp)
        }
    }
}

private fun time(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60
    val s = total % 60
    return m.toString() + ":" + (if (s < 10) "0" else "") + s
}

/**
 * The transport, sized the way the expressive media samples size it: one key that is obviously the
 * main one, and the two skips small enough to sit beside it without competing. The play key morphs
 * its own shape on the press and springs back, which is the shape-morph behaviour M3 Expressive
 * gives button groups, used here on the one control that matters most.
 */
@Composable
private fun Transport(state: PlayerFaceState, ink: Color, page: Color) {
    var pressed by remember { mutableStateOf(false) }
    val squash by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        PlayerMotion.Press,
        label = "play squash",
    )
    val corner by animateFloatAsState(
        if (pressed) 34f else 50f,
        PlayerMotion.Press,
        label = "play corner",
    )
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Press(state.onPrevious, enabled = state.canPrevious) {
            Icon(OrisIcons.SkipPrevious, contentDescription = "Previous", tint = ink, modifier = Modifier.size(38.dp))
        }
        Box(
            Modifier.size(78.dp)
                .graphicsLayer { scaleX = squash; scaleY = squash }
                .clip(RoundedCornerShape(percent = corner.toInt()))
                .background(ink)
                .pointerInput(state.playing) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            tryAwaitRelease()
                            pressed = false
                        },
                    ) { state.onPlayPause() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (state.playing) OrisIcons.Pause else OrisIcons.PlayArrow,
                contentDescription = if (state.playing) "Pause" else "Play",
                tint = page,
                modifier = Modifier.size(34.dp),
            )
        }
        Press(state.onNext, enabled = state.canNext) {
            Icon(OrisIcons.SkipNext, contentDescription = "Next", tint = ink, modifier = Modifier.size(38.dp))
        }
    }
}

/** The v3.0.1 foot row: like, words, up next, more. The four things a player is asked for. */
@Composable
private fun Foot(state: PlayerFaceState, ink: Color) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Press(state.onToggleLike) {
            Icon(
                if (state.liked) OrisIcons.Favorite else OrisIcons.FavoriteBorder,
                contentDescription = if (state.liked) "Liked" else "Like",
                tint = ink,
                modifier = Modifier.size(24.dp),
            )
        }
        Press(state.onOpenLyrics) {
            Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(24.dp))
        }
        Press(state.onOpenQueue) {
            Icon(OrisIcons.QueueMusic, contentDescription = "Up next", tint = ink, modifier = Modifier.size(24.dp))
        }
        Press(state.onOpenTray) {
            Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(24.dp))
        }
    }
}

/** A 48dp target around a glyph, with the press spring the rest of the player uses. */
@Composable
private fun Press(
    onClick: () -> Unit,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var down by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (down) PlayerMotion.PressScale else 1f,
        PlayerMotion.Press,
        label = "press",
    )
    Box(
        Modifier.size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = if (enabled) 1f else PlayerMotion.DisabledAlpha }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onPress = {
                        down = true
                        tryAwaitRelease()
                        down = false
                    },
                ) { onClick() }
            },
        contentAlignment = Alignment.Center,
    ) { content() }
}
