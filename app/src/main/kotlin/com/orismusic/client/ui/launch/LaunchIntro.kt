package com.orismusic.client.ui.launch

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.orismusic.client.ui.components.rememberReducedMotion
import com.orismusic.client.ui.glass.BlurEffectCache
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.pow

/*
 * A cold start, in order:
 *
 *  1. The system splash shows the launcher icon. On the app's first frame [LaunchIntroOverlay]
 *     draws the very same mark in the very same spot and the splash goes (see SplashScreenExit).
 *  2. The mark holds still while the essentials come up underneath it: the player connection and
 *     Home (its logo and first pieces). Anything slow here is invisible, nothing moves.
 *  3. The mark flies into Home's logo, the filled record dissolving into the line one with a
 *     blur through the middle, while the top of Home rises in ([launchRise]).
 *  4. Only then does the heavy work get the main thread ([LaunchGate.awaitIntro]).
 */

/** Process-wide: heavy startup work waits here until the launch intro has landed. */
object LaunchGate {
    private val introDone = MutableStateFlow(false)
    private val splashGone = MutableStateFlow(false)

    /** A fresh launch from the launcher: the intro will play. */
    fun begin() {
        splashGone.value = false
        introDone.value = false
    }

    /** No intro this time (a deep link, a recreated activity): nothing waits. */
    fun skip() {
        introDone.value = true
    }

    /** The system splash has stepped aside; the app's own mark is the one on screen now. */
    fun onSplashGone() {
        splashGone.value = true
    }

    internal fun finish() {
        introDone.value = true
    }

    internal suspend fun awaitSplashGone(timeoutMillis: Long) {
        withTimeoutOrNull(timeoutMillis) { splashGone.first { it } }
    }

    /**
     * Suspends until the intro has landed. Never longer than [timeoutMillis]: a process started
     * for the player service alone has no intro, and its work shouldn't sit waiting for one.
     */
    suspend fun awaitIntro(timeoutMillis: Long = 8_000L) {
        withTimeoutOrNull(timeoutMillis) { introDone.first { it } }
    }
}

// The flight: still -> a gentle start -> a long settle into the logo. Scale leads the move a
// little, so the big mark has shrunk before it crosses the screen.
private const val FlightMillis = 660
private val MoveEasing = CubicBezierEasing(0.55f, 0f, 0.1f, 1f)
private val ScaleEasing = CubicBezierEasing(0.45f, 0f, 0.1f, 1f)

// Home's pieces: each rises a little after the one above it.
private const val RiseDelayMillis = 80
private const val RiseMillis = 520
private const val RiseStaggerMillis = 50
private const val RiseOrders = 4
private const val RiseTotalMillis = RiseMillis + (RiseOrders - 1) * RiseStaggerMillis
private val RiseEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private val RiseDistance = 56.dp

// The essentials get this long, then the intro plays regardless. Generous on purpose: Home's
// first real composition is the heaviest frame of the launch, and it has to land while the mark
// stands still, not halfway through its flight.
private const val EssentialsTimeoutMillis = 2_500L

// The splash steps aside once the first frame is up; a launch with no splash at all moves on after this.
private const val SplashTimeoutMillis = 1_500L

// Blur through the middle of the morph, in the mark's own units (it scales with the mark).
private const val BlurPeak = 8f

// The system splash draws the icon over a 288dp box; this overlay works in that box's 235 units.
// The icon's 108-viewport art lands 195.83 units wide, centred: adaptive layers at 240dp, scaled.
private val SplashIconSize = 288.dp
private const val SplashViewport = 235f
private const val ArtSpan = 240f / 288f * SplashViewport
private const val ArtScale = ArtSpan / 108f
private val Pivot = Offset(SplashViewport / 2f, SplashViewport / 2f)

// The mark, plus room for the blur, in splash units.
private const val LayerLeft = 12f
private const val LayerTop = 12f
private const val LayerSize = SplashViewport - 24f

// The backdrop behind the splash and the first frame.
private val LaunchBlack = Color(0xFF0B0B0B)

@Stable
class LaunchIntroState internal constructor(
    val plays: Boolean,
) {
    internal val flight = Animatable(if (plays) 0f else 1f)
    internal val rise = Animatable(if (plays) 0f else 1f)

    /** Home's logo in root coordinates: where the mark lands. */
    internal var markBounds by mutableStateOf<Rect?>(null)

    /** The real Home (not its shell) has composed once. */
    internal var homeComposed by mutableStateOf(false)

    /** The mark has reached the logo; the real logo shows from this frame on. */
    internal var landed by mutableStateOf(!plays)

    /** Everything has settled; the overlay and every launch modifier step out of the way. */
    var done by mutableStateOf(!plays)
        internal set

    internal fun riseAt(order: Int): Float {
        val millis = rise.value * RiseTotalMillis - order * RiseStaggerMillis
        return RiseEasing.transform((millis / RiseMillis).coerceIn(0f, 1f))
    }
}

val LocalLaunchIntro = staticCompositionLocalOf<LaunchIntroState?> { null }

@Composable
fun rememberLaunchIntroState(plays: Boolean): LaunchIntroState = remember { LaunchIntroState(plays) }

/**
 * Home's logo: the spot the launch mark lands on. It reports where it is and stays hidden until
 * the flying mark gets there, then takes over in the same frame.
 */
@Composable
fun Modifier.launchMarkTarget(): Modifier {
    val state = LocalLaunchIntro.current ?: return this
    if (state.done) return this
    return this
        .onGloballyPositioned { state.markBounds = it.boundsInRoot() }
        .graphicsLayer { alpha = if (state.landed) 1f else 0f }
}

/**
 * A piece of Home that rises into place during the intro; [order] staggers it after the pieces
 * above it. Read in the draw phase only, so the rise never recomposes anything.
 */
@Composable
fun Modifier.launchRise(order: Int, distance: Dp = RiseDistance): Modifier {
    val state = LocalLaunchIntro.current ?: return this
    if (state.done) return this
    return graphicsLayer {
        val e = state.riseAt(order)
        alpha = e
        translationY = (1f - e) * distance.toPx()
        // Faded per draw rather than through a buffer: some of these pieces are screen-sized.
        compositingStrategy = CompositingStrategy.ModulateAlpha
    }
}

/** The real Home calls this once it has composed; the mark doesn't take off before then. */
@Composable
fun ReportLaunchHomeComposed() {
    val state = LocalLaunchIntro.current ?: return
    if (state.done || state.homeComposed) return
    LaunchedEffect(state) { state.homeComposed = true }
}

/** Where the mark is and how big, at one point of its flight. */
private class MarkPlacement(val origin: Offset, val unit: Float)

/** This frame's placement, worked out in the layout pass and read by the layer and draw passes. */
private class MarkFrame {
    var origin = Offset.Zero
    var unit = 1f
    var layerTopLeft = Offset.Zero
}

/**
 * Sits on top of the whole app for the intro: the black of the splash, and the mark flying from
 * the splash's spot into Home's logo. [essentialsReady] is what the mark waits for before it moves.
 */
@Composable
fun LaunchIntroOverlay(state: LaunchIntroState, essentialsReady: Boolean) {
    if (state.done) return
    val ready by rememberUpdatedState(essentialsReady)
    val reduced = rememberReducedMotion()
    val frame = remember { MarkFrame() }

    LaunchedEffect(state) {
        if (reduced) {
            // Animations off at the system level: the mark has nowhere to fly, hand over at once.
            state.landed = true
            LaunchGate.finish()
            state.done = true
            return@LaunchedEffect
        }
        val shownAt = SystemClock.uptimeMillis()
        val inTime = withTimeoutOrNull(EssentialsTimeoutMillis) {
            androidx.compose.runtime.snapshotFlow { ready && state.homeComposed && state.markBounds != null }.first { it }
        } != null
        // The system splash still covers us until the first frame is up; flying under it would
        // spend the start of the flight where nobody can see it.
        LaunchGate.awaitSplashGone(SplashTimeoutMillis)
        Timber.tag("LaunchIntro").d(
            "take-off after %dms, essentials %s (ready=%b home=%b logo=%b)",
            SystemClock.uptimeMillis() - shownAt, if (inTime) "ready" else "timed out",
            ready, state.homeComposed, state.markBounds != null,
        )
        // Whatever just came up draws its first (heavy) frame while the mark is still standing.
        withFrameNanos { }
        withFrameNanos { }
        val flightAt = SystemClock.uptimeMillis()
        var worstFrame = 0L
        coroutineScope {
            val watch = launch {
                var last = withFrameNanos { it }
                while (true) {
                    val now = withFrameNanos { it }
                    worstFrame = maxOf(worstFrame, (now - last) / 1_000_000L)
                    last = now
                }
            }
            launch { state.rise.animateTo(1f, tween(RiseTotalMillis, RiseDelayMillis, LinearEasing)) }
            state.flight.animateTo(1f, tween(FlightMillis, easing = LinearEasing))
            state.landed = true
            watch.cancel()
        }
        Timber.tag("LaunchIntro").d(
            "landed %dms after take-off, worst frame %dms", SystemClock.uptimeMillis() - flightAt, worstFrame,
        )
        LaunchGate.finish()
        state.done = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // The splash's black, fading off Home; it also keeps taps off the content underneath.
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                        }
                    }
                }
                .drawBehind {
                    val backdrop = 1f - smoothstep(0.18f, 0.7f, state.flight.value)
                    if (backdrop > 0f) drawRect(LaunchBlack.copy(alpha = backdrop))
                }
        )

        // Fixed-size layer scaled by graphicsLayer so skia reuses one fbo instead of allocating
        // scratch render targets across the flight.
        Spacer(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placement = placementAt(state, IntSize(constraints.maxWidth, constraints.maxHeight))
                    val baseUnit = SplashIconSize.toPx() / SplashViewport
                    val baseW = ceil(LayerSize * baseUnit).toInt().coerceAtLeast(1)
                    val baseH = ceil(LayerSize * baseUnit).toInt().coerceAtLeast(1)
                    frame.origin = placement.origin
                    frame.unit = placement.unit
                    frame.layerTopLeft = Offset(
                        placement.origin.x + LayerLeft * placement.unit,
                        placement.origin.y + LayerTop * placement.unit,
                    )
                    val placeable = measurable.measure(Constraints.fixed(baseW, baseH))
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(0, 0)
                    }
                }
                .graphicsLayer {
                    val baseUnit = SplashIconSize.toPx() / SplashViewport
                    val ratio = frame.unit / baseUnit
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    translationX = frame.layerTopLeft.x
                    translationY = frame.layerTopLeft.y
                    scaleX = ratio
                    scaleY = ratio
                    renderEffect = BlurEffectCache.get(BlurPeak * bell((state.flight.value - 0.04f) / 0.76f) * baseUnit)
                }
                .drawBehind {
                    val t = state.flight.value
                    if (state.landed) return@drawBehind
                    val baseUnit = SplashIconSize.toPx() / SplashViewport
                    val fade = if (state.markBounds == null) 1f - smoothstep(0.55f, 1f, t) else 1f
                    val filledAlpha = (1f - smoothstep(0.3f, 0.78f, t)) * fade
                    val outlineAlpha = smoothstep(0.12f, 0.6f, t) * fade
                    drawContext.canvas.save()
                    drawContext.canvas.translate(-LayerLeft * baseUnit, -LayerTop * baseUnit)
                    drawContext.canvas.scale(baseUnit, baseUnit)
                    drawLaunchMark(filledAlpha, outlineAlpha)
                    drawContext.canvas.restore()
                }
        )
    }
}

/** The mark's place at the flight's current point, for an overlay of [size]. */
private fun Density.placementAt(state: LaunchIntroState, size: IntSize): MarkPlacement {
    val t = state.flight.value
    val splashSize = SplashIconSize.toPx()
    val startUnit = splashSize / SplashViewport
    val startOrigin = Offset(size.width / 2f - splashSize / 2f, size.height / 2f - splashSize / 2f)

    val target = state.markBounds
    val endUnit: Float
    val endPivot: Offset
    if (target != null) {
        // The logo draws the mark centred in its box, filling it.
        val side = min(target.width, target.height)
        endUnit = side / ArtSpan
        endPivot = target.center
    } else {
        // Nowhere to land (Home never laid out): settle smaller where it is and fade.
        endUnit = startUnit * 0.6f
        endPivot = Offset(size.width / 2f, size.height / 2f)
    }

    val unit = startUnit * (endUnit / startUnit).pow(ScaleEasing.transform(t))
    val pivot = lerp(startOrigin + Pivot * startUnit, endPivot, MoveEasing.transform(t))
    return MarkPlacement(origin = pivot - Pivot * unit, unit = unit)
}

/*
 * The record mark twice over, in splash units, centred on Pivot: the filled launcher icon and
 * the line logo from Home. Both fade as whole drawings; the flight crossfades one into the other.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLaunchMark(filledAlpha: Float, outlineAlpha: Float) {
    val ink = Color(0xFFE9E4DC)
    val dark = Color(0xFF0C0C0D)
    val warm = Color(0xFFE8B4A0)
    if (filledAlpha > 0.002f) {
        // The launcher icon: dark disc, orbit rings, the salmon planet, the tone arm and its pivot.
        drawCircle(dark, radius = 33f * ArtScale, center = Pivot, alpha = filledAlpha)
        drawCircle(ink, radius = 31.1f * ArtScale, center = Pivot, alpha = filledAlpha, style = Stroke(3.7f * ArtScale))
        drawCircle(Color(0xFF454038), radius = 32.7f * ArtScale, center = Pivot, alpha = filledAlpha * 0.5f, style = Stroke(0.55f * ArtScale))
        drawCircle(ink, radius = 22.4f * ArtScale, center = Pivot, alpha = filledAlpha * 0.45f, style = Stroke(1.5f * ArtScale))
        drawCircle(warm, radius = 8.7f * ArtScale, center = Pivot, alpha = filledAlpha)
        drawCircle(dark, radius = 2.2f * ArtScale, center = Pivot, alpha = filledAlpha)
        val arm = Path().apply {
            moveTo(sx(72.7f), sy(35.3f)); lineTo(sx(64f), sy(41.5f)); lineTo(sx(59.6f), sy(47.8f))
        }
        drawPath(arm, ink, alpha = filledAlpha, style = Stroke(3.2f * ArtScale, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(ink, radius = 4.35f * ArtScale, center = Offset(sx(72.65f), sy(35.3f)), alpha = filledAlpha)
    }
    if (outlineAlpha > 0.002f) {
        // Home's logo: the same record as line work, the planet kept warm.
        val k = ArtSpan / 64f
        // Logo geometry in its own 64-box; the logo origin sits at (22,22) in the icon's 108-space.
        fun lp(x: Float, y: Float) = Offset(Pivot.x + (22f - 54f) * ArtScale + (x - 22f) * k, Pivot.y + (22f - 54f) * ArtScale + (y - 22f) * k)
        val disc = lp(54f, 54f)
        drawCircle(ink, radius = 25f * k, center = disc, alpha = outlineAlpha, style = Stroke(3f * k))
        drawCircle(ink, radius = 18f * k, center = disc, alpha = outlineAlpha * 0.45f, style = Stroke(1.2f * k))
        drawCircle(warm, radius = 7f * k, center = disc, alpha = outlineAlpha)
        drawCircle(LaunchBlack, radius = 1.8f * k, center = disc, alpha = outlineAlpha)
        val arm = Path().apply {
            moveTo(lp(69f, 39f).x, lp(69f, 39f).y); lineTo(lp(62f, 44f).x, lp(62f, 44f).y); lineTo(lp(58.5f, 49f).x, lp(58.5f, 49f).y)
        }
        drawPath(arm, ink, alpha = outlineAlpha, style = Stroke(2.6f * k, cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(ink, radius = 3.5f * k, center = lp(69f, 39f), alpha = outlineAlpha)
    }
}

private fun sx(x: Float) = Pivot.x + (x - 54f) * ArtScale
private fun sy(y: Float) = Pivot.y + (y - 54f) * ArtScale

private fun smoothstep(from: Float, to: Float, x: Float): Float {
    val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** 0 at both ends, 1 in the middle, soft all the way. */
private fun bell(x: Float): Float {
    if (x <= 0f || x >= 1f) return 0f
    val s = kotlin.math.sin(kotlin.math.PI.toFloat() * x)
    return s * s
}
