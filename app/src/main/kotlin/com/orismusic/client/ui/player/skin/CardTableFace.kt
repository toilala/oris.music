package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.utils.formatTime
import kotlinx.coroutines.launch

private val Felt = Color(0xFF14201B)
private val FeltDeep = Color(0xFF0C1411)
private val CardPaper = Color(0xFFEDE7DA)
private val CardInk = Color(0xFF191713)
private val Chip = Color(0xFFC98A3B)

/**
 * CardTable: the queue as a deck on a felt table. The playing song is the top card;
 * the next ones peek out behind it. Fling the top card left and the next song is dealt.
 */
@Composable
fun CardTableFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val tick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { withFrameNanos { tick.longValue = it } }
    }
    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { kotlinx.coroutines.delay(1000); secondTick.longValue++ }
    }

    var scrub by remember { mutableStateOf<Float?>(null) }

    // The top card's sideways slide while it is being flung away.
    val fling = remember { Animatable(0f) }

    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Felt, FeltDeep)))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = CardPaper.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.weight(1f))
                Text("YOUR HAND", style = MaterialTheme.typography.labelSmall, color = CardPaper.copy(alpha = 0.35f), letterSpacing = 3.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = CardPaper.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.weight(0.45f))

            // The deck: two cards waiting behind the one on top.
            BoxWithConstraints(Modifier.fillMaxWidth().weight(3.6f), Alignment.Center) {
                val deckW = maxWidth * 0.72f

                // The card at the back of the fan: just a back pattern.
                Box(
                    Modifier
                        .width(deckW)
                        .aspectRatio(0.95f)
                        .graphicsLayer { rotationZ = 7f; translationX = 18.dp.toPx(); translationY = 10.dp.toPx() }
                        .shadow(10.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(Chip)
                        .drawBehind {
                            val step = 18.dp.toPx()
                            var x = -size.height
                            while (x < size.width) {
                                drawLine(Color(0x33FFFFFF), Offset(x, 0f), Offset(x + size.height, size.height), strokeWidth = 3f)
                                x += step
                            }
                        },
                )

                // The next song, waiting its turn.
                Box(
                    Modifier
                        .width(deckW)
                        .aspectRatio(0.95f)
                        .graphicsLayer { rotationZ = -5f; translationX = (-16).dp.toPx(); translationY = 6.dp.toPx() }
                        .shadow(12.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardPaper)
                        .pressClickable(state.onNext, 0.97f)
                        .padding(18.dp),
                ) {
                    Column {
                        FaceArtwork(
                            remember(state.nextTitle, state.nextArtUrl, state.previewArtNext) {
                                PlayerFaceState(
                                    title = state.nextTitle ?: "Up next",
                                    artist = "",
                                    artUrl = state.nextArtUrl,
                                    duration = 0L,
                                    playing = false,
                                    liked = false,
                                    nextTitle = null,
                                    nextArtUrl = null,
                                    position = { 0L },
                                    onPlayPause = {}, onNext = {}, onPrevious = {}, onSeekTo = {},
                                    onToggleLike = {}, onCollapse = {}, onOpenQueue = {}, onOpenLyrics = {},
                                    onOpenTray = {}, onOpenChooser = {},
                                    previewArt = state.previewArtNext,
                                )
                            },
                            RoundedCornerShape(10.dp),
                            Modifier.fillMaxWidth().aspectRatio(1.42f),
                            px = 600,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("UP NEXT", style = MaterialTheme.typography.labelSmall, color = CardInk.copy(alpha = 0.45f), letterSpacing = 2.sp)
                        Spacer(Modifier.height(2.dp))
                        Text(state.nextTitle ?: "Up next", style = MaterialTheme.typography.titleSmall, color = CardInk.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                // The top card: the song on the table. Fling it left to deal the next.
                Box(
                    Modifier
                        .width(deckW)
                        .aspectRatio(0.95f)
                        .graphicsLayer {
                            translationX = fling.value
                            rotationZ = fling.value / 46f
                        }
                        .shadow(18.dp, RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .background(CardPaper)
                        .pointerInput(state.title) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    if (fling.value < -size.width * 0.32f) {
                                        if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        scope.launch {
                                            fling.animateTo(-size.width * 1.4f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
                                            state.onNext()
                                            fling.snapTo(size.width * 1.4f)
                                            fling.animateTo(0f, spring(0.78f, Spring.StiffnessMediumLow))
                                        }
                                    } else if (fling.value > size.width * 0.32f) {
                                        if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        scope.launch {
                                            fling.animateTo(size.width * 1.4f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow))
                                            state.onPrevious()
                                            fling.snapTo(-size.width * 1.4f)
                                            fling.animateTo(0f, spring(0.78f, Spring.StiffnessMediumLow))
                                        }
                                    } else {
                                        scope.launch { fling.animateTo(0f, spring(0.6f, Spring.StiffnessMedium)) }
                                    }
                                },
                            ) { change, drag ->
                                change.consume()
                                scope.launch { fling.snapTo(fling.value + drag) }
                            }
                        }
                        .padding(18.dp),
                ) {
                    Column {
                        FaceArtwork(state, RoundedCornerShape(10.dp), Modifier.fillMaxWidth().aspectRatio(1.42f), px = 1200)
                        Spacer(Modifier.height(10.dp))
                        Crossfade(state.title, label = "card title") { t ->
                            Text(t, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = CardInk,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(2.dp))
                        Crossfade(state.artist, label = "card artist") { a ->
                            Text(a, style = MaterialTheme.typography.bodyMedium, color = CardInk.copy(alpha = 0.6f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Spacer(Modifier.height(8.dp))

                        // The card's printed meter.
                        secondTick.longValue
                        var meterSize by remember { mutableStateOf(IntSize.Zero) }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .pointerInput(state.duration) {
                                    detectTapGestures { p ->
                                        if (state.duration > 0) {
                                            if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                            state.onSeekTo(((p.x / meterSize.width.toFloat()).coerceIn(0f, 1f) * state.duration).toLong())
                                        }
                                    }
                                }
                                .onSizeChanged { meterSize = it }
                                .drawBehind {
                                    tick.longValue
                                    val progress = scrub
                                        ?: if (state.duration > 0) (state.position().toFloat() / state.duration).coerceIn(0f, 1f) else 0f
                                    val y = size.height / 2f
                                    drawLine(CardInk.copy(alpha = 0.15f), Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx())
                                    if (progress > 0f) {
                                        drawLine(Chip, Offset(0f, y), Offset(size.width * progress, y), strokeWidth = 2.5.dp.toPx())
                                        drawCircle(Chip, 3.5.dp.toPx(), Offset(size.width * progress, y))
                                    }
                                },
                        )
                        Row(Modifier.fillMaxWidth()) {
                            Text(formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()),
                                style = MaterialTheme.typography.labelMedium, color = CardInk.copy(alpha = 0.5f))
                            Spacer(Modifier.weight(1f))
                            Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = CardInk.copy(alpha = 0.5f))
                        }
                    }
                }
            }

            Spacer(Modifier.weight(0.5f))

            // Chips row: the transport.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                TableChip({ state.onPrevious() }) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = CardPaper, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.size(18.dp))
                Box(
                    Modifier
                        .size(64.dp)
                        .pressClickable(state.onPlayPause, 0.9f)
                        .clip(CircleShape)
                        .background(Chip),
                    Alignment.Center,
                ) {
                    Icon(if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pause" else "Play", tint = FeltDeep, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.size(18.dp))
                TableChip({ state.onNext() }) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = CardPaper, modifier = Modifier.size(24.dp))
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(Modifier.fillMaxWidth().padding(bottom = 22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) Chip else CardPaper.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(28.dp))
                Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = CardPaper.copy(alpha = 0.5f),
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(10.dp))
                Spacer(Modifier.size(28.dp))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = CardPaper.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun TableChip(onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(46.dp)
            .pressClickable(onClick, 0.88f)
            .clip(CircleShape)
            .drawBehind {
                drawCircle(CardPaper.copy(alpha = 0.08f))
                drawCircle(CardPaper.copy(alpha = 0.35f), radius = size.minDimension / 2f - 1.5.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            },
        Alignment.Center,
    ) { content() }
}
