// the "liked" label that follows the title into the page header).

package com.orismusic.client.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.orismusic.client.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.random.Random

/** Which like button a heart flies home to: the one on the page that's showing. */
enum class LikeSlot { PLAYER, LYRICS, QUEUE, TRAY }

private val LikeRed = Color(0xFFFF2D55)
private val LikePink = Color(0xFFFF8FAB)

/** The heart at the centre, at rest. Its width is the only size the shape is built at. */
private val HeartWidth = 104.dp

/** The glyph inside a like button, which the heart leaves from. */
private val ButtonGlyphWidth = 18.dp

/** Double taps in quick succession each get a heart, up to this many in the air at once. */
private const val MaxFlights = 4

private const val LabelHoldMs = 2_600L

/**
 * Drives the like animation: a heart leaves the like button (or the spot double-tapped on the
 * cover), climbs to the middle of the screen growing as it goes, lands with a squash and a spring
 * back, breathes once, then leaves upward while the like button bounces under it.
 */
@Stable
class LikeBurstState {
    internal class Flight(val id: Long, val origin: Offset, val fromButton: Boolean, val seed: Int)

    internal val flights = mutableStateListOf<Flight>()
    private var nextId = 0L

    /** Each like button's bounds in root coordinates. Written on layout, read while drawing. */
    internal val buttonBounds = HashMap<LikeSlot, Rect>()

    /** The page showing, so a heart heads for the button the user can see. */
    var slotProvider: () -> LikeSlot = { LikeSlot.PLAYER }

    /** The like button's scale: 1 at rest, kicked when a heart lands. */
    internal val landing = Animatable(1f)

    /** Counts likes (not unlikes), for the "added" label above the title. */
    var likeCount by mutableIntStateOf(0)
        private set

    internal fun homeTarget(): Offset? = buttonBounds[slotProvider()]?.center

    /** A like button tapped. The chosen celebration: a heart flies, a pop, or nothing. */
    fun likeFromButton(slot: LikeSlot, liked: Boolean, toggleLike: () -> Unit) {
        if (!liked) {
            when (com.orismusic.client.settings.PlayerSettings.likeAnimation) {
                "calm" -> { }
                "pop" -> pop()
                else -> buttonBounds[slot]?.let { launch(it.center, fromButton = true) }
            }
            if (com.orismusic.client.settings.PlayerSettings.likeAnimation != "calm") likeCount++
        }
        toggleLike()
    }

    /**
     * A double tap on the cover. Always a like, never an unlike - the heart still flies on a song
     * that's already liked, it just doesn't toggle anything.
     */
    fun likeFromDoubleTap(rootPosition: Offset, liked: Boolean, toggleLike: () -> Unit) {
        when (com.orismusic.client.settings.PlayerSettings.likeAnimation) {
            "calm" -> { }
            "pop" -> pop()
            else -> launch(rootPosition, fromButton = false)
        }
        if (!liked) {
            if (com.orismusic.client.settings.PlayerSettings.likeAnimation != "calm") likeCount++
            toggleLike()
        }
    }

    /** The button's scale bounce on its own, for the Pop celebration. */
    internal var popScope: kotlinx.coroutines.CoroutineScope? = null
    internal fun pop() {
        val s = popScope ?: return
        s.launch {
            landing.snapTo(1f)
            landing.animateTo(1.35f, tween(110, easing = LinearOutSlowInEasing))
            landing.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 520f))
        }
    }

    fun clear() = flights.clear()

    private fun launch(origin: Offset, fromButton: Boolean) {
        if (flights.size >= MaxFlights) flights.removeAt(0)
        flights += Flight(nextId++, origin, fromButton, Random.nextInt())
    }
}

/**
 * Marks a like button as the home of its [slot]: hearts launch from and land on it, and it
 * bounces when one lands. Put it on the button's modifier.
 */
fun Modifier.likeButtonTarget(state: LikeBurstState?, slot: LikeSlot): Modifier =
    if (state == null) {
        this
    } else {
        this
            .onGloballyPositioned { state.buttonBounds[slot] = it.boundsInRoot() }
            .graphicsLayer {
                if (state.slotProvider() == slot) {
                    val s = state.landing.value
                    scaleX = s
                    scaleY = s
                }
            }
    }

/** Draws the hearts in flight. Full screen, above the player, and never takes a touch. */
@Composable
fun LikeBurstOverlay(state: LikeBurstState, modifier: Modifier = Modifier) {
    // The button's bounce outlives the heart that started it, so it runs here, not in the flight,
    // and this is remembered ahead of the early return so it is not cancelled with the last heart.
    val scope = rememberCoroutineScope()
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    androidx.compose.runtime.SideEffect { state.popScope = scope }
    if (state.flights.isEmpty()) return
    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { rootOffset = it.positionInRoot() },
    ) {
        for (flight in state.flights) {
            key(flight.id) {
                HeartFlight(
                    state = state,
                    flight = flight,
                    rootOffset = { rootOffset },
                    bounceScope = scope,
                    onDone = { state.flights.remove(flight) },
                )
            }
        }
    }
}

/**
 * Our own heart, drawn as two lobes falling to a point. Built here rather than taken from a
 * drawable so the shape is ours, and so it can be scaled and squashed as a single path.
 */
private fun heartPath(width: Float): Path {
    val w = width
    val h = w * 0.92f
    return Path().apply {
        moveTo(0f, h * 0.46f)
        cubicTo(-w * 0.56f, h * 0.02f, -w * 0.44f, -h * 0.50f, 0f, -h * 0.18f)
        cubicTo(w * 0.44f, -h * 0.50f, w * 0.56f, h * 0.02f, 0f, h * 0.46f)
        close()
    }
}

/** Four dots that leave the heart as it lands, so the settle has something to settle through. */
private class Spark(val dx: Float, val dy: Float, val reach: Float, val scale: Float, val color: Color)

// Our own timing: up fast, land, hold a beat, leave. Short enough that a second tap starts
// before the first has finished, which is what makes it feel like it responds to him.
private const val RiseMs = 280
private const val RestMs = 240
private const val LeaveMs = 220

@Composable
private fun HeartFlight(
    state: LikeBurstState,
    flight: LikeBurstState.Flight,
    rootOffset: () -> Offset,
    bounceScope: CoroutineScope,
    onDone: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val glyphScale = ButtonGlyphWidth / HeartWidth

    val rise = remember { Animatable(0f) }
    val scale = remember { Animatable(if (flight.fromButton) glyphScale else 0.55f) }
    val settle = remember { Animatable(0f) }
    val rest = remember { Animatable(0f) }
    val leave = remember { Animatable(0f) }
    val spark = remember { Animatable(0f) }

    val random = remember { Random(flight.seed) }
    val side = remember { if (random.nextBoolean()) 1f else -1f }
    val sparks = remember {
        val palette = listOf(LikeRed, LikePink, Color.White)
        List(4) { i ->
            val angle = i * 2f * PI.toFloat() / 4f + (random.nextFloat() - 0.5f) * 0.6f
            Spark(
                dx = cos(angle),
                dy = sin(angle),
                reach = (34 + random.nextInt(26)).dp.value,
                scale = 0.7f + random.nextFloat() * 0.4f,
                color = palette[i % palette.size],
            )
        }
    }
    val density = LocalDensity.current
    val path = remember(density) { heartPath(with(density) { HeartWidth.toPx() }) }

    LaunchedEffect(Unit) {
        if (!flight.fromButton) haptic.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
        // Up: one curve, one clock. The heart grows as it climbs, so it arrives at the size it
        // will be read at rather than popping afterwards.
        coroutineScope {
            launch { scale.animateTo(1f, tween(RiseMs + 60, easing = FastOutSlowInEasing)) }
            rise.animateTo(1f, tween(RiseMs, easing = FastOutSlowInEasing))
        }

        // Landing: the weight of it. A quick squash and a spring back, with the dots thrown off.
        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
        launch { spark.animateTo(1f, tween(520, easing = LinearOutSlowInEasing)) }
        launch { scale.animateTo(1.26f, tween(90, easing = LinearOutSlowInEasing)) }
        launch { settle.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 420f)) }

        // Rest: it breathes once, small, so it reads as alive rather than as a sticker.
        rest.animateTo(1f, tween(RestMs, easing = LinearEasing))

        // Leave: up and out, quickly, so the screen is clean again.
        leave.animateTo(1f, tween(LeaveMs, easing = FastOutSlowInEasing))
        bounceScope.launch {
            state.landing.snapTo(1f)
            state.landing.animateTo(1.24f, tween(90, easing = LinearOutSlowInEasing))
            state.landing.animateTo(1f, spring(dampingRatio = 0.38f, stiffness = 520f))
        }
        onDone()
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val offset = rootOffset()
        val origin = flight.origin - offset
        val center = Offset(size.width / 2f, size.height * 0.44f)
        val heartW = HeartWidth.toPx()

        val control = Offset(
            (origin.x + center.x) / 2f + side * 40.dp.toPx(),
            min(origin.y, center.y) - 80.dp.toPx(),
        )
        val p = rise.value
        val at = quad(origin, control, center, p)
        val l = leave.value
        val pos = at + Offset(0f, -(l * 14.dp.toPx()))

        // Squash on landing: wider than tall for a beat, then it settles back.
        val squash = (scale.value - 1f).coerceAtLeast(0f)
        val breath = 1f + 0.04f * sin(rest.value * PI.toFloat())
        val s = scale.value * (1f - l * 0.18f) * breath
        val sx = s * (1f + squash * 0.26f)
        val sy = s * (1f - squash * 0.12f)
        val alpha = 1f - l
        val rotation = (1f - p) * -18f * side + sin(rest.value * PI.toFloat()) * 2.5f

        drawSparks(center, heartW, sparks, spark.value)

        if (alpha > 0f && s > 0f) {
            // A soft shadow so a white heart still reads over a bright cover.
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.Black.copy(alpha = 0.20f * alpha), Color.Transparent),
                    center = pos + Offset(0f, 7.dp.toPx() * s),
                    radius = heartW * 0.70f * s,
                ),
                radius = heartW * 0.70f * s,
                center = pos + Offset(0f, 7.dp.toPx() * s),
            )
            withTransform({
                translate(pos.x, pos.y)
                rotate(rotation, pivot = Offset.Zero)
                scale(sx, sy, pivot = Offset.Zero)
            }) {
                drawPath(path, color = LikeRed, alpha = alpha)
                // A white core at the top of the shape: the red reads as a fill, not a flat blob.
                drawPath(path, color = Color.White, alpha = alpha * 0.16f)
            }
        }
    }
}

/** The dots that leave the heart as it lands. */
private fun DrawScope.drawSparks(center: Offset, heartW: Float, sparks: List<Spark>, progress: Float) {
    if (progress <= 0f || progress >= 1f) return
    val out = 1f - (1f - progress) * (1f - progress)
    val fade = 1f - progress
    val start = heartW * 0.30f
    for (spark in sparks) {
        val distance = start + spark.reach.dp.toPx() * out
        val at = center + Offset(spark.dx * distance, spark.dy * distance)
        drawCircle(
            color = spark.color.copy(alpha = 0.85f * fade),
            radius = (5.dp.toPx() * spark.scale) * (1f - progress * 0.4f),
            center = at,
        )
    }
}

private fun quad(a: Offset, control: Offset, b: Offset, t: Float): Offset {
    val u = 1f - t
    return Offset(
        u * u * a.x + 2f * u * t * control.x + t * t * b.x,
        u * u * a.y + 2f * u * t * control.y + t * t * b.y,
    )
}

/** the note's own text style, small and quiet above the title */
private val NoteTextStyle = TextStyle(fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium)

/** quieter than the artist line (white at 0.7) */
private val NoteColor = Color.White.copy(alpha = 0.45f)

/** a faint dark halo behind the note, so it still reads over a bright cover */
private fun noteShadow(density: Density): Shadow = with(density) {
    Shadow(color = Color.Black.copy(alpha = 0.42f), offset = Offset(0f, 0.5.dp.toPx()), blurRadius = 4.dp.toPx())
}

/**
 * "Added to Liked Songs", tiny and grey above the song title, for a moment after a like.
 * Follows the title from the player up into the page header the same way the title itself
 * morphs there, so it's drawn by the player rather than by either page.
 */
@Composable
fun LikedLabel(
    likeCount: Int,
    /** The title's bounds on the player page, in root coordinates. */
    sourceRectProvider: () -> Rect?,
    /** Where the title sits in the lyrics/queue header, in root coordinates. */
    headerTitleX: Dp,
    headerTitleY: Dp,
    lyricsProgressProvider: () -> Float,
    sheetProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
) {
    var likeVisible by remember { mutableStateOf(false) }
    LaunchedEffect(likeCount) {
        if (likeCount > 0) {
            likeVisible = true
            delay(LabelHoldMs)
            likeVisible = false
        }
    }
    val shown by animateFloatAsState(
        targetValue = if (likeVisible) 1f else 0f,
        animationSpec = tween(durationMillis = if (likeVisible) 320 else 460),
        label = "likedLabel",
    )
    if (shown <= 0.001f) return

    Box(
        modifier = modifier.graphicsLayer {
            val source = sourceRectProvider()
            if (source == null) {
                alpha = 0f
                return@graphicsLayer
            }
            val lp = lyricsProgressProvider()
            val x = lerp(source.left, headerTitleX.toPx(), lp)
            val top = lerp(source.top, headerTitleY.toPx(), lp)
            translationX = x
            // Sits just above the title, dropping in a few dp as it appears.
            translationY = top - size.height - 2.dp.toPx() - (1f - shown) * 4.dp.toPx()
            alpha = ((sheetProgressProvider() - 0.9f) / 0.1f).coerceIn(0f, 1f)
        },
    ) {
        val density = LocalDensity.current
        val style = remember(density) { NoteTextStyle.copy(shadow = noteShadow(density)) }
        Text(
            text = "Added to Liked Songs",
            style = style,
            color = NoteColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.graphicsLayer { alpha = shown },
        )
    }
}
