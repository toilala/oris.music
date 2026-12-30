package com.orismusic.client.ui.player.skin

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import com.orismusic.client.R
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.theme.OrisIcons
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The one control grammar every face uses, built on the app's own marks.
 *
 * The marks are the flagship drawables from before the face rebuild: filled paths, heavier than
 * the Material line icons that replaced them, and still in the tree. The play key is a filled
 * circle with the mark cut into it, which is what it was, and every key springs on the press.
 * Haptics fire on the three keys that change the music and nowhere else: a tick on every tap
 * stops carrying any meaning.
 */

/** A 48dp target around a glyph, with the press spring the rest of the player uses. */
@Composable
internal fun Press(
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

/** The app's own skip mark, one triangle, mirrored for the other direction. */
@Composable
internal fun SkipMark(back: Boolean, tint: Color, size: Int) {
    // A bare wedge reads as rewind and forward, not as previous and next track: the bar is what
    // makes it skip. So the mark is the pair, drawn here, filled, in the box it is given.
    androidx.compose.foundation.Canvas(
        Modifier.size(size.dp).graphicsLayer { if (back) scaleX = -1f },
    ) {
        val w = this.size.width
        val h = this.size.height
        val bar = w * 0.17f
        val gap = w * 0.05f
        val apex = w - bar - gap
        val top = h * 0.16f
        val bottom = h * 0.84f
        drawRoundRect(
            color = tint,
            topLeft = androidx.compose.ui.geometry.Offset(w - bar, top),
            size = androidx.compose.ui.geometry.Size(bar, bottom - top),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(bar / 2f),
        )
        val wedge = androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, top)
            lineTo(apex, h / 2f)
            lineTo(0f, bottom)
            close()
        }
        drawPath(wedge, tint)
        // A round-join stroke over the filled shape rounds its corners: the wedge's point and its
        // two back corners become curves, which is the difference between a mark and a spike.
        drawPath(
            wedge,
            tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = bar * 1.05f,
                join = androidx.compose.ui.graphics.StrokeJoin.Round,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
            ),
        )
    }
}

/**
 * The play key: a filled circle with the mark cut into it. `page` is the colour the mark is cut
 * out of, so it reads as a hole in the key rather than a shape drawn on top of it.
 */
@Composable
internal fun FacePlayKey(
    playing: Boolean,
    ink: Color,
    page: Color,
    onClick: () -> Unit,
    diameter: Int = 86,
) {
    var pressed by remember { mutableStateOf(false) }
    val squash by animateFloatAsState(
        if (pressed) 0.9f else 1f,
        PlayerMotion.Press,
        label = "play squash",
    )
    Box(
        // No disc under the mark: a filled circle on one face and bare marks on another is two
        // transport languages, and the disc was the heaviest object on the page.
        Modifier.size(diameter.dp)
            .graphicsLayer { scaleX = squash; scaleY = squash }
            .pointerInput(playing) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                ) { onClick() }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (playing) {
            // Two bars, not two leaves. The old corner radius was half the bar width, so every
            // end was a full semicircle and the pair read as a bracket; the box was also wide
            // enough to stand half again as tall as the skip wedges either side of it. The box
            // now sits in the same family as the skips, and the bars keep straight sides.
            Canvas(Modifier.size((diameter * 0.34f).dp)) {
                val bar = size.width * 0.34f
                val radius = androidx.compose.ui.geometry.CornerRadius(bar * 0.22f)
                drawRoundRect(
                    ink,
                    topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    ink,
                    topLeft = androidx.compose.ui.geometry.Offset(size.width - bar, 0f),
                    size = androidx.compose.ui.geometry.Size(bar, size.height),
                    cornerRadius = radius,
                )
            }
        } else {
            // A play mark with no points on it: every corner is a curve.
            Canvas(Modifier.size((diameter * 0.52f).dp)) {
                val r = size.width * 0.18f
                val shape = androidx.compose.ui.graphics.Path().apply {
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

/** Previous, play, next: two marks either side of the one key that is obviously the main one. */
@Composable
internal fun FaceTransportRow(state: PlayerFaceState, ink: Color, page: Color) {
    // The tick for these keys is the player's, in the state's own callbacks, so every face gets it
    // once whether it draws the shared row or its own keys.
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Press(state.onPrevious, enabled = state.canPrevious) {
            SkipMark(back = true, tint = ink, size = 40)
        }
        FacePlayKey(state.playing, ink, page, state.onPlayPause)
        Press(state.onNext, enabled = state.canNext) {
            SkipMark(back = false, tint = ink, size = 40)
        }
    }
}


/** Which mark the foot row draws. */
internal enum class FootMarkKind { LYRICS, QUEUE, MORE }

/**
 * A foot-row mark, drawn as a filled shape with the page's own colour cut into it, so it carries
 * the same weight as the transport and still says what it does.
 */
@Composable
internal fun FootMark(kind: FootMarkKind, ink: Color, page: Color, size: Int = 26) {
    androidx.compose.foundation.Canvas(Modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        when (kind) {
            FootMarkKind.LYRICS -> {
                drawRoundRect(
                    ink,
                    androidx.compose.ui.geometry.Offset(0f, h * 0.06f),
                    androidx.compose.ui.geometry.Size(w, h * 0.64f),
                    androidx.compose.ui.geometry.CornerRadius(w * 0.20f),
                )
                drawRoundRect(
                    page,
                    androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.26f),
                    androidx.compose.ui.geometry.Size(w * 0.64f, h * 0.10f),
                    androidx.compose.ui.geometry.CornerRadius(h * 0.05f),
                )
                drawRoundRect(
                    page,
                    androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.44f),
                    androidx.compose.ui.geometry.Size(w * 0.42f, h * 0.10f),
                    androidx.compose.ui.geometry.CornerRadius(h * 0.05f),
                )
                val tail = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.24f, h * 0.68f)
                    lineTo(w * 0.54f, h * 0.68f)
                    lineTo(w * 0.24f, h * 0.96f)
                    close()
                }
                drawPath(tail, ink)
            }
            FootMarkKind.QUEUE -> {
                for (i in 0..2) {
                    drawRoundRect(
                        ink,
                        androidx.compose.ui.geometry.Offset(0f, h * (0.14f + i * 0.27f)),
                        androidx.compose.ui.geometry.Size(w * (1f - i * 0.20f), h * 0.15f),
                        androidx.compose.ui.geometry.CornerRadius(h * 0.075f),
                    )
                }
            }
            FootMarkKind.MORE -> {
                for (i in 0..2) {
                    drawCircle(
                        ink,
                        w * 0.10f,
                        androidx.compose.ui.geometry.Offset(w * (0.18f + i * 0.32f), h * 0.5f),
                    )
                }
            }
        }
    }
}

/** Like, words, up next, more: four marks, evenly spaced, no boxes. */
@Composable
internal fun FaceFoot(
    state: PlayerFaceState,
    ink: Color,
    page: Color = Color.Black,
    // Which marks a face carries. The sleeve and Oris drop the lyrics mark because the lyric line
    // itself is the way in, and Oris drops the more mark because that face has no three dots on it.
    lyrics: Boolean = true,
    more: Boolean = true,
    markSize: Int = 26,
    spacing: Dp = 0.dp,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (spacing > 0.dp) Arrangement.spacedBy(spacing) else Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The heart is the app's own pair of marks, filled and outlined, as it was before the
        // rebuild. The burst that answers the tap is the player's, not a second one of ours.
        Press(state.onToggleLike) {
            Image(
                painter = painterResource(
                    if (state.liked) R.drawable.flagship_heart else R.drawable.flagship_heart_outline,
                ),
                contentDescription = if (state.liked) "Liked" else "Like",
                colorFilter = ColorFilter.tint(ink),
                modifier = Modifier.size((markSize + 4).dp),
            )
        }
        // The foot's marks are drawn here rather than borrowed from an outline icon set: at this
        // size an outline glyph next to a filled transport reads as two different hands on the
        // same page, which is what he kept pointing at.
        if (lyrics) Press(state.onOpenLyrics) { FootMark(FootMarkKind.LYRICS, ink, page, markSize) }
        Press(state.onOpenQueue) { FootMark(FootMarkKind.QUEUE, ink, page, markSize) }
        if (more) Press(state.onOpenTray) { FootMark(FootMarkKind.MORE, ink, page, markSize) }
    }
}

/**
 * The cover, arriving on a spring instead of a crossfade. A new song's artwork comes up from
 * slightly small and slightly transparent and lands with the page's own spring, so a skip reads as
 * the page changing rather than a picture being swapped behind glass.
 */
@Composable
internal fun FaceCoverArt(
    url: String?,
    modifier: Modifier,
    title: String?,
    px: Int,
    // A cover is a picture, not a background: a face that draws it as the subject asks for the
    // whole square, never a crop into one corner of it.
    uncropped: Boolean = false,
    // The decoded picture's own size, so a face can build the hero around the shape it is given.
    onSize: ((Int, Int) -> Unit)? = null,
) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(url) {
        if (url == null) return@LaunchedEffect
        // A new song's cover arrives by moving, not by fading: the picture comes up from just under
        // full size on the page's spring, at full opacity the whole way, so the change reads as the
        // cover being replaced rather than one picture dissolving into another.
        scale.snapTo(0.88f)
        scale.animateTo(1f, PlayerMotion.PageSwitch)
    }
    Artwork(
        url,
        modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value },
        androidx.compose.ui.graphics.RectangleShape,
        title,
        px = px,
        uncropped = uncropped,
        onSize = onSize,
    )
}

/** The page's own springs, in the unit a slide needs. */
private val SlideSpring = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
    dampingRatio = 0.84f, stiffness = 290f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1),
)
private val SettleSpring = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
    dampingRatio = 0.96f, stiffness = 340f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1),
)

/**
 * The song's line, on the face.
 *
 * It is the same system the full page uses, at the scale a single line allows: the line arrives
 * from below on the page's own spring while it fades and grows into place, and the line it
 * replaces settles down and dims rather than being cut. A lyric change is the most frequent event
 * on this screen, so it is the one place where a cut reads as a stutter.
 */
@Composable
internal fun FaceLyricLine(
    state: PlayerFaceState,
    ink: Color,
    fontSize: Int = 14,
    // Centred when the face puts the words under the song's name rather than under its controls.
    center: Boolean = false,
) {
    if (state.lyricLines.isEmpty()) return
    val at = state.position() - state.lyricOffsetMs
    val line = state.lyricLines.lastOrNull { (it.timeMs ?: -1L) <= at }?.text?.trim().orEmpty()
    AnimatedContent(
        targetState = line,
        transitionSpec = {
            (slideInVertically(SlideSpring) { h -> h / 2 }
                + fadeIn(PlayerMotion.PageSwitch)
                + scaleIn(PlayerMotion.PageSwitch, initialScale = 0.94f))
                .togetherWith(
                    slideOutVertically(SettleSpring) { h -> -h / 3 }
                        + fadeOut(PlayerMotion.PageClose)
                        + scaleOut(PlayerMotion.PageClose, targetScale = 0.97f),
                )
        },
        label = "face lyric",
    ) { t ->
        Text(
            t,
            color = ink.copy(alpha = 0.86f),
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Medium,
            // Two lines before it truncates: a real lyric is longer than a test string, and at
            // this size a long line has to be allowed to break rather than be cut mid-phrase.
            maxLines = if (center) 2 else 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (center) TextAlign.Center else TextAlign.Start,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The phone's volume, on the face.
 *
 * One switch for every face: off unless he turns it on, and when it is on it is the same bar in
 * the same place whatever the face looks like. The speaker is the grip that drags it up or down the
 * page, and the fader keeps horizontal drags, so the two gestures never fight over a finger.
 */
@Composable
internal fun FaceVolumeBar(
    screenHeight: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
    ink: Color = Color.White,
) {
    val settings = com.orismusic.client.settings.PlayerSettings
    val hPx = with(androidx.compose.ui.platform.LocalDensity.current) { screenHeight.toPx() }
    Row(
        modifier
            .offset(y = screenHeight * settings.faceVolumeY - 22.dp)
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp)
                .pointerInput(hPx) {
                    detectVerticalDragGestures { _, dy ->
                        settings.faceVolumeY = (settings.faceVolumeY + dy / hPx).coerceIn(0.86f, 0.975f)
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { settings.save() }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.VolumeUp,
                contentDescription = "Move the volume bar",
                tint = ink.copy(alpha = 0.50f),
                modifier = Modifier.size(14.dp),
            )
        }
        com.orismusic.client.ui.player.HorizontalVolumeSlider(Modifier.weight(1f))
    }
}
