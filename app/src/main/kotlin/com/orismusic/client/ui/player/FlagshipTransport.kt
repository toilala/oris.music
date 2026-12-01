// Transport row adapted from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.orismusic.client.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import com.orismusic.client.R
import com.orismusic.client.settings.TransportButtons
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DesignWidth = 1172f
private const val SquashLow = 0.5f
private const val HoldFast = 2f
private const val HoldSlow = 0.5f
private val ButtonTouch = 76.dp
private val ThreeCentres = floatArrayOf(0.215f, 0.5f, 0.785f)
private val TenCentres = floatArrayOf(0.1485f, 0.2981f, 0.5f, 0.7019f, 0.8507f)
private const val TenCircle = 187f
private const val TenIconWidth = 100f
private const val TenIconHeight = 99f
private const val QueueIconSize = 96f
private const val RepeatIconWidth = 80f
private const val RepeatIconHeight = 65f
private const val TenSecondsMs = 10_000L
private val TenSkipTouch = 58.dp

@Immutable
private class TransportShapes(
    val play: Path,
    val playSize: Size,
    val skip: Path,
    val skipSize: Size,
    val skipStep: Float,
    val pairWidth: Float,
    val playShift: Float,
)

@Composable
private fun rememberTransportShapes(small: Boolean = false): TransportShapes {
    val play = ImageVector.vectorResource(if (small) R.drawable.flagship_play_small else R.drawable.flagship_play)
    val skip = ImageVector.vectorResource(if (small) R.drawable.flagship_skip_small else R.drawable.flagship_skip)
    return remember(play, skip, small) {
        TransportShapes(
            play = play.toFlatPath(),
            playSize = Size(play.viewportWidth, play.viewportHeight),
            skip = skip.toFlatPath(),
            skipSize = Size(skip.viewportWidth, skip.viewportHeight),
            skipStep = if (small) 45f else 61f,
            pairWidth = if (small) 116.22f else 157.32f,
            playShift = if (small) 9.05f else 12.88f,
        )
    }
}

private fun ImageVector.toFlatPath(): Path {
    val out = Path()
    fun walk(group: VectorGroup, dx: Float, dy: Float) {
        for (i in 0 until group.size) {
            when (val node = group[i]) {
                is VectorGroup -> walk(node, dx + node.translationX, dy + node.translationY)
                is VectorPath -> out.addPath(node.pathData.toPath(), Offset(dx, dy))
            }
        }
    }
    walk(root, 0f, 0f)
    return out
}

@Stable
private class PlayGlyphState(playing: Boolean) {
    val squash = Animatable(1f)
    var showsPause by mutableStateOf(playing)
        private set

    suspend fun swapTo(playing: Boolean) {
        if (playing == showsPause && squash.value == 1f) return
        squash.animateTo(SquashLow, tween(durationMillis = 110, easing = FastOutLinearInEasing))
        showsPause = playing
        squash.animateTo(1f, spring(dampingRatio = 0.34f, stiffness = 420f))
    }
}

@Composable
private fun rememberPlayGlyph(playing: Boolean): PlayGlyphState {
    val state = remember { PlayGlyphState(playing) }
    LaunchedEffect(playing) { state.swapTo(playing) }
    return state
}

private fun DrawScope.drawPlayGlyph(shapes: TransportShapes, glyph: PlayGlyphState, unit: Float, color: Color) {
    val s = glyph.squash.value
    val cx = size.width / 2f
    val cy = size.height / 2f
    withTransform({ scale(s, s, Offset(cx, cy)) }) {
        if (glyph.showsPause) {
            drawPause(cx, cy, shapes.playSize.height * unit, color)
        } else {
            val w = shapes.playSize.width * unit
            val h = shapes.playSize.height * unit
            withTransform({
                translate(cx + shapes.playShift * unit - w / 2f, cy - h / 2f)
                scale(unit, unit, Offset.Zero)
            }) {
                drawPath(shapes.play, color)
            }
        }
    }
}

private fun DrawScope.drawPause(cx: Float, cy: Float, playHeight: Float, color: Color) {
    val barW = playHeight * 0.29f
    val barH = playHeight * 0.86f
    val gap = playHeight * 0.145f
    val radius = CornerRadius(barW / 2f)
    drawRoundRect(color, Offset(cx - gap / 2f - barW, cy - barH / 2f), Size(barW, barH), radius)
    drawRoundRect(color, Offset(cx + gap / 2f, cy - barH / 2f), Size(barW, barH), radius)
}

@Stable
private class SkipCycleState {
    val position = Animatable(0f)
    var target by mutableIntStateOf(0)
        private set

    suspend fun step() {
        target += 1
        position.animateTo(target.toFloat(), spring(dampingRatio = 0.6f, stiffness = 320f))
    }

    fun phase(): Float {
        val f = position.value - (target - 1)
        return if (f >= 0f) f else position.value - kotlin.math.floor(position.value)
    }
}

private fun DrawScope.drawSkipGlyph(shapes: TransportShapes, phase: Float, unit: Float, color: Color, backwards: Boolean) {
    val w = shapes.skipSize.width * unit
    val h = shapes.skipSize.height * unit
    val step = shapes.skipStep * unit
    val left = size.width / 2f - shapes.pairWidth * unit / 2f
    val top = size.height / 2f - h / 2f
    val f = phase.coerceAtLeast(0f)
    val gone = f.coerceAtMost(1f)
    withTransform({ if (backwards) scale(-1f, 1f, Offset(size.width / 2f, size.height / 2f)) }) {
        skipTriangle(shapes, left, top, w, h, unit, scale = f, alpha = (f * 2.5f).coerceIn(0f, 1f), color = color)
        skipTriangle(shapes, left + step * f, top, w, h, unit, scale = 1f, alpha = 1f, color = color)
        if (gone < 1f) {
            skipTriangle(shapes, left + step + step * 0.8f * gone, top, w, h, unit, scale = 1f - gone, alpha = 1f - gone, color = color)
        }
    }
}

private fun DrawScope.skipTriangle(
    shapes: TransportShapes, x: Float, y: Float, w: Float, h: Float, unit: Float, scale: Float, alpha: Float, color: Color,
) {
    if (scale <= 0.001f || alpha <= 0.001f) return
    withTransform({
        scale(scale, scale, Offset(x + w / 2f, y + h / 2f))
        translate(x, y)
        scale(unit, unit, Offset.Zero)
    }) {
        drawPath(shapes.skip, color, alpha = alpha)
    }
}

@Composable
internal fun FlagshipTransportRow(
    player: Player,
    isPlaying: Boolean,
    ended: Boolean,
    canPrevious: Boolean,
    canNext: Boolean,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    layout: TransportButtons = TransportButtons.Three,
    queueOpen: Boolean = false,
    onQueue: () -> Unit = {},
    repeatMode: Int = Player.REPEAT_MODE_OFF,
    onRepeat: () -> Unit = {},
) {
    val shapes = rememberTransportShapes(small = layout != TransportButtons.Three)
    val hold = remember(player) { HoldSpeed(player) }
    DisposableEffect(hold) { onDispose { hold.end() } }
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val unit = (maxWidth / DesignWidth).coerceIn(0.18.dp, 0.42.dp)
        val touch = minOf(ButtonTouch, maxWidth * 0.27f).coerceAtLeast(36.dp)
        when (layout) {
            TransportButtons.Three -> {
                SlotRow(ThreeCentres) {
                    SkipButton(shapes, unit, true, canPrevious, onPrevious, { hold.start(HoldSlow) }, hold::end, "0.5×", 900L, "Previous", touch)
                    PlayButton(shapes, unit, isPlaying, ended, onPlayPause, touch)
                    SkipButton(shapes, unit, false, canNext, onNext, { hold.start(HoldFast) }, hold::end, "2×", 420L, "Next", touch)
                }
            }
            else -> {
                val fiveSkipTouch = minOf(TenSkipTouch, maxWidth * 0.145f).coerceAtLeast(32.dp)
                val fiveOuterTouch = minOf(56.dp, maxWidth * 0.145f).coerceAtLeast(32.dp)
                val circle = (unit * TenCircle).coerceAtMost(maxWidth * 0.19f)
                val playPad = minOf(14.dp, maxWidth * 0.025f)
                SlotRow(TenCentres) {
                    if (layout == TransportButtons.TenSeconds) {
                        TenSecondsButton(
                            forward = false,
                            iconSize = DpSize(unit * TenIconWidth, unit * TenIconHeight),
                            onClick = { player.seekTo((player.currentPosition - TenSecondsMs).coerceAtLeast(0L)) },
                            description = "Back 10 seconds",
                            touch = fiveOuterTouch,
                        )
                    } else {
                        QueueButton(queueOpen, DpSize(unit * QueueIconSize, unit * QueueIconSize), onQueue, "Queue", fiveOuterTouch)
                    }
                    SkipButton(shapes, unit, true, canPrevious, onPrevious, { hold.start(HoldSlow) }, hold::end, "0.5×", 900L, "Previous", fiveSkipTouch)
                    PlayButton(shapes, unit, isPlaying, ended, onPlayPause, circle + playPad, circle = true, circleSize = circle)
                    SkipButton(shapes, unit, false, canNext, onNext, { hold.start(HoldFast) }, hold::end, "2×", 420L, "Next", fiveSkipTouch)
                    if (layout == TransportButtons.TenSeconds) {
                        TenSecondsButton(
                            forward = true,
                            iconSize = DpSize(unit * TenIconWidth, unit * TenIconHeight),
                            onClick = {
                                val d = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                                player.seekTo((player.currentPosition + TenSecondsMs).coerceAtMost(d))
                            },
                            description = "Forward 10 seconds",
                            touch = fiveOuterTouch,
                        )
                    } else {
                        RepeatButton(repeatMode, DpSize(unit * RepeatIconWidth, unit * RepeatIconHeight), onRepeat, "Repeat", fiveOuterTouch)
                    }
                }
            }
        }
    }
}

private class HoldSpeed(private val player: Player) {
    private var saved: PlaybackParameters? = null

    fun start(factor: Float) {
        val base = saved ?: player.playbackParameters.also { saved = it }
        player.playbackParameters = PlaybackParameters((base.speed * factor).coerceIn(0.25f, 4f), base.pitch)
    }

    fun end() {
        val base = saved ?: return
        saved = null
        player.playbackParameters = base
    }
}

@Composable
private fun SlotRow(centres: FloatArray, content: @Composable () -> Unit) {
    Layout(content = content, modifier = Modifier.fillMaxWidth()) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val placeables = measurables.map { it.measure(loose) }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        val width = constraints.maxWidth
        layout(width, height) {
            placeables.forEachIndexed { i, p ->
                val x = (width * centres.getOrElse(i) { 0.5f } - p.width / 2f).roundToInt()
                p.place(x, (height - p.height) / 2)
            }
        }
    }
}

@Composable
private fun pressScale(source: MutableInteractionSource): () -> Float {
    val pressed by source.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = spring(dampingRatio = 0.54f, stiffness = 720f),
        label = "flagshipPress",
    )
    return { scale.value }
}

@Composable
private fun PlayButton(
    shapes: TransportShapes,
    unit: Dp,
    playing: Boolean,
    ended: Boolean,
    onClick: () -> Unit,
    touch: Dp,
    circle: Boolean = false,
    circleSize: Dp = 0.dp,
) {
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    val glyph = rememberPlayGlyph(playing)
    val description = if (ended) "Replay" else if (playing) "Pause" else "Play"
    val glyphColor = if (circle) Color.Black else Color.White
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touch)
            .graphicsLayer { val s = press(); scaleX = s; scaleY = s }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(if (circle) circleSize else touch)
                .then(
                    if (circle) {
                        // the white circle squashes and bounces along with its glyph
                        Modifier
                            .graphicsLayer {
                                val s = glyph.squash.value
                                scaleX = 0.85f + 0.15f * s
                                scaleY = 0.85f + 0.15f * s
                            }
                            .clip(CircleShape)
                            .background(Color.White)
                    } else Modifier,
                ),
        ) {
            if (ended) {
                Image(
                    painter = painterResource(R.drawable.flagship_replay),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(glyphColor),
                    modifier = Modifier.size(unit * shapes.playSize.height * 0.9f),
                )
            } else {
                Spacer(Modifier.fillMaxSize().drawBehind { drawPlayGlyph(shapes, glyph, unit.toPx(), glyphColor) })
            }
        }
    }
}

// a tap gives the ten second arrow a quick turn its way and lets it bounce back
@Composable
private fun TenSecondsButton(forward: Boolean, iconSize: DpSize, onClick: () -> Unit, description: String, touch: Dp) {
    val scope = rememberCoroutineScope()
    val spin = remember { Animatable(0f) }
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touch)
            .graphicsLayer { val s = press(); scaleX = s; scaleY = s }
            .clickable(interactionSource = source, indication = null) {
                onClick()
                scope.launch {
                    spin.animateTo(1f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                    spin.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 260f))
                }
            }
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        Image(
            painter = painterResource(R.drawable.flagship_ten_seconds),
            contentDescription = null,
            modifier = Modifier
                .size(iconSize)
                .graphicsLayer { rotationZ = spin.value * (if (forward) 32f else -32f) },
        )
    }
}

@Composable
private fun QueueButton(active: Boolean, iconSize: DpSize, onClick: () -> Unit, description: String, touch: Dp) {
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    val lit by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "queueLit",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touch)
            .graphicsLayer { val s = press(); scaleX = s; scaleY = s }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        Image(
            painter = painterResource(R.drawable.flagship_queue),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
        )
        ActiveDot(lit = { lit }, offsetY = iconSize.height / 2 + 5.dp)
    }
}

@Composable
private fun RepeatButton(repeatMode: Int, iconSize: DpSize, onClick: () -> Unit, description: String, touch: Dp) {
    val scope = rememberCoroutineScope()
    val spin = remember { Animatable(0f) }
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    val active = repeatMode != Player.REPEAT_MODE_OFF
    val lit by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "repeatLit",
    )
    val one by animateFloatAsState(
        targetValue = if (repeatMode == Player.REPEAT_MODE_ONE) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "repeatOne",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touch)
            .graphicsLayer { val s = press(); scaleX = s; scaleY = s }
            .clickable(interactionSource = source, indication = null) {
                onClick()
                scope.launch {
                    spin.animateTo(1f, tween(durationMillis = 120, easing = FastOutSlowInEasing))
                    spin.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 260f))
                }
            }
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.repeat),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color.White),
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer { rotationZ = spin.value * 28f },
            )
            if (one > 0.01f) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 4.dp, y = 4.dp)
                        .size(13.dp)
                        .graphicsLayer {
                            val s = one.coerceIn(0f, 1.2f)
                            alpha = s.coerceIn(0f, 1f)
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(Color.White),
                ) {
                    Text(
                        text = "1",
                        color = Color.Black,
                        fontSize = 8.sp,
                        lineHeight = 8.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
        ActiveDot(lit = { lit }, offsetY = iconSize.height / 2 + 6.dp)
    }
}

@Composable
private fun ActiveDot(lit: () -> Float, offsetY: Dp) {
    Box(
        modifier = Modifier
            .offset(y = offsetY)
            .size(4.dp)
            .graphicsLayer {
                val a = lit()
                alpha = a
                scaleX = a
                scaleY = a
            }
            .background(Color.White, CircleShape),
    )
}

@Composable
private fun SkipButton(
    shapes: TransportShapes, unit: Dp, backwards: Boolean, enabled: Boolean, onClick: () -> Unit,
    onHoldStart: () -> Unit, onHoldEnd: () -> Unit, holdLabel: String, holdPulseMs: Long, description: String, touch: Dp,
) {
    val scope = rememberCoroutineScope()
    val cycle = remember { SkipCycleState() }
    val source = remember { MutableInteractionSource() }
    val press = pressScale(source)
    var holding by remember { mutableStateOf(false) }
    LaunchedEffect(holding) {
        while (holding) {
            launch { cycle.step() }
            delay(holdPulseMs)
        }
    }
    val badge by animateFloatAsState(
        targetValue = if (holding) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 520f),
        label = "flagshipHoldBadge",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(touch)
            .graphicsLayer { val s = press(); scaleX = s; scaleY = s; alpha = if (enabled) 1f else 0.36f }
            .tapOrHold(
                enabled = enabled,
                onTap = { scope.launch { cycle.step() }; onClick() },
                onHoldStart = { holding = true; onHoldStart() },
                onHoldEnd = { holding = false; onHoldEnd() },
                interactionSource = source,
            )
            .semantics { contentDescription = description; role = Role.Button },
    ) {
        Spacer(Modifier.fillMaxSize().drawBehind { drawSkipGlyph(shapes, cycle.phase(), unit.toPx(), Color.White, backwards) })
        if (badge > 0.01f) {
            Text(
                text = holdLabel,
                color = Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .graphicsLayer {
                        alpha = badge.coerceIn(0f, 1f)
                        val s = 0.6f + 0.4f * badge
                        scaleX = s
                        scaleY = s
                        translationY = -(4.dp.toPx() + 12.dp.toPx() * badge)
                    }
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(horizontal = 9.dp, vertical = 2.dp),
            )
        }
    }
}

private fun Modifier.tapOrHold(
    enabled: Boolean,
    onTap: () -> Unit,
    onHoldStart: () -> Unit,
    onHoldEnd: () -> Unit,
    interactionSource: MutableInteractionSource,
): Modifier = composed {
    val tap by rememberUpdatedState(onTap)
    val holdStart by rememberUpdatedState(onHoldStart)
    val holdEnd by rememberUpdatedState(onHoldEnd)
    val haptic = LocalHapticFeedback.current
    this
        .semantics { role = Role.Button }
        .pointerInput(enabled, interactionSource) {
            if (!enabled) return@pointerInput
            var holding = false
            detectTapGestures(
                onPress = { offset ->
                    val press = PressInteraction.Press(offset)
                    interactionSource.emit(press)
                    val released = tryAwaitRelease()
                    interactionSource.emit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                    if (holding) {
                        holding = false
                        haptic.performHapticFeedback(HapticFeedbackType.GestureEnd)
                        holdEnd()
                    }
                },
                onLongPress = {
                    holding = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    holdStart()
                },
                onTap = { tap() },
            )
        }
}
