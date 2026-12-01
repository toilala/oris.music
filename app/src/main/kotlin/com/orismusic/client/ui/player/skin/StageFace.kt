package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.utils.formatTime

private val StageBlack = Color(0xFF070707)
private val StageLight = Color(0xFFFFF4E0)
private val StageInk = Color(0xFFF3EFE6)

/**
 * Stage: a black room, one light, the cover on it. When the music pauses the light
 * comes down and the room goes dim; when it plays the cover is lit and casts a
 * reflection on the floor. Progress runs along the footlights.
 */
@Composable
fun StageFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current

    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { withFrameNanos { tick.longValue = it } }
    }
    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    // The light follows the music: up when playing, down when paused.
    val light by animateFloatAsState(if (state.playing) 1f else 0.42f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessLow), label = "stage light")
    val coverScale by animateFloatAsState(if (state.playing) 1f else 0.965f, spring(0.72f, Spring.StiffnessMediumLow), label = "stage cover")

    var scrub by remember { mutableStateOf<Float?>(null) }

    Box(modifier.fillMaxSize().background(StageBlack)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = StageInk.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("LIVE ON STAGE", style = MaterialTheme.typography.labelSmall, color = StageInk.copy(alpha = 0.35f * light + 0.1f), letterSpacing = androidx.compose.ui.unit.TextUnit(3f, androidx.compose.ui.unit.TextUnitType.Sp))
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = StageInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.5f))

            // The lit cover and its floor.
            Box(Modifier.fillMaxWidth(), Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.66f)
                            .aspectRatio(1f)
                            .graphicsLayer { scaleX = coverScale; scaleY = coverScale }
                            .drawBehind {
                                drawCircle(
                                    Brush.radialGradient(
                                        listOf(StageLight.copy(alpha = 0.5f * light), Color.Transparent),
                                        center = center, radius = size.minDimension * 0.92f,
                                    ),
                                )
                            },
                    ) {
                        FaceArtwork(
                            state, RoundedCornerShape(10.dp),
                            Modifier.fillMaxSize().shadow(28.dp, RoundedCornerShape(10.dp)),
                            px = 1200,
                        )
                    }
                    // The floor: the cover thrown back, fading into the boards.
                    Box(
                        Modifier
                            .fillMaxWidth(0.66f)
                            .aspectRatio(3.2f)
                            .graphicsLayer {
                                scaleY = -1f
                                alpha = 0.32f * light
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.86f), Color.Black.copy(alpha = 0.2f))),
                                    blendMode = BlendMode.DstIn,
                                )
                            },
                    ) {
                        FaceArtwork(state, RoundedCornerShape(10.dp), Modifier.fillMaxSize(), px = 600)
                    }
                }
            }

            Spacer(Modifier.weight(0.6f))

            // The bill, centered under the light.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Crossfade(state.title, label = "stage title") { t ->
                    Text(t, style = MaterialTheme.typography.headlineSmall, color = StageInk.copy(alpha = 0.45f + 0.55f * light),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Crossfade(state.artist, label = "stage artist") { a ->
                    Text(a, style = MaterialTheme.typography.bodyMedium, color = StageInk.copy(alpha = 0.3f + 0.3f * light),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }

            Spacer(Modifier.weight(0.9f))

            // Transport: a lit button and two shadows.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(52.dp).pressClickable(state.onPrevious, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = StageInk.copy(alpha = 0.75f), modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.size(30.dp))
                Box(
                    Modifier
                        .size(72.dp)
                        .pressClickable(state.onPlayPause, 0.92f)
                        .clip(CircleShape)
                        .background(StageLight),
                    Alignment.Center,
                ) {
                    Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pause" else "Play", tint = StageBlack, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.size(30.dp))
                Box(Modifier.size(52.dp).pressClickable(state.onNext, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = StageInk.copy(alpha = 0.75f), modifier = Modifier.size(30.dp))
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) StageLight else StageInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(26.dp))
                Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = StageInk.copy(alpha = 0.5f),
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(10.dp))
                Spacer(Modifier.size(26.dp))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = StageInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(12.dp))

            // Times above the footlights.
            secondTick.longValue
            Row(Modifier.fillMaxWidth()) {
                Text(formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()),
                    style = MaterialTheme.typography.labelMedium, color = StageInk.copy(alpha = 0.4f))
                Spacer(Modifier.weight(1f))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = StageInk.copy(alpha = 0.4f))
            }
            Spacer(Modifier.height(18.dp))
        }

        // The footlights: the seek line runs the full width of the stage edge.
        var footSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(28.dp)
                .pointerInput(state.duration) {
                    detectTapGestures { p ->
                        if (state.duration > 0) {
                            if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            state.onSeekTo(((p.x / footSize.width.toFloat()).coerceIn(0f, 1f) * state.duration).toLong())
                        }
                    }
                }
                .pointerInput(state.duration) {
                    detectDragGestures(
                        onDragStart = { p -> if (state.duration > 0) scrub = (p.x / footSize.width.toFloat()).coerceIn(0f, 1f) },
                        onDrag = { change, _ -> if (scrub != null) { change.consume(); scrub = (change.position.x / footSize.width.toFloat()).coerceIn(0f, 1f) } },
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
                .onSizeChanged { footSize = it }
                .drawBehind {
                    tick.longValue
                    val progress = scrub
                        ?: if (state.duration > 0) (state.position().toFloat() / state.duration).coerceIn(0f, 1f) else 0f
                    val y = size.height - 2.dp.toPx()
                    drawLine(StageInk.copy(alpha = 0.14f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                    if (progress > 0f) {
                        val glow = Brush.horizontalGradient(
                            0f to StageLight.copy(alpha = 0f), 0.06f to StageLight.copy(alpha = 0.85f * light + 0.15f),
                            1f to StageLight, startX = 0f, endX = size.width * progress,
                        )
                        drawRect(glow, topLeft = Offset(0f, y - 5.dp.toPx()), size = androidx.compose.ui.geometry.Size(size.width * progress, 5.dp.toPx()))
                        drawLine(StageLight, Offset(0f, y), Offset(size.width * progress, y), strokeWidth = 2.dp.toPx())
                        drawCircle(StageLight, 3.5.dp.toPx(), Offset(size.width * progress, y))
                    }
                },
        )
    }
}
