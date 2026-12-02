package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import kotlinx.coroutines.launch
import kotlin.math.abs

private val SleeveInk = Color(0xFFF2F0EB)
private val SleeveNight = Color(0xFF0B0B0E)

// How far the sleeve tips toward the thumb, in degrees at the screen's edge.
private const val MaxTilt = 13f

/**
 * Sleeve: the cover is a record sleeve held in the hand. It tips toward the thumb as it is
 * dragged, its shadow and blur trailing a beat behind; let go and it settles flat. Sliding
 * the sleeve up lifts it away to show the queue, the way a record comes out of its sleeve.
 * The artwork washes the whole face behind it.
 */
@Composable
fun SleeveFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val reducedMotion = rememberReducedMotion()
    val scope = rememberCoroutineScope()

    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    val tiltX = remember { Animatable(0f) }
    val tiltY = remember { Animatable(0f) }
    val lift = remember { Animatable(0f) }

    Box(modifier.fillMaxSize().background(SleeveNight)) {
        // The wash loads tiny and zooms past the cover's label area, so no cover detail
        // reads through on any API level; the blur only deepens it where blur exists.
        FaceArtwork(
            state, RoundedCornerShape(0.dp),
            Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }
                .then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(70.dp) else Modifier),
            px = 48,
        )
        Box(Modifier.fillMaxSize().background(SleeveNight.copy(alpha = 0.80f)))

        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", tint = SleeveInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = SleeveInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.35f))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(3.2f), Alignment.Center) {
                val sleeveDp = maxWidth * 0.86f
                val held = remember { androidx.compose.runtime.mutableStateOf(false) }

                Box(
                    Modifier
                        .size(sleeveDp)
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            rotationX = tiltX.value
                            rotationY = tiltY.value
                            translationY = -lift.value * size.height
                        },
                ) {
                    // The sleeve's body shadow, deeper while held, drifting opposite the tip.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = -tiltY.value * 2.2f
                                translationY = 14.dp.toPx() - tiltX.value * -2.2f
                            }
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.Black.copy(alpha = 0.5f)),
                    )
                    // The sleeve itself.
                    Box(
                        Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(6.dp)),
                    ) {
                        FaceArtwork(state, RoundedCornerShape(6.dp), Modifier.fillMaxSize(), px = 1400)
                        // The light across the board shifts as it tips.
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(
                                    androidx.compose.ui.graphics.Brush.linearGradient(
                                        0f to Color.White.copy(alpha = 0.10f + 0.08f * (tiltX.value / MaxTilt)),
                                        0.5f to Color.Transparent,
                                        1f to Color.Black.copy(alpha = 0.14f + 0.06f * (tiltY.value / MaxTilt)),
                                    ),
                                ),
                        )
                    }
                }

                // The hand: drag tips the sleeve, a lift past a third of it takes it away to
                // the queue, letting go sets it back down flat.
                Box(
                    Modifier
                        .size(sleeveDp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                held.value = true
                                var movedUp = false
                                drag(down.id) { change ->
                                    change.consume()
                                    val nx = ((change.position.x / size.width) - 0.5f) * 2f
                                    val ny = ((change.position.y / size.height) - 0.5f) * 2f
                                    scope.launch {
                                        tiltY.snapTo((nx * MaxTilt).coerceIn(-MaxTilt, MaxTilt))
                                        tiltX.snapTo((-ny * MaxTilt).coerceIn(-MaxTilt, MaxTilt))
                                    }
                                    if (change.position.y < 0f && abs(change.previousPosition.y - change.position.y) > 6f) movedUp = true
                                }
                                held.value = false
                                if (movedUp) {
                                    if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    scope.launch {
                                        if (reducedMotion) lift.snapTo(1.2f) else lift.animateTo(1.2f, spring(dampingRatio = 0.9f, stiffness = 260f))
                                        state.onOpenQueue()
                                        lift.snapTo(0f)
                                    }
                                } else {
                                    scope.launch {
                                        tiltX.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 300f))
                                        tiltY.animateTo(0f, spring(dampingRatio = 0.6f, stiffness = 300f))
                                    }
                                }
                            }
                        },
                )
            }

            Spacer(Modifier.weight(0.4f))

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(state.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    color = SleeveInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Text(state.artist, style = MaterialTheme.typography.bodyMedium,
                    color = SleeveInk.copy(alpha = 0.6f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text("Slide the sleeve up for the queue", style = MaterialTheme.typography.labelSmall,
                    color = SleeveInk.copy(alpha = 0.35f))
            }

            Spacer(Modifier.height(12.dp))

            secondTick.longValue
            val railDrag = remember { mutableStateOf(-1f) }
            val durationMs = state.duration.coerceAtLeast(1L)
            // The groove: a hairline etch with a square nick riding it, like a lathe mark.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(if (railDrag.value >= 0f) (railDrag.value * durationMs).toLong() else state.position()),
                    style = MaterialTheme.typography.labelMedium, color = SleeveInk.copy(alpha = 0.45f))
                Spacer(Modifier.size(12.dp))
                GrooveRail(
                    fraction = {
                        if (railDrag.value >= 0f) railDrag.value
                        else (state.position().toFloat() / durationMs).coerceIn(0f, 1f)
                    },
                    onDragTo = { frac, done ->
                        railDrag.value = frac
                        if (done) {
                            state.onSeekTo((frac * durationMs).toLong())
                            railDrag.value = -1f
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(12.dp))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = SleeveInk.copy(alpha = 0.45f))
            }

            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("PREV", style = MaterialTheme.typography.labelMedium, color = SleeveInk.copy(alpha = 0.55f), letterSpacing = 4.sp,
                    modifier = Modifier.pressClickable(state.onPrevious, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
                Spacer(Modifier.size(20.dp))
                Text(if (state.playing) "PAUSE" else "PLAY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = SleeveInk, letterSpacing = 5.sp,
                    modifier = Modifier.pressClickable(state.onPlayPause, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
                Spacer(Modifier.size(20.dp))
                Text("NEXT", style = MaterialTheme.typography.labelMedium, color = SleeveInk.copy(alpha = 0.55f), letterSpacing = 4.sp,
                    modifier = Modifier.pressClickable(state.onNext, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) Color(0xFFE5484D) else SleeveInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(28.dp))
                Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = SleeveInk.copy(alpha = 0.5f),
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(10.dp))
                Spacer(Modifier.size(28.dp))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = SleeveInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}


@Composable
private fun GrooveRail(fraction: () -> Float, onDragTo: (Float, Boolean) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(26.dp)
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
                drawLine(SleeveInk.copy(alpha = 0.22f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
                val fx = fraction().coerceIn(0f, 1f) * size.width
                val nick = 2.5.dp.toPx()
                drawLine(SleeveInk.copy(alpha = 0.5f), Offset(0f, cy), Offset(fx, cy), strokeWidth = 1.dp.toPx())
                drawRect(SleeveInk, topLeft = Offset(fx - nick, cy - nick), size = androidx.compose.ui.geometry.Size(nick * 2f, nick * 2f))
            },
    )
}
