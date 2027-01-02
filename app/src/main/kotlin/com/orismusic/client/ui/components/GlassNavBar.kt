package com.orismusic.client.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.CustomSettings
import com.orismusic.client.settings.SurfaceStyle
import com.orismusic.client.ui.glass.GlassPillBackground
import com.orismusic.client.ui.glass.GlassState
import com.orismusic.client.ui.glass.PageGlass
import com.orismusic.client.ui.glass.glassRim
import kotlin.math.abs

/**
 * The floating nav bar, drawn to the customization's own numbers and moved on its own springs.
 *
 * The bar is one capsule off the bottom of the page: 64dp tall by default, 8dp in from the sides
 * and 8dp off the bottom, rounded fully, its tabs inset from the ends and the selected one carrying
 * a mark a little wider than itself. Every one of those is a setting, with the ranges
 * southstar21-patches' glass bar uses, so the bar answers the same way theirs does.
 *
 * The mark is a drop of liquid rather than a rectangle: it travels on a spring, stretches with its
 * own speed, leaves a piece of itself behind on the tab it came from with a neck that thins and
 * parts (see [Goo] and [Melt]), swells under a finger, and nudges the bar as it lands. The body is
 * the app's own glass: the backdrop blurred at the setting's radius, the page's surface as tint at
 * the chosen strength, and the rim that makes it a surface rather than a hole.
 */
@Composable
fun GlassNavBar(
    count: Int,
    selected: Int,
    label: (Int) -> String,
    icon: (Int) -> ImageVector,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    embedded: Boolean = false,
    wide: Boolean = false,
    values: com.orismusic.client.settings.CustomValues = CustomSettings.values,
) {
    if (count <= 0) return
    // The Expressive style is a different bar, not this one in other colours: it draws its own.
    if (values.style == SurfaceStyle.Expressive) {
        ExpressiveNavBar(count, selected, label, icon, onSelect, modifier, values)
        return
    }
    val v = values
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val height = v.barHeightDp.dp
    val round = v.roundness / 100f
    // Full roundness on a 64dp bar is a capsule; the setting pulls it back towards a rounded slab.
    val shape = RoundedCornerShape((height.value / 2f * round).dp)
    val inset = v.tabInsetDp.dp
    val selExtra = v.selectionWidthDp.dp
    val sel = selected.coerceAtLeast(0)
    val none = selected < 0
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val px = with(density) { 1.dp.toPx() }

    // The bar's material: the page's own surface, nudged towards the playing song's colour when
    // there is one, at the strength the setting names.
    // A step above the page's own surface, so the bar reads as an object over the page rather than
    // as the page seen through a rim. Their glass gets this from the material; ours has to name it.
    val base = scheme.surfaceContainerHighest
    val foundation = tint?.let { lerp(base, it, 0.24f) } ?: base
    // The setting is how much of the bar is its own material, so it maps straight onto the tint's
    // alpha: at the default 55 the body is a surface you can see, not a pane you look through.
    val tintAlpha = ((v.tintStrength / 100f) * if (dark) 0.95f else 0.9f).coerceIn(0f, 0.92f)
    // The customization decides the body, not the old Look switch: Liquid Glass means the glass is
    // drawn, on any phone that can blur.
    val glass = v.style == SurfaceStyle.LiquidGlass && !embedded
    // The mark: light on a dark page, ink on a light one, at the chosen shade.
    val markColor = if (dark) Color.White.copy(alpha = (0.16f * v.selectionShade / 100f).coerceIn(0f, 0.5f))
    else Color.Black.copy(alpha = (0.10f * v.selectionShade / 100f).coerceIn(0f, 0.4f))

    Box(
        modifier
            .fillMaxWidth()
            .padding(
                start = if (embedded) 0.dp else v.sideMarginDp.dp,
                end = if (embedded) 0.dp else v.sideMarginDp.dp,
                bottom = if (embedded) 0.dp else v.bottomGapDp.dp,
            )
            .height(height)
            .clip(shape)
            // The body is painted first and the glass goes over it, so the bar is a surface even on
            // a phone that cannot blur, and never a rim with nothing inside it.
            .background(foundation.copy(alpha = if (v.style == SurfaceStyle.Plain) 1f else tintAlpha)),
    ) {
        if (glass) {
            GlassPillBackground(
                state = PageGlass.current ?: remember { GlassState() },
                // The setting is in dp; the blur takes pixels.
                blurRadius = { with(density) { v.blurDp.dp.toPx() } },
                tint = foundation.copy(alpha = tintAlpha),
                shape = shape,
                modifier = Modifier.matchParentSize(),
            )
            Box(Modifier.matchParentSize().glassRim(shape))
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tabW = (maxWidth - inset * 2) / count
            val tabWpx = with(density) { tabW.toPx() }
            val insetPx = inset.value * px
            val heightPx = height.value * px
            val selInsetPx = v.selectionInsetDp * px
            val extraPx = selExtra.value * px
            val hh = (heightPx - selInsetPx * 2) / 2f
            val hw = tabWpx / 2f + extraPx / 2f

            // The drop's own motion, and what it leaves behind.
            val drop = remember { GlassSpring(330f, 0.95f, 0.05f * px) }
            val trail = remember { TabTrail(px) }
            val melt = remember { Melt() }
            val goo = remember { Goo() }
            val path = remember { Path() }
            fun centreOf(i: Int) = insetPx + tabWpx * (i + 0.5f)
            // Everything the mark's outline needs, held as state: the draw lambda reads these, so a
            // frame that changes any of them redraws the mark and nothing else recomposes.
            var atX by remember { mutableFloatStateOf(centreOf(sel)) }
            var trailAt by remember { mutableFloatStateOf(centreOf(sel)) }
            var trailMass by remember { mutableFloatStateOf(0f) }
            var stretch by remember { mutableFloatStateOf(1f) }
            var meltAt by remember { mutableFloatStateOf(1f) }
            var nudge by remember { mutableFloatStateOf(0f) }
            var pressedTab by remember { mutableIntStateOf(-1) }

            LaunchedEffect(sel, v.liquidDrop) {
                if (!v.liquidDrop) {
                    drop.snap(centreOf(sel))
                    trail.reset()
                    atX = drop.value
                    trailMass = 0f
                    nudge = 0f
                    return@LaunchedEffect
                }
                trail.start(atX, centreOf(sel), tabWpx, hold = true)
                melt.start()
                melt.target(1f)
                drop.target = centreOf(sel)
                var last = 0L
                while (true) {
                    val settled = withFrameNanos { now ->
                        val dt = if (last == 0L) 0.016f
                        else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                        last = now
                        drop.step(dt)
                        trail.step(dt, drop.value, drop.velocity, centreOf(sel), tabWpx, false)
                        melt.step(dt)
                        atX = drop.value
                        trailAt = trail.trailAt
                        trailMass = trail.trailMass
                        stretch = 1f + trail.stretch.value
                        meltAt = melt.value
                        nudge = trail.nudge.value
                        abs(drop.value - drop.target) < 0.5f &&
                            abs(drop.velocity) < 1f &&
                            melt.value > 0.999f
                    }
                    if (settled) break
                }
            }

            if (!none) {
                // The drop, the piece it left behind and the neck between them, traced as one
                // outline each frame. Everything that moves lives in this canvas, so a tab change
                // redraws the mark without recomposing the bar.
                Canvas(Modifier.fillMaxSize()) {
                    // The mark swells under a finger by the setting's percentage.
                    val grow = if (pressedTab == sel && !none) v.dropSize / 100f else 1f
                    val width = hw * stretch * grow
                    goo.clear()
                    goo.add(atX, heightPx / 2f, width, hh)
                    if (v.liquidDrop && trailMass > 0.05f) {
                        val m = trailMass
                        goo.add(trailAt, heightPx / 2f, width * m, hh * m)
                        val leftIsTrail = trailAt <= atX
                        val e1 = if (leftIsTrail) trailAt + width * m else atX - width
                        val e2 = if (leftIsTrail) atX - width else trailAt + width * m
                        melt.neck(
                            goo, e1, e2, heightPx / 2f,
                            q = melt.thin(meltAt),
                            thick = hh * 1.15f,
                            thinnest = MeltFeel.WAIST * px,
                            over = 0f,
                            reach = MeltFeel.FLOW * px,
                            bias = 0.5f,
                            upright = false,
                            fill = 1f,
                        )
                    }
                    path.reset()
                    if (goo.trace(path, cell = 4f * px) > 0) drawPath(path, markColor)
                }
            }

            Row(
                Modifier.fillMaxSize().padding(horizontal = inset)
                    // The bar leans with the landing: the tabs move with it, so the mark reads as
                    // having pushed the bar rather than as having been drawn on top of it.
                    .graphicsLayer { translationX = nudge },
            ) {
                repeat(count) { i ->
                    val active = i == sel && !none
                    val pressSrc = remember { MutableInteractionSource() }
                    val pressed by pressSrc.collectIsPressedAsState()
                    LaunchedEffect(pressed) {
                        if (pressed) pressedTab = i else if (pressedTab == i) pressedTab = -1
                    }
                    val swell by animateFloatAsState(
                        if (pressed) v.dropSize / 100f else 1f,
                        spring(0.7f, 600f),
                        label = "nav press",
                    )
                    val ink by androidx.compose.animation.animateColorAsState(
                        if (active) scheme.onSurface else scheme.onSurface.copy(alpha = 0.45f),
                        label = "nav ink",
                    )
                    Box(
                        Modifier
                            .width(tabW)
                            .height(height)
                            // The tab carries the accessible name: a control must not depend on a
                            // child icon's node reaching the tree.
                            .semantics { contentDescription = label(i) }
                            .clickable(interactionSource = pressSrc, indication = null) {
                                if (v.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelect(i)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon(i),
                            contentDescription = null,
                            tint = ink,
                            modifier = Modifier.size(24.dp)
                                .graphicsLayer { scaleX = swell; scaleY = swell },
                        )
                    }
                }
            }
        }
    }
}
