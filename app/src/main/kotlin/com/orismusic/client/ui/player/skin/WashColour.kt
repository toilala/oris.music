package com.orismusic.client.ui.player.skin

import androidx.compose.ui.graphics.Color

/**
 * The wash face's colour rules, in pure maths so a unit test can hold them to account without a
 * device. The page is the artwork's own colour, used as it is: no lightness pin, no saturation
 * push, no mixing with a grey base. The only permitted change is the smallest nudge that keeps
 * the words above the contrast floor, and that nudge has to be invisible.
 */
object WashColour {

    /** Words on a dark page, and on a pale one. */
    val InkLight = Color(0xFFFBFAF4)
    val InkDark = Color(0xFF11150C)

    /** Below this a page is dark enough for white words; above it, dark words are the readable pair. */
    private const val InkFlip = 0.46f

    /** The band where neither ink clears the floor: a page inside it is nudged out by the least. */
    private const val DeadLow = 0.40f
    private const val DeadHigh = 0.58f

    fun luminance(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

    /**
     * The page, which is the artwork's own colour. Outside the dead band it is returned untouched;
     * inside it the value moves the least it can to one side, which is the one adjustment allowed.
     */
    fun page(cover: Color): Color {
        val lum = luminance(cover)
        if (lum <= DeadLow || lum >= DeadHigh) return cover
        val hsv = toHsv(cover)
        val target = if (lum < InkFlip) DeadLow else DeadHigh
        // Walk the value until the perceived lightness crosses to the target side.
        var v = hsv[2]
        var step = 0
        while (step < 40) {
            v += if (target < lum) -0.01f else 0.01f
            val candidate = fromHsv(hsv[0], hsv[1], v.coerceIn(0f, 1f))
            if ((target < lum && luminance(candidate) <= DeadLow) || (target >= lum && luminance(candidate) >= DeadHigh)) {
                return candidate
            }
            step++
        }
        return cover
    }

    fun inkFor(page: Color): Color = if (luminance(page) < InkFlip) InkLight else InkDark

    /** The pill: the page's own hue lifted to a pale tone with the saturation softened. */
    fun pill(page: Color): Color {
        val hsv = toHsv(page)
        return fromHsv(hsv[0], (hsv[1] * 0.72f).coerceIn(0.18f, 0.55f), 0.84f)
    }

    /**
     * The circles and the capsule: the page plus a little of the ink's own direction. A white lift
     * on a pale page is nothing at all, so the lift follows the ink: white ink lifts toward white,
     * dark ink deepens toward black, and the element stays visible on any cover.
     */
    fun lift(page: Color, ink: Color, amount: Float): Color {
        val toward = if (relativeLuminance(ink) > relativeLuminance(page)) 1f else 0f
        return Color(
            red = page.red + (toward - page.red) * amount,
            green = page.green + (toward - page.green) * amount,
            blue = page.blue + (toward - page.blue) * amount,
            alpha = 1f,
        )
    }

    /** WCAG contrast ratio, 1 to 21. */
    fun contrast(a: Color, b: Color): Float {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    private fun relativeLuminance(c: Color): Float {
        fun lin(v: Float): Float =
            if (v <= 0.04045f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        return 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
    }

    /**
     * The lit things on the page: the play pill and the seek's played part. The accent keeps its
     * hue but takes whichever direction clears 3:1 against the page, lighter on a dark page and
     * deeper on a pale one, and moves only as far as it must.
     */
    fun pillOn(page: Color, accent: Color): Color {
        if (contrast(page, accent) >= 3f) return accent
        val lighter = relativeLuminance(page) < 0.5f
        val hsv = toHsv(accent)
        var v = hsv[2]
        var s = hsv[1]
        repeat(60) {
            if (lighter) {
                v += 0.02f
                s = (s - 0.01f).coerceAtLeast(0f)
            } else {
                v -= 0.02f
                s = (s + 0.02f).coerceAtMost(1f)
            }
            val candidate = fromHsv(hsv[0], s, v.coerceIn(0f, 1f))
            if (contrast(page, candidate) >= 3f) return candidate
        }
        return if (lighter) Color.White else Color.Black
    }

    /** The glyph that reads on the pill itself. */
    fun onPill(pill: Color): Color =
        if (contrast(pill, InkLight) >= contrast(pill, InkDark)) InkLight else InkDark

    /** Hue in degrees, saturation and value 0..1. */
    fun toHsv(color: Color): FloatArray {
        val r = color.red
        val g = color.green
        val b = color.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val h = when {
            delta < 0.00001f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val s = if (max <= 0f) 0f else delta / max
        return floatArrayOf(if (h < 0f) h + 360f else h, s, max)
    }

    fun fromHsv(h: Float, s: Float, v: Float): Color {
        val c = v * s
        val x = c * (1f - kotlin.math.abs(((h / 60f) % 2f) - 1f))
        val m = v - c
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m, 1f)
    }
}
