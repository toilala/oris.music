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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.draw.shadow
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

        // 2. Everything flows in one column: the way out in its own row, then the cover taking
        //    whatever room is left, then the words and the controls directly under it. The page
        //    used to hold the words at a fixed spacer the width of the cover and then let a
        //    weighted gap absorb the rest, which is why the empty band kept reappearing between
        //    the artist and the seek on every screen that was not the one it was tuned on.
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()
                .padding(start = 24.dp, end = 24.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.Top,
        ) {
            // The way out keeps its own row on the field. Nothing is drawn over the artwork.
            Row(Modifier.fillMaxWidth().height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                Press(state.onCollapse) {
                    Icon(
                        OrisIcons.KeyboardArrowDown,
                        contentDescription = "Close",
                        tint = ink,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // The cover, whole: fitted inside the room that is left, never cropped and never
            // stretched, with the same picture's own blur filling the box around it so the space
            // either side of the art is the art rather than a bare band.
            BoxWithConstraints(
                Modifier.fillMaxWidth().weight(1f).graphicsLayer { alpha = state.artworkAlpha() },
            ) {
                val artSide = minOf(maxWidth, maxHeight)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val picture = tone.picture
                    if (picture != null) {
                        Image(
                            bitmap = picture,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.2f; scaleY = 1.2f }
                                .blur(48.dp),
                        )
                    }
                    // The page darkens as it moves away from the cover, so the cover reads as
                    // the centre of the screen instead of a picture pasted on a flat band.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.radialGradient(
                                colorStops = arrayOf(0.42f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.62f)),
                            ),
                        ),
                    )
                    // The cover is an object on the page, so it casts: without an edge it reads as
                    // the same picture continued rather than a whole cover sitting on it.
                    Box(
                        Modifier.size(artSide).shadow(
                            elevation = 26.dp,
                            shape = RectangleShape,
                            clip = false,
                            ambientColor = Color.Black.copy(alpha = 0.46f),
                            spotColor = Color.Black.copy(alpha = 0.56f),
                        ),
                    ) {
                        Cover(state, Modifier.fillMaxSize().footSoft(), px = 1200)
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                state.title,
                color = ink,
                fontSize = if (state.title.length > 24) 25.sp else 30.sp,
                lineHeight = if (state.title.length > 24) 29.sp else 34.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                state.artist.ifBlank { "Unknown artist" },
                color = soft,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.artistTap(state),
            )

            Spacer(Modifier.height(18.dp))
            FaceSeek(state, ink, ink, showTimes = true, timeLeft = com.orismusic.client.settings.PlayerSettings.remaining)
            Spacer(Modifier.height(10.dp))
            FaceTransportRow(state, ink, Color(0xFF101010))
            // The words are one quiet line under the controls, not a button in the row below them.
            Spacer(Modifier.height(10.dp))
            LyricLine(state, ink)
            Spacer(Modifier.height(12.dp))
            FaceFoot(
                state, ink, Color(0xFF101010),
                lyrics = false, more = false, markSize = 24, spacing = 22.dp,
            )
        }
    }
}
/** The artwork itself, or the chooser's generated preview when there is no url to load. */
@Composable
private fun Cover(state: PlayerFaceState, modifier: Modifier, px: Int) {
    val preview = state.previewArt
    Box(modifier) {
        if (state.artUrl == null && preview != null) {
            Image(bitmap = preview, contentDescription = state.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            FaceCoverArt(state.artUrl, Modifier.fillMaxSize(), state.title, px, uncropped = true)
        }
        // The song's video loop, when the setting is on and one resolved, plays in the cover's own
        // place: the still stays underneath as its poster until the first frame arrives.
        val video = state.coverVideo
        if (video != null) video(Modifier.fillMaxSize())
    }
}

/**
 * The cover's own last few percent, softened so the picture does not end on a ruled line across the
 * page. Short enough that the artwork is whole: only the edge stops being a line.
 */
private fun Modifier.footSoft(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to Color.Black,
                    0.94f to Color.Black,
                    0.975f to Color.Black.copy(alpha = 0.45f),
                    1f to Color.Transparent,
                ),
            ),
            blendMode = BlendMode.DstIn,
        )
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
    FaceLyricLine(state, ink, 14)
}

