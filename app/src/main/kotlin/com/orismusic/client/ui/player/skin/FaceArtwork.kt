package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.orismusic.client.ui.components.Artwork

/**
 * The face's cover: the real artwork in the player, the generated preview cover in the chooser.
 * One seam so a face never cares which it is drawing.
 */
/**
 * The play/pause response and the song-change lift are adapted from Mochy Music
 * (https://github.com/realidkroo/Mochy-Music, GPL-3.0), `ui/player/MorphingCover.kt` at commit
 * bea4090: their pauseScale and pauseSaturation pair, a 400ms FastOutSlowIn ease that answers the
 * play button, and the cover arriving a touch larger as the carousel moves.
 * Changed 2026-12-11 for Oris: the cover settles inward on pause rather than growing past its own
 * bounds, because a cover is never cropped here, the saturation drop rides this layer instead of a
 * cached filter object, and the arrival lift runs off the song's own artwork key rather than a
 * carousel offset we do not have.
 */
@Composable
fun Modifier.coverMotion(playing: Boolean, key: String?): Modifier {
    val settle by animateFloatAsState(
        targetValue = if (playing) 1f else 0.94f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "cover settle",
    )
    val saturation by animateFloatAsState(
        targetValue = if (playing) 1f else 0.80f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "cover saturation",
    )
    // A new song arrives a touch larger and settles back, so a track change is something the eye
    // sees instead of a picture that quietly swapped.
    val lift = remember { Animatable(1f) }
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(key) {
        if (first) {
            first = false
            return@LaunchedEffect
        }
        lift.snapTo(1.035f)
        lift.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }
    return graphicsLayer {
        // read here, in the draw phase, so a moving cover never recomposes the picture above it
        val scale = settle * lift.value
        scaleX = scale
        scaleY = scale
        colorFilter = if (saturation < 0.999f) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
        } else {
            null
        }
    }
}

@Composable
fun FaceArtwork(
    state: PlayerFaceState,
    shape: Shape,
    modifier: Modifier,
    px: Int = 1200,
    /** Crop to the cover instead of showing the whole picture. Right for a face whose whole
     *  premise is that the artwork is the face: an album whose image carries the sleeve's back
     *  cover would otherwise print its tracklist under the lyrics. */
    crop: Boolean = false,
) {
    val response = Modifier.coverMotion(state.playing, state.artUrl)
    val preview = state.previewArt
    if (preview != null) {
        Image(preview, state.title, modifier.then(response).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Artwork(state.artUrl, modifier.then(response), shape, state.title, px = px, uncropped = !crop)
    }
}

/** Small painted covers for the chooser's previews, so they look real with no network. */
object PreviewCovers {
    private var cache: List<ImageBitmap>? = null

    fun all(): List<ImageBitmap> = cache ?: listOf(dusk(), ember(), moss(), sleeve(), haze()).also { cache = it }

    private fun cover(paint: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit): ImageBitmap {
        val bmp = ImageBitmap(640, 640)
        val canvas = androidx.compose.ui.graphics.Canvas(bmp)
        val scope = androidx.compose.ui.graphics.drawscope.CanvasDrawScope()
        scope.draw(
            androidx.compose.ui.unit.Density(1f), androidx.compose.ui.unit.LayoutDirection.Ltr,
            canvas, androidx.compose.ui.geometry.Size(640f, 640f),
        ) { paint() }
        return bmp
    }


    /**
     * A sleeve the way real ones are set: type hard against the top edge and a mark in the corner.
     * The player's hero crops, so this is the cover that proves a crop takes a title or does not.
     */
    private fun sleeve() = cover {
        drawRect(Color(0xFFE9E2D4))
        drawRect(
            Color(0xFF16161A),
            androidx.compose.ui.geometry.Offset(0f, 0f),
            androidx.compose.ui.geometry.Size(640f, 92f),
        )
        for (i in 0 until 4) {
            drawRect(
                Color(0xFF16161A),
                androidx.compose.ui.geometry.Offset(36f, 128f + i * 72f),
                androidx.compose.ui.geometry.Size(540f - i * 96f, 40f),
            )
        }
        drawCircle(
            Color(0xFF16161A),
            190f,
            androidx.compose.ui.geometry.Offset(420f, 430f),
            style = Stroke(6f),
        )
        drawRect(
            Color(0xFFB3402F),
            androidx.compose.ui.geometry.Offset(0f, 556f),
            androidx.compose.ui.geometry.Size(150f, 84f),
        )
    }


    /**
     * A mid-tone cover: saturated but not bright, the range where a page lands in the middle and
     * where white ink and a white key both start to go weak. The player's ink is chosen against it.
     */
    private fun haze() = cover {
        drawRect(Brush.linearGradient(listOf(Color(0xFFB98A3E), Color(0xFF6E7A4E)), start = Offset(0f, 0f), end = Offset(640f, 640f)))
        drawCircle(Color(0xFFE8CFA6), 190f, androidx.compose.ui.geometry.Offset(320f, 300f))
        drawRect(
            Color(0xFF3B3226),
            androidx.compose.ui.geometry.Offset(0f, 470f),
            androidx.compose.ui.geometry.Size(640f, 170f),
        )
        drawRect(
            Color(0xFF3B3226),
            androidx.compose.ui.geometry.Offset(40f, 510f),
            androidx.compose.ui.geometry.Size(420f, 34f),
        )
    }

    private fun dusk() = cover {
        drawRect(Brush.linearGradient(listOf(Color(0xFF1B2A4A), Color(0xFF0E1220)), start = Offset(0f, 0f), end = Offset(640f, 640f)))
        drawCircle(Color(0xFFE8B4A0), 150f, Offset(430f, 250f))
        drawCircle(Color(0xFF1B2A4A), 132f, Offset(468f, 228f))
        drawCircle(Color(0x66E9E4DC), 210f, Offset(430f, 250f), style = Stroke(2.5f))
        drawCircle(Color(0x14E8B4A0), 300f, Offset(430f, 250f))
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, 1f to Color(0x590E1220), startY = 340f, endY = 640f),
            size = androidx.compose.ui.geometry.Size(640f, 640f),
        )
    }

    private fun ember() = cover {
        drawRect(Brush.radialGradient(listOf(Color(0xFF4A2318), Color(0xFF160B08)), center = Offset(320f, 300f), radius = 520f))
        for (i in 0 until 5) {
            drawCircle(Color(0x22E8B4A0), 60f + i * 52f, Offset(320f, 330f), style = Stroke(10f - i))
        }
        drawCircle(Color(0xFFE8B4A0), 46f, Offset(320f, 330f))
    }

    private fun moss() = cover {
        drawRect(Brush.linearGradient(listOf(Color(0xFF22331F), Color(0xFF0D130B)), start = Offset(640f, 0f), end = Offset(0f, 640f)))
        drawCircle(Color(0xFFB7CBA0), 120f, Offset(230f, 260f))
        drawCircle(Color(0x3322331F), 220f, Offset(400f, 420f))
        drawCircle(Color(0x66E9E4DC), 260f, Offset(400f, 420f), style = Stroke(3f))
    }
}
