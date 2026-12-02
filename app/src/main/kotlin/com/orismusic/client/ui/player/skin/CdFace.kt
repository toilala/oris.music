package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.rememberReducedMotion
import com.orismusic.client.utils.formatTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

private val Deck = Color(0xFF101014)
private val Tray = Color(0xFF1B1B22)
private val TrayEdge = Color(0xFF2E2E38)
private val DiscSilver = Color(0xFFD9DBE0)
private val DiscHub = Color(0xFFB9BDC6)
private val LaserRed = Color(0xFFE5484D)
private val PanelInk = Color(0xFFEDECE8)

// The disc's spin: a CD reads from the hub outward, so the disc turns fast.
private const val SpinDegPerMs = 0.55f
// One full turn of the finger jogs forty five seconds of music.
private const val MsPerDeg = 45_000f / 360f

/**
 * CD: the face is a deck with its tray open. The disc spins while the music plays and the
 * laser rides from the hub to the rim with the song. Grab the disc and turn it to jog the
 * track, flick it and it free-spins through the music, tap it to stop the deck. A new disc
 * drops in when the song changes.
 */
@Composable
fun CdFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { withFrameNanos { tick.longValue = it } }
    }
    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    // The hand on the disc: a visual offset from the playhead's angle, sprung back on release.
    val spinOffset = remember { androidx.compose.animation.core.Animatable(0f) }
    val scrubMs = remember { mutableLongStateOf(-1L) }
    val discHeld = remember { mutableStateOf(false) }

    // A new song: the old disc lifts out and the new one drops in.
    val trayLift = remember { Animatable(0f) }
    LaunchedEffect(state.title, state.artist) {
        if (reducedMotion) return@LaunchedEffect
        trayLift.animateTo(-0.55f, tween(260))
        trayLift.snapTo(0.65f)
        trayLift.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 300f))
    }

    Box(modifier.fillMaxSize().background(Deck)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", tint = PanelInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = PanelInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.4f))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(3.4f), Alignment.Center) {
                val trayWidth = maxWidth * 0.96f
                val discDp = maxWidth * 0.78f

                Box(Modifier.size(trayWidth, discDp * 1.08f), Alignment.TopCenter) {
                    // The tray slab the disc rides in.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Tray)
                            .drawBehind {
                                drawRoundRect(
                                    TrayEdge, style = Stroke(1.5.dp.toPx()),
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                                )
                            },
                    )

                    // The disc, turning with the playhead plus whatever spin the hand added.
                    Box(
                        Modifier
                            .padding(top = discDp * 0.04f)
                            .size(discDp)
                            .graphicsLayer {
                                translationY = trayLift.value * size.height
                                tick.longValue
                                rotationZ = state.position() * SpinDegPerMs + spinOffset.value
                            }
                            .drawBehind {
                                val r = size.minDimension / 2f
                                drawCircle(Color.Black.copy(alpha = 0.35f), r * 1.01f, Offset(center.x, center.y + 3.dp.toPx()))
                                drawCircle(DiscSilver, r)
                                // The pressed tracks: faint rings between the hub and the rim.
                                var tr = r * 0.30f
                                while (tr < r * 0.97f) {
                                    drawCircle(Color(0xFF9FA3AC).copy(alpha = 0.35f), tr, center, style = Stroke(0.8f))
                                    tr += 3.2.dp.toPx()
                                }
                                // The rainbow sheen that sweeps as the disc turns.
                                drawCircle(
                                    Brush.sweepGradient(
                                        0f to Color.Transparent,
                                        0.18f to Color(0x33FFFFFF),
                                        0.36f to Color(0x2EA7F3FF),
                                        0.52f to Color(0x2EFFD1F7),
                                        0.70f to Color(0x33FFF7C2),
                                        0.88f to Color(0x24FFFFFF),
                                        1f to Color.Transparent,
                                    ),
                                    r,
                                )
                                drawCircle(Color(0xFFF4F5F7).copy(alpha = 0.5f), r, center, style = Stroke(1.6.dp.toPx()))
                                // The hub and the hole.
                                drawCircle(DiscHub, r * 0.21f)
                                drawCircle(Color(0xFF8A8E98), r * 0.21f, center, style = Stroke(1.dp.toPx()))
                                drawCircle(Deck, r * 0.12f)
                                // The laser: it reads from the hub outward as the song plays.
                                secondTick.longValue
                                val progress = if (scrubMs.longValue >= 0L && state.duration > 0) {
                                    scrubMs.longValue.toFloat() / state.duration
                                } else if (state.duration > 0) {
                                    (state.position().toFloat() / state.duration).coerceIn(0f, 1f)
                                } else 0f
                                val readR = r * (0.24f + 0.72f * progress)
                                val beamAngle = Math.toRadians(100.0)
                                val beam = Offset(center.x + (cos(beamAngle) * readR).toFloat(), center.y + (sin(beamAngle) * readR).toFloat())
                                drawCircle(LaserRed.copy(alpha = 0.25f), 9.dp.toPx(), beam)
                                drawCircle(LaserRed, 3.dp.toPx(), beam)
                            },
                    ) {
                        // Grab the disc to jog, flick it to free-spin, tap it to stop the deck.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .pointerInput(state.duration) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        if (state.duration <= 0) {
                                            state.onPlayPause()
                                            return@awaitEachGesture
                                        }
                                        down.consume()
                                        discHeld.value = true
                                        scope.launch { spinOffset.stop() }
                                        if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        val cx = size.width / 2f
                                        val cy = size.height / 2f
                                        val startMs = state.position()
                                        val startAngle = degreesOf(down.position, cx, cy)
                                        scrubMs.longValue = startMs
                                        var vel = 0f
                                        var lastAngle = startAngle
                                        var lastT = down.uptimeMillis
                                        var moved = false
                                        var lastTickSecond = startMs / 10_000L
                                        drag(down.id) { change ->
                                            change.consume()
                                            val a = degreesOf(change.position, cx, cy)
                                            var d = a - lastAngle
                                            if (d > 180f) d -= 360f
                                            if (d < -180f) d += 360f
                                            val dt = (change.uptimeMillis - lastT).coerceAtLeast(1L)
                                            vel = 0.75f * vel + 0.25f * (d / dt)
                                            lastAngle = a
                                            lastT = change.uptimeMillis
                                            if (abs(a - startAngle) > 1.5f) moved = true
                                            if (moved) {
                                                val ms = (scrubMs.longValue + d * MsPerDeg).toLong().coerceIn(0L, state.duration)
                                                scrubMs.longValue = ms
                                                scope.launch { spinOffset.snapTo(spinOffset.value + d) }
                                                val tenSeconds = ms / 10_000L
                                                if (tenSeconds != lastTickSecond) {
                                                    if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                    lastTickSecond = tenSeconds
                                                }
                                            }
                                        }
                                        discHeld.value = false
                                        if (!moved) {
                                            // A plain tap: stop the deck.
                                            scrubMs.longValue = -1L
                                            state.onPlayPause()
                                            return@awaitEachGesture
                                        }
                                        state.onSeekTo(scrubMs.longValue.coerceIn(0L, state.duration))
                                        // A flick keeps jogging with friction until it dies or is caught.
                                        val flick = vel
                                        scope.launch {
                                            var v = flick
                                            if (abs(v) > 0.25f) {
                                                var lastFrame = withFrameNanos { it }
                                                while (abs(v) > 0.06f && !discHeld.value) {
                                                    val now = withFrameNanos { it }
                                                    val dtMs = (now - lastFrame) / 1_000_000f
                                                    lastFrame = now
                                                    v *= 0.94f.pow(dtMs / 16f)
                                                    val ms = (scrubMs.longValue + v * dtMs * MsPerDeg).toLong().coerceIn(0L, state.duration)
                                                    scrubMs.longValue = ms
                                                    spinOffset.snapTo(spinOffset.value + v * dtMs)
                                                }
                                                if (!discHeld.value) {
                                                    state.onSeekTo(scrubMs.longValue.coerceIn(0L, state.duration))
                                                }
                                            }
                                            if (!discHeld.value) scrubMs.longValue = -1L
                                            // The disc settles back onto the playhead's angle.
                                            spinOffset.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 200f))
                                        }
                                    }
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.weight(0.35f))

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = PanelInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(state.artist, style = MaterialTheme.typography.bodyMedium,
                    color = PanelInk.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            Spacer(Modifier.height(10.dp))

            secondTick.longValue
            val railDrag = remember { mutableStateOf(-1f) }
            val durationMs = state.duration.coerceAtLeast(1L)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(if (railDrag.value >= 0f) (railDrag.value * durationMs).toLong()
                    else if (scrubMs.longValue >= 0L) scrubMs.longValue else state.position()),
                    style = MaterialTheme.typography.labelMedium, color = PanelInk.copy(alpha = 0.45f), letterSpacing = 1.sp)
                Spacer(Modifier.size(12.dp))
                // The laser's rail: the deck's seek, a dot of red riding a dark track.
                LaserRail(
                    fraction = {
                        if (railDrag.value >= 0f) railDrag.value
                        else (state.position().toFloat() / durationMs).coerceIn(0f, 1f)
                    },
                    onDragTo = { frac, done ->
                        railDrag.value = frac
                        if (done) {
                            if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            state.onSeekTo((frac * durationMs).toLong())
                            railDrag.value = -1f
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(12.dp))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium,
                    color = PanelInk.copy(alpha = 0.45f), letterSpacing = 1.sp)
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                DeckKey("PREV", state.onPrevious, Modifier.weight(1f))
                Spacer(Modifier.size(10.dp))
                DeckKey(if (state.playing) "PAUSE" else "PLAY", state.onPlayPause, Modifier.weight(1.3f), accent = state.playing)
                Spacer(Modifier.size(10.dp))
                DeckKey("NEXT", state.onNext, Modifier.weight(1f))
                Spacer(Modifier.size(10.dp))
                DeckKey("EJECT", state.onOpenQueue, Modifier.weight(1f))
            }

            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Text("SAVE", style = MaterialTheme.typography.labelSmall,
                    color = if (state.liked) LaserRed else PanelInk.copy(alpha = 0.45f), letterSpacing = 3.sp,
                    modifier = Modifier.pressClickable(state.onToggleLike, 0.92f).padding(horizontal = 14.dp, vertical = 8.dp))
                Spacer(Modifier.size(18.dp))
                Text("WORDS", style = MaterialTheme.typography.labelSmall, color = PanelInk.copy(alpha = 0.45f), letterSpacing = 3.sp,
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(horizontal = 14.dp, vertical = 8.dp))
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}


@Composable
private fun DeckKey(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, accent: Boolean = false) {
    Box(
        modifier
            .pressClickable(onClick, 0.9f)
            .clip(RoundedCornerShape(5.dp))
            .background(if (accent) LaserRed.copy(alpha = 0.18f) else PanelInk.copy(alpha = 0.07f))
            .border(1.dp, if (accent) LaserRed.copy(alpha = 0.45f) else TrayEdge, RoundedCornerShape(5.dp))
            .padding(vertical = 11.dp),
        Alignment.Center,
    ) {
        Crossfade(targetState = label, label = "key") { text ->
            Text(text, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                color = if (accent) LaserRed else PanelInk.copy(alpha = 0.8f), letterSpacing = 2.sp)
        }
    }
}

@Composable
private fun LaserRail(fraction: () -> Float, onDragTo: (Float, Boolean) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(28.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onDragTo((down.position.x / size.width).coerceIn(0f, 1f), false)
                    drag(down.id) { change ->
                        change.consume()
                        onDragTo((change.position.x / size.width).coerceIn(0f, 1f), false)
                    }
                    onDragTo(fraction(), true)
                }
            }
            .drawBehind {
                val cy = size.height / 2f
                drawLine(TrayEdge, Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                val fx = fraction().coerceIn(0f, 1f) * size.width
                drawLine(LaserRed.copy(alpha = 0.55f), Offset(0f, cy), Offset(fx, cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(LaserRed.copy(alpha = 0.30f), radius = 7.dp.toPx(), center = Offset(fx, cy))
                drawCircle(LaserRed, radius = 3.dp.toPx(), center = Offset(fx, cy))
            },
    )
}

private fun degreesOf(point: Offset, cx: Float, cy: Float): Float =
    Math.toDegrees(atan2(point.y - cy, point.x - cx).toDouble()).toFloat()
