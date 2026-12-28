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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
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
 * The Oris face is not this face: it keeps its own layout and stays in the picker as an option.
 */
@Composable
fun ReadmeFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val tone = rememberCoverTone(state.artUrl, state.previewArt)
    // The page under the cover is the cover's own colour, eased rather than cut on a song change.
    val page: Color = animateColorAsState(WashColour.page(tone.dominant), tween(700), label = "readme page").value
    val ink = Color.White
    SideEffect { PlayerInk.dark = false }

    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val h = maxHeight
        val w = maxWidth
        // The left and right margin the screenshot uses: 7.3% of the width, which is the same
        // rule for the title, the seek, the times and the words.
        val side = w * 0.073f

        // 1. The page: the cover's colour, with its own picture washed over it so the half of the
        //    screen below the art still belongs to the art.
        Box(Modifier.fillMaxSize().background(page))
        tone.picture?.let { picture ->
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.25f; scaleY = 1.25f; alpha = 0.34f }
                    .blur(72.dp),
            )
            Box(Modifier.fillMaxSize().background(page.copy(alpha = 0.72f)))
        }

        // 2. The cover: full width, from the very top, its rect ending at 45% of the height. It
        //    dissolves into the page at its foot instead of stopping on an edge.
        Box(Modifier.fillMaxWidth().height(h * 0.45f).graphicsLayer { alpha = state.artworkAlpha() }) {
            val preview = state.previewArt
            if (state.artUrl == null && preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = state.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().dissolve(),
                )
            } else {
                FaceCoverArt(state.artUrl, Modifier.fillMaxSize().dissolve(), state.title, 1200)
            }
        }

        // 3. A scrim from the art's foot down: it hands the bottom of the screen to the words and
        //    keeps the top of the art readable under the status bar.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    colorStops = arrayOf<Pair<Float, Color>>(
                        0f to Color.Black.copy(alpha = 0.34f),
                        0.12f to Color.Transparent,
                        0.34f to Color.Transparent,
                        0.46f to Color.Black.copy(alpha = 0.30f),
                        0.60f to Color.Black.copy(alpha = 0.62f),
                        1f to Color.Black.copy(alpha = 0.80f),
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
            Press(state.onToggleLike) {
                Image(
                    painter = painterResource(
                        if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(24.dp),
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

        FaceSeek(
            state,
            ink,
            ink,
            modifier = Modifier.fillMaxWidth().offset(y = h * 0.628f).padding(start = side, end = side),
            showTimes = false,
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

        // 5. The transport, as bare marks with no discs around them.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.741f).padding(start = side, end = side),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Press(state.onPrevious, enabled = state.canPrevious) {
                SkipMark(back = true, tint = ink, size = 40)
            }
            Press(state.onPlayPause) { BarePlayKey(state.playing, ink) }
            Press(state.onNext, enabled = state.canNext) {
                SkipMark(back = false, tint = ink, size = 40)
            }
        }

        // 6. Four marks, each inside a thin ring: like, words, up next, more.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.838f).padding(start = side, end = side),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RingedMark(state.onToggleLike) {
                Image(
                    painter = painterResource(
                        if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(17.dp),
                )
            }
            RingedMark(state.onOpenLyrics) {
                Icon(OrisIcons.Lyrics, contentDescription = "Lyrics", tint = ink, modifier = Modifier.size(17.dp))
            }
            RingedMark(state.onOpenQueue) {
                Image(
                    painter = painterResource(R.drawable.flagship_queue),
                    contentDescription = "Up next",
                    colorFilter = ColorFilter.tint(ink),
                    modifier = Modifier.size(17.dp),
                )
            }
            RingedMark(state.onOpenTray) {
                Icon(OrisIcons.MoreVert, contentDescription = "More", tint = ink, modifier = Modifier.size(17.dp))
            }
        }

        // 7. The hairline, with its dot at the left end, then the song's two lines under it.
        Row(
            Modifier.fillMaxWidth().offset(y = h * 0.884f).padding(start = side, end = side),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(3.dp).background(ink.copy(alpha = 0.55f), CircleShape))
            Box(Modifier.weight(1f).height(1.dp).background(ink.copy(alpha = 0.22f)))
        }

        Column(
            Modifier.fillMaxWidth().offset(y = h * 0.896f).padding(start = side, end = side)
                .navigationBarsPadding(),
        ) {
            val at = state.position() - state.lyricOffsetMs
            val lines = state.lyricLines
            val index = lines.indexOfLast { (it.timeMs ?: -1L) <= at }
            // The screenshot has the line just sung dim above the line being sung, so the bright
            // line is the lower of the two.
            val sung = lines.getOrNull(index)?.text?.trim().orEmpty()
            val before = lines.getOrNull(index - 1)?.text?.trim().orEmpty()
            if (before.isNotEmpty()) {
                Text(
                    before,
                    color = ink.copy(alpha = 0.42f),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (sung.isNotEmpty()) {
                Text(
                    sung,
                    color = ink.copy(alpha = 0.95f),
                    fontSize = 13.sp,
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
 * Erases the art towards its foot so it ends in the page instead of on a straight edge: a
 * destination-in gradient multiplies what is already drawn by its own alpha, which fades the
 * picture itself rather than painting over it.
 */
private fun Modifier.dissolve(): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to Color.Black,
                    0.58f to Color.Black,
                    0.80f to Color.Black.copy(alpha = 0.72f),
                    0.94f to Color.Black.copy(alpha = 0.22f),
                    1f to Color.Transparent,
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
            Canvas(Modifier.size(28.dp)) {
                val bar = size.width * 0.26f
                drawRect(ink, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.10f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
                drawRect(ink, topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.64f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height))
            }
        } else {
            Image(
                painter = painterResource(R.drawable.flagship_play),
                contentDescription = "Play",
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** A mark inside a thin ring, on a 48dp target so the ring can stay as small as the reference. */
@Composable
private fun RingedMark(onClick: () -> Unit, content: @Composable () -> Unit) {
    Press(onClick) {
        Box(
            Modifier.size(34.dp).border(1.dp, Color.White.copy(alpha = 0.62f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}
