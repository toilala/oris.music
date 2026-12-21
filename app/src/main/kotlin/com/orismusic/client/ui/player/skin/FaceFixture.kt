package com.orismusic.client.ui.player.skin

import com.orismusic.client.BuildConfig
import com.orismusic.client.lyrics.LyricLine

/**
 * Debug only, and never in a release build: an album and a set of timed lines so the frame check
 * can photograph the two rows that carry this face, the album line and the sung lyric line, which
 * a bare test tone has no data for. BuildConfig.DEBUG is false in every release, so this cannot
 * reach his phone.
 */
object FaceFixture {

    val enabled: Boolean = BuildConfig.DEBUG

    const val album: String = "Nightfall"

    val lines: List<LyricLine> = listOf(
        LyricLine(0L, "the lights come up on an empty street"),
        LyricLine(3_500L, "and every window holds a little heat"),
        LyricLine(7_000L, "I keep the long way home in mind"),
        LyricLine(10_500L, "for all the things I left behind"),
        LyricLine(14_000L, "hold the line, hold the light"),
    )
}
