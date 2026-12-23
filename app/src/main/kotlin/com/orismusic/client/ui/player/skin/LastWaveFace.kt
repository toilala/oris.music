/*
 * Oris is free software under the GPL-3.0. This face is a copy of LastWave's now-playing screen,
 * reproduced from its source so the arrangement is theirs and not mine:
 *   LastWave (GPL-3.0), app/src/main/java/com/lastwave/app/ui/player/FullPlayer.kt (the
 *   NOW_PLAYING column: a cover that fills the top of the page and melts into it, the 44dp header
 *   circles, the left-aligned title over the artist with like and lyrics at the right of that row,
 *   the seek under it, then the transport), PlayerControls.kt (MainControls: 58dp side circles at
 *   14% ink, 16dp apart, a 60dp play plate whose corner is 18dp playing and 30dp paused, and
 *   PlayerUtilityControls, the 58dp segmented pill below them), PlayerSeekBar.kt (the line, the
 *   times under it, elapsed left and the time left right), WavySeekBar.kt (the three-lobed wave
 *   with its envelope and round thumb) and PlayerSeekBar.kt's capsule thumb for the exact option.
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.settings.LastWaveButtons
import com.orismusic.client.settings.LastWaveSeek
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.SeekThumb
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.player.next
import com.orismusic.client.ui.player.pause
import com.orismusic.client.ui.player.play
import com.orismusic.client.ui.player.previous

private val LwPage = Color(0xFF0B0B0D)
private val LwInk = Color.White

/** LastWave's now-playing screen, copied: its hero cover, its header, its seek, its transport. */
@Composable
fun LastWaveFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(LwPage).facePull(state)) {
        // Their hero: the cover fills the top of the page and fades into it before the controls.
        if (state.previewArt != null) {
            Image(
                bitmap = state.previewArt,
                contentDescription = state.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else if (state.artUrl != null) {
            AsyncImage(
                model = state.artUrl,
                contentDescription = state.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.30f to Color.Transparent,
                    0.55f to LwPage.copy(alpha = 0.92f),
                    0.72f to LwPage,
                ),
            ),
        )

        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(20.dp))
            LwHeader(state)
            Spacer(Modifier.weight(1f))
            LwTitle(state)
            Spacer(Modifier.height(10.dp))
            LwSeek(state)
            Spacer(Modifier.height(2.dp))
            LwTimes(state)
            Spacer(Modifier.height(6.dp))
            LwTransport(state)
            Spacer(Modifier.height(14.dp))
            LwUtility(state)
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Their header: the 44dp circles at either end and the two lines between them. */
@Composable
private fun LwHeader(state: PlayerFaceState) {
    Row(
        Modifier.fillMaxWidth().height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(LwInk.copy(alpha = 0.14f))
                .pressClickable({ state.onCollapse() }, 0.9f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.ExpandMore,
                "Minimise the player",
                tint = LwInk.copy(alpha = 0.94f),
                modifier = Modifier.size(26.dp),
            )
        }
        Column(
            Modifier.weight(1f).padding(horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "NOW PLAYING",
                color = LwInk.copy(alpha = 0.95f),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.album?.takeIf { it.isNotBlank() } ?: "Oris",
                color = LwInk.copy(alpha = 0.70f),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(LwInk.copy(alpha = 0.14f))
                .pressClickable({ state.onOpenTray() }, 0.9f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.MoreVert,
                "Song options",
                tint = LwInk.copy(alpha = 0.94f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Their title block: extra-bold title over the artist, both left, with like and lyrics beside. */
@Composable
private fun LwTitle(state: PlayerFaceState) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                state.title,
                color = LwInk,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.35).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                state.artist,
                color = LwInk.copy(alpha = 0.72f),
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().then(Modifier.artistTap(state)),
            )
        }
        Spacer(Modifier.width(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                    if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (state.liked) "Unlike" else "Like",
                    tint = if (state.liked) LwInk else LwInk.copy(alpha = 0.82f),
                    modifier = Modifier.size(24.dp).then(state.likeTargetModifier)
                        .pressClickable({ state.onToggleLike() }, 0.9f),
                )
            }
            Box(
                Modifier.size(46.dp).clip(CircleShape).background(LwInk.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.FormatQuote,
                    "Lyrics",
                    tint = LwInk.copy(alpha = 0.90f),
                    modifier = Modifier.size(24.dp).pressClickable({ state.onOpenLyrics() }, 0.9f),
                )
            }
        }
    }
}

/** Their seek: our line, or their wave, both scrubbed the same way. */
@Composable
private fun LwSeek(state: PlayerFaceState) {
    val duration = state.duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    val resting = if (PlayerSettings.seekThumb == SeekThumb.Always) 9f else 0f
    val thumb by animateFloatAsState(
        targetValue = if (scrub != null) 11f else resting,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 1200f),
        label = "lwThumb",
    )
    val wave = PlayerSettings.lastWaveSeek == LastWaveSeek.Wave
    Box(
        Modifier.fillMaxWidth().height(44.dp)
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { at -> scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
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
            // Drawn in the draw phase, so the playhead moves without a recomposition.
            val fraction = scrub ?: (state.position().toFloat() / duration).coerceIn(0f, 1f)
            if (wave) drawLastWaveWave(fraction, LwInk) else drawLastWaveLine(fraction, LwInk, thumb)
        }
    }
}

/** One line at the weight he picked: the played part in ink, the rest a whisper of it. */
private fun DrawScope.drawLastWaveLine(fraction: Float, ink: Color, thumb: Float) {
    val middle = size.height / 2f
    val thickness = PlayerSettings.seekWeight.weightDp * density
    val radius = thickness / 2f
    drawRoundRect(
        ink.copy(alpha = 0.16f),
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
    if (thumb > 0.5f) {
        val t = thumb.dp.toPx()
        drawRoundRect(
            ink,
            topLeft = Offset(
                (size.width * fraction - t / 2f).coerceIn(0f, size.width - t),
                middle - t / 2f,
            ),
            size = Size(t, t),
            cornerRadius = CornerRadius(t / 2f),
        )
    }
}

/** Their wave: three lobes over the played part, flattened at both ends, with a round thumb. */
private fun DrawScope.drawLastWaveWave(fraction: Float, ink: Color) {
    val width = size.width
    val centerY = size.height / 2f + 7.dp.toPx()
    val thumbX = (fraction.coerceIn(0f, 1f) * width).coerceIn(0f, width)
    val trackPx = 4.5.dp.toPx()
    val half = trackPx / 2f
    val topY = centerY - half
    drawLine(ink.copy(alpha = 0.24f), Offset(0f, centerY), Offset(width, centerY), trackPx, StrokeCap.Round)
    if (thumbX > 0f) {
        val transition = minOf(44.dp.toPx(), thumbX * 0.48f)
        val inverse = if (transition > 0f) 1f / transition else 0f
        val step = 1.5.dp.toPx()
        fun smootherstep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return c * c * c * (c * (c * 6f - 15f) + 10f)
        }
        fun contour(wavelengthDp: Float, amplitudeDp: Float, phase: Float): Path {
            val amplitude = amplitudeDp.dp.toPx()
            val k = (2 * kotlin.math.PI / wavelengthDp.dp.toPx()).toFloat()
            val path = Path()
            path.moveTo(0f, topY)
            var x = 0f
            while (x < thumbX) {
                val envelope = if (inverse > 0f) {
                    smootherstep(x * inverse) * smootherstep((thumbX - x) * inverse)
                } else {
                    1f
                }
                path.lineTo(x, topY - (0.5f + 0.5f * kotlin.math.sin(x * k - phase)) * amplitude * envelope)
                x += step
            }
            path.lineTo(thumbX, topY)
            return path
        }
        clipRect(left = -half, right = thumbX + half) {
            drawPath(
                contour(160f, 13f, 2.2f),
                ink.copy(alpha = 0.40f),
                style = Stroke(1.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                contour(125f, 10f, 1.2f),
                ink.copy(alpha = 0.68f),
                style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                contour(95f, 7.5f, 0f),
                ink.copy(alpha = 0.95f),
                style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(ink, Offset(0f, centerY), Offset(thumbX, centerY), trackPx, StrokeCap.Round)
        }
    }
    val thumbRadius = 7.5.dp.toPx()
    val center = Offset(thumbX, centerY)
    drawCircle(ink.copy(alpha = 0.35f), thumbRadius + 3.5.dp.toPx(), center)
    drawCircle(ink, thumbRadius, center)
    drawCircle(ink.copy(alpha = 0.55f), thumbRadius, center, style = Stroke(1.2.dp.toPx()))
}

/** Their times: elapsed at the left, the time left at the right, ticking while it plays. */
@Composable
private fun LwTimes(state: PlayerFaceState) {
    var elapsed by remember { mutableLongStateOf(state.position()) }
    LaunchedEffect(state.playing, state.title) {
        while (true) {
            elapsed = state.position()
            kotlinx.coroutines.delay(if (state.playing) 500L else 1000L)
        }
    }
    val duration = state.duration.coerceAtLeast(0L)
    val shown = elapsed.coerceIn(0L, if (duration > 0L) duration else Long.MAX_VALUE)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            lwTime(shown),
            color = LwInk.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
        )
        Text(
            if (duration > 0L) "\u2212" + lwTime((duration - shown).coerceAtLeast(0L)) else "--:--",
            color = LwInk.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
        )
    }
}

private fun lwTime(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    return "%d:%02d".format(total / 60, total % 60)
}

/** Their transport: the two side circles and the play plate between them. */
@Composable
private fun LwTransport(state: PlayerFaceState) {
    val theirs = PlayerSettings.lastWaveButtons == LastWaveButtons.Theirs
    val side = if (theirs) 54.dp else 58.dp
    val gap = if (theirs) 18.dp else 16.dp
    val plateHeight = if (theirs) 56.dp else 60.dp
    val sideGlyph = if (theirs) 28.dp else 31.dp
    val corner by animateDpAsState(if (state.playing) 18.dp else 30.dp, label = "lwPlate")
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val plateWidth = (maxWidth - side * 2 - gap * 2).coerceIn(112.dp, 188.dp)
        Row(
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(side).clip(CircleShape).background(LwInk.copy(alpha = 0.14f))
                    .pressClickable({ state.onPrevious() }, 0.92f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (theirs) Icons.Rounded.SkipPrevious else PlayerSettings.skipGlyph.previous(),
                    "Previous",
                    tint = LwInk,
                    modifier = Modifier.size(sideGlyph),
                )
            }
            Box(
                Modifier.width(plateWidth).height(plateHeight)
                    .clip(RoundedCornerShape(corner)).background(LwInk)
                    .pressClickable({ state.onPlayPause() }, 0.92f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (theirs) {
                        if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow
                    } else {
                        if (state.playing) PlayerSettings.playGlyph.pause() else PlayerSettings.playGlyph.play()
                    },
                    if (state.playing) "Pause" else "Play",
                    tint = Color(0xFF14110F),
                    modifier = Modifier.size(30.dp),
                )
            }
            Box(
                Modifier.size(side).clip(CircleShape).background(LwInk.copy(alpha = 0.14f))
                    .pressClickable({ state.onNext() }, 0.92f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (theirs) Icons.Rounded.SkipNext else PlayerSettings.skipGlyph.next(),
                    "Next",
                    tint = LwInk,
                    modifier = Modifier.size(sideGlyph),
                )
            }
        }
    }
}

/** Their utility pill: the three segments under the transport, in its own corner shapes. */
@Composable
private fun LwUtility(state: PlayerFaceState) {
    Row(
        Modifier.fillMaxWidth().height(58.dp).clip(CircleShape).background(LwInk.copy(alpha = 0.06f))
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LwSegment(
            icon = Icons.Rounded.QueueMusic,
            label = "Queue",
            shape = RoundedCornerShape(
                topStart = CornerSize(50), bottomStart = CornerSize(50),
                topEnd = CornerSize(8.dp), bottomEnd = CornerSize(8.dp),
            ),
            active = state.queueOpen,
            onClick = { state.onOpenQueue() },
        )
        LwSegment(
            icon = Icons.Rounded.Radio,
            label = "Radio",
            shape = RoundedCornerShape(8.dp),
            active = false,
            onClick = { state.onStartRadio() },
        )
        LwSegment(
            icon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                Icons.Rounded.RepeatOne
            } else {
                Icons.Rounded.Repeat
            },
            label = "Repeat",
            shape = RoundedCornerShape(
                topStart = CornerSize(8.dp), bottomStart = CornerSize(8.dp),
                topEnd = CornerSize(50), bottomEnd = CornerSize(50),
            ),
            active = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF,
            onClick = { state.onRepeat() },
        )
    }
}

@Composable
private fun RowScope.LwSegment(
    icon: ImageVector,
    label: String,
    shape: Shape,
    active: Boolean,
    onClick: () -> Unit,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clip(shape)
            .background(LwInk.copy(alpha = if (active) 0.24f else 0.14f))
            .pressClickable(onClick, 0.92f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            label,
            tint = LwInk.copy(alpha = if (active) 1f else 0.82f),
            modifier = Modifier.size(20.dp),
        )
    }
}
