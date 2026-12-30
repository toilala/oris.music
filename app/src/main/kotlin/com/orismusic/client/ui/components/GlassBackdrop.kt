package com.orismusic.client.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize

/** The page behind the floating bar, recorded once so glass pieces can blur their own patch of it. */
@Stable
class Backdrop(val layer: GraphicsLayer) {
    var origin by mutableStateOf(Offset.Zero)
}

val LocalBackdrop = compositionLocalOf<Backdrop?> { null }

val glassSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun rememberBackdrop(): Backdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { Backdrop(layer) }
}

fun Modifier.backdropSource(backdrop: Backdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * Frosted body: blurs the real page behind the piece, then lays a tint over it. Below Android 12
 * (no blur) or with no recorded page it falls back to the solid colour so contrast never drops.
 */
@Composable
fun Modifier.glassBody(shape: Shape, tint: Color, solid: Color, blur: Dp = 20.dp): Modifier {
    val backdrop = LocalBackdrop.current
    if (backdrop == null || !glassSupported) return this.clip(shape).background(solid)
    val glass = rememberGraphicsLayer()
    var pos by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { pos = it.positionInRoot() }
        .clip(shape)
        .drawWithContent {
            val mode = com.orismusic.client.settings.NavSettings.glassDebug
            val px = blur.toPx()
            glass.renderEffect = if (mode == 2) null else BlurEffect(px, px, TileMode.Clamp)
            glass.record {
                translate(backdrop.origin.x - pos.x, backdrop.origin.y - pos.y) { drawLayer(backdrop.layer) }
            }
            drawLayer(glass)
            if (mode == 0) drawRect(tint)
            drawContent()
        }
}

/** Softens the page right behind the dock so rows fade out instead of cutting at its edge, and
 *  keeps the bar's own band solid so no row shows through under the icons. Touches pass through.
 *  [solid] is the part that must be opaque: the bar and the space beneath it, to the bottom edge. */
@androidx.compose.runtime.Composable
fun androidx.compose.foundation.layout.BoxScope.DockScrim(
    height: androidx.compose.ui.unit.Dp,
    solid: androidx.compose.ui.unit.Dp = 0.dp,
) {
    // Ends on the page's own colour, so content fades out as it reaches the bar and the band
    // under the icons is exactly the page, not a black strip laid over it.
    val page = com.orismusic.client.ui.player.skin.PageTone.colour
    val bg = if (page == androidx.compose.ui.graphics.Color.Unspecified) androidx.compose.material3.MaterialTheme.colorScheme.background else page
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier
            .align(androidx.compose.ui.Alignment.BottomCenter)
            .fillMaxWidth()
            .height(height)
            // Two bands drawn once: the fade above the bar, then a flat block the colour of the
            // page from the bar's top edge to the bottom of the screen. One long ramp still let
            // the last rows of a shelf show through under the icons.
            .drawBehind {
                val fade = (size.height - solid.toPx()).coerceIn(0f, size.height)
                if (fade > 0f) {
                    drawRect(
                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(androidx.compose.ui.graphics.Color.Transparent, bg), 0f, fade,
                        ),
                        topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                        size = androidx.compose.ui.geometry.Size(size.width, fade),
                    )
                }
                if (fade < size.height) {
                    drawRect(
                        color = bg,
                        topLeft = androidx.compose.ui.geometry.Offset(0f, fade),
                        size = androidx.compose.ui.geometry.Size(size.width, size.height - fade),
                    )
                }
            },
    )
}
