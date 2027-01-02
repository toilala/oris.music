package com.orismusic.client.ui.player

/*
 * Compact player bar. Its pill shape, progress-ring thumbnail, marquee text and wavy mini
 */

import com.orismusic.client.ui.components.glassBody
import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.RectangleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.ui.glass.glassRim
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.pressTiltClickable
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
    docked: Boolean = false,
    onSignIn: () -> Unit = {},
) {
    val metadata = connection.currentMetadata.collectAsState().value
    if (metadata == null) {
        // No pill on screen: an empty rect tells the player morph to fall back to a plain rise.
        androidx.compose.runtime.SideEffect { onBounds(androidx.compose.ui.geometry.Rect.Zero) }
        return
    }
    // The pill's transport keys answer the finger the same way the player's do.
    val pillView = androidx.compose.ui.platform.LocalView.current
    val pillTick: () -> Unit = {
        if (com.orismusic.client.settings.PlayerSettings.haptics) {
            pillView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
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
            onToggle = { pillTick(); connection.togglePlayPause() },
            onExpand = onExpand,
            modifier = modifier,
            progress = { if (duration > 0) positionState.value.toFloat() / duration else 0f },
        )
        return
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val outline = MaterialTheme.colorScheme.outline

    // The pill wears the song's own colour. It is the page colour the player face paints, from the
    // cover's own tone and lifted the same way, so the bar and the player read as one thing rather
    // than a bar in the app's palette sitting over a player in the artwork's.
    val pillTone = com.orismusic.client.ui.player.skin.rememberCoverTone(artwork, null)
    val pillColor = com.orismusic.client.ui.player.skin.liftedPage(
        com.orismusic.client.ui.player.skin.WashColour.page(pillTone.dominant),
        0.34f,
    )
    // The ink on the pill is chosen the same way the face chooses it: by measured contrast against
    // the colour the pill actually is, not by a fixed assumption.
    val pillL = pillColor.luminance()
    val onPill = if ((pillL + 0.05f) / 0.056f > 1.05f / (pillL + 0.05f)) Color(0xFF16151C) else Color.White
    val accent = onPill

    val miniStyle = com.orismusic.client.settings.NavSettings.miniStyle
    // The mini player wears the same style as the bar: one customization, one surface language. A
    // glass bar beside a painted player would be two apps on one screen.
    val custom = com.orismusic.client.settings.CustomSettings.values
    val glassStyle = custom.style == com.orismusic.client.settings.SurfaceStyle.LiquidGlass
    val bodyTint = (custom.songTint / 100f).coerceIn(0f, 1f)
    val density = androidx.compose.ui.platform.LocalDensity.current
    // Alone at the foot of the page the pill is a capsule. Sitting against the dock its ends have
    // to be square, or a round end meets a straight bar and looks like a mistake. The radius is
    // animated between the two so it settles instead of snapping, on the app's own spring.
    val cornerTarget = if (docked) 8.dp else 28.dp
    val corner by androidx.compose.animation.core.animateDpAsState(
        cornerTarget,
        androidx.compose.animation.core.spring(dampingRatio = 0.9f, stiffness = 320f),
        label = "pill corner",
    )
    val pillShape = RoundedCornerShape(corner)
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
                                x > skipThreshold || flickRight -> { offX.animateTo(360f, OrisMotion.micro()); pillTick(); connection.seekToPrevious(); offX.snapTo(-360f); offX.animateTo(0f, androidx.compose.animation.core.spring(0.62f, 380f)) }
                                x < -skipThreshold || flickLeft -> { offX.animateTo(-360f, OrisMotion.micro()); pillTick(); connection.seekToNext(); offX.snapTo(360f); offX.animateTo(0f, androidx.compose.animation.core.spring(0.62f, 380f)) }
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
            // One height for the whole stack: the pill and the dock are the same instrument.
            .heightIn(min = 64.dp)
            // Nothing inside the pill may leave its outline, the progress line included.
            .clip(pillShape)
            .drawWithContent {
                drawContent()
                // Where you are, said along the foot of the pill in the look's accent: the same
                // hairline language as every seek in the app, and no ring around the thumbnail.
                val track = 2.dp.toPx()
                // The line lives inside the pill, not across its feet: it starts and ends where the
                // corner curve has finished, so it can never poke out of the shape it belongs to.
                val curve = corner.toPx()
                val left = curve * 0.9f
                val right = size.width - left
                val y = size.height - track / 2f
                drawLine(
                    accent.copy(alpha = 0.18f), Offset(left, y), Offset(right, y), track, StrokeCap.Round,
                )
                val played = if (duration > 0) (positionState.value.toFloat() / duration).coerceIn(0f, 1f) else 0f
                if (played > 0f) {
                    drawLine(
                        accent, Offset(left, y), Offset(left + (right - left) * played, y), track, StrokeCap.Round,
                    )
                }
            }
            // A soft shadow, low and wide, so a bar this close to the page still reads as sitting on
            // it rather than as a hole in the list. The paper look has its rules for that job and
            // takes none of this.
            .then(
                if (embedded) Modifier
                else Modifier.shadow(
                    elevation = 12.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.14f),
                ),
            )
            .then(
                // In the Liquid Glass look the pill carries no opaque body at all: what is behind it
                // is blurred and tinted, which is the difference between glass and a see-through
                // rectangle.
                if (embedded) Modifier
                // Under the glass style the body is still painted, at the strength the customization
                // names, and the glass goes over it: a blurred backdrop alone leaves a hole wherever
                // there is nothing behind it to blur.
                else if (glassStyle) Modifier.background(pillColor.copy(alpha = bodyTint), pillShape)
                else when (miniStyle) {
                    // The pill is opaque in every style: the look's own surface, not a window onto
                    // the list behind it. A translucent bar over a bright cover was the one place
                    // the page's colour came through the controls and made the words hard to read.
                    com.orismusic.client.settings.MiniStyle.Tinted -> Modifier
                        .background(pillColor, pillShape)
                    com.orismusic.client.settings.MiniStyle.Solid -> Modifier
                        .background(pillColor, pillShape)
                    com.orismusic.client.settings.MiniStyle.Clear -> Modifier
                },
            )
            .pressTiltClickable(onExpand, pressedScale = 0.97f, maxTiltDegrees = 6f),
    ) {
        if (glassStyle && !embedded) {
            com.orismusic.client.ui.glass.GlassPillBackground(
                state = com.orismusic.client.ui.glass.PageGlass.current
                    ?: remember { com.orismusic.client.ui.glass.GlassState() },
                blurRadius = { with(density) { custom.blurDp.dp.toPx() } },
                tint = pillColor.copy(alpha = bodyTint),
                shape = pillShape,
                modifier = Modifier.matchParentSize(),
            )
            // The rim is what makes the pill a surface rather than a hole: a caught-light edge and
            // a sheen under the top, drawn on the glass itself.
            Box(Modifier.matchParentSize().glassRim(pillShape))
        }
        Row(
            // A taller bar with the cover inset: the artwork reads as an object on the pill rather
            // than as the pill's own edge, and the two lines of type get room to breathe.
            modifier = Modifier.height(custom.songHeightDp.dp).padding(start = 8.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The cover is the pill's leading end, not a thumbnail sitting in it: full height, no
            // gap, its own corners taken from the pill's, so the artwork and the bar are one object.
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.height(48.dp).width(48.dp).clip(RoundedCornerShape(14.dp)).graphicsLayer {
                    val d = offX.value
                    translationX = d * 0.3f
                    rotationZ = d * 0.12f
                    val k = 1f - (abs(d) / 900f).coerceAtMost(0.25f)
                    scaleX = k; scaleY = k
                }.onGloballyPositioned { onCoverBounds(it.boundsInRoot()) },
            ) {
                Artwork(artwork, Modifier.fillMaxSize(), RoundedCornerShape(14.dp), metadata.title?.toString(), px = 300, share = true)
            }
            Spacer(Modifier.width(14.dp))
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
                    color = onPill,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // The failure takes the artist's line rather than adding a third one. A third line
                // grew the pill taller than its own cover, which left the artwork a short block in
                // a tall bar instead of the bar's leading end.
                val needsSignIn by com.orismusic.client.utils.PlaybackDiagnostic.guestRefusal.collectAsState()
                val failureLine = if (error != null && diagForCurrent) {
                    if (needsSignIn) "Sign in to play"
                    else diagFailure?.let { com.orismusic.client.utils.diagnosticShort(it) } ?: "Playback error"
                } else null
                Text(
                    failureLine ?: (tagOverride?.artist ?: metadata.artist?.toString().orEmpty()),
                    color = if (failureLine != null) MaterialTheme.colorScheme.error else onPill.copy(alpha = 0.70f),
                    fontSize = 12.5.sp,
                    lineHeight = 16.sp,
                    modifier = if (failureLine != null && needsSignIn) Modifier.clickable { onSignIn() } else Modifier,
                    // One line, cut with an ellipsis. The marquee made the second line drift on its
                    // own while the title stood still, which read as two things moving at once in a
                    // bar the height of a thumb.
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

            }
            // Skip, then play. The pill had one mark and a swipe for the rest, so the only way
            // forward was a gesture nothing on the bar mentioned.
            Box(
                Modifier.size(40.dp).pressClickable({ pillTick(); connection.seekToNext() }, 0.90f),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    androidx.compose.material.icons.Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = onPill.copy(alpha = 0.86f),
                    modifier = Modifier.size(22.dp),
                )
            }
            val ended = playbackState == Player.STATE_ENDED
            Box(
                Modifier.size(44.dp).pressClickable({
                    if (ended) {
                        connection.player.seekTo(0, 0)
                        connection.player.playWhenReady = true
                    } else { pillTick(); connection.togglePlayPause() }
                }, 0.90f),
                contentAlignment = Alignment.Center,
            ) {
                // The mark squashes into the next one instead of swapping on the frame: the
                // outgoing glyph shrinks under a spring, the incoming one springs up to size, and
                // a short crossfade keeps the swap from flickering.
                val mark = if (isPlaying || ended) androidx.compose.material.icons.Icons.Rounded.Pause
                else androidx.compose.material.icons.Icons.Rounded.PlayArrow
                AnimatedContent(
                    targetState = mark,
                    transitionSpec = {
                        (fadeIn(OrisMotion.micro()) +
                            scaleIn(OrisMotion.pressRelease(), initialScale = 0.62f)).togetherWith(
                            fadeOut(OrisMotion.micro()) +
                                scaleOut(OrisMotion.pressSquish(), targetScale = 0.62f))
                    },
                    label = "pill mark",
                ) { glyph ->
                    Icon(
                        glyph,
                        contentDescription = if (glyph == androidx.compose.material.icons.Icons.Rounded.Pause) "Pause" else "Play",
                        tint = onPill,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}
