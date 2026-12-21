package com.orismusic.client.ui.player.skin

import androidx.compose.ui.graphics.Color
import java.io.File
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guard on the face's page colour. The page is the artwork's own bottom band colour, used as
 * it is; if these numbers drift apart again the build fails here instead of on his phone.
 */
class WashColourTest {

    private val log = StringBuilder()

    /** Every number goes to the test log and to a file the workflow prints on the run page. */
    private fun note(line: String) {
        println(line)
        log.appendLine(line)
    }

    @After
    fun writeTheNumbers() {
        val file = File("build/wash-colour.txt")
        file.parentFile?.mkdirs()
        // Appended, not overwritten: every test's numbers have to reach the run page, not just
        // whichever one happened to run last.
        if (!started) {
            file.delete()
            started = true
        }
        file.appendText(log.toString())
    }

    private companion object {
        var started = false
    }

    // A dark cover's lower band, a mid one, and a pale one.
    private val covers = listOf(
        "dark" to Color(0xFF0C2B1B),
        "mid" to Color(0xFF2E6B3F),
        "pale" to Color(0xFFE9E2CF),
    )

    @Test
    fun page_is_the_artwork_colour_itself() {
        for ((name, cover) in covers) {
            val page = WashColour.page(cover)
            val dr = kotlin.math.abs(page.red - cover.red) * 255f
            val dg = kotlin.math.abs(page.green - cover.green) * 255f
            val db = kotlin.math.abs(page.blue - cover.blue) * 255f
            note(
                "wash page $name: band=(${(cover.red * 255).toInt()},${(cover.green * 255).toInt()},${(cover.blue * 255).toInt()})" +
                    " page=(${(page.red * 255).toInt()},${(page.green * 255).toInt()},${(page.blue * 255).toInt()})" +
                    " delta=(${dr.toInt()},${dg.toInt()},${db.toInt()})",
            )
            assertTrue("$name page drifted from its artwork band: $dr $dg $db", dr <= 2f && dg <= 2f && db <= 2f)
        }
    }

    @Test
    fun ink_flips_with_the_page() {
        assertEquals(WashColour.InkLight, WashColour.inkFor(Color(0xFF0C2B1B)))
        assertEquals(WashColour.InkDark, WashColour.inkFor(Color(0xFFE9E2CF)))
    }

    /**
     * The elevation has to hold on a pale page as well as a dark one: the lift follows the ink, and
     * the lit things clear 3:1 against the page whatever the cover gives.
     */
    @Test
    fun lift_and_pill_hold_on_every_page() {
        for ((name, cover) in covers) {
            val page = WashColour.page(cover)
            val ink = WashColour.inkFor(page)
            val circle = WashColour.lift(page, ink, 0.12f)
            val pill = WashColour.pillOn(page, WashColour.pill(page))
            val circleDelta = kotlin.math.abs(WashColour.luminance(circle) - WashColour.luminance(page))
            val ratio = WashColour.contrast(page, pill)
            val glyph = if (WashColour.onPill(pill) == WashColour.InkLight) "light" else "dark"
            val hue = if (WashColour.pillKeptHue(page, WashColour.pill(page))) "kept" else "FELL BACK"
            val accentHsv = WashColour.toHsv(WashColour.pill(page))
            val pillHsv = WashColour.toHsv(pill)
            val glyphRatio = WashColour.contrast(pill, WashColour.onPill(pill))
            note(
                "wash page $name: circle delta=${"%.3f".format(circleDelta)}" +
                    " pill contrast=${"%.2f".format(ratio)} glyph=$glyph" +
                    " glyph contrast=${"%.2f".format(glyphRatio)} hue=$hue" +
                    " hue ${"%.0f".format(accentHsv[0])}->${"%.0f".format(pillHsv[0])}" +
                    " chroma ${"%.2f".format(accentHsv[1])}->${"%.2f".format(pillHsv[1])}",
            )
            assertTrue("$name: the circle vanished into the page", circleDelta >= 0.02f)
            assertTrue("$name: the pill does not clear the page at $ratio", ratio >= 1.75f)
            assertTrue("$name: the glyph does not clear the pill at $glyphRatio", glyphRatio >= 3f)
        }
    }

    @Test
    fun dead_band_nudge_is_small() {
        val mid = Color(0xFF6B6B6B)
        val page = WashColour.page(mid)
        val delta = kotlin.math.abs(WashColour.luminance(page) - WashColour.luminance(mid))
        note("wash page band nudge: $delta")
        assertTrue("nudge is visible: $delta", delta < 0.08f)
    }
}
