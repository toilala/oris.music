package com.orismusic.client.ui.player.skin

import androidx.compose.ui.draw.blur
import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.orismusic.client.settings.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.player.ClusterButton
import com.orismusic.client.ui.utils.stableNavigationBarsPadding
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import com.orismusic.client.ui.player.PlayerChipShape
import com.orismusic.client.ui.player.PlayerTextButtonColor
import com.orismusic.client.ui.theme.OrisIcons
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private val LyricSlideSpring = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
    dampingRatio = 0.84f, stiffness = 290f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1),
)
private val LyricSettleSpring = androidx.compose.animation.core.spring<androidx.compose.ui.unit.IntOffset>(
    dampingRatio = 0.96f, stiffness = 340f, visibilityThreshold = androidx.compose.ui.unit.IntOffset(1, 1),
)

private val LabelPaper = Color(0xFFEDE4D3)
private val Vinyl = Color(0xFF1D1D21)
private val LabelRed = Color(0xFFC8452C)
// The played rim runs from the label's red into a warmer metal as the side goes on, so the seek
// reads as wear on the edge rather than a progress bar in a single flat colour.
private val RimWarm = Color(0xFFE3A75C)
private val ArmMetal = Color(0xFFD8D8DE)
private val ArmMetalDark = Color(0xFF3A3A40)

// The disc hangs off the top left of the face: centre off-frame, most of the record visible.
// The tonearm pivots off the disc's top right shoulder, far enough out that the wand reads
// like a real deck's: down from the corner onto the rim.
private const val ArmPivotX = 1.06f
private const val ArmPivotY = 0.04f
// 33 1/3 rpm in degrees per second.

private fun armAngleFor(positionMs: Long, durationMs: Long, startDeg: Float, endDeg: Float): Float =
    if (durationMs <= 0L) startDeg
    else startDeg + (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) * (endDeg - startDeg)

private fun armMsFor(angleDeg: Float, durationMs: Long, startDeg: Float, endDeg: Float): Long =
    (((angleDeg - startDeg) / (endDeg - startDeg)).coerceIn(0f, 1f) * durationMs).toLong()

/**
 * Label: the turntable face. A giant record rides off the top left corner, cover art as its
 * label, spinning at 33 1/3 and easing to a stop when the music does. The tonearm follows the
 * song, lifts on pause and swings on seeks; drag it to scrub. The red ring on the rim
 * is the seekbar and stays in view. The transport is the house chip
 * stack on the right, title and format badge bottom left. Tap the record to play or pause,
 * swipe up for lyrics, swipe down to close.
 */
@Composable
fun LabelFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    // The label page is a fixed near-black with the artwork blurred over it, so the ink is
    // always light whatever the cover is. Pinning it here means a pale sleeve cannot turn the
    // words dark on a dark page.
    androidx.compose.runtime.CompositionLocalProvider(
        com.orismusic.client.ui.player.LocalPlayerInkDark provides false,
    ) {
        LabelFaceBody(state, modifier)
    }
}

@Composable
private fun LabelFaceBody(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    // The platter: a free-running spin that winds up and coasts down, never snaps.
    val spinDeg = remember { mutableFloatStateOf(0f) }
    val spinTarget = if (VinylSettings.spins) VinylSettings.speed.dps else 0f
    val spinSpeed = remember { Animatable(if (state.playing) spinTarget else 0f) }
    LaunchedEffect(state.playing, spinTarget) {
        spinSpeed.animateTo(
            if (state.playing) spinTarget else 0f,
            tween(if (state.playing) 1500 else 2400),
        )
    }
    LaunchedEffect(state.playing) {
        // Frames only while spinning up, turning or coasting down; a stopped platter sleeps.
        var last = -1L
        while (state.playing || spinSpeed.isRunning) {
            withFrameNanos { now ->
                if (last > 0L) {
                    spinDeg.floatValue = (spinDeg.floatValue + spinSpeed.value * (now - last) / 1_000_000_000f) % 360f
                }
                last = now
            }
        }
    }

    val armLift = remember { Animatable(0f) }
    // The hand on the record: the needle lifts off when the music stops and drops back down when
    // it starts, and a new song gets a fresh drop rather than the arm sliding across the grooves.
    LaunchedEffect(state.playing, state.title) {
        if (!state.playing) {
            armLift.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 150f))
            return@LaunchedEffect
        }
        armLift.snapTo(1f)
        kotlinx.coroutines.delay(200)
        armLift.animateTo(0f, spring(dampingRatio = 0.42f, stiffness = 210f))
    }
    val scrubMs = remember { mutableLongStateOf(-1L) }
    val armDragging = remember { mutableStateOf(false) }

    // The rim ring is the seekbar: any touch brings it back, then it rests out of sight.
    val arcTouch = remember { mutableLongStateOf(0L) }
    var arcAwake by remember { mutableStateOf(true) }
    LaunchedEffect(arcTouch.longValue) {
        arcAwake = true
        kotlinx.coroutines.delay(2600)
        arcAwake = false
    }
    val arcAlpha by androidx.compose.animation.core.animateFloatAsState(
        1f, tween(450), label = "arc fade",
    )

    // A vertical pull on the face itself: down closes the player, up opens the lyrics.
    val pull = remember { mutableFloatStateOf(0f) }
    val pullScope = rememberCoroutineScope()

    val seekSwing = remember { mutableStateOf(false) }

    // The player reports the position about once a second; this carries it between reports so the
    // ring and the needle glide instead of stepping.
    val glidePos = remember { mutableFloatStateOf(state.position().toFloat()) }
    LaunchedEffect(Unit) {
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                val real = state.position().toFloat()
                val dtMs = if (last > 0L) (now - last) / 1_000_000f else 0f
                last = now
                val predicted = glidePos.floatValue + if (state.playing) dtMs else 0f
                glidePos.floatValue = if (abs(real - predicted) > 1800f || !state.playing) real else predicted + (real - predicted) * 0.12f
            }
        }
    }

    // The paper face sits on a dark base: the wash may be missing (no cover yet) and the ink is
    // always white, so the app background must never be what shows through.
    BoxWithConstraints(modifier.fillMaxSize().background(Color(0xFF0B0B0D)).graphicsLayer {
        translationY = pull.floatValue.coerceAtLeast(0f) * 0.35f
    }) {
        // The cover is the page. Sharp, full bleed, cropped to the screen, with the record riding
        // on it. It used to be a square sleeve over a blurred copy of itself, and because the disc
        // covers nine tenths of the sleeve, almost everything the eye saw around the record was
        // the blur: a sharp band at the top left and a soft ghost of the rest. This is the same
        // answer the cover gave on the other face, at the largest request the art host serves.
        // The picture is pushed back: it is the page under the record, not a second subject, so it
        // is softened and darkened rather than shown at full strength.
        FaceCoverArt(state.artUrl, Modifier.fillMaxSize().blur(7.dp), state.title, 2000)
        // A scrim over the page so the record's edge separates from it and the words stay legible.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.58f),
                    0.30f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.46f),
                    0.62f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.72f),
                    1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.90f),
                ),
            ),
        )
        val wPx = constraints.maxWidth.toFloat()
        val hPx = constraints.maxHeight.toFloat()
        val span = VinylSettings.size.k
        val cx = VinylSettings.shift.x
        val cy = VinylSettings.height.y
        val armRight = VinylSettings.armSide == VinylSide.Right
        val armOn = VinylSettings.arm
        // The whole record always fits the window: the disc is never larger than the screen, and
        // its centre is held far enough in that no edge of the vinyl leaves the frame, whatever
        // size, shift or height the record player is set to.
        val discDp = minOf(maxWidth * span, maxHeight)
        val discPx = with(androidx.compose.ui.platform.LocalDensity.current) { discDp.toPx() }
        val discR = discPx / 2f
        val discCenterX = if (wPx > discPx) (wPx * cx).coerceIn(discR, wPx - discR) else wPx / 2f
        val discCenterY = if (hPx > discPx) (hPx * cy).coerceIn(discR, hPx - discR) else hPx / 2f
        val discC = Offset(discCenterX, discCenterY)
        val pivot = Offset(wPx * (if (armRight) ArmPivotX else 1f - ArmPivotX), hPx * ArmPivotY)
        val reach = wPx * VinylSettings.armLength.k

        // The arm's swing from rim to label, worked out from the deck's geometry so the
        // needle tracks the record on any screen.
        val pivotToCenter = sqrt((discC.x - pivot.x) * (discC.x - pivot.x) + (discC.y - pivot.y) * (discC.y - pivot.y))
        val phiDeg = Math.toDegrees(atan2((discC.y - pivot.y).toDouble(), (discC.x - pivot.x).toDouble())).toFloat()
        fun armTheta(radius: Float): Float {
            val cosA = ((pivotToCenter * pivotToCenter + reach * reach - radius * radius) / (2f * pivotToCenter * reach)).coerceIn(-1f, 1f)
            val swing = Math.toDegrees(acos(cosA).toDouble()).toFloat()
            return if (armRight) phiDeg - swing else phiDeg + swing
        }
        val armStart = armTheta(discR * 0.985f)
        val armEnd = armTheta(discR * 0.52f)

        val armAngle = remember(armStart) { Animatable(armStart) }

        // The arm: follows the playhead, swings on seeks, never fights the hand dragging it.
        LaunchedEffect(state.playing, state.duration, armStart, armEnd) {
            var swing: kotlinx.coroutines.Job? = null
            while (true) {
                withFrameNanos { }
                if (armDragging.value) continue
                val target = armAngleFor(glidePos.floatValue.toLong(), state.duration, armStart, armEnd)
                if (abs(target - armAngle.value) > 1.5f) {
                    if (swing?.isActive != true) {
                        // A jump, not a groove: lift the needle, swing across, drop back on the record.
                        swing = launch {
                            seekSwing.value = true
                            armLift.animateTo(1f, tween(160))
                            armAngle.animateTo(target, spring(dampingRatio = 0.72f, stiffness = 92f))
                            seekSwing.value = false
                        }
                    }
                } else if (!armAngle.isRunning) {
                    armAngle.snapTo(target)
                }
            }
        }
        // Paused, held or mid-swing: the needle cues up off the vinyl and its shadow stretches.
        LaunchedEffect(state.playing, armDragging.value, seekSwing.value) {
            armLift.animateTo(if (armDragging.value || !state.playing || seekSwing.value) 1f else 0f, tween(280))
        }

        // A new song starting: the stylus trace draws itself along the rim for a moment.
        val trace = remember { Animatable(0f) }
        LaunchedEffect(state.title, state.artist) {
            if (!state.playing) return@LaunchedEffect
            trace.snapTo(0f)
            trace.animateTo(1f, tween(700))
            trace.animateTo(0f, tween(450))
        }

        // The record itself: vinyl, grooves and the cover as its label, all turning together.
        Box(
            Modifier
                .size(discDp)
                .align(Alignment.TopStart)
                .offset(
                    x = with(androidx.compose.ui.platform.LocalDensity.current) { (discCenterX / density).dp } - discDp / 2,
                    y = with(androidx.compose.ui.platform.LocalDensity.current) { (discCenterY / density).dp } - discDp / 2,
                )
                .graphicsLayer { rotationZ = spinDeg.floatValue }
                // The record turns every frame, so its strokes and its band list are built once
                // per size rather than once per frame.
                .drawWithCache {
                    val r = size.minDimension / 2f
                    val grooves = VinylSettings.grooves.alpha
                    val grooveStroke = Stroke(1f)
                    val grooveStep = 4.dp.toPx()
                    val grooveFloor = r * 0.47f
                    val grooveTop = r * 0.985f
                    val bandStroke = Stroke(3.dp.toPx())
                    val bands = floatArrayOf(0.62f, 0.74f, 0.86f)
                    val outerStroke = Stroke(1.2.dp.toPx())
                    val deadWaxStroke = Stroke(1.dp.toPx())
                    val labelStroke = Stroke(1.5.dp.toPx())
                    val rimStroke = Stroke(2.5.dp.toPx())
                    val outerRadius = r - 1.dp.toPx()
                    onDrawBehind {
                        drawCircle(Vinyl, r)
                        var gr = grooveTop
                        while (gr > grooveFloor) {
                            drawCircle(Color.White.copy(alpha = grooves), gr, center, style = grooveStroke)
                            gr -= grooveStep
                        }
                        // The quiet bands between tracks.
                        for (f in bands) {
                            drawCircle(Color.Black.copy(alpha = 0.4f), r * f, center, style = bandStroke)
                        }
                        drawCircle(Color.White.copy(alpha = 0.32f), outerRadius, center, style = outerStroke)
                        // The played part of the record, drawn as a lighter band of grooves from
                        // the outer edge inward: the record itself says how far into the song it
                        // is, so the position is on the object and not only on a bar under it.
                        val played = (state.position().toFloat() / state.duration.coerceAtLeast(1L)).coerceIn(0f, 1f)
                        if (played > 0f) {
                            val playedStroke = Stroke(1.4.dp.toPx())
                            val playedFrom = grooveTop - (grooveTop - grooveFloor) * played
                            var pr = grooveTop
                            while (pr > grooveFloor) {
                                if (pr <= playedFrom) {
                                    drawCircle(LabelRed.copy(alpha = 0.22f), pr, center, style = playedStroke)
                                }
                                pr -= grooveStep
                            }
                        }
                        // Dead wax between the grooves and the label.
                        drawCircle(Color.White.copy(alpha = 0.14f), r * 0.455f, center, style = deadWaxStroke)
                        // The paper ring the cover sits in, so the label reads even while art loads.
                        drawCircle(LabelPaper, r * 0.435f)
                        drawCircle(LabelRed, r * 0.435f, center, style = labelStroke)
                        // A pale rim at the label's own edge, so a dark cover still reads as a circle.
                        drawCircle(LabelPaper, r * 0.505f, center, style = rimStroke)
                        // A glint caught on the grooves. It is drawn inside the turning layer, so
                        // it travels round as the record does: on a black disc the grooves alone
                        // are circles and a turning record with no glint reads as a still one.
                        drawCircle(
                            Brush.sweepGradient(
                                0.00f to Color.Transparent,
                                0.055f to Color.White.copy(alpha = 0.13f),
                                0.13f to Color.Transparent,
                                0.50f to Color.Transparent,
                                0.555f to Color.White.copy(alpha = 0.07f),
                                0.63f to Color.Transparent,
                                1.00f to Color.Transparent,
                                center = center,
                            ),
                            r * 0.90f,
                            center,
                        )
                        // Paper tooth on the ring: a ring of hairlines that only shows as texture.
                        // Drawn in the cached layer, so it costs nothing while the record turns.
                        val tooth = Color.White.copy(alpha = 0.05f)
                        var tr = r * 0.512f
                        while (tr < r * 0.60f) {
                            drawCircle(tooth, tr, center, style = Stroke(1f))
                            tr += 1.2.dp.toPx()
                        }
                    }
                },
        ) {
            // A real label is printed, not a photograph. Cropping the cover into the circle cut
            // the title in half ("S DAVIS") and read as a mistake, so the label now carries the
            // cover's own colour and lets the paper rings around it do the rest.
            val labelTone = rememberCoverTone(state.artUrl, state.previewArt)
            // The hue is the cover's, mixed part of the way to the paper: a nearly black cover
            // would otherwise print a label that reads as a hole in the record.
            val labelInk = androidx.compose.ui.graphics.lerp(LabelPaper, labelTone.dominant, 0.45f)
            Box(
                Modifier.size(discDp * VinylSettings.label.k).align(Alignment.Center)
                    .clip(CircleShape).background(labelInk),
            ) {
                // A record's label carries the art, small and round. A flat disc of colour reads
                // as a placeholder however good the colour is.
                com.orismusic.client.ui.components.Artwork(
                    state.artUrl,
                    Modifier.fillMaxSize().graphicsLayer { alpha = 0.94f },
                    CircleShape,
                    state.title,
                    px = 400,
                )
                // A thin wash of the label's own colour over the art, so the spindle and the paper
                // ring still read as print on a label rather than as a photo in a hole.
                Box(Modifier.fillMaxSize().background(labelInk.copy(alpha = 0.14f)))
            }
            // The spindle: a punched hole, with a lit edge on the top of the bore and a shadow
            // inside it, so it reads as a hole in paper rather than a dark dot.
            Box(
                Modifier
                    .size(discDp * 0.038f)
                    .align(Alignment.Center)
                    .drawBehind {
                        drawCircle(Color(0xFF07070A))
                        drawArc(
                            Color.White.copy(alpha = 0.28f), 190f, 160f, false,
                            topLeft = Offset(0f, 0f), size = size, style = Stroke(1.dp.toPx()),
                        )
                        drawCircle(Color.Black.copy(alpha = 0.55f), size.minDimension * 0.42f)
                    },
            )
        }

        // Everything the light and the hand touch: sheen, the red ring, the arm, the gestures.
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    // The record's shadow, and a sheen that stays with the light, not the vinyl.
                    drawCircle(Color.Black.copy(alpha = 0.45f), discR * 0.985f, Offset(discC.x + 5.dp.toPx(), discC.y + 7.dp.toPx()), style = Stroke(16.dp.toPx()))
                    drawCircle(
                        Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.26f * VinylSettings.sheen.k), Color.Transparent, Color.White.copy(alpha = 0.12f * VinylSettings.sheen.k)),
                            start = Offset(discC.x - discR, discC.y - discR),
                            end = Offset(discC.x + discR, discC.y + discR),
                        ),
                        discR, discC,
                    )

                    // The seek ring lives on the stretch of rim the screen can see: from where
                    // the record crosses the top edge round to its bottom.
                    val inset = 5.dp.toPx()
                    val rArc = discR - inset
                    val wholeRing = discC.y >= rArc
                    var enterDeg = if (wholeRing) -90f else Math.toDegrees(asin((0f - discC.y) / rArc).toDouble()).toFloat()
                    if (!enterDeg.isFinite()) enterDeg = -90f
                    val sweepAll = if (wholeRing) 360f else 90f - enterDeg
                    val progress = if (scrubMs.longValue >= 0L && state.duration > 0) {
                        scrubMs.longValue.toFloat() / state.duration
                    } else if (state.duration > 0) {
                        (glidePos.floatValue / state.duration).coerceIn(0f, 1f)
                    } else 0f
                    // One control for every seek in the app: the rim is as thick as the seek weight
                    // says, because a second slider for the same line was a setting he would find in
                    // five minutes and call dead.
                    val ringPx = com.orismusic.client.settings.PlayerSettings.seekWeight.weightDp.dp.toPx()
                    // No seek arc on this face: the arm is the position, and two indicators on the
                    // same rim read as one smudge. The rim is still the drag target, it just
                    // does not draw a second playhead.
                    if (armOn) drawArm(pivot, armAngle.value, reach, armLift.value)
                }
                .pointerInput(state.duration) {
                    val grabPx = 30.dp.toPx()
                    val commitPx = 40.dp.toPx()
                    val flingPx = 600.dp.toPx()
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        arcTouch.longValue++
                        val onArm = armOn && distanceToArm(down.position, pivot, armAngle.value, reach) < grabPx
                        if (onArm && state.duration > 0) {
                            down.consume()
                            armDragging.value = true
                            if (PlayerSettings.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            scope.launch { armAngle.stop() }
                            // It turns by as much as the finger does round the pivot, from wherever it was taken.
                            val grabbed = armAngle.value - degreesOf(down.position, pivot)
                            var lastTickSecond = -1L
                            scrubMs.longValue = armMsFor(armAngle.value, state.duration, armStart, armEnd)
                            drag(down.id) { change ->
                                change.consume()
                                val next = (degreesOf(change.position, pivot) + grabbed).coerceIn(minOf(armStart, armEnd), maxOf(armStart, armEnd))
                                scope.launch { armAngle.snapTo(next) }
                                val ms = armMsFor(next, state.duration, armStart, armEnd)
                                scrubMs.longValue = ms
                                val tenSeconds = ms / 10_000L
                                if (tenSeconds != lastTickSecond) {
                                    if (lastTickSecond >= 0L && PlayerSettings.haptics) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    }
                                    lastTickSecond = tenSeconds
                                }
                            }
                            val landed = scrubMs.longValue.coerceIn(0L, state.duration)
                            state.onSeekTo(landed)
                            // Hold the ring and needle on the spot until the player has really arrived,
                            // so they never hop back to the old position and forward again.
                            glidePos.floatValue = landed.toFloat()
                            armDragging.value = false
                            scope.launch {
                                val started = System.nanoTime()
                                while (abs(state.position() - landed) > 1200L && System.nanoTime() - started < 2_000_000_000L) {
                                    kotlinx.coroutines.delay(30)
                                }
                                if (!armDragging.value) scrubMs.longValue = -1L
                            }
                            return@awaitEachGesture
                        }
                        // Not the arm: a tap on the record plays or pauses, a vertical pull turns the page.
                        var vertical = false
                        var horizontal = false
                        val slop = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                            val dx = abs(change.position.x - down.position.x)
                            val dy = abs(change.position.y - down.position.y)
                            if (dy > dx) {
                                vertical = true
                                change.consume()
                            } else {
                                horizontal = true
                            }
                        }
                        if (slop == null) {
                            val dx = down.position.x - discC.x
                            val dy = down.position.y - discC.y
                            val onRecord = dx * dx + dy * dy <= discR * discR
                            if (!horizontal && onRecord && VinylSettings.tapToPause && (state.duration > 0 || state.playing)) state.onPlayPause()
                            return@awaitEachGesture
                        }
                        if (!vertical) return@awaitEachGesture
                        val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                        tracker.addPointerInputChange(slop)
                        drag(slop.id) { change ->
                            change.consume()
                            tracker.addPointerInputChange(change)
                            pull.floatValue += change.position.y - change.previousPosition.y
                        }
                        val settled = pull.floatValue
                        val velocity = tracker.calculateVelocity().y
                        val quick = abs(velocity) > flingPx && abs(settled) > 8.dp.toPx() && (settled > 0f) == (velocity > 0f)
                        if (settled > commitPx || (settled > 0f && quick)) { pull.floatValue = 0f; state.onCollapse() }
                        else if (settled < -commitPx || (settled < 0f && quick)) { pull.floatValue = 0f; state.onOpenLyrics() }
                        else {
                            // A pull that does not commit springs back into place instead of jumping,
                            // and it carries the hand's velocity with it: a flick that did not go far
                            // enough still throws the face back rather than letting it glide home.
                            pullScope.launch {
                                androidx.compose.animation.core.animate(
                                    initialValue = pull.floatValue, targetValue = 0f,
                                    initialVelocity = velocity,
                                    animationSpec = PlayerMotion.PageClose,
                                ) { v, _ -> pull.floatValue = v }
                            }
                        }
                    }
                },
        )

        // Top bar, as before.
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).stableStatusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                Icon(OrisIcons.KeyboardArrowDown, "Collapse", tint = PlayerTextButtonColor.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
            }
        }

        // The transport used to be seven chips stacked down one side, which is the furniture he
        // keeps calling garbage. It is one row now: the same grammar the Oris face uses, so the
        // two faces are one system rather than two styles. Everything the rail carried is still
        // here, in the foot row under it.


        // The stack he asked for on Nov 30, restored: labelled keys down the right side, in the
        // app's own marks, with the filled circle play key in the middle of them. It is the only
        // transport on this face; a second row underneath would carry the same keys twice.
        val stackView = androidx.compose.ui.platform.LocalView.current
        val stackTick = {
            if (com.orismusic.client.settings.PlayerSettings.haptics) {
                stackView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).offset(y = maxHeight * 0.2f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StackKey("LIKE", active = state.liked, mark = {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(
                        if (state.liked) com.orismusic.client.R.drawable.flagship_heart
                        else com.orismusic.client.R.drawable.flagship_heart_outline,
                    ),
                    contentDescription = if (state.liked) "Liked" else "Like",
                    colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(PlayerTextButtonColor),
                    modifier = Modifier.size(26.dp),
                )
            }) { state.onToggleLike() }
            StackKey("PREV", mark = {
                SkipMark(back = true, tint = PlayerTextButtonColor, size = 26)
            }, enabled = state.canPrevious) { stackTick(); state.onPrevious() }
            // The play key sits in the same slot as every other key, at the size the stack can
            // carry: the 72dp disc was the heaviest object on the page and broke the rhythm.
            StackKey("PLAY", mark = {
                FacePlayKey(state.playing, PlayerTextButtonColor, Color(0xFF101010), {
                    stackTick(); state.onPlayPause()
                }, diameter = 44)
            }) { stackTick(); state.onPlayPause() }
            StackKey("NEXT", mark = {
                SkipMark(back = false, tint = PlayerTextButtonColor, size = 26)
            }, enabled = state.canNext) { stackTick(); state.onNext() }
            StackKey("LYRICS", mark = {
                androidx.compose.material3.Icon(
                    OrisIcons.Lyrics, contentDescription = "Lyrics",
                    tint = PlayerTextButtonColor, modifier = Modifier.size(24.dp),
                )
            }) { state.onOpenLyrics() }
            StackKey("MORE", mark = {
                androidx.compose.material3.Icon(
                    Icons.Rounded.MoreVert, contentDescription = "More",
                    tint = PlayerTextButtonColor, modifier = Modifier.size(24.dp),
                )
            }) { state.onOpenTray() }
        }
        // A plain horizontal volume slider in the clear band between the record and the lyrics,
        // on the side opposite the button stack. It sets the phone's media volume.
        val sliderOn = VinylSettings.knob
        if (sliderOn) com.orismusic.client.ui.player.HorizontalVolumeSlider(
            Modifier.align(if (VinylSettings.controlsSide == VinylSide.Right) Alignment.CenterStart else Alignment.CenterEnd)
                .padding(start = if (VinylSettings.controlsSide == VinylSide.Right) 28.dp else 116.dp,
                    end = if (VinylSettings.controlsSide == VinylSide.Right) 116.dp else 28.dp)
                .offset(y = maxHeight * 0.14f),
        )

        // No rail to clear any more, so the words run the full width, and the block they sit in
        // ends where the record does rather than where the old stack of chips used to start.
        val lyricsLift = when (VinylSettings.lyricsPos) { VinylLyricsPos.Low -> (-22).dp; VinylLyricsPos.Regular -> 0.dp; VinylLyricsPos.High -> maxHeight * 0.08f }
        // The synced lines, in the clear band between the bottom of the record and the title.
        // The stack is back on this side, so the words stop at its edge: the play key sits in the
        // middle of the stack and a line running under it reads as a bug, not a layout.
        val stackInset = 8.dp + 72.dp + 8.dp
        if (VinylSettings.lyrics) FaceLyrics(
            state,
            Modifier.align(Alignment.BottomStart).stableNavigationBarsPadding().padding(start = 24.dp, end = stackInset, bottom = 138.dp + lyricsLift).fillMaxWidth().height(maxHeight * 0.13f),
        )

        // Title, artist, the times, the transport and the foot, one block at the bottom.
        // The system bar is not a place for type: the times sat in the nav band, so the whole
        // foot lifts by the inset instead of hugging the edge.
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().stableNavigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = PlayerTextButtonColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (!state.badgeText.isNullOrBlank()) {
                    Text(
                        state.badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = PlayerTextButtonColor.copy(alpha = 0.75f),
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 8.dp)
                            .border(1.dp, PlayerTextButtonColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                state.artist,
                style = MaterialTheme.typography.titleMedium,
                color = PlayerTextButtonColor.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.artistTap(state),
            )
            // The rim ring is the seek and it is the only one on this face, so all that is left
            // here is the two numbers: where the song is, and how long it is.
            Spacer(Modifier.height(10.dp))
            VinylTimes(state)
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

private fun DrawScope.drawArm(pivot: Offset, angleDeg: Float, reach: Float, lift: Float) {
    // A cueing lift reads as the needle rising: a touch of back-swing and a longer shadow.
    val swung = angleDeg - lift * 5.5f
    val a = Math.toRadians(swung.toDouble())
    val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
    val tip = Offset(pivot.x + dir.x * reach, pivot.y + dir.y * reach)
    val counter = Offset(pivot.x - dir.x * reach * 0.13f, pivot.y - dir.y * reach * 0.13f)
    val shadowOff = Offset(2.5.dp.toPx() * (1f + lift * 1.8f), 3.5.dp.toPx() * (1f + lift * 2.2f))
    val shadowAlpha = 0.30f - 0.13f * lift

    // The pivot's plinth and bearing, and its shadow.
    drawCircle(Color.Black.copy(alpha = shadowAlpha + 0.05f), 22.dp.toPx(), Offset(pivot.x + shadowOff.x, pivot.y + shadowOff.y))
    drawCircle(ArmMetalDark, 20.dp.toPx(), pivot)
    drawCircle(Color(0xFF232328), 13.dp.toPx(), pivot)
    drawCircle(ArmMetal, 6.5.dp.toPx(), pivot)

    // Counterweight stub behind the pivot.
    drawLine(Color.Black.copy(alpha = shadowAlpha),
        Offset(pivot.x + shadowOff.x, pivot.y + shadowOff.y),
        Offset(counter.x + shadowOff.x, counter.y + shadowOff.y), 9.dp.toPx(), StrokeCap.Round)
    drawLine(ArmMetalDark, pivot, counter, 9.dp.toPx(), StrokeCap.Round)
    drawCircle(ArmMetalDark, 8.dp.toPx(), counter)

    // The wand and its shadow.
    drawLine(Color.Black.copy(alpha = shadowAlpha),
        Offset(pivot.x + shadowOff.x, pivot.y + shadowOff.y),
        Offset(tip.x + shadowOff.x, tip.y + shadowOff.y), 5.5.dp.toPx(), StrokeCap.Round)
    drawLine(ArmMetal, pivot, tip, 4.5.dp.toPx(), StrokeCap.Round)

    // The headshell: a cartridge block at the tip, angled into the groove, stylus under it.
    rotate(swung - 14f, pivot = tip) {
        drawRoundRect(
            ArmMetalDark,
            topLeft = Offset(tip.x - 4.dp.toPx(), tip.y - 6.dp.toPx()),
            size = Size(26.dp.toPx(), 12.dp.toPx()),
            cornerRadius = CornerRadius(3.dp.toPx()),
        )
        drawRoundRect(
            Color(0xFF17171A),
            topLeft = Offset(tip.x + 14.dp.toPx(), tip.y - 3.5.dp.toPx()),
            size = Size(9.dp.toPx(), 7.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx()),
        )
    }
    val perp = Offset(-dir.y, dir.x)
    drawLine(
        Color(0xFF101013),
        Offset(tip.x + perp.x * 8.dp.toPx(), tip.y + perp.y * 8.dp.toPx()),
        Offset(tip.x + perp.x * 15.dp.toPx(), tip.y + perp.y * 15.dp.toPx()),
        2.5.dp.toPx(), StrokeCap.Round,
    )
}

/** The sung line in its own voice, a line either side softer. Nothing at all without timed lyrics. */
@Composable
private fun FaceLyrics(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val lines = state.lyricLines
    if (lines.none { it.timeMs != null }) return
    val index by remember(lines) {
        androidx.compose.runtime.snapshotFlow {
            com.orismusic.client.lyrics.activeLyric(lines, state.position() + state.lyricOffsetMs)
        }.distinctUntilChanged()
    }.collectAsState(initial = com.orismusic.client.lyrics.activeLyric(lines, state.position() + state.lyricOffsetMs))
    Box(modifier, contentAlignment = Alignment.BottomStart) {
        androidx.compose.animation.AnimatedContent(
            targetState = index,
            transitionSpec = {
                (androidx.compose.animation.slideInVertically(LyricSlideSpring) { h -> h / 3 }
                    + androidx.compose.animation.fadeIn(PlayerMotion.PageSwitch))
                    .togetherWith(
                        androidx.compose.animation.slideOutVertically(LyricSettleSpring) { h -> -h / 4 }
                            + androidx.compose.animation.fadeOut(PlayerMotion.PageClose),
                    )
            },
            label = "face lyrics",
        ) { at ->
            fun textAt(i: Int) = lines.getOrNull(i)?.text?.trim().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val before = textAt(at - 1)
                val now = if (at >= 0) textAt(at) else ""
                val after = textAt(at + 1)
                if (before.isNotEmpty()) Text(before, style = MaterialTheme.typography.titleMedium, color = PlayerTextButtonColor.copy(alpha = 0.38f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                // The sung line and the song title used to sit here in the same weight, size and
                // white, so the sleeve read as one block. No slant: the name above stays the
                // boldest, brightest thing on the page, and the line being sung is a lighter
                // weight in warm paper, a step smaller, so the eye knows which is the song's name
                // and which is the song.
                // The sung line springs rather than swapping, so the face has motion of its own
                // and the words arrive with the beat instead of blinking.
                androidx.compose.animation.AnimatedContent(
                    targetState = now,
                    transitionSpec = {
                        (androidx.compose.animation.fadeIn(OrisMotion.quick()) +
                            androidx.compose.animation.slideInVertically(OrisMotion.quick()) { it / 3 })
                            .togetherWith(
                                androidx.compose.animation.fadeOut(OrisMotion.micro()) +
                                    androidx.compose.animation.slideOutVertically(OrisMotion.micro()) { -it / 3 },
                            )
                    },
                    label = "vinyl line",
                ) { line ->
                    Text(
                        line,
                        style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 0.1.sp),
                        fontWeight = FontWeight.Normal,
                        color = Color(0xFFF0E2CC),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (after.isNotEmpty()) Text(after, style = MaterialTheme.typography.titleMedium, color = PlayerTextButtonColor.copy(alpha = 0.38f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Elapsed and the whole song, ticking while the music plays. The ring shows position; these say it. */
@Composable
private fun VinylTimes(state: PlayerFaceState) {
    var pos by remember { mutableLongStateOf(state.position()) }
    LaunchedEffect(state.playing, state.artUrl) {
        while (true) {
            pos = state.position()
            kotlinx.coroutines.delay(250)
        }
    }
    // Read once, outside the draw scope: the button colour is a composable read, and a draw
    // lambda is not a composable context.
    val tick = PlayerTextButtonColor
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(vinylClock(pos), color = tick.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
        // The line the two clocks were sitting either side of with nothing between them. It is the
        // seek, thin as the face's other rules, and it drags.
        SeekBand(
            position = { pos },
            duration = state.duration.coerceAtLeast(1L),
            onSeekTo = state.onSeekTo,
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
            bandHeight = 30.dp,
            thumbResting = 0f,
            // Named, not trailing: the last parameter of SeekBand is the times slot, so a trailing
            // lambda lands there and the draw code has no DrawScope to read its size from.
            draw = { fraction, _, _ ->
            val cy = size.height / 2f
            val bar = 2.dp.toPx()
            drawLine(
                tick.copy(alpha = 0.26f),
                androidx.compose.ui.geometry.Offset(0f, cy),
                androidx.compose.ui.geometry.Offset(size.width, cy),
                bar,
                androidx.compose.ui.graphics.StrokeCap.Round,
            )
            val x = size.width * fraction
            if (x > 0.5f) {
                drawLine(
                    tick.copy(alpha = 0.82f),
                    androidx.compose.ui.geometry.Offset(0f, cy),
                    androidx.compose.ui.geometry.Offset(x, cy),
                    bar,
                    androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }
            },
        )
        Text(vinylClock(state.duration), color = tick.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
    }
}

private fun vinylClock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    val m = total / 60
    val s = total % 60
    return m.toString() + ":" + (if (s < 10) "0" else "") + s
}

/** One key of the side stack: the app's mark over its word, with the press spring. */
@Composable
private fun StackKey(
    word: String?,
    active: Boolean = false,
    enabled: Boolean = true,
    mark: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Press(onClick, enabled = enabled) {
        // Every key is the same height whether or not it carries a word, so the spacing down the
        // stack is one rhythm: the play key used to be taller and pushed its neighbours apart.
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.height(46.dp),
        ) {
            mark()
            if (word != null) {
                androidx.compose.material3.Text(
                    word,
                    color = if (active) PlayerTextButtonColor else PlayerTextButtonColor.copy(alpha = 0.62f),
                    fontSize = 8.sp,
                    letterSpacing = 1.2.sp,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}


