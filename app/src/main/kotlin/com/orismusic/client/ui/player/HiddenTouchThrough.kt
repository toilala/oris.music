// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0:
// ui/player/HiddenTouchThrough.kt.

package com.orismusic.client.ui.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/** Fainter than this, a part can't be seen, so cutting it out of the picture changes nothing. */
private const val TouchThroughAlpha = 0.01f

/** A clip no finger can land in: one pixel just off the layer's top-left corner. */
private val NoTouchShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(-2f, -2f, -1f, -1f))
}

/**
 * Lets touches go straight through this layer once its alpha has faded it out, so hidden
 * controls don't take taps meant for the lyrics or queue under them. Call it last in a
 * `graphicsLayer` block, after alpha is set.
 */
internal fun GraphicsLayerScope.letTouchesThroughWhenHidden() {
    if (alpha < TouchThroughAlpha) {
        shape = NoTouchShape
        clip = true
    }
}
