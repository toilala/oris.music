package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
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
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.rememberReducedMotion
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.utils.formatTime
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private val Ink = Color(0xFFF2EFE9)
private val Warm = Color(0xFFE8B4A0)
private val DeepSpace = Color(0xFF0B0B0D)

/**
 * Meridian: the cover hangs in orbit, the progress ring circles it, a satellite dot rides the
 * ring's head. One control row, one quiet icon row, nothing else.
 */
@Composable
fun MeridianFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val reduced = rememberReducedMotion()
    val haptic = LocalHapticFeedback.current

    // A frame tick only while playing, so the ring draws smoothly without recomposing.
    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { withFrameNanos { tick.longValue = it } }
    }

    // The written times need only a second's cadence; the ring gets the frame tick above.
    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    // The cover settles into place when playback resumes.
    val breathe = remember { Animatable(1f) }
    LaunchedEffect(state.playing) {
        if (reduced) return@LaunchedEffect
        if (state.playing) {
            breathe.snapTo(0.975f)
            breathe.animateTo(1f, OrisMotion.pressRelease())
        }
    }

    Box(modifier.fillMaxSize().background(
        Brush.verticalGradient(listOf(Color(0xFF17171C), DeepSpace, DeepSpace)))) {

        // Top bar: fold the player away, or open the tray.
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = Ink.copy(alpha = 0.75f), modifier = Modifier.size(30.dp))
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                Icon(Icons.Rounded.MoreVert, "More", tint = Ink.copy(alpha = 0.75f), modifier = Modifier.size(24.dp))
            }
        }

        Column(Modifier.fillMaxSize().padding(top = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(0.9f))

            // The orbit: ring, cover, satellite. Drag the ring to seek; tap the cover to pause.
            var scrub by remember { mutableStateOf<Float?>(null) }
            BoxWithConstraints(Modifier.fillMaxWidth(0.74f).graphicsLayer {
                scaleX = breathe.value; scaleY = breathe.value
            }) {
                val orbitSide = constraints.maxWidth.toFloat()
                val orbitSideDp = maxWidth
                val ringPad = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
                val ringRadius = orbitSide / 2f - ringPad
                val center = Offset(orbitSide / 2f, orbitSide / 2f)

                fun fractionAt(touch: Offset, side: Float): Float {
                    val c = Offset(side / 2f, side / 2f)
                    val angle = Math.toDegrees(atan2((touch.y - c.y).toDouble(), (touch.x - c.x).toDouble()).toFloat().toDouble()).toFloat()
                    return (((angle + 90f) % 360f + 360f) % 360f) / 360f
                }

                Box(
                    Modifier
                        .size(orbitSideDp)
                        .pointerInput(state.duration) {
                            detectDragGestures(
                                onDragStart = { p -> if (state.duration > 0) scrub = fractionAt(p, orbitSide) },
                                onDrag = { change, _ -> if (scrub != null) { change.consume(); scrub = fractionAt(change.position, orbitSide) } },
                                onDragEnd = {
                                    scrub?.let { f ->
                                        if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        state.onSeekTo((f * state.duration).toLong())
                                    }
                                    scrub = null
                                },
                                onDragCancel = { scrub = null },
                            )
                        }
                        .pointerInput(state.duration) {
                            detectTapGestures { if (scrub == null) state.onPlayPause() }
                        },
                ) {
                    // Ring + satellite, drawn from position() so a smooth ring costs no recomposition.
                    Canvas(Modifier.fillMaxSize()) {
                        tick.longValue
                        val progress = scrub
                            ?: if (state.duration > 0) (state.position().toFloat() / state.duration).coerceIn(0f, 1f) else 0f
                        val stroke = 3.dp.toPx()
                        drawCircle(Ink.copy(alpha = 0.14f), ringRadius, center, style = Stroke(stroke))
                        if (progress > 0.002f) {
                            drawArc(
                                Warm, -90f, progress * 360f, false,
                                topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                                size = androidx.compose.ui.geometry.Size(ringRadius * 2, ringRadius * 2),
                                style = Stroke(stroke * 1.2f, cap = StrokeCap.Round),
                            )
                        }
                        val head = (-90f + progress * 360f) * (Math.PI / 180f).toFloat()
                        val dot = Offset(center.x + cos(head) * ringRadius, center.y + sin(head) * ringRadius)
                        if (com.orismusic.client.settings.PlayerSettings.meridianDot) {
                            val dotColor = if (state.playing) Warm else Ink.copy(alpha = 0.45f)
                            drawCircle(dotColor.copy(alpha = 0.22f), 11.dp.toPx(), dot)
                            drawCircle(dotColor, 4.5.dp.toPx(), dot)
                        }
                    }
                    FaceArtwork(
                        state, CircleShape,
                        Modifier
                            .align(Alignment.Center)
                            .fillMaxSize(0.88f)
                            .shadow(24.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black),
                    )
                }
            }

            // The ring's measure: the times sit right under the orbit, at its exact width.
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(0.74f)) {
                secondTick.longValue
                Text(formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()),
                    style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.5f))
                Spacer(Modifier.weight(1f))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = Ink.copy(alpha = 0.5f))
            }

            Spacer(Modifier.weight(0.5f))

            // Words, set to the ring's width.
            Column(Modifier.fillMaxWidth(0.74f), horizontalAlignment = Alignment.CenterHorizontally) {
                Crossfade(state.title, label = "meridian title") { t ->
                    Text(t, style = MaterialTheme.typography.headlineSmall, color = Ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Crossfade(state.artist, label = "meridian artist") { a ->
                    Text(a, style = MaterialTheme.typography.bodyMedium, color = Ink.copy(alpha = 0.6f),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }

            Spacer(Modifier.weight(1f))

            // Transport: one filled disc, two quiet skips.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(34.dp)) {
                MeridianGhostButton({ state.onPrevious() }) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Ink.copy(alpha = 0.8f), modifier = Modifier.size(30.dp))
                }
                Box(
                    Modifier
                        .size(74.dp)
                        .pressClickable(state.onPlayPause, 0.92f)
                        .clip(CircleShape)
                        .background(Warm),
                    Alignment.Center,
                ) {
                    Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pause" else "Play", tint = DeepSpace, modifier = Modifier.size(34.dp))
                }
                MeridianGhostButton({ state.onNext() }) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = Ink.copy(alpha = 0.8f), modifier = Modifier.size(30.dp))
                }
            }

            Spacer(Modifier.height(22.dp))

            // The quiet row: like, lyrics, queue.
            Row(horizontalArrangement = Arrangement.spacedBy(30.dp), verticalAlignment = Alignment.CenterVertically) {
                MeridianGhostButton(state.onToggleLike) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) Warm else Ink.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
                }
                MeridianGhostButton(state.onOpenLyrics) {
                    Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = Ink.copy(alpha = 0.55f))
                }
                MeridianGhostButton(state.onOpenQueue) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = Ink.copy(alpha = 0.55f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(30.dp))
        }
    }
}

@Composable
private fun MeridianGhostButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(44.dp).pressClickable(onClick, 0.88f), Alignment.Center) { content() }
}
