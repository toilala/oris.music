package com.orismusic.client.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.orismusic.client.ui.theme.LocalGlassLook

/**
 * The floating nav bar, drawn to the customization's own numbers.
 *
 * It is one capsule off the bottom of the page: 64dp tall by default, 8dp in from the sides and
 * 8dp off the bottom, rounded fully, with the selected tab carrying its own mark - a capsule a
 * little wider than the tab and inset from the bar's edges. Every one of those is a setting, with
 * the ranges southstar21-patches' glass bar uses, so the bar answers the same way its does.
 *
 * The body is the app's own glass: the backdrop blurred by [CustomSettings.values]' blur, the page's
 * surface as tint at the chosen strength, and the rim that makes it a surface rather than a hole.
 * The style decides the body: Plain paints it, Liquid Glass blurs behind it, and the Expressive
 * style (the next piece) draws a different bar over the same tab geometry.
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
) {
    if (count <= 0) return
    val v = CustomSettings.values
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val height = v.barHeightDp.dp
    val round = v.roundness / 100f
    // Full roundness on a 64dp bar is a capsule; the setting pulls it back towards a rounded slab.
    val shape = RoundedCornerShape((height.value / 2f * round).dp)
    val selShape = RoundedCornerShape(((height.value - v.selectionInsetDp * 2) / 2f * round).dp)
    val inset = v.tabInsetDp.dp
    val selInset = v.selectionInsetDp.dp
    val selExtra = v.selectionWidthDp.dp
    val sel = selected.coerceAtLeast(0)
    val none = selected < 0
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // The bar's material: the page's own surface, nudged towards the playing song's colour when
    // there is one, at the strength the setting names.
    val foundation = tint?.let { lerp(scheme.surfaceContainerHigh, it, 0.24f) } ?: scheme.surfaceContainerHigh
    val tintAlpha = (v.tintStrength / 100f) * if (dark) 0.62f else 0.88f
    val glass = v.style == SurfaceStyle.LiquidGlass && LocalGlassLook.current && !embedded
    // The selected tab's mark: light on a dark page, ink on a light one, at the chosen shade.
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
            .then(if (glass) Modifier else Modifier.background(foundation.copy(alpha = if (v.style == SurfaceStyle.Plain) 1f else tintAlpha))),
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
            // The mark is a little wider than its tab and holds its distance from the ends, so it
            // reads as a pill of its own rather than as the tab changing colour.
            val markW = tabW + selExtra
            val markLeft by animateDpAsState(
                targetValue = inset + tabW * sel - selExtra / 2,
                animationSpec = spring(0.62f, 420f),
                label = "nav mark",
            )
            if (!none) {
                Box(
                    Modifier
                        .offset(x = markLeft, y = selInset)
                        .width(markW)
                        .height(height - selInset * 2)
                        .clip(selShape)
                        .background(markColor),
                )
            }
            Row(Modifier.fillMaxSize()) {
                repeat(count) { i ->
                    val active = i == sel && !none
                    val pressSrc = remember { MutableInteractionSource() }
                    val pressed by pressSrc.collectIsPressedAsState()
                    // The mark grows under the finger, by the setting's percentage.
                    val grow by animateFloatAsState(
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
                            modifier = Modifier.size(24.dp).graphicsLayer { scaleX = grow; scaleY = grow },
                        )
                    }
                }
            }
        }
    }
}
