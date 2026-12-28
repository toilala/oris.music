package com.orismusic.client.ui.player

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Where the player page puts its album cover, in root coordinates, as a function of the screen and
 * the look.
 *
 * The page places its own artwork through this, and the open animation flies the sleeve's cover to
 * the same rect, so the two cannot disagree at any screen size in either look. Nothing in the path
 * waits for a layout callback: the rect is arithmetic on the screen, not a measurement.
 */
object PlayerCoverGeometry {
    /**
     * The paper page's header band: 56dp of air, the mono label's line, 14dp under it. The header
     * row in BrutalistPlayer is given this exact height, so the constant here and the page's own
     * layout are the same number.
     */
    val BrutalistHeaderHeight: Dp = 56.dp + 20.dp + 14.dp

    /**
     * The cover rect for this look. The Oris face takes a band 58% of the screen's height under the
     * status bar and fits the picture inside it; the paper look prints the plate square, edge to
     * edge, under its header.
     */
    fun rect(screenWidth: Float, screenHeight: Float, brutalist: Boolean, topInset: Float, density: Float): Rect =
        if (brutalist) {
            val top = BrutalistHeaderHeight.value * density
            Rect(0f, top, screenWidth, top + screenWidth)
        } else {
            Rect(0f, topInset, screenWidth, topInset + screenHeight * 0.58f)
        }
}
