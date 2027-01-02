package com.orismusic.client.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** One corner ladder for surfaces that aren't on the user's own Home corner dial:
 *  tight covers, rows a little softer than their cover, one top curve for sheets.
 *
 *  In the brutalist Look every corner is square. The ladder is read as properties rather than
 *  fixed values, so one switch squares every row, card, sheet and thumb in the app without each
 *  screen having to know about the language. */
object OrisShapes {
    private fun square(): Boolean = com.orismusic.client.settings.AppearanceSettings.brutalist
    /** The chosen style's corners. */
    private val tokens get() = StyleTokens.of()

    val Thumb: RoundedCornerShape
        get() = RoundedCornerShape(if (square()) 0.dp else 6.dp)
    val Row: RoundedCornerShape
        get() = RoundedCornerShape(if (square()) 0.dp else tokens.rowRadius)
    /** The cover in a list row: the row's own radius, so a cover sits in its line. */
    val RowThumb: RoundedCornerShape
        get() = RoundedCornerShape(if (square()) 0.dp else tokens.rowRadius)
    val Card: RoundedCornerShape
        get() = RoundedCornerShape(if (square()) 0.dp else tokens.cardRadius)
    val Sheet: RoundedCornerShape
        get() = if (square()) RoundedCornerShape(0.dp)
        else RoundedCornerShape(topStart = tokens.sheetRadius, topEnd = tokens.sheetRadius)
    val Panel: RoundedCornerShape
        get() = RoundedCornerShape(if (square()) 0.dp else tokens.sheetRadius)
}
