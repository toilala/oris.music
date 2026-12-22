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
     * The cover's colour: the hue family that covers the picture, weighted by area, not the most
     * saturated cluster. A portrait's skin is one tight warm cluster while its blues split across
     * several, so by area the blues win and a blue photograph gets a blue page. Near black and
     * near white families are ignored while a colour family covers enough of the picture, and a
     * genuinely monochrome picture falls back to its own neutral.
     */
    fun pickCover(pixels: IntArray, width: Int, height: Int): Color {
        val n = FloatArray(12)
        val r = FloatArray(12)
        val g = FloatArray(12)
        val b = FloatArray(12)
        val vSum = FloatArray(12)
        // The value of each family, bucketed, so the page can take the family's median depth
        // rather than a mean that a pale tail drags upward.
        val vHist = Array(12) { IntArray(101) }
        // Inside a family, the tone that covers most of it: the navy a photograph reads as, not
        // the average of that navy and the pale sky behind it.
        val toneN = Array(12) { FloatArray(10) }
        val toneR = Array(12) { FloatArray(10) }
        val toneG = Array(12) { FloatArray(10) }
        val toneB = Array(12) { FloatArray(10) }
        val rows = height.coerceAtLeast(1)
        var darkN = 0
        var darkR = 0f
        var darkG = 0f
        var darkB = 0f
        var lightN = 0
        var lightR = 0f
        var lightG = 0f
        var lightB = 0f
        // The artwork's own chroma, area weighted, and its 75th percentile: the page never carries
        // more saturation than the picture has, so a greyscale cover gives a greyscale page.
        val satHist = IntArray(101)
        var satSum = 0f
        var satCount = 0
        for ((index, p) in pixels.withIndex()) {
            if (((p ushr 24) and 0xFF) < 8) continue
            // The lower the pixel, the more it counts: the page has to meet the artwork's own
            // bottom edge, where the feather is, so the family that lives there carries weight.
            val y = if (width > 0) (index / width).toFloat() / (rows - 1).coerceAtLeast(1) else 0.5f
            val weight = 0.35f + 0.65f * y
            val rr = ((p shr 16) and 0xFF) / 255f
            val gg = ((p shr 8) and 0xFF) / 255f
            val bb = (p and 0xFF) / 255f
            val hsv = toHsv(Color(rr, gg, bb, 1f))
            if (hsv[2] >= 0.10f) {
                satHist[(hsv[1] * 100f).toInt().coerceIn(0, 100)]++
                satSum += hsv[1]
                satCount++
            }
            when {
                hsv[2] < 0.12f -> {
                    darkN++
                    darkR += rr
                    darkG += gg
                    darkB += bb
                }
                hsv[2] > 0.92f && hsv[1] < 0.12f -> {
                    lightN++
                    lightR += rr
                    lightG += gg
                    lightB += bb
                }
                else -> {
                    val bin = (((hsv[0] + 15f) / 30f).toInt()) % 12
                    n[bin] += weight
                    r[bin] += rr * weight
                    g[bin] += gg * weight
                    b[bin] += bb * weight
                    vSum[bin] += hsv[2] * weight
                    vHist[bin][(hsv[2] * 100f).toInt().coerceIn(0, 100)]++
                    val tone = (hsv[2] * 10f).toInt().coerceIn(0, 9)
                    toneN[bin][tone] += weight
                    toneR[bin][tone] += rr * weight
                    toneG[bin][tone] += gg * weight
                    toneB[bin][tone] += bb * weight
                }
            }
        }
        val total = n.sum() + darkN + lightN
        if (total <= 0f) return Color(0xFF14140F)
        // The artwork's own saturation, held to its 75th percentile.
        var p75 = 1f
        if (satCount > 0) {
            val target = (satCount * 3) / 4
            var acc = 0
            for (i in 0..100) {
                acc += satHist[i]
                if (acc >= target) {
                    p75 = i / 100f
                    break
                }
            }
        }
        val ownSat = if (satCount > 0) minOf(satSum / satCount, p75) else 0f
        val best = (0 until 12).maxByOrNull { n[it] } ?: -1
        if (best >= 0 && n[best] > 0f && n[best] >= total * 0.10f) {
            // The tone that covers the family, not the family's average.
            var tone = 0
            for (i in 1..9) if (toneN[best][i] > toneN[best][tone]) tone = i
            val mean = Color(
                toneR[best][tone] / toneN[best][tone],
                toneG[best][tone] / toneN[best][tone],
                toneB[best][tone] / toneN[best][tone],
                1f,
            )
            val hue = toHsv(mean)[0]
            // The family's depth is the depth of its mean colour: averaging the pixels' own values
            // lets a pale tail brighten the page, while the mean colour is the tone the family
            // actually reads as.
            val value = toHsv(mean)[2].coerceIn(0.08f, 0.98f)
            // Hue from the family that covers the picture, chroma from the picture itself.
            return fromHsv(hue, ownSat, value)
        }
        // A monochrome picture has no colour family: it is its own neutral.
        val neutral = when {
            darkN >= lightN && darkN > 0 ->
                Color(darkR / darkN, darkG / darkN, darkB / darkN, 1f)
            lightN > 0 -> Color(lightR / lightN, lightG / lightN, lightB / lightN, 1f)
            else -> Color(0xFF14140F)
        }
        return fromHsv(toHsv(neutral)[0], ownSat, toHsv(neutral)[2].coerceIn(0.08f, 0.98f))
    }

    /**
     * The page, which is the artwork's own colour. Outside the dead band it is returned untouched;
     * inside it the value moves the least it can to one side, which is the one adjustment allowed.
     */
    /** The ink floor: the page and the words on it have to separate by at least this much. */
    const val InkFloor = 3f

    /**
     * The page is a background, not a sample. The artwork supplies the hue and the colour's own
     * strength; the page sits at background depth so the artwork floats on it, the way every player
     * he compares us to does. Calibrated on his green frame: cover rgb(3,59,3) at value 0.23 gives
     * a page of rgb(3,64,3) here, against the rgb(5,63,5) he approved.
     */
    const val BackgroundValue = 0.25f

    fun page(cover: Color): Color {
        val hsv = toHsv(cover)
        val held = fromHsv(hsv[0], hsv[1], BackgroundValue)
        if (contrast(held, inkFor(held)) >= InkFloor) return held
        // Never expected at background depth, but the page still has to carry its ink.
        var v = BackgroundValue
        var step = 0
        while (step < 40) {
            v = (v - 0.01f).coerceIn(0f, 1f)
            val candidate = fromHsv(hsv[0], hsv[1], v)
            if (contrast(candidate, inkFor(candidate)) >= InkFloor) return candidate
            step++
        }
        return held
    }

    fun inkFor(page: Color): Color = if (luminance(page) < InkFlip) InkLight else InkDark

    /** The pill: the page's own hue lifted to a pale tone with the saturation softened. */
    fun pill(page: Color): Color {
        val hsv = toHsv(page)
        // The pill is a pale tint of the page's own hue, and it never invents chroma the page does
        // not have: a greyscale cover gives a grey pill.
        return fromHsv(hsv[0], (hsv[1] * 0.90f).coerceIn(0.04f, 0.75f), 0.84f)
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
     * The contrast the pill must clear against the page: it has to separate from the page, not
     * shout. The accent is what ties the face to the song, so it keeps its hue and its chroma and
     * only changes weight.
     */
    const val PillFloor = 1.8f

    /**
     * The lit things on the page: the play pill and the seek's played part. The accent keeps its
     * hue and its saturation; the value moves, deeper on a light page and lighter on a dark one,
     * only as far as the floor asks. White or black is the last resort, and the guard says so
     * when it happens.
     */
    fun pillOn(page: Color, accent: Color): Color {
        if (contrast(page, accent) >= PillFloor) return accent
        val hsv = toHsv(accent)
        val deepFirst = relativeLuminance(page) >= 0.5f
        for (dir in if (deepFirst) listOf(-1, 1) else listOf(1, -1)) {
            var v = hsv[2]
            var s = hsv[1]
            while (v > 0.03f && v < 0.99f) {
                v += dir * 0.02f
                // Going deeper, the saturation climbs as the value falls, so the pill keeps its
                // colour: a salmon page gives a burnt orange, never a brown. Going lighter, the
                // saturation gives way a little so a pale pill stays clean.
                s = if (dir < 0) (s + 0.06f).coerceAtMost(1f) else (s - 0.01f).coerceAtLeast(0.25f)
                val candidate = fromHsv(hsv[0], s, v.coerceIn(0f, 1f))
                if (contrast(page, candidate) >= PillFloor) return candidate
            }
        }
        // Even the deepest version of the hue cannot clear the floor on this page.
        return if (deepFirst) Color.Black else Color.White
    }

    /** Whether the pill kept its own hue, or had to fall back to white or black. */
    fun pillKeptHue(page: Color, accent: Color): Boolean {
        val pill = pillOn(page, accent)
        if (pill == Color.White || pill == Color.Black) return false
        val a = toHsv(accent)
        val b = toHsv(pill)
        return kotlin.math.abs(a[0] - b[0]) < 2f
    }

    /** The glyph that reads on the pill itself. */
    fun onPill(pill: Color): Color =
        if (contrast(pill, InkLight) >= contrast(pill, InkDark)) InkLight else InkDark

    /** The glyph has to clear 3:1 on the pill itself; the guard checks it for every cover. */
    const val GlyphFloor = 3f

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
