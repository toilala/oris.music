package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.orismusic.client.utils.formatTime
import kotlin.math.atan2

private val Shelf = Color(0xFF101012)
private val Vinyl = Color(0xFF161618)
private val LabelPaper = Color(0xFFEDE4D3)
private val LabelInk = Color(0xFF1B1915)
private val LabelRed = Color(0xFFC8452C)

/**
 * Label: the whole face is the record. The vinyl fills the face and turns at 33 1/3
 * while the song plays, grooves, sheen, paper label and all. The rim carries the
 * progress arc; drag it to move the needle. Tap the record to stop the turntable.
 */
@Composable
fun LabelFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current

    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { withFrameNanos { tick.longValue = it } }
    }
    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    var scrub by remember { mutableStateOf<Float?>(null) }

    Box(modifier.fillMaxSize().background(Shelf)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = LabelPaper.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("SIDE ONE", style = MaterialTheme.typography.labelSmall, color = LabelPaper.copy(alpha = 0.35f), letterSpacing = 3.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = LabelPaper.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.4f))

            BoxWithConstraints(Modifier.fillMaxWidth().weight(3.4f), Alignment.Center) {
                val discDp = maxWidth * 0.92f

                // The turntable's mat under the disc.
                Box(
                    Modifier
                        .size(discDp)
                        .graphicsLayer {
                            // 33 1/3 rpm, driven off the playhead so the label is where the needle says.
                            tick.longValue
                            rotationZ = ((state.position() * 0.2f) % 360f)
                        }
                        .pointerInput(state.duration) {
                            detectTapGestures { if (scrub == null) state.onPlayPause() }
                        }
                        .pointerInput(state.duration) {
                            detectDragGestures(
                                onDragStart = { p -> if (state.duration > 0) scrub = fractionAt(p, size.width.toFloat()) },
                                onDrag = { change, _ -> if (scrub != null) { change.consume(); scrub = fractionAt(change.position, size.width.toFloat()) } },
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
                        .drawBehind {
                            val r = size.minDimension / 2f
                            drawCircle(Vinyl, r)
                            // The grooves.
                            var gr = r
                            while (gr > r * 0.34f) {
                                drawCircle(Color.White.copy(alpha = 0.05f), gr, center, style = Stroke(1f))
                                gr -= 5.dp.toPx()
                            }
                            // A static sheen across the vinyl.
                            drawCircle(
                                Brush.linearGradient(
                                    listOf(Color.White.copy(alpha = 0.07f), Color.Transparent, Color.White.copy(alpha = 0.04f)),
                                    start = Offset(0f, 0f), end = Offset(size.width, size.height),
                                ),
                                r,
                            )
                            // The progress lives on the rim.
                            secondTick.longValue
                            val progress = scrub
                                ?: if (state.duration > 0) (state.position().toFloat() / state.duration).coerceIn(0f, 1f) else 0f
                            if (progress > 0.002f) {
                                drawArc(
                                    LabelRed, -90f, progress * 360f, false,
                                    topLeft = Offset(center.x - r + 4.dp.toPx(), center.y - r + 4.dp.toPx()),
                                    size = androidx.compose.ui.geometry.Size((r - 4.dp.toPx()) * 2, (r - 4.dp.toPx()) * 2),
                                    style = Stroke(2.5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                )
                            }
                            // The paper label.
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
                    // Printed like a real label: words above the hole, words below it, nothing through it.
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
            }

            Spacer(Modifier.weight(0.5f))

            // The times, off the record.
            secondTick.longValue
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()),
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

            Spacer(Modifier.height(14.dp))

            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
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

private fun fractionAt(touch: Offset, side: Float): Float {
    val c = Offset(side / 2f, side / 2f)
    val angle = Math.toDegrees(atan2((touch.y - c.y).toDouble(), (touch.x - c.x).toDouble()).toFloat().toDouble()).toFloat()
    return (((angle + 90f) % 360f + 360f) % 360f) / 360f
}
