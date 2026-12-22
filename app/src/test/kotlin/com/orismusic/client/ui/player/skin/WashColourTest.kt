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

    /**
     * The page is a background, not a sample: the artwork supplies the hue and the colour's own
     * strength, the page sits at background depth, and the words are white on it. Calibrated on the
     * green frame he approved.
     */
    @Test
    fun page_sits_at_background_depth_in_the_artworks_hue() {
        for ((name, cover) in covers) {
            val page = WashColour.page(cover)
            val coverHsv = WashColour.toHsv(cover)
            val pageHsv = WashColour.toHsv(page)
            val ink = WashColour.inkFor(page)
            note(
                "wash page $name: hue ${"%.0f".format(coverHsv[0])}->${"%.0f".format(pageHsv[0])}" +
                    " chroma ${"%.2f".format(coverHsv[1])}->${"%.2f".format(pageHsv[1])}" +
                    " value ${"%.2f".format(pageHsv[2])} ink=${if (ink == WashColour.InkLight) "light" else "dark"}" +
                    " contrast=${"%.1f".format(WashColour.contrast(page, ink))}",
            )
            assertTrue("$name: the page left the background band at ${pageHsv[2]}", pageHsv[2] in 0.22f..0.28f)
            assertEquals(coverHsv[0], pageHsv[0], 2f)
            assertEquals(coverHsv[1], pageHsv[1], 0.02f)
            assertEquals(WashColour.InkLight, ink)
            assertTrue(
                "$name: the page and its ink are too close",
                WashColour.contrast(page, ink) >= WashColour.InkFloor,
            )
        }
    }

    @Test
    fun the_approved_green_frame_reproduces() {
        // His green frame: cover rgb(3,59,3) at value 0.23, page rgb(5,63,5) at 0.25.
        val page = WashColour.page(Color(3, 59, 3))
        note(
            "green frame: page rgb(${(page.red * 255).toInt()},${(page.green * 255).toInt()},${(page.blue * 255).toInt()})",
        )
        assertEquals(3f, page.red * 255f, 6f)
        assertEquals(64f, page.green * 255f, 8f)
        assertEquals(3f, page.blue * 255f, 6f)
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

    private fun argb(r: Int, g: Int, b: Int): Int = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    /**
     * The picker has to choose the family that covers the picture, not the most saturated cluster.
     * A portrait's skin is one tight warm cluster while its blues split across several.
     */
    @Test
    fun the_cover_colour_is_the_family_that_covers_the_picture() {
        val portrait = ArrayList<Int>()
        repeat(150) { portrait.add(argb(182, 111, 79)) }
        repeat(150) { portrait.add(argb(133, 143, 179)) }
        repeat(90) { portrait.add(argb(79, 102, 147)) }
        repeat(130) { portrait.add(argb(28, 30, 52)) }
        repeat(160) { portrait.add(argb(18, 20, 34)) }
        repeat(320) { portrait.add(argb(8, 8, 10)) }
        val ph = WashColour.toHsv(WashColour.pickCover(portrait.toIntArray(), 25, 40))
        note("cover pick portrait: hue=${"%.0f".format(ph[0])} chroma=${"%.2f".format(ph[1])} value=${"%.2f".format(ph[2])}")
        assertTrue("a blue portrait picked hue ${ph[0]}", ph[0] > 180f && ph[0] < 260f)
        assertTrue("the portrait page invented chroma at ${ph[1]}", ph[1] <= 0.60f)

        val green = ArrayList<Int>()
        repeat(600) { green.add(argb(46, 107, 63)) }
        repeat(200) { green.add(argb(233, 226, 207)) }
        repeat(200) { green.add(argb(12, 12, 12)) }
        val gh = WashColour.toHsv(WashColour.pickCover(green.toIntArray(), 25, 40))
        note("cover pick green: hue=${"%.0f".format(gh[0])} chroma=${"%.2f".format(gh[1])}")
        assertTrue("a green cover picked hue ${gh[0]}", gh[0] > 90f && gh[0] < 160f)

        // A monochrome picture has no colour family: it falls back to its own neutral.
        val mono = ArrayList<Int>()
        repeat(900) { mono.add(argb(12, 12, 14)) }
        repeat(100) { mono.add(argb(240, 240, 238)) }
        val mh = WashColour.toHsv(WashColour.pickCover(mono.toIntArray(), 25, 40))
        note("cover pick monochrome: value=${"%.2f".format(mh[2])} chroma=${"%.2f".format(mh[1])}")
        assertTrue("a monochrome cover went bright", mh[2] < 0.3f)
        assertTrue("a monochrome cover invented chroma at ${mh[1]}", mh[1] < 0.15f)
    }

    /**
     * The page keeps the artwork's own depth. A pale sky in the same hue family must not drag the
     * page bright, and the ink follows the page rather than the page being lifted for the ink.
     */
    @Test
    fun the_page_keeps_the_artworks_depth() {
        val px = ArrayList<Int>()
        repeat(200) { px.add(argb(170, 200, 235)) }
        repeat(300) { px.add(argb(58, 77, 121)) }
        repeat(300) { px.add(argb(20, 24, 34)) }
        val page = WashColour.page(WashColour.pickCover(px.toIntArray(), 20, 40))
        val hsv = WashColour.toHsv(page)
        val ink = WashColour.inkFor(page)
        note(
            "page depth: hue=${"%.0f".format(hsv[0])} chroma=${"%.2f".format(hsv[1])}" +
                " value=${"%.2f".format(hsv[2])} ink=${if (ink == WashColour.InkLight) "light" else "dark"}",
        )
        assertTrue("the page brightened to ${hsv[2]}", hsv[2] < 0.60f)
        assertEquals(WashColour.InkLight, ink)
        assertTrue(
            "the page and its ink are too close",
            WashColour.contrast(page, ink) >= WashColour.InkFloor,
        )
    }

}
