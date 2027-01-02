package com.orismusic.client.ui.glass

import android.graphics.RenderNode
import kotlin.math.roundToInt
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

@Stable
class GlassState {
    /**
     * The backdrop render node, deliberately typed [Any].
     *
     * `android.graphics.RenderNode` is API 29. Naming it in a property type puts it into this
     * class's accessor signatures, so ART has to resolve it as soon as an accessor is reached -
     * on Android 8 and 9 that is a `NoClassDefFoundError`, even though every real *use* of the
     * node is already version-guarded. Since the glass system backs the nav pill, the player and
     * most screens, that turns into crashes all over the app on older devices.
     *
     * Every touch goes through the guarded helpers below, which cast internally.
     */
    var renderNode by mutableStateOf<Any?>(null)
    var rootPosition by mutableStateOf(Offset.Zero)
    // bumped whenever glassRoot records a fresh display list so fallback gl surfaces skip idle captures
    internal var drawGeneration: Long = 0L
    // count of active api 29-30 fallback glass readers; api 29-30 skips recording when zero
    internal val fallbackReaders = mutableIntStateOf(0)

    internal fun addFallbackReader() {
        fallbackReaders.intValue++
    }

    internal fun removeFallbackReader() {
        fallbackReaders.intValue = (fallbackReaders.intValue - 1).coerceAtLeast(0)
    }

    // drops the recorded screen display list when the window hides so gpu textures can be reclaimed
    fun discard() {
        val node = renderNode ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) glassNodeDiscard(node)
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun glassNodeDiscard(node: Any) {
    (node as RenderNode).discardDisplayList()
}

/*
 * RenderNode helpers. Each is annotated so it is only ever entered above the API level that
 * defines the class, which keeps the reference out of any method reachable on older devices.
 */

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeFor(existing: Any?, width: Int, height: Int): Any =
    (existing as? RenderNode ?: RenderNode("GlassRoot")).apply { setPosition(0, 0, width, height) }

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeHasContent(node: Any): Boolean = (node as RenderNode).hasDisplayList()

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeBeginRecording(node: Any): android.graphics.Canvas = (node as RenderNode).beginRecording()

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeEndRecording(node: Any) {
    (node as RenderNode).endRecording()
}

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeWidth(node: Any): Int = (node as RenderNode).width

@RequiresApi(Build.VERSION_CODES.Q)
internal fun glassNodeHeight(node: Any): Int = (node as RenderNode).height

@RequiresApi(Build.VERSION_CODES.Q)
internal fun android.graphics.Canvas.drawGlassNode(node: Any) {
    drawRenderNode(node as RenderNode)
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun damageNode(width: Int, height: Int): Any =
    RenderNode("DamageBoundary").apply {
        setPosition(0, 0, width, height)
        // the whole point: the renderer only bounds a change by a node's size when the node clips
        // to it. Compose's own layers clip by outline instead, so to the renderer a change in any
        // of them is a change to the entire screen
        setClipToBounds(true)
    }

@RequiresApi(Build.VERSION_CODES.Q)
private fun damageNodeBeginRecording(node: Any): android.graphics.Canvas = (node as RenderNode).beginRecording()

@RequiresApi(Build.VERSION_CODES.Q)
private fun damageNodeEndRecording(node: Any) {
    (node as RenderNode).endRecording()
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun android.graphics.Canvas.drawDamageNode(node: Any) {
    drawRenderNode(node as RenderNode)
}

/**
 * Keeps whatever animates inside this from counting as a change to the rest of the screen.
 *
 * To the renderer, a change inside a Compose layer is a change to everything (Compose's layers clip
 * by outline, and the renderer only bounds a change by a node's size when it clips to bounds).
 * So a few bouncing equaliser bars, the hero's video or a marquee repainted the whole window on
 * every one of their frames, and made every glass surface that samples the app (the nav bar, the
 * mini player) render and blur its backdrop again although nothing under it had moved. Recorded
 * into a node that clips to its own bounds, a change in here only dirties this rectangle.
 *
 * Content is clipped to the bounds, so only use it where nothing draws outside them.
 */
fun Modifier.damageBoundary(): Modifier =
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
        this
    } else {
        this.drawWithCache {
            val width = size.width.toInt()
            val height = size.height.toInt()
            val node = if (width > 0 && height > 0) damageNode(width, height) else null
            onDrawWithContent {
                val target = drawContext.canvas
                if (node == null || !target.nativeCanvas.isHardwareAccelerated) {
                    drawContent()
                    return@onDrawWithContent
                }
                drawContext.canvas = Canvas(damageNodeBeginRecording(node))
                try {
                    drawContent()
                } finally {
                    drawContext.canvas = target
                    damageNodeEndRecording(node)
                }
                target.nativeCanvas.drawDamageNode(node)
            }
        }
            // a plain layer inside, so content that draws itself repaints only this rectangle
            .graphicsLayer()
    }

fun Modifier.glassRoot(state: GlassState, isActive: () -> Boolean = { true }): Modifier =
    // The brutalist Look has no glass at all: no recording, no blur, no frosted bar. Turning it off
    // here takes it out of every screen that reads the list through a bar, in one place.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) this else glassRootOn(state, isActive)

private fun Modifier.glassRootOn(state: GlassState, isActive: () -> Boolean = { true }): Modifier = this
    .onGloballyPositioned { state.rootPosition = it.positionInWindow() }
    .drawWithCache {
        val width = size.width.toInt()
        val height = size.height.toInt()

        val node: Any? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && width > 0 && height > 0) {
            glassNodeFor(state.renderNode, width, height)
        } else null

        state.renderNode = node

        onDrawWithContent {
            val drawContextCanvas = drawContext.canvas
            val recordForApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && state.fallbackReaders.intValue > 0)

            if (node != null && recordForApi && isActive() && drawContextCanvas.nativeCanvas.isHardwareAccelerated) {
                val nativeCanvas = glassNodeBeginRecording(node)
                val composeCanvas = Canvas(nativeCanvas)

                drawContext.canvas = composeCanvas
                try {
                    drawContent()
                } finally {
                    drawContext.canvas = drawContextCanvas
                    glassNodeEndRecording(node)
                }
                state.drawGeneration++

                if (glassNodeHasContent(node)) {
                    drawIntoCanvas { it.nativeCanvas.drawGlassNode(node) }
                }
            } else {
                drawContent()
            }
        }
    }

/**
 * How far below full resolution a glass surface draws what's under it before blurring.
 *
 * A blur this wide removes everything a full-resolution picture of the backdrop adds - Skia
 * itself shrinks the picture by halves before blurring a large radius - so drawing the backdrop
 * at half (or quarter) size and blurring it by a half (or quarter) radius gives the same glass.
 * What it saves is drawing all of the backdrop that sits under the glass at full resolution, plus
 * the first passes of the blur, every frame the glass or what's under it moves. Small radii keep
 * full resolution: there the detail still shows.
 */
/**
 * The masked glass path rebuilds its RenderEffect (a blur chained with a mask shader) whenever the
 * radius it is keyed on changes, so the radius has to move in steps a person cannot see. The
 * generic quantizer steps by 0.5 to 2 px, which is right for a fixed radius and wrong for an
 * animated one: the Home bar fades its blur from 0 to 50 as it appears and moves it with the
 * scroll, so on the old steps a new native effect and a new shader were allocated almost every
 * frame in the top 140 px of a scroll. These steps are finer where the eye can see a jump and
 * coarser where it cannot, which takes that to a handful of rebuilds across the whole fade.
 */
internal fun maskedBlurStep(radius: Float): Float = when {
    radius <= 0.5f -> 0f
    radius <= 8f -> (radius / 2f).roundToInt().coerceAtLeast(1) * 2f
    radius <= 16f -> (radius / 4f).roundToInt().coerceAtLeast(1) * 4f
    else -> (radius / 8f).roundToInt().coerceAtLeast(1) * 8f
}

internal fun glassDownscale(effectiveRadius: Float, low: Boolean = false): Int = when {
    effectiveRadius >= 64f -> 4
    // low quality drops a step sooner: a little softer, a quarter of the pixels to draw and blur
    low && effectiveRadius >= 32f -> 4
    effectiveRadius >= 16f -> 2
    // the faint first steps of a low progressive bar are its biggest, and drawn at full size they cost the most for a blur you can hardly see
    low && effectiveRadius >= 2f -> 2
    else -> 1
}

/** Lays its content out [margin] px bigger on every side, centred over the space it takes. */
internal fun Modifier.bleed(margin: () -> Int): Modifier = layout { measurable, constraints ->
    val m = margin().coerceAtLeast(0)
    val width = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.minWidth
    val height = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.minHeight
    val placeable = measurable.measure(Constraints.fixed(width + m * 2, height + m * 2))
    layout(width, height) { placeable.place(-m, -m) }
}

/** The size a downscaled layout was given, before it was divided down. */
private class FullSize {
    var width = 0
    var height = 0
}

/** Lays its content out at 1/[downscale] of the space it takes, from the top left. */
private fun Modifier.downscaledLayout(downscale: () -> Int, full: FullSize): Modifier = layout { measurable, constraints ->
    val k = downscale().coerceAtLeast(1)
    val fullWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else 0
    val fullHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else 0
    full.width = fullWidth
    full.height = fullHeight
    val placeable = measurable.measure(
        Constraints.fixed((fullWidth + k - 1) / k, (fullHeight + k - 1) / k)
    )
    layout(fullWidth, fullHeight) { placeable.place(0, 0) }
}

/** The last masked glass effect, reused while its radius, size and mask stay the same. */
private class MaskedEffectCache {
    var radius = -1f
    var width = -1f
    var height = -1f
    var tileOrdinal = -1
    var mask: Brush? = null
    var effect: RenderEffect? = null
}

/**
 * The blur and the mask in one effect: the blurred content kept only where [mask] is opaque
 * (DstIn) - what drawing the glass into an offscreen layer and DstIn-ing the mask over it did,
 * without that extra layer.
 */
@RequiresApi(Build.VERSION_CODES.S)
private fun maskedBlurEffect(radius: Float, tileMode: android.graphics.Shader.TileMode, mask: android.graphics.Shader): RenderEffect {
    val content = if (radius > 0.5f) {
        android.graphics.RenderEffect.createBlurEffect(radius, radius, tileMode)
    } else {
        android.graphics.RenderEffect.createOffsetEffect(0f, 0f)
    }
    return android.graphics.RenderEffect.createBlendModeEffect(
        content,
        android.graphics.RenderEffect.createShaderEffect(mask),
        android.graphics.BlendMode.DST_IN,
    ).asComposeRenderEffect()
}

/**
 * Whatever [draw] draws, blurred by [radius] (the radius actually applied - see
 * [BlurEffectCache.effectiveRadius]) and optionally faded by [mask] (DstIn).
 *
 * Drawn at the resolution [glassDownscale] picks for the radius: into a layer 1/k the size, blurred
 * by radius/k and scaled back up - see [glassDownscale] for why that's the same picture for less
 * work. [draw] works in full-size coordinates and gets the full size; the scaling is done here.
 */
@Composable
internal fun DownscaledBlur(
    radius: () -> Float,
    tileMode: android.graphics.Shader.TileMode?,
    mask: Brush?,
    modifier: Modifier = Modifier,
    /** Draw into a buffer of its own even without a blur, for a [draw] that erases with blend modes. */
    offscreen: (() -> Boolean)? = null,
    // set to grow the blur from sharp to radius across the height (true: strongest at the bottom), android 13+ only
    growDown: Boolean? = null,
    // grows across the width instead (growDown true: strongest at the right), full strength ramp of the way along
    growAcross: Boolean = false,
    growRamp: Float = 1f,
    draw: DrawScope.(fullSize: Size) -> Unit,
) {
    if (growDown != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ProgressiveBlurBands(radius, mask, modifier, offscreen, growDown, growAcross, growRamp, draw)
        return
    }
    val currentRadius by rememberUpdatedState(radius)
    val currentOffscreen by rememberUpdatedState(offscreen)
    // A radius that animates only re-lays this out when it crosses into another resolution step.
    val low = false
    val downscale by remember(low) { derivedStateOf { glassDownscale(currentRadius(), low) } }
    val maskCache = remember { MaskedEffectCache() }
    val full = remember { FullSize() }

    Box(
        modifier = modifier
            .clipToBounds()
            .then(
                // Without RenderEffect (below API 31) the mask is applied the old way.
                if (mask != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    Modifier
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(brush = mask, blendMode = BlendMode.DstIn)
                        }
                } else Modifier
            )
    ) {
        androidx.compose.foundation.Canvas(
            modifier = Modifier
                .downscaledLayout({ downscale }, full)
                .graphicsLayer {
                    val k = downscale.toFloat()
                    scaleX = k
                    scaleY = k
                    transformOrigin = TransformOrigin(0f, 0f)
                    val r = currentRadius() / k
                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val mode = tileMode ?: android.graphics.Shader.TileMode.DECAL
                        if (mask is ShaderBrush) {
                            val quantized = maskedBlurStep(r)
                            val cache = maskCache
                            if (cache.effect == null || cache.radius != quantized || cache.width != size.width ||
                                cache.height != size.height || cache.tileOrdinal != mode.ordinal || cache.mask != mask
                            ) {
                                cache.effect = maskedBlurEffect(quantized, mode, mask.createShader(size))
                                cache.radius = quantized
                                cache.width = size.width
                                cache.height = size.height
                                cache.tileOrdinal = mode.ordinal
                                cache.mask = mask
                            }
                            cache.effect
                        } else {
                            BlurEffectCache.get(r, mode)
                        }
                    } else {
                        null
                    }
                    compositingStrategy = if (currentOffscreen?.invoke() == true) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                    clip = true
                }
        ) {
            val k = downscale.toFloat()
            val fullSize = Size(full.width.toFloat(), full.height.toFloat())
            scale(1f / k, 1f / k, pivot = Offset.Zero) { draw(fullSize) }
        }
    }
}

/**
 * The rim that turns a blurred rectangle into a surface: a hairline edge that is bright where the
 * light would catch it and dead at the opposite corner, plus a short sheen under the top edge.
 * Drawn over the glass, so it belongs to the surface rather than sitting behind it. Without this
 * a glass pill reads as a translucent block no matter how good the blur behind it is.
 */
fun Modifier.glassRim(shape: Shape, alpha: Float = 1f): Modifier = this
    .clip(shape)
    .drawWithContent {
        drawContent()
        if (alpha <= 0.01f) return@drawWithContent
        val w = size.width
        val h = size.height
        // The edge: one hairline, brightest at the top left, almost gone at the bottom right.
        drawRect(
            brush = Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.38f * alpha),
                0.45f to Color.White.copy(alpha = 0.11f * alpha),
                1f to Color.White.copy(alpha = 0.04f * alpha),
                start = Offset.Zero,
                end = Offset(w, h),
            ),
            size = androidx.compose.ui.geometry.Size(w, h),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()),
        )
        // The sheen: a hand's width of light just under the top edge, gone by the middle.
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.14f * alpha),
                1f to Color.Transparent,
                startY = 0f,
                endY = h * 0.52f,
            ),
            size = androidx.compose.ui.geometry.Size(w, h * 0.52f),
        )
    }

@Composable
fun GlassPillBackground(
    state: GlassState,
    blurRadius: () -> Float = { 24f },
    tint: Color = Color.Transparent,
    foundationColor: Color? = null,
    shape: Shape? = null,

    /**
     * Null means DECAL, resolved inside the API 31 guard below.
     *
     * `Shader.TileMode.DECAL` is API 31, and naming it as a default argument makes every caller
     * that omits the parameter evaluate it - throwing NoSuchFieldError on Android 8 through 11.
     * The value is only ever *used* above API 31, so it is resolved there instead.
     */
    tileMode: android.graphics.Shader.TileMode? = null,
    /**
     * Fades the finished glass (backdrop, foundation and tint alike) by this brush's alpha, as a
     * DstIn would. On API 31+ the mask runs inside the blur's own effect; it used to need an
     * offscreen layer of its own around the glass.
     */
    mask: Brush? = null,
    /** a colour laid over [tint], read only while drawing so it can animate without recomposing */
    accentWash: (() -> Color)? = null,
    /**
     * Also blur a margin of the backdrop as wide as the blur around the surface, so the edges are
     * blurred from what's really past them. Without it the blur has to make that part up, and a
     * clamped edge row smears anything bright touching it across the surface. The extra is drawn
     * outside the bounds, so the parent has to clip.
     */
    bleed: Boolean = false,
    // grows the blur from sharp at the start to blurRadius at the far end, in one pass (android 13+)
    progressive: BlurDirection? = null,
    // how far along the progressive blur reaches its full radius (1 is the far end), holding it from there on
    progressiveRamp: Float = 1f,
    modifier: Modifier = Modifier
) {
    var position by remember { mutableStateOf(Offset.Zero) }

    val disableBlur = false

    val currentBlurRadius by rememberUpdatedState(blurRadius)

    // The blur actually applied, clamped the way BlurEffectCache clamps it.
    val radius = {
        if (disableBlur) 0f
        else BlurEffectCache.effectiveRadius(currentBlurRadius())
    }

    DownscaledBlur(
        radius = radius,
        tileMode = tileMode,
        mask = mask,
        growDown = progressive?.let { it == BlurDirection.TopToBottom },
        growRamp = progressiveRamp,
        modifier = modifier
            .then(if (shape != null) Modifier.clip(shape) else Modifier)
            .then(
                // no blur below Android 12, so nothing to read past the edges; and low quality
                // keeps to what's right under the glass, a much smaller area to blur
                if (bleed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    true
                ) {
                    Modifier.bleed { kotlin.math.ceil(radius()).toInt() }
                } else Modifier
            )
            .onGloballyPositioned { position = it.positionInWindow() },
    ) { fullSize ->
        if (foundationColor != null) {
            drawRect(color = foundationColor, size = fullSize)
        }
        if (!disableBlur) {
            val node = state.renderNode
            if (node != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && glassNodeHasContent(node)) {
                val relX = position.x - state.rootPosition.x
                val relY = position.y - state.rootPosition.y
                translate(left = -relX, top = -relY) {
                    drawIntoCanvas { it.nativeCanvas.drawGlassNode(node) }
                }
            }
        }
        if (tint != Color.Transparent) {
            drawRect(color = tint, size = fullSize)
        }
        val wash = accentWash?.invoke()
        if (wash != null && wash.alpha > 0f) {
            drawRect(color = wash, size = fullSize)
        }
    }
}

enum class BlurDirection { TopToBottom, BottomToTop }

/**
 * The glass state of the page on screen. A screen records its own content with glassRoot; the
 * pill and the dock are drawn outside that screen, in the scaffold, so the glass they paint has
 * no way to reach the recording unless the page leaves this handle behind. One page is visible at
 * a time, so one handle is enough.
 */
object PageGlass {
    var current: GlassState? = null
}
