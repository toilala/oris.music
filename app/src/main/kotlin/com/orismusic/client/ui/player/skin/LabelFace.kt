package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.rememberReducedMotion
import com.orismusic.client.utils.formatTime
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val Shelf = Color(0xFF101012)
private val Vinyl = Color(0xFF161618)
private val LabelPaper = Color(0xFFEDE4D3)
private val LabelInk = Color(0xFF1B1915)
private val LabelRed = Color(0xFFC8452C)
private val ArmMetal = Color(0xFFD8D8DE)
private val ArmMetalDark = Color(0xFF3A3A40)

// The tonearm hangs off the top right corner of the record; these place its pivot in the
// disc box's own fractions and its reach so the needle lands dead centre when asked.
private const val ArmPivotX = 0.90f
private const val ArmPivotY = 0.04f
private const val ArmReach = 0.609f
// The needle's arc across the side: the rim's top edge at the song's start, the label's
// edge at its end. Dragging is clamped to the same arc.
private const val ArmStartDegrees = 179.5f
private const val ArmEndDegrees = 152.2f

private fun armAngleFor(positionMs: Long, durationMs: Long): Float =
    if (durationMs <= 0L) ArmStartDegrees
    else ArmStartDegrees - (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) * (ArmStartDegrees - ArmEndDegrees)

private fun armMsFor(angleDeg: Float, durationMs: Long): Long =
    (((ArmStartDegrees - angleDeg) / (ArmStartDegrees - ArmEndDegrees)).coerceIn(0f, 1f) * durationMs).toLong()

/**
 * Label: the whole face is the record. The vinyl fills the face and turns at 33 1/3
 * while the song plays, grooves, sheen, paper label and all. A tonearm rides the side:
 * it follows the song, lifts when the music stops, and dragging it scrubs with a tick
 * every ten seconds. Tap the record to stop the turntable.
 */
@Composable
fun LabelFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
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

    // The arm: follows the playhead, swings on seeks, never fights the hand dragging it.
    val armAngle = remember { Animatable(ArmStartDegrees) }
    val armLift = remember { Animatable(0f) }
    val scrubMs = remember { mutableLongStateOf(-1L) }
    val armDragging = remember { androidx.compose.runtime.mutableStateOf(false) }

    LaunchedEffect(state.playing, state.duration) {
        var swing: kotlinx.coroutines.Job? = null
        while (true) {
            withFrameNanos { }
            if (armDragging.value) continue
            val target = armAngleFor(state.position(), state.duration)
            if (abs(target - armAngle.value) > 1.5f) {
                if (swing?.isActive != true) {
                    swing = launch { armAngle.animateTo(target, spring(dampingRatio = 0.9f, stiffness = 120f)) }
                }
            } else if (!armAngle.isRunning) {
                armAngle.snapTo(target)
            }
        }
    }
    // Paused or held: the needle cues up off the vinyl and its shadow stretches.
    LaunchedEffect(state.playing, armDragging.value) {
        armLift.animateTo(if (armDragging.value || !state.playing) 1f else 0f, tween(280))
    }

    // A new song starting: the stylus trace draws itself along the rim for a moment.
    val trace = remember { Animatable(0f) }
    LaunchedEffect(state.title, state.artist) {
        if (reducedMotion || !state.playing) return@LaunchedEffect
        trace.snapTo(0f)
        trace.animateTo(1f, tween(700))
        trace.animateTo(0f, tween(450))
    }

    Box(modifier.fillMaxSize().background(Shelf)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", tint = LabelPaper.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = LabelPaper.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.4f))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(3.4f), Alignment.Center) {
                val discDp = maxWidth * 0.92f

                Box(Modifier.size(discDp), Alignment.Center) {
                    // The turntable's mat under the disc.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // 33 1/3 rpm, driven off the playhead so the label is where the needle says.
                                tick.longValue
                                rotationZ = ((state.position() * 0.2f) % 360f)
                            }
                            .drawBehind {
                                val r = size.minDimension / 2f
                                drawCircle(Vinyl, r)
                                var gr = r
                                while (gr > r * 0.34f) {
                                    drawCircle(Color.White.copy(alpha = 0.05f), gr, center, style = Stroke(1f))
                                    gr -= 5.dp.toPx()
                                }
                                drawCircle(
                                    Brush.linearGradient(
                                        listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.White.copy(alpha = 0.04f)),
                                        start = Offset(0f, 0f), end = Offset(size.width, size.height),
                                    ),
                                    r,
                                )
                                secondTick.longValue
                                val progress = if (scrubMs.longValue >= 0L && state.duration > 0) {
                                    scrubMs.longValue.toFloat() / state.duration
                                } else if (state.duration > 0) {
                                    (state.position().toFloat() / state.duration).coerceIn(0f, 1f)
                                } else 0f
                                if (progress > 0.002f) {
                                    drawArc(
                                        LabelRed, -90f, progress * 360f, false,
                                        topLeft = Offset(center.x - r + 4.dp.toPx(), center.y - r + 4.dp.toPx()),
                                        size = androidx.compose.ui.geometry.Size((r - 4.dp.toPx()) * 2, (r - 4.dp.toPx()) * 2),
                                        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                                // The stylus trace on a fresh side: a brighter pass over the same rim.
                                if (trace.value > 0.01f && progress > 0.002f) {
                                    drawArc(
                                        Color.White.copy(alpha = 0.55f * trace.value), -90f,
                                        progress * 360f * trace.value.coerceAtLeast(0.15f), false,
                                        topLeft = Offset(center.x - r + 4.dp.toPx(), center.y - r + 4.dp.toPx()),
                                        size = androidx.compose.ui.geometry.Size((r - 4.dp.toPx()) * 2, (r - 4.dp.toPx()) * 2),
                                        style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                                drawCircle(LabelPaper, r * 0.44f)
                                drawCircle(LabelRed, r * 0.44f, style = Stroke(2.dp.toPx()))
                                drawCircle(Shelf, r * 0.05f)
                            },
                    )

                    // The label's print, spinning with the record. One block, centered on the label.
                    Column(
                        Modifier.size(discDp * 0.44f).graphicsLayer {
                            tick.longValue
                            rotationZ = ((state.position() * 0.2f) % 360f)
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text("ORIS", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                            color = LabelRed, letterSpacing = 2.5.sp, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        Text(state.title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                            color = LabelInk, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(discDp * 0.13f))
                        Text(state.artist, style = MaterialTheme.typography.labelSmall, color = LabelInk.copy(alpha = 0.65f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(2.dp))
                        Text("33\u2153 RPM", style = MaterialTheme.typography.labelSmall, color = LabelInk.copy(alpha = 0.45f), letterSpacing = 1.5.sp)
                    }

                    // The tonearm, and the touch layer: grab the arm to scrub, tap the record to stop it.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val w = size.width
                                val pivot = Offset(w * ArmPivotX, w * ArmPivotY)
                                drawArm(pivot, armAngle.value, w * ArmReach, armLift.value)
                            }
                            .pointerInput(state.duration) {
                                val grabPx = 30.dp.toPx()
                                awaitEachGesture {
                                    val w = size.width.toFloat()
                                    val pivot = Offset(w * ArmPivotX, w * ArmPivotY)
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val onArm = distanceToArm(down.position, pivot, armAngle.value, w * ArmReach) < grabPx
                                    if (!onArm) {
                                        // The record itself: a tap stops the turntable.
                                        if (state.duration > 0 || state.playing) state.onPlayPause()
                                        return@awaitEachGesture
                                    }
                                    if (state.duration <= 0) return@awaitEachGesture
                                    down.consume()
                                    armDragging.value = true
                                    if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch { armAngle.stop() }
                                    // It turns by as much as the finger does round the pivot, from wherever it was taken.
                                    val grabbed = armAngle.value - degreesOf(down.position, pivot)
                                    var lastTickSecond = -1L
                                    scrubMs.longValue = armMsFor(armAngle.value, state.duration)
                                    drag(down.id) { change ->
                                        change.consume()
                                        val next = (degreesOf(change.position, pivot) + grabbed).coerceIn(ArmEndDegrees, ArmStartDegrees)
                                        scope.launch { armAngle.snapTo(next) }
                                        val ms = armMsFor(next, state.duration)
                                        scrubMs.longValue = ms
                                        val tenSeconds = ms / 10_000L
                                        if (tenSeconds != lastTickSecond) {
                                            if (lastTickSecond >= 0L && PlayerSettings.haptics) {
                                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            }
                                            lastTickSecond = tenSeconds
                                        }
                                    }
                                    state.onSeekTo(scrubMs.longValue.coerceIn(0L, state.duration))
                                    armDragging.value = false
                                    scope.launch {
                                        kotlinx.coroutines.delay(400)
                                        if (!armDragging.value) scrubMs.longValue = -1L
                                    }
                                }
                            },
                    )
                }
            }

            Spacer(Modifier.weight(0.5f))

            // The times, off the record.
            secondTick.longValue
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(if (scrubMs.longValue >= 0L) scrubMs.longValue else state.position()),
                    style = MaterialTheme.typography.labelMedium, color = LabelPaper.copy(alpha = 0.45f))
                Spacer(Modifier.weight(1f))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = LabelPaper.copy(alpha = 0.45f))
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(50.dp).pressClickable(state.onPrevious, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = LabelPaper.copy(alpha = 0.75f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.size(26.dp))
                Box(
                    Modifier
                        .size(66.dp)
                        .pressClickable(state.onPlayPause, 0.9f)
                        .clip(CircleShape)
                        .background(LabelRed),
                    Alignment.Center,
                ) {
                    Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pause" else "Play", tint = LabelPaper, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.size(26.dp))
                Box(Modifier.size(50.dp).pressClickable(state.onNext, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = LabelPaper.copy(alpha = 0.75f), modifier = Modifier.size(28.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) LabelRed else LabelPaper.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(28.dp))
                Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = LabelPaper.copy(alpha = 0.5f),
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(10.dp))
                Spacer(Modifier.size(28.dp))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = LabelPaper.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

private fun degreesOf(point: Offset, pivot: Offset): Float =
    Math.toDegrees(atan2((point.y - pivot.y).toDouble(), (point.x - pivot.x).toDouble())).toFloat()

/** Distance from a touch to the arm's line, so only real grabs move the needle. */
private fun distanceToArm(point: Offset, pivot: Offset, angleDeg: Float, reach: Float): Float {
    val a = Math.toRadians(angleDeg.toDouble())
    val dirX = cos(a).toFloat()
    val dirY = sin(a).toFloat()
    val relX = point.x - pivot.x
    val relY = point.y - pivot.y
    val along = (relX * dirX + relY * dirY).coerceIn(-reach * 0.15f, reach)
    val closestX = pivot.x + dirX * along
    val closestY = pivot.y + dirY * along
    val dx = point.x - closestX
    val dy = point.y - closestY
    return sqrt(dx * dx + dy * dy)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawArm(pivot: Offset, angleDeg: Float, reach: Float, lift: Float) {
    val a = Math.toRadians(angleDeg.toDouble())
    // A cueing lift reads as the needle rising: a touch of back-swing and a longer shadow.
    val swung = angleDeg - lift * 2.5f
    val sa = Math.toRadians(swung.toDouble())
    val dir = Offset(cos(sa).toFloat(), sin(sa).toFloat())
    val tip = Offset(pivot.x + dir.x * reach, pivot.y + dir.y * reach)
    val counter = Offset(pivot.x - dir.x * reach * 0.14f, pivot.y - dir.y * reach * 0.14f)
    val shadowOff = Offset(2.dp.toPx() * (1f + lift * 1.8f), 3.dp.toPx() * (1f + lift * 2.2f))
    val shadowAlpha = 0.30f - 0.13f * lift
    val stroke = 5.dp.toPx()
    drawLine(Color.Black.copy(alpha = shadowAlpha),
        Offset(counter.x + shadowOff.x, counter.y + shadowOff.y),
        Offset(tip.x + shadowOff.x, tip.y + shadowOff.y), stroke * 1.15f, StrokeCap.Round)
    drawCircle(Color.Black.copy(alpha = shadowAlpha - 0.05f), reach * 0.05f,
        Offset(pivot.x + shadowOff.x, pivot.y + shadowOff.y))
    drawLine(ArmMetal, counter, tip, stroke, StrokeCap.Round)
    drawCircle(ArmMetalDark, reach * 0.05f, pivot)
    drawCircle(ArmMetal, reach * 0.028f, pivot)
    // The stylus: a short tick at the tip, angled into the groove.
    val perp = Offset(-dir.y, dir.x)
    drawLine(Color(0xFF2A2A2E), tip, Offset(tip.x + perp.x * 6.dp.toPx(), tip.y + perp.y * 6.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
}
