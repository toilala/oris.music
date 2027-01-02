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
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.CustomValues
import kotlin.math.abs

/**
 * The Material 3 Expressive bar: a toolbar with one shape behind the open tab, travelling between
 * the tabs and folding from one of Material's shapes into another as it goes.
 *
 * The bar is its own size - a slot per tab at the chosen spacing, twelve dp of end either side -
 * and everything in it is the customization's number: how much colour it carries, which shape the
 * open tab wears, whether that shape turns as it travels, how round the bar's corners are, how big
 * the whole bar and its icons are, how far off the edge it sits, how deep its shadow is, how much
 * its springs swing past their mark and how fast they run, and how much light it throws.
 *
 * The shapes are [ExpressiveShapes]: the same 180 points on every one of them, so a change of tab
 * is a morph rather than a cut, which is what makes the movement read as one object.
 */
@Composable
internal fun ExpressiveNavBar(
    count: Int,
    selected: Int,
    label: (Int) -> String,
    icon: (Int) -> ImageVector,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    values: CustomValues,
) {
    if (count <= 0) return
    val v = values
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val haptic = LocalHapticFeedback.current
    val speed = (v.expressiveSpeed / 100f).coerceAtLeast(0.1f)
    val bounce = (v.expressiveBounce / 100f).coerceIn(0f, 1f)
    // No bounce arrives on its mark; all of it swings well past and comes back.
    val damping = 0.55f + (1f - bounce) * 0.45f
    val spec = spring<Float>(dampingRatio = damping, stiffness = 420f * speed * speed)
    val position by animateFloatAsState(selected.coerceAtLeast(0).toFloat(), spec, label = "expressive position")
    val selectedAmount by animateFloatAsState(if (selected < 0) 0f else 1f, spec, label = "expressive selected")
    var pressed by remember { mutableIntStateOf(-1) }
    val press by animateFloatAsState(
        if (pressed >= 0) 1f else 0f,
        spring(dampingRatio = 0.9f, stiffness = 900f),
        label = "expressive press",
    )
    val spread = v.expressiveSpread / 100f
    val scale = v.expressiveSize / 100f
    val iconScale = v.expressiveIcons / 100f
    val corners = v.expressiveCorners / 100f
    val height = 64.dp * scale
    val ends = 12.dp

    // What the bar is made of, and what the open tab's shape is, from the fill.
    val plain = if (dark) scheme.surfaceContainerHigh else scheme.surfaceContainer
    val barColor: Color
    val offColor: Color
    val markColor: Color
    val onColor: Color
    when (v.expressiveFill) {
        1 -> {
            barColor = plain
            offColor = scheme.onSurfaceVariant
            markColor = scheme.secondaryContainer
            onColor = scheme.onSecondaryContainer
        }
        2 -> {
            barColor = scheme.primaryContainer
            offColor = scheme.onPrimaryContainer
            markColor = scheme.primary
            onColor = scheme.onPrimary
        }
        3 -> {
            barColor = scheme.primary
            offColor = scheme.onPrimary
            markColor = scheme.primaryContainer
            onColor = scheme.onPrimaryContainer
        }
        else -> {
            barColor = plain
            offColor = if (dark) scheme.onSurface else scheme.onSurfaceVariant
            markColor = scheme.primary
            onColor = scheme.onPrimary
        }
    }

    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = v.expressiveGap.dp).height(height)) {
        val slot = minOf(64.dp * spread, (maxWidth - ends * 2) / count)
        val barWidth = slot * count + ends * 2
        val radius = (height.value / 2f) * (0.2f + 0.8f * corners)
        val barShape = RoundedCornerShape(radius.dp)

        // The light the bar throws: a soft wash of its own colour under and around it.
        if (v.expressiveGlow > 0) {
            val glowRadius = with(LocalDensity.current) { (barWidth * 0.9f).toPx() }
            Box(
                Modifier.align(Alignment.BottomCenter)
                    .width(barWidth * 1.5f).height(height * 2.4f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                lerp(barColor, markColor, 0.55f).copy(alpha = 0.28f * v.expressiveGlow / 100f),
                                Color.Transparent,
                            ),
                            center = Offset.Unspecified,
                            radius = glowRadius,
                        ),
                    ),
            )
        }

        Box(
            Modifier.align(Alignment.BottomCenter).width(barWidth).height(height)
                .shadow(elevation = (v.expressiveShadow / 100f * 18f).dp, shape = barShape, clip = false)
                .background(barColor, barShape),
        ) {
            val path = remember { Path() }
            Canvas(Modifier.fillMaxSize()) {
                val slotPx = slot.toPx()
                val endPx = ends.toPx()
                val cy = size.height / 2f
                val markX = endPx + slotPx * (position + 0.5f)
                if (selectedAmount > 0.01f) {
                    // It dips while a tab is held, and never grows past the bar.
                    val shapeRadius = minOf(54.dp.toPx(), slotPx - 4.dp.toPx()) / 2f *
                        (1f - 0.1f * press.coerceIn(0f, 1.5f))
                    val at = position.coerceIn(0f, (count - 1).toFloat())
                    val from = at.toInt()
                    val to = minOf(count - 1, from + 1)
                    ExpressiveShapes.path(
                        path, shapeAt(from, v), shapeAt(to, v), at - from,
                        markX, cy, shapeRadius,
                        if (v.expressiveSpin) 90f * position else 0f,
                    )
                    drawPath(path, lerp(barColor, markColor, selectedAmount))
                }
            }
            Row(
                Modifier.fillMaxSize().padding(horizontal = ends),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until count) {
                    // An icon turns over quickly as the selection's edge passes its middle: halfway
                    // between the two colours it can hardly be read on either side of that edge.
                    val closeness = (1f - abs(position - i)).coerceIn(0f, 1f)
                    val ink = if (selected < 0) 0f else ((closeness - 0.52f) / 0.12f).coerceIn(0f, 1f)
                    val source = remember { MutableInteractionSource() }
                    val held by source.collectIsPressedAsState()
                    LaunchedEffect(held) {
                        pressed = if (held) i else if (pressed == i) -1 else pressed
                    }
                    Box(
                        Modifier.width(slot).fillMaxHeight()
                            .clickable(interactionSource = source, indication = null) {
                                if (v.haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelect(i)
                            }
                            .semantics { contentDescription = label(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon(i), contentDescription = null,
                            tint = lerp(offColor, onColor, ink),
                            modifier = Modifier.size(24.dp * iconScale),
                        )
                    }
                }
            }
        }
    }
}

/** The six shapes an open tab can wear, in the order the customization offers them. */
private val EXPRESSIVE_SHAPES = intArrayOf(
    ExpressiveShapes.COOKIE_9,
    ExpressiveShapes.COOKIE_7,
    ExpressiveShapes.CLOVER,
    ExpressiveShapes.SUNNY,
    ExpressiveShapes.COOKIE_4,
    ExpressiveShapes.CIRCLE,
)

/** One shape for every tab, or a different one on each when the choice is Mix. */
private fun shapeAt(tab: Int, v: CustomValues): Int =
    if (v.expressiveShape in 1..EXPRESSIVE_SHAPES.size) EXPRESSIVE_SHAPES[v.expressiveShape - 1]
    else EXPRESSIVE_SHAPES[tab % EXPRESSIVE_SHAPES.size]
