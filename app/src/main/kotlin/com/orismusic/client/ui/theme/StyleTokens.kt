package com.orismusic.client.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.CustomSettings
import com.orismusic.client.settings.SurfaceStyle

/**
 * The numbers a style draws with: its corners, its spacing, its motion, and whether its surfaces
 * are glass.
 *
 * One style is a whole-app decision, not a skin on one bar. Choosing Material has to give a
 * Material app - its own radii, its own spacing, its own surfaces - and choosing Liquid Glass the
 * glass equivalent, with the bar, the mini player, the sheets, the cards and the rows all moving
 * together. That only holds if every surface reads one resolved set instead of each screen holding
 * its own literals, so this is the one place a style becomes numbers.
 *
 * Adding the next style means a branch here, not a restyle of every screen.
 */
data class StyleTokens(
    val style: SurfaceStyle,
    /** Corners. */
    val rowRadius: Dp,
    val cardRadius: Dp,
    val sheetRadius: Dp,
    /** The page's own edge: where content starts on a screen. */
    val pageInset: Dp,
    /** Between two things in a row or a shelf. */
    val gap: Dp,
    val rowHeight: Dp,
    val barHeight: Dp,
    /** How a settled spring behaves: 1 arrives without passing, lower goes past it first. */
    val motionDamping: Float,
    val motionStiffness: Float,
    /** Whether surfaces are drawn as glass: blurred backdrop, tint and rim. */
    val glass: Boolean,
) {
    companion object {
        /** What the app ships with today, before a style is chosen. */
        val Plain = StyleTokens(
            style = SurfaceStyle.Plain,
            rowRadius = 14.dp, cardRadius = 12.dp, sheetRadius = 24.dp,
            pageInset = 16.dp, gap = 12.dp, rowHeight = 54.dp, barHeight = 64.dp,
            motionDamping = 0.62f, motionStiffness = 420f, glass = false,
        )

        /**
         * The glass style: the geometry the app already has, drawn with the blurred backdrop, the
         * tint at the customization's strength and the rim that makes a surface of it.
         */
        val LiquidGlass = Plain.copy(
            style = SurfaceStyle.LiquidGlass,
            pageInset = 36.dp, gap = 15.dp, glass = true,
        )

        /**
         * Material 3 Expressive: rounder, a little denser, with a spring that passes its mark and
         * settles rather than arriving flat - the shape and motion their bar is built on.
         */
        val Expressive = StyleTokens(
            style = SurfaceStyle.Expressive,
            rowRadius = 20.dp, cardRadius = 20.dp, sheetRadius = 28.dp,
            pageInset = 20.dp, gap = 12.dp, rowHeight = 56.dp, barHeight = 64.dp,
            motionDamping = 0.72f, motionStiffness = 520f, glass = false,
        )

        /** The tokens for the style the customization is set to. */
        fun of(style: SurfaceStyle = CustomSettings.values.style): StyleTokens = when (style) {
            SurfaceStyle.Plain -> Plain
            SurfaceStyle.LiquidGlass -> LiquidGlass
            SurfaceStyle.Expressive -> Expressive
        }
    }
}
