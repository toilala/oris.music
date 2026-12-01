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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.utils.formatTime
import kotlin.math.sin

private val DeepSea = Color(0xFF0B1C2C)
private val Abyss = Color(0xFF071321)
private val Foam = Color(0xFFEAF3F1)
private val TideA = Color(0xFF7FD1C0)

/**
 * Tide: a sea chart of a player. Cover on the left, the words and the transport on the
 * right, and the tide itself along the bottom: a slow wave that fills with the song.
 * Landscape is home; in portrait the panes stack and the wave still runs.
 */
@Composable
fun TideFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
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

    BoxWithConstraints(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(DeepSea, Abyss)))) {
        val landscape = maxWidth > maxHeight

        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = Foam.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("TIDE", style = MaterialTheme.typography.labelSmall, color = Foam.copy(alpha = 0.35f), letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = Foam.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            val panes: @Composable (@Composable () -> Unit, @Composable () -> Unit) -> Unit =
                { cover, words ->
                    if (landscape) {
                        Row(Modifier.fillMaxSize().padding(horizontal = 36.dp)) {
                            Box(Modifier.weight(0.9f).fillMaxHeight(), Alignment.Center) { cover() }
                            Column(Modifier.weight(1f).fillMaxHeight().padding(start = 34.dp), verticalArrangement = Arrangement.Center) { words() }
                        }
                    } else {
                        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
                            Box(Modifier.fillMaxWidth().weight(1.1f), Alignment.Center) { cover() }
                            Spacer(Modifier.height(12.dp))
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { words() }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }

            Box(Modifier.weight(1f).fillMaxWidth()) {
            panes(
                {
                    FaceArtwork(
                        state, RoundedCornerShape(14.dp),
                        (if (landscape) Modifier.fillMaxHeight(0.86f) else Modifier.fillMaxWidth(0.58f))
                            .aspectRatio(1f)
                            .shadow(26.dp, RoundedCornerShape(14.dp)),
                        px = 1200,
                    )
                },
                {
                    Crossfade(state.title, label = "tide title") { t ->
                        Text(t, style = MaterialTheme.typography.headlineMedium, color = Foam,
                            maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(6.dp))
                    Crossfade(state.artist, label = "tide artist") { a ->
                        Text(a, style = MaterialTheme.typography.bodyLarge, color = Foam.copy(alpha = 0.55f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    Spacer(Modifier.height(if (landscape) 34.dp else 20.dp))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(if (landscape) 26.dp else 18.dp, if (landscape) Alignment.Start else Alignment.CenterHorizontally)) {
                        Box(Modifier.size(48.dp).pressClickable(state.onPrevious, 0.88f), Alignment.Center) {
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Foam.copy(alpha = 0.75f), modifier = Modifier.size(28.dp))
                        }
                        Box(
                            Modifier
                                .size(if (landscape) 68.dp else 62.dp)
                                .pressClickable(state.onPlayPause, 0.9f)
                                .clip(CircleShape)
                                .background(TideA),
                            Alignment.Center,
                        ) {
                            Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                if (state.playing) "Pause" else "Play", tint = Abyss, modifier = Modifier.size(30.dp))
                        }
                        Box(Modifier.size(48.dp).pressClickable(state.onNext, 0.88f), Alignment.Center) {
                            Icon(Icons.Rounded.SkipNext, "Next", tint = Foam.copy(alpha = 0.75f), modifier = Modifier.size(28.dp))
                        }
                    }

                    Spacer(Modifier.height(if (landscape) 26.dp else 16.dp))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp, if (landscape) Alignment.Start else Alignment.CenterHorizontally)) {
                        Box(Modifier.size(42.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                            Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                                tint = if (state.liked) TideA else Foam.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                        }
                        Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = Foam.copy(alpha = 0.5f),
                            modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(8.dp))
                        Box(Modifier.size(42.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                            Icon(Icons.Rounded.QueueMusic, "Queue", tint = Foam.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )
            }

            // Times, moored above the water.
            secondTick.longValue
            Row(Modifier.fillMaxWidth().padding(horizontal = 26.dp)) {
                Text(formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()),
                    style = MaterialTheme.typography.labelMedium, color = Foam.copy(alpha = 0.45f))
                Spacer(Modifier.weight(1f))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = Foam.copy(alpha = 0.45f))
            }

            // The tide: a slow wave, filling to the song's progress. Drag along it to seek.
            var seaSize by remember { mutableStateOf(IntSize.Zero) }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .pointerInput(state.duration) {
                        detectTapGestures { p ->
                            if (state.duration > 0) {
                                if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                state.onSeekTo(((p.x / seaSize.width.toFloat()).coerceIn(0f, 1f) * state.duration).toLong())
                            }
                        }
                    }
                    .pointerInput(state.duration) {
                        detectDragGestures(
                            onDragStart = { p -> if (state.duration > 0) scrub = (p.x / seaSize.width.toFloat()).coerceIn(0f, 1f) },
                            onDrag = { change, _ -> if (scrub != null) { change.consume(); scrub = (change.position.x / seaSize.width.toFloat()).coerceIn(0f, 1f) } },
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
                    .onSizeChanged { seaSize = it }
                    .drawBehind {
                        tick.longValue
                        val progress = scrub
                            ?: if (state.duration > 0) (state.position().toFloat() / state.duration).coerceIn(0f, 1f) else 0f
                        val w = size.width
                        val base = size.height * 0.42f
                        val amp = 5.dp.toPx()
                        val phase = tick.longValue / 2.2e8f
                        val wave = Path()
                        val fill = Path()
                        val step = 6f
                        var x = 0f
                        fill.moveTo(0f, size.height)
                        while (x <= w) {
                            val y = base + sin(x / 62f + phase) * amp + sin(x / 137f - phase * 0.7f) * amp * 0.6f
                            if (x == 0f) { wave.moveTo(x, y); fill.lineTo(x, y) } else { wave.lineTo(x, y); fill.lineTo(x, y) }
                            x += step
                        }
                        fill.lineTo(w, size.height)
                        fill.close()

                        // The whole sea, then the part the song has reached, cut brighter.
                        drawPath(fill, TideA.copy(alpha = 0.10f))
                        val reached = Path()
                        val rx = w * progress
                        if (rx > 0f) {
                            reached.moveTo(0f, size.height)
                            var cx = 0f
                            while (cx <= rx) {
                                val y = base + sin(cx / 62f + phase) * amp + sin(cx / 137f - phase * 0.7f) * amp * 0.6f
                                reached.lineTo(cx, y)
                                cx += step
                            }
                            reached.lineTo(rx, size.height)
                            reached.close()
                            drawPath(reached, TideA.copy(alpha = 0.32f))
                        }
                        drawPath(wave, Foam.copy(alpha = 0.22f), style = Stroke(1.6.dp.toPx()))
                        if (progress > 0f) {
                            val headY = base + sin(rx / 62f + phase) * amp + sin(rx / 137f - phase * 0.7f) * amp * 0.6f
                            drawCircle(TideA, 4.dp.toPx(), Offset(rx, headY))
                        }
                    },
            )
        }
    }
}
