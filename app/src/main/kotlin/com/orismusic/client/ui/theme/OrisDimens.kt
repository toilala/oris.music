package com.orismusic.client.ui.theme

import androidx.compose.ui.unit.dp

/** The shared size scale. Bars, rows, covers and margins are the dimensions
 *  measured from the reference clients' own dimension files. */
object OrisDimens {
    /** The chosen style's spacing, so a style moves the rows and the page with it. */
    private val tokens get() = StyleTokens.of()

    val AppBarHeight = 64.dp
    val NavBarHeight = 80.dp
    val MiniPlayerHeight = 64.dp
    val ListRowHeight get() = tokens.rowHeight
    val ListThumb = 42.dp
    val GridCard = 164.dp
    val ContentMargin get() = tokens.pageInset
}
