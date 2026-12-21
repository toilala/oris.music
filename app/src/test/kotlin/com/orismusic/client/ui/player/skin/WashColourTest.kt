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
        file.writeText(log.toString())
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

    @Test
    fun dead_band_nudge_is_small() {
        val mid = Color(0xFF6B6B6B)
        val page = WashColour.page(mid)
        val delta = kotlin.math.abs(WashColour.luminance(page) - WashColour.luminance(mid))
        note("wash page band nudge: $delta")
        assertTrue("nudge is visible: $delta", delta < 0.08f)
    }
}
