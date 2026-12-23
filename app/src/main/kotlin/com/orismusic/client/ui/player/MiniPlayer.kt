package com.orismusic.client.ui.player

/*
 * Compact player bar. Its pill shape, progress-ring thumbnail, marquee text and wavy mini
 */

import com.orismusic.client.ui.components.glassBody
import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.pressClickable
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(
    connection: PlayerConnection,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    onCoverBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    embedded: Boolean = false,
    wide: Boolean = false,
) {
    val metadata = connection.currentMetadata.collectAsState().value
    if (metadata == null) {
        // No pill on screen: an empty rect tells the player morph to fall back to a plain rise.
        androidx.compose.runtime.SideEffect { onBounds(androidx.compose.ui.geometry.Rect.Zero) }
        return
    }
    val scope = rememberCoroutineScope()
    val offX = remember { Animatable(0f) }
    val offY = remember { Animatable(0f) }
    var dismissed by remember { mutableStateOf(false) }
    val skipThreshold = when (com.orismusic.client.settings.PlayerSettings.swipeSensitivity) {
        com.orismusic.client.settings.SwipeSensitivity.Low -> 220f
        com.orismusic.client.settings.SwipeSensitivity.Regular -> 150f
        com.orismusic.client.settings.SwipeSensitivity.High -> 95f
    }
    val isPlaying by connection.isPlaying.collectAsState()
    val playbackState by connection.playbackState.collectAsState()
    LaunchedEffect(isPlaying) { if (isPlaying) dismissed = false }
    if (dismissed) {
        androidx.compose.runtime.SideEffect { onBounds(androidx.compose.ui.geometry.Rect.Zero) }
        return
    }
    val positionState = rememberSmoothPositionState(connection)
    val duration by connection.duration.collectAsState()
    val error by connection.error.collectAsState()
    val diagFailure by com.orismusic.client.utils.PlaybackDiagnostic.activeFailure.collectAsState()
    val diagFailureFor by com.orismusic.client.utils.PlaybackDiagnostic.activeFailureFor.collectAsState()
    val diagForCurrent = diagFailureFor == null || diagFailureFor == connection.player.currentMediaItem?.mediaId
    // A tag fixed in the library shows here too: the pill is where most of a song's life is seen,
    // and a corrected title that only appears in the library reads as the fix not working.
    val tagOverride = com.orismusic.client.library.TagOverrides.of(connection.player.currentMediaItem?.mediaId.orEmpty())
    val artwork = tagOverride?.cover ?: metadata.artworkUri?.toString()

    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        // The second language does not float: the bar is a band of paper with a hairline, the song
        // in the bold face and the play mark in the loud colour. No glass, no pill, no cover.
        androidx.compose.runtime.SideEffect { onBounds(androidx.compose.ui.geometry.Rect.Zero) }
        com.orismusic.client.ui.screens.BrutalistMiniPlayer(
            title = tagOverride?.title ?: metadata.title?.toString().orEmpty(),
            artist = tagOverride?.artist ?: metadata.artist?.toString().orEmpty(),
            playing = isPlaying,
            onToggle = { connection.togglePlayPause() },
            onExpand = onExpand,
            modifier = modifier,
        )
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline

    // The pill wears the song: its body and progress ring lean into the artwork's colour,
    // a little richer while the music is actually playing.
    val artworkTint = com.orismusic.client.ui.components.rememberArtworkColor(artwork)
    val pillColor by androidx.compose.animation.animateColorAsState(
        targetValue = artworkTint?.let {
            androidx.compose.ui.graphics.lerp(
                MaterialTheme.colorScheme.surfaceContainerHigh, it, if (isPlaying) 0.22f else 0.14f,
            )
        } ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = OrisMotion.slow(), label = "mini pill colour",
    )
    val ringColor by androidx.compose.animation.animateColorAsState(
        targetValue = artworkTint?.let { androidx.compose.ui.graphics.lerp(primary, it, 0.65f) } ?: primary,
        animationSpec = OrisMotion.slow(), label = "mini ring colour",
    )

    val miniStyle = com.orismusic.client.settings.NavSettings.miniStyle
    val pillShape = RoundedCornerShape(com.orismusic.client.settings.NavSettings.miniShape.radius)
    Box(
        modifier = modifier
            .then(if (embedded || wide) Modifier.fillMaxWidth() else Modifier.widthIn(max = 340.dp))
            .then(if (embedded || wide) Modifier else Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            // The resting rect, before any swipe translation: the player morph starts here.
            .onGloballyPositioned { onBounds(it.boundsInRoot()) }
            .graphicsLayer {
                // sideways swipes move what is inside the pill, not the pill; only vertical drags move it
                translationY = offY.value
                alpha = 1f - minOf(0.85f, offY.value.coerceAtLeast(0f) / 350f)
            }
            .pointerInput(connection, com.orismusic.client.settings.MotionSettings.miniGestures) {
                if (!com.orismusic.client.settings.MotionSettings.miniGestures) return@pointerInput
                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                val flingPx = 500.dp.toPx()
                val nudgePx = 20.dp.toPx()
                detectDragGestures(
                    onDragStart = { tracker.resetTracking() },
                    onDragEnd = {
                        val velocity = tracker.calculateVelocity()
                        tracker.resetTracking()
                        scope.launch {
                            val x = offX.value; val y = offY.value
                            val flickRight = velocity.x > flingPx && x > nudgePx && abs(velocity.x) > abs(velocity.y)
                            val flickLeft = velocity.x < -flingPx && x < -nudgePx && abs(velocity.x) > abs(velocity.y)
                            val flickUp = velocity.y < -flingPx && y < -nudgePx / 2 && abs(velocity.y) > abs(velocity.x)
                            when {
                                x > skipThreshold || flickRight -> { offX.animateTo(360f, OrisMotion.micro()); connection.seekToPrevious(); offX.snapTo(-360f); offX.animateTo(0f, androidx.compose.animation.core.spring(0.62f, 380f)) }
                                x < -skipThreshold || flickLeft -> { offX.animateTo(-360f, OrisMotion.micro()); connection.seekToNext(); offX.snapTo(360f); offX.animateTo(0f, androidx.compose.animation.core.spring(0.62f, 380f)) }
                                y < -90f || flickUp -> { launch { offY.animateTo(0f, OrisMotion.soft()) }; onExpand() }
                                y > 100f -> { offY.animateTo(500f, OrisMotion.micro()); connection.pause(); dismissed = true; offY.snapTo(0f) }
                                else -> { launch { offX.animateTo(0f, OrisMotion.settle()) }; offY.animateTo(0f, OrisMotion.settle()) }
                            }
                        }
                    },
                    onDragCancel = { tracker.resetTracking(); scope.launch { offX.snapTo(0f); offY.snapTo(0f) } },
                    onDrag = { change, drag ->
                        change.consume()
                        tracker.addPointerInputChange(change)
                        scope.launch {
                            if (abs(drag.x) >= abs(drag.y) && abs(offY.value) < 8f) offX.snapTo(offX.value + drag.x)
                            else offY.snapTo((offY.value + drag.y).coerceAtLeast(-260f))
                        }
                    },
                )
            }
            .heightIn(min = com.orismusic.client.settings.NavSettings.miniHeight.height.dp)
            .then(
                if (embedded) Modifier
                else when (miniStyle) {
                    com.orismusic.client.settings.MiniStyle.Tinted -> Modifier
                        .glassBody(pillShape, pillColor.copy(alpha = 0.5f), pillColor)
                        .border(1.dp, outline.copy(alpha = 0.3f), pillShape)
                    com.orismusic.client.settings.MiniStyle.Solid -> Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, pillShape)
                        .border(1.dp, outline.copy(alpha = 0.3f), pillShape)
                    com.orismusic.client.settings.MiniStyle.Clear -> Modifier
                },
            )
            .pressClickable(onExpand, 0.985f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Artwork with a progress ring around it.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).drawWithContent {
                    drawContent()
                    val stroke = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    val diameter = size.minDimension
                    val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
                    drawArc(outline.copy(alpha = 0.2f), 0f, 360f, false, topLeft, Size(diameter, diameter), style = stroke)
                    drawArc(ringColor, -90f, 360f * (if (duration > 0) (positionState.value.toFloat() / duration).coerceIn(0f, 1f) else 0f), false, topLeft, Size(diameter, diameter), style = stroke)
                },
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(40.dp).graphicsLayer {
                        val d = offX.value
                        translationX = d * 0.3f
                        rotationZ = d * 0.12f
                        val k = 1f - (abs(d) / 900f).coerceAtMost(0.25f)
                        scaleX = k; scaleY = k
                    }.onGloballyPositioned { onCoverBounds(it.boundsInRoot()) }.clip(CircleShape).border(1.dp, outline.copy(alpha = 0.3f), CircleShape),
                ) {
                    Artwork(artwork, Modifier.size(40.dp), CircleShape, metadata.title?.toString(), px = 200, share = true)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(
                Modifier.weight(1f).graphicsLayer {
                    // the song info slides with the finger, thins out and softens as it leaves, then the next one springs in
                    val d = offX.value
                    translationX = d * 0.55f
                    alpha = (1f - abs(d) / 260f).coerceIn(0f, 1f)
                },
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    (tagOverride?.title ?: metadata.title?.toString().orEmpty()),
                    color = onSurface,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                )
                Text(
                    (tagOverride?.artist ?: metadata.artist?.toString().orEmpty()),
                    color = onSurface.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                )
                androidx.compose.animation.AnimatedVisibility(visible = error != null && diagForCurrent) {
                    Text(
                        // A genuinely short label: the pill clips even a first sentence.
                        diagFailure?.let { com.orismusic.client.utils.diagnosticShort(it) }
                            ?: "Playback error",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(4.dp))
            val canSkipPrevious by connection.canSkipPrevious.collectAsState()
            val canSkipNext by connection.canSkipNext.collectAsState()
            // Mini orbit play button, matching the full player's disc and satellite dot.
            val ringAlpha by animateFloatAsState(if (isPlaying) 1f else 0f, OrisMotion.standard(easing = LinearEasing), label = "mini orbit ring")
            val spin = rememberInfiniteTransition(label = "mini orbit spin")
            val degrees by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(OrisMotion.OrbitPeriod, easing = LinearEasing)), label = "mini orbit degrees")
            val ended = playbackState == Player.STATE_ENDED
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(48.dp).clip(CircleShape).clickable {
                    if (ended) {
                        connection.player.seekTo(0, 0)
                        connection.player.playWhenReady = true
                    } else connection.togglePlayPause()
                },
            ) {
                if (!wide) Box(Modifier.size(38.dp).clip(CircleShape).background(primary))
                if (ringAlpha > 0.01f) {
                    androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                        val radius = size.minDimension / 2f - 1.5.dp.toPx()
                        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                        drawCircle(
                            onSurface.copy(alpha = 0.35f * ringAlpha),
                            radius = radius,
                            center = center,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx()),
                        )
                        val rad = Math.toRadians(degrees.toDouble())
                        drawCircle(
                            primary.copy(alpha = ringAlpha),
                            radius = 2.4.dp.toPx(),
                            center = androidx.compose.ui.geometry.Offset(
                                (center.x + radius * kotlin.math.cos(rad)).toFloat(),
                                (center.y + radius * kotlin.math.sin(rad)).toFloat(),
                            ),
                        )
                    }
                }
                Crossfade(isPlaying || ended, label = "mini play") { active ->
                    Icon(
                        imageVector = if (ended) com.orismusic.client.ui.theme.OrisIcons.Replay else if (active) com.orismusic.client.settings.PlayerSettings.playGlyph.pause() else com.orismusic.client.settings.PlayerSettings.playGlyph.play(),
                        contentDescription = if (ended) "Replay" else if (active) "Pause" else "Play",
                        tint = if (wide) onSurface else onPrimary,
                        modifier = Modifier.size(if (wide) 30.dp else 24.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            IconButton(
                enabled = canSkipNext,
                onClick = { connection.seekToNext() },
                modifier = Modifier.size(32.dp),
            ) {
                Icon(com.orismusic.client.settings.PlayerSettings.skipGlyph.next(), "Next", Modifier.size(20.dp), tint = onSurface)
            }
        }
    }
}
