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
enum class CoverLook { Oris, Paper, Readme }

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
        rect(screenWidth, screenHeight, lookOf(brutalist = brutalist), topInset, density)

    /** The same rect, for a look named outright. */
    fun rect(screenWidth: Float, screenHeight: Float, look: CoverLook, topInset: Float, density: Float): Rect =
        when (look) {
            // The paper page prints its plate under its header, square and edge to edge.
            CoverLook.Paper -> {
                val top = BrutalistHeaderHeight.value * density
                Rect(0f, top, screenWidth, top + screenWidth)
            }
            // The README face runs the art full width from the very top of the screen, and its
            // rect ends at 45% of the height: on a 9:19.5 phone that is the square the art was
            // made for, and on any other screen it is the band that face draws.
            CoverLook.Readme -> Rect(0f, 0f, screenWidth, screenHeight * 0.45f)
            CoverLook.Oris -> Rect(0f, topInset, screenWidth, topInset + screenHeight * 0.58f)
        }

    /** Which of the three page looks is up, so the page and the flight agree on one number. */
    fun lookOf(brutalist: Boolean, skin: com.orismusic.client.settings.PlayerSkin? = null): CoverLook = when {
        brutalist -> CoverLook.Paper
        skin == com.orismusic.client.settings.PlayerSkin.Classic -> CoverLook.Readme
        else -> CoverLook.Oris
    }
}
