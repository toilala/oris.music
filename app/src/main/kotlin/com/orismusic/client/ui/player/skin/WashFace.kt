package com.orismusic.client.ui.player.skin

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.orismusic.client.playback.SleepTimer
import com.orismusic.client.settings.PlaybackPreferences
import com.orismusic.client.ui.theme.DisplayHeavy
import kotlinx.coroutines.delay

/**
 * The wash face: the cover's own colour is the whole page, the cover sits full bleed at the top
 * of it, and the controls read on that colour in ink picked from its brightness.
 *
 * Every number here is measured off the reference frame (944 by 2048) and carried as a fraction
 * of the screen, so the face keeps its proportions on any phone:
 *
 *   handle centre 8.9%      cover 0 to 47%          caption centre 50.8%
 *   artist 57.3%            title 59.9%             seek 64.2%
 *   times 66.4%             transport centre 78.8%  capsule 89.8 to 97.3%
 *
 *   text inset 7.9% of width   transport 9.3%   capsule 8.3%
 *   circle 19.1% of width      pill 40.6% wide, same height, gaps 1.7%
 *   capsule height 16.1% of width
 */

private val InkDark = Color(0xFF15180F)
private val InkLight = Color(0xFFF8F8F1)
private val Cream = Color(0xFFF7F1E3)
private val Night = Color(0xFF08110F)

private class Wash(val page: Color, val accent: Color, val ink: Color)

@Composable
fun WashFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val wash = rememberWash(state.artUrl, state.previewArt, dark)
    val ink = wash.ink
    val context = LocalContext.current
    val prefs = remember { PlaybackPreferences(context) }
    var speed by remember { mutableStateOf(prefs.playbackSpeed) }
    var speedMenu by remember { mutableStateOf(false) }
    var sleepMenu by remember { mutableStateOf(false) }
    val timerEnd by SleepTimer.endsAt.collectAsState()

    BoxWithConstraints(modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth
        val textInset = w * 0.079f
        val circle = w * 0.191f
        val pillWidth = w * 0.406f
        val pillGap = w * 0.017f

        Box(Modifier.fillMaxSize().background(wash.page))

        // The cover: full bleed, its own bottom edge landing on the page as a hard edge.
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(h * 0.47f),
        ) {
            FaceArtwork(state, RectangleShape, Modifier.fillMaxSize(), crop = true)
        }

        // The handle: drag it down or tap it to close.
        var pulled by remember { mutableFloatStateOf(0f) }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = h * 0.0886f - 18.dp)
                .size(80.dp, 36.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (pulled > 60.dp.toPx()) state.onCollapse()
                            pulled = 0f
                        },
                        onDragCancel = { pulled = 0f },
                    ) { _, dy -> pulled += dy }
                }
                .pointerInput(Unit) { detectTapGestures { state.onCollapse() } },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.width(w * 0.142f).height(4.dp).clip(CircleShape).background(ink.copy(alpha = 0.45f)))
        }

        // One centred caption line under the cover: the album, when the song has one.
        val caption = state.album?.takeIf { it.isNotBlank() }
        if (caption != null) {
            Box(
                Modifier.align(Alignment.TopCenter).offset(y = h * 0.508f - 11.dp)
                    .fillMaxWidth().padding(horizontal = textInset).height(22.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    caption,
                    color = ink.copy(alpha = 0.56f),
                    fontSize = 16.sp,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Artist above, the title and its menu on one row, both on the left inset.
        Box(
            Modifier.align(Alignment.TopStart).offset(y = h * 0.573f - 10.dp)
                .fillMaxWidth().padding(horizontal = textInset).height(20.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                state.artist,
                color = ink.copy(alpha = 0.62f),
                fontSize = 13.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.3.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            Modifier.align(Alignment.TopStart).offset(y = h * 0.599f - 15.dp)
                .fillMaxWidth().padding(start = textInset, end = textInset - 8.dp).height(30.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                state.title,
                color = ink,
                fontFamily = DisplayHeavy,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Box(
                Modifier.size(34.dp).clip(CircleShape).clickable { state.onOpenTray() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MoreVert, "Song menu", tint = ink.copy(alpha = 0.9f), modifier = Modifier.size(20.dp))
            }
        }

        WashSeek(
            state, ink,
            Modifier.align(Alignment.TopStart).offset(y = h * 0.642f - 12.dp)
                .fillMaxWidth().padding(horizontal = textInset).height(24.dp),
        )
        WashTimes(
            state, ink,
            Modifier.align(Alignment.TopStart).offset(y = h * 0.664f - 8.dp)
                .fillMaxWidth().padding(horizontal = textInset).height(16.dp),
        )

        // Previous, the play/pause pill, next: the pill is the one lit thing on the page.
        Row(
            Modifier.align(Alignment.TopCenter).offset(y = h * 0.7875f - circle / 2).width(w * 0.82f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WashRound(
                icon = Icons.Rounded.SkipPrevious, label = "Previous", ink = ink,
                size = circle, enabled = state.canPrevious,
            ) { state.onPrevious() }
            Spacer(Modifier.width(pillGap))
            Box(
                Modifier.width(pillWidth).height(circle).clip(CircleShape).background(wash.accent)
                    .clickable { state.onPlayPause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (state.playing) "Pause" else "Play",
                    tint = Color(0xFF12140E),
                    modifier = Modifier.size(circle * 0.42f),
                )
            }
            Spacer(Modifier.width(pillGap))
            WashRound(
                icon = Icons.Rounded.SkipNext, label = "Next", ink = ink,
                size = circle, enabled = state.canNext,
            ) { state.onNext() }
        }

        // The capsule: five controls, every one of them doing its own job.
        Row(
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding()
                .fillMaxWidth().padding(horizontal = w * 0.083f).height(w * 0.161f)
                .clip(RoundedCornerShape(w * 0.0805f)).background(ink.copy(alpha = 0.13f)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.weight(1f).fillMaxSize()) {
                Box(Modifier.fillMaxSize().clickable { speedMenu = true }, contentAlignment = Alignment.Center) {
                    Text(
                        speedLabel(speed), color = ink.copy(alpha = 0.92f),
                        fontSize = 13.sp, fontWeight = FontWeight.Medium,
                    )
                }
                DropdownMenu(speedMenu, { speedMenu = false }) {
                    PlaybackPreferences.SPEEDS.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(speedLabel(option)) },
                            onClick = {
                                speed = option
                                prefs.playbackSpeed = option
                                state.player?.setPlaybackSpeed(option)
                                speedMenu = false
                            },
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxSize().clickable { state.onOpenLyrics() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.FormatQuote, "Lyrics", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(w * 0.056f))
            }
            Box(Modifier.weight(1f).fillMaxSize().clickable { state.onStartRadio() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Radio, "Radio", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(w * 0.056f))
            }
            Box(Modifier.weight(1f).fillMaxSize().clickable { state.onOpenQueue() }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.QueueMusic, "Queue", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(w * 0.056f))
            }
            Box(Modifier.weight(1f).fillMaxSize()) {
                Box(
                    Modifier.fillMaxSize().clickable { sleepMenu = true },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Bedtime, "Sleep timer",
                        tint = ink.copy(alpha = if (timerEnd != null) 1f else 0.92f),
                        modifier = Modifier.size(w * 0.056f),
                    )
                }
                DropdownMenu(sleepMenu, { sleepMenu = false }) {
                    if (timerEnd != null) {
                        DropdownMenuItem(
                            text = { Text("Turn off timer") },
                            onClick = { SleepTimer.cancel(); sleepMenu = false },
                        )
                    }
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        DropdownMenuItem(
                            text = { Text("Stop after $minutes min") },
                            onClick = {
                                SleepTimer.start(minutes) { state.player?.pause() }
                                sleepMenu = false
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WashRound(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    ink: Color,
    size: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(ink.copy(alpha = if (enabled) 0.18f else 0.09f))
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon, label,
            tint = ink.copy(alpha = if (enabled) 1f else 0.35f),
            modifier = Modifier.size(size * 0.42f),
        )
    }
}

/** A hairline track with a small round thumb: drag anywhere on it to seek. */
@Composable
private fun WashSeek(state: PlayerFaceState, ink: Color, modifier: Modifier) {
    val duration = state.duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    Box(
        modifier
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { at ->
                        scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        scrub?.let { state.onSeekTo((it * duration).toLong()) }
                        scrub = null
                    },
                    onDragCancel = { scrub = null },
                ) { change, _ ->
                    scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                }
            }
            .pointerInput(duration) {
                detectTapGestures { at ->
                    state.onSeekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * duration).toLong())
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Read in the draw phase, so a moving playhead redraws the line and never recomposes it.
            val fraction = scrub ?: (state.position().toFloat() / duration).coerceIn(0f, 1f)
            val middle = size.height / 2f
            val thickness = 3.dp.toPx()
            val radius = thickness / 2f
            drawRoundRect(
                ink.copy(alpha = 0.28f),
                topLeft = Offset(0f, middle - radius),
                size = Size(size.width, thickness),
                cornerRadius = CornerRadius(radius),
            )
            drawRoundRect(
                ink,
                topLeft = Offset(0f, middle - radius),
                size = Size(size.width * fraction, thickness),
                cornerRadius = CornerRadius(radius),
            )
            drawCircle(ink, radius = 6.dp.toPx(), center = Offset(size.width * fraction, middle))
        }
    }
}

/** Elapsed on the left, what is left on the right, said as a negative: -44:50. */
@Composable
private fun WashTimes(state: PlayerFaceState, ink: Color, modifier: Modifier) {
    var position by remember { mutableLongStateOf(state.position()) }
    LaunchedEffect(state.duration) {
        while (true) {
            position = state.position()
            delay(250)
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(clock(position), color = ink.copy(alpha = 0.62f), fontSize = 12.sp)
        Text("-" + clock((state.duration - position).coerceAtLeast(0L)), color = ink.copy(alpha = 0.62f), fontSize = 12.sp)
    }
}

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    val minutes = total / 60
    val seconds = total % 60
    return if (seconds < 10) "$minutes:0$seconds" else "$minutes:$seconds"
}

private fun speedLabel(speed: Float): String =
    if (speed == speed.toInt().toFloat()) "${speed.toInt()}.0x" else "${speed}x"

/**
 * The page and the pill both come off the cover's own lower half, where the picture's colour
 * actually lives: the page is that colour pushed towards the theme's base, the pill is the same
 * hue carried to full brightness.
 */
@Composable
private fun rememberWash(url: String?, preview: ImageBitmap?, dark: Boolean): Wash {
    val context = LocalContext.current
    val halves by produceState<Pair<Color, Color>?>(null, url) {
        if (url == null) {
            value = null
            return@produceState
        }
        val request = ImageRequest.Builder(context).data(url).size(32, 32).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap: Bitmap? = (result as? SuccessResult)?.image?.toBitmap()
        value = bitmap?.let { topAndBottom(it) }
    }
    val previewHalves = remember(preview) { preview?.let { topAndBottom(it.asAndroidBitmap()) } }
    val cover = (halves ?: previewHalves)?.second
        ?: MaterialTheme.colorScheme.surfaceVariant
    val page = if (dark) lerp(cover, Night, 0.62f) else lerp(cover, Cream, 0.16f)
    val ink = if (luminance(page) > 0.55f) InkDark else InkLight
    val accent = remember(cover, dark) { bright(cover, dark) }
    return Wash(page, accent, ink)
}

private fun luminance(color: Color): Float =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

/** The pill's colour: the cover's hue, light and saturated against a deeper page. */
private fun bright(color: Color, dark: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(
        android.graphics.Color.rgb(
            (color.red * 255f).toInt().coerceIn(0, 255),
            (color.green * 255f).toInt().coerceIn(0, 255),
            (color.blue * 255f).toInt().coerceIn(0, 255),
        ),
        hsv,
    )
    hsv[1] = (hsv[1] * 0.62f).coerceIn(0.20f, 0.60f)
    hsv[2] = if (dark) 0.98f else 1f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Average colour of the top half and of the bottom half, leaning on the saturated pixels. */
private fun topAndBottom(bitmap: Bitmap): Pair<Color, Color> {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return Color.Gray to Color.DarkGray
    val hsv = FloatArray(3)
    fun average(from: Int, to: Int): Color {
        var r = 0.0; var g = 0.0; var b = 0.0; var weight = 0.0
        for (y in from until to) for (x in 0 until w) {
            val p = bitmap.getPixel(x, y)
            android.graphics.Color.colorToHSV(p, hsv)
            val wt = 0.15 + hsv[1] * hsv[2]
            r += android.graphics.Color.red(p) * wt
            g += android.graphics.Color.green(p) * wt
            b += android.graphics.Color.blue(p) * wt
            weight += wt
        }
        if (weight == 0.0) return Color.Gray
        return Color(
            (r / weight).toInt().coerceIn(0, 255),
            (g / weight).toInt().coerceIn(0, 255),
            (b / weight).toInt().coerceIn(0, 255),
        )
    }
    val half = h / 2
    return average(0, half) to average(half, h)
}
