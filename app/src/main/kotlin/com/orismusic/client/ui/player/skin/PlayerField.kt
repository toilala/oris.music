package com.orismusic.client.ui.player.skin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/**
 * The player's colour field: the cover's own colour, lifted at the top so the top of the page is
 * the brightest part of it, deepened at the foot so the words have their ground, with the cover's
 * picture blurred underneath so the light belongs to the artwork rather than to a colour picked off
 * it. One definition, so the face and the words page cannot drift apart.
 */
internal class PlayerField(
    val page: Color,
    val picture: ImageBitmap?,
    // The cover's own four corners, top left to bottom right, so the page can be painted with the
    // picture's colours in the places they actually sit rather than one average of all of them.
    val corners: List<Color> = emptyList(),
    // The cover's top band. The back and more discs sit on the art, not on the page, so their ink
    // has to be chosen against what is under them, which is this and not the page colour.
    val top: Color? = null,
    // The cover's bottom band. The page begins in this colour, so the artwork can end without the
    // page drawing a line under it: a dark cover against a lifted page is a hard edge no matter how
    // short the fade is, and this is what removes it.
    val bottom: Color? = null,
    // The cover shrunk to a few dozen pixels before it is ever drawn as a wash. Blurring the full
    // size picture keeps its shapes: a poster's own lettering came through the page legible, which
    // reads as a rendering fault. At this size only the colours are left.
    val wash: ImageBitmap? = null,
)


/**
 * The page colour lifted out of the shadows.
 *
 * The wash takes a cover's dominant colour and darkens it, which is right for a scrim and wrong for
 * a page: pages were landing at 0.04 to 0.24 luminance, which is a dark room with a tint in it
 * rather than a colour. This keeps the hue and holds the saturation, and raises the lightness to a
 * floor, so the page reads as the cover's colour the way the references do.
 */
internal fun liftedPage(colour: Color, floor: Float = 0.44f): Color {
    val max = maxOf(colour.red, colour.green, colour.blue)
    val min = minOf(colour.red, colour.green, colour.blue)
    val lightness = (max + min) / 2f
    val delta = max - min
    if (delta < 0.001f) return Color.hsl(0f, 0f, maxOf(lightness, floor))
    val saturation = if (lightness > 0.5f) delta / (2f - max - min) else delta / (max + min)
    val hue = when (max) {
        colour.red -> ((colour.green - colour.blue) / delta + if (colour.green < colour.blue) 6f else 0f) / 6f
        colour.green -> ((colour.blue - colour.red) / delta + 2f) / 6f
        else -> ((colour.red - colour.green) / delta + 4f) / 6f
    }
    return Color.hsl(hue * 360f, saturation.coerceIn(0.32f, 1f), maxOf(lightness, floor))
}

/** The page a content screen wears. It keeps the cover's hue and takes the colour down to a deep,
 *  quiet tone: saturation at most 0.40 and lightness at most 0.16, which holds white type above
 *  7 to 1 on the page. A page flooded with the cover's raw accent is a painted surface, not an
 *  art-derived one. The player faces keep their own field; this is for Home, the library, search,
 *  the album pages and the detail pages. */
internal fun contentPage(colour: Color): Color {
    val max = maxOf(colour.red, colour.green, colour.blue)
    val min = minOf(colour.red, colour.green, colour.blue)
    val lightness = (max + min) / 2f
    val delta = max - min
    if (delta < 0.001f) return Color.hsl(0f, 0f, minOf(lightness, 0.14f))
    val saturation = if (lightness > 0.5f) delta / (2f - max - min) else delta / (max + min)
    val hue = when (max) {
        colour.red -> ((colour.green - colour.blue) / delta + if (colour.green < colour.blue) 6f else 0f) / 6f
        colour.green -> ((colour.blue - colour.red) / delta + 2f) / 6f
        else -> ((colour.red - colour.green) / delta + 4f) / 6f
    }
    return Color.hsl(hue * 360f, saturation.coerceIn(0f, 0.40f), minOf(lightness, 0.16f))
}

/**
 * The page colour of whichever content screen is on screen. Every content page already calls
 * rememberContentPage, so the colour is published from there instead of being threaded through
 * as a parameter. The dock's scrim reads it, so the fade under the bar ends on the page's own
 * colour rather than the theme's black.
 */
internal object PageTone {
    private val state = androidx.compose.runtime.mutableStateOf(Color.Unspecified)
    var colour: Color
        get() = state.value
        set(value) { state.value = value }
}

@Composable
internal fun rememberContentPage(artUrl: String?, preview: ImageBitmap? = null): Color {
    val tone = rememberCoverTone(artUrl, preview)
    val target = contentPage(WashColour.page(tone.dominant))
    val page = animateColorAsState(target, tween(700), label = "content page").value
    // The settled colour, not the frame-by-frame one: the ink is decided once per page.
    androidx.compose.runtime.SideEffect { PageTone.colour = target }
    return page
}

@Composable
internal fun rememberPlayerField(artUrl: String?, preview: ImageBitmap?): PlayerField {
    val tone = rememberCoverTone(artUrl, preview)
    val page: Color = animateColorAsState(liftedPage(WashColour.page(tone.dominant)), tween(700), label = "player field").value
    val corners = remember(tone.picture) { cornersOf(tone.picture) }
    val top = remember(tone.picture) { topBandOf(tone.picture) }
    val bottom = remember(tone.picture) { bandOf(tone.picture, 0.965f, 1f) }
    val wash = remember(tone.picture) { washOf(tone.picture) }
    return PlayerField(page, tone.picture, corners, top, bottom, wash)
}


/** The cover at a handful of pixels across: the colour of the artwork with none of its shapes. */
private fun washOf(picture: ImageBitmap?): ImageBitmap? {
    if (picture == null) return null
    val bitmap = picture.asAndroidBitmap()
    if (bitmap.width < 2 || bitmap.height < 2) return null
    val small = android.graphics.Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    return small.asImageBitmap()
}

/** The average of the cover's top band, where the discs sit. Null when there is no picture. */
private fun topBandOf(picture: ImageBitmap?): Color? = bandOf(picture, 0f, 0.125f)

/** The average of a horizontal band of the cover, from `from` to `to` of its height. */
private fun bandOf(picture: ImageBitmap?, from: Float, to: Float): Color? {
    if (picture == null) return null
    val bitmap = picture.asAndroidBitmap()
    val w = bitmap.width
    val h = bitmap.height
    if (w < 2 || h < 2) return null
    val y0 = (h * from).toInt().coerceIn(0, h - 1)
    val rows = ((h * (to - from)).toInt()).coerceIn(1, h - y0)
    val pixels = IntArray(w * rows)
    bitmap.getPixels(pixels, 0, w, 0, y0, w, rows)
    var r = 0L
    var g = 0L
    var b = 0L
    for (c in pixels) {
        r += android.graphics.Color.red(c)
        g += android.graphics.Color.green(c)
        b += android.graphics.Color.blue(c)
    }
    val n = pixels.size.toLong()
    return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
}

/** The cover's four quadrant averages, in reading order. Empty when there is no picture. */
private fun cornersOf(picture: ImageBitmap?): List<Color> {
    if (picture == null) return emptyList()
    val bitmap = picture.asAndroidBitmap()
    val w = bitmap.width
    val h = bitmap.height
    if (w < 2 || h < 2) return emptyList()
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    fun average(x0: Int, y0: Int, x1: Int, y1: Int): Color {
        var r = 0L
        var g = 0L
        var b = 0L
        var n = 0L
        for (y in y0 until y1) {
            for (x in x0 until x1) {
                val c = pixels[y * w + x]
                r += android.graphics.Color.red(c)
                g += android.graphics.Color.green(c)
                b += android.graphics.Color.blue(c)
                n++
            }
        }
        if (n == 0L) return Color.Gray
        return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }
    val mx = w / 2
    val my = h / 2
    return listOf(
        average(0, 0, mx, my),
        average(mx, 0, w, my),
        average(0, my, mx, h),
        average(mx, my, w, h),
    )
}

@Composable
internal fun PlayerFieldSurface(field: PlayerField, modifier: Modifier = Modifier) {
    val page = field.page
    // The field is never still: a slow light crosses it, so the page reads as lit rather than
    // painted. It is a gradient, not the blurred picture, because a moving blur costs frames.
    val drift = rememberInfiniteTransition(label = "field drift")
    val lightX by drift.animateFloat(
        initialValue = 0.16f,
        targetValue = 0.84f,
        animationSpec = infiniteRepeatable(tween(17_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "field light x",
    )
    val lightY by drift.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.62f,
        animationSpec = infiniteRepeatable(tween(23_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "field light y",
    )
    val lightAlpha by drift.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(tween(9_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "field light alpha",
    )
    // Each pool of colour drifts on its own loop, and no two loops are the same length, so the
    // page never repeats itself: it is the cover's colours moving slowly, not a video of them.
    val m1 by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(19_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "mesh one",
    )
    val m2 by drift.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(23_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "mesh two",
    )
    val m3 by drift.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(29_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "mesh three",
    )
    val m4 by drift.animateFloat(
        initialValue = 0.9f,
        targetValue = 0.1f,
        animationSpec = infiniteRepeatable(tween(31_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "mesh four",
    )
    Box(
        // The picture is drawn at 1.14 so its blur reaches the edges; without a clip that extra
        // band shows past the page as a lighter strip along one side.
        modifier.fillMaxSize().clipToBounds().background(
            // The page is the cover's colour, kept. It lifts a little at the top so the top of the
            // screen is the lightest part of it, and settles by almost nothing at the foot: the
            // words are set on the colour itself, and their ink is chosen by contrast against it,
            // so the page has no need to be darkened into a ground for them.
            Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to lerp(page, Color.White, 0.10f),
                    0.50f to page,
                    1f to lerp(page, Color.Black, 0.07f),
                ),
            ),
        ),
    ) {
        field.wash?.let { wash ->
            Image(
                bitmap = wash,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                // The wash is the artwork's colour, not a picture of it: it is drawn from a 24 pixel
                // copy, so blurring it leaves light and hue and nothing legible.
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.14f; scaleY = 1.14f; alpha = 0.34f }
                    .blur(90.dp),
            )
        }
        // The page the cover paints: four soft pools of its own corner colours, placed where those
        // corners are, each drifting on its own slow loop. This is the mesh the reference has, and
        // it is why every song gets a page of its own instead of one flat wash.
        if (field.corners.size == 4) {
            Box(
                Modifier.fillMaxSize().drawWithContent {
                    drawContent()
                    val pool = field.corners
                    val spots = listOf(
                        Offset(size.width * (0.20f + 0.14f * m1), size.height * (0.16f + 0.10f * m2)),
                        Offset(size.width * (0.80f - 0.14f * m3), size.height * (0.26f + 0.10f * m1)),
                        Offset(size.width * (0.22f + 0.14f * m4), size.height * (0.74f - 0.10f * m2)),
                        Offset(size.width * (0.82f - 0.14f * m2), size.height * (0.84f - 0.10f * m3)),
                    )
                    spots.forEachIndexed { i, at ->
                        // The pools are the cover's corners at the page's own lightness, so they
                        // tint the page rather than sink it: hue and saturation travel, value does
                        // not.
                        val colour = lerp(page, liftedPage(pool[i], 0.40f), 0.65f)
                        drawRect(
                            Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to colour.copy(alpha = 0.72f),
                                    0.55f to colour.copy(alpha = 0.32f),
                                    1f to Color.Transparent,
                                ),
                                center = at,
                                radius = size.maxDimension * 0.66f,
                            ),
                        )
                    }
                },
            )
        }
        // The moving light, drawn over the picture so it lifts the whole page rather than one band.
        Box(
            Modifier.fillMaxSize().drawWithContent {
                drawContent()
                drawRect(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to lerp(page, Color.White, 0.55f).copy(alpha = lightAlpha),
                            0.55f to lerp(page, Color.White, 0.30f).copy(alpha = lightAlpha * 0.45f),
                            1f to Color.Transparent,
                        ),
                        center = Offset(size.width * lightX, size.height * lightY),
                        radius = size.maxDimension * 0.75f,
                    ),
                )
            },
        )
    }
}
