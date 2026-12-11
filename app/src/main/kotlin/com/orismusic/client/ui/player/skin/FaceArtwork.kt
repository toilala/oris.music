package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
 * The play/pause response is adapted from Mochy Music (https://github.com/realidkroo/Mochy-Music,
 * GPL-3.0), `ui/player/MorphingCover.kt` at commit bea4090: their pauseScale and pauseSaturation
 * pair, a 400ms FastOutSlowIn ease that answers the play button.
 * Changed 2026-12-11 for Oris: the cover settles inward on pause rather than growing past its own
 * bounds, because a cover is never cropped here, and the saturation drop rides this layer instead
 * of a cached filter object.
 */
@Composable
fun FaceArtwork(state: PlayerFaceState, shape: Shape, modifier: Modifier, px: Int = 1200) {
    val settle by animateFloatAsState(
        targetValue = if (state.playing) 1f else 0.94f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "cover settle",
    )
    val saturation by animateFloatAsState(
        targetValue = if (state.playing) 1f else 0.80f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "cover saturation",
    )
    val response = Modifier.graphicsLayer {
        scaleX = settle
        scaleY = settle
        colorFilter = if (saturation < 0.999f) {
            ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(saturation) })
        } else {
            null
        }
    }
    val preview = state.previewArt
    if (preview != null) {
        Image(preview, state.title, modifier.then(response).clip(shape), contentScale = ContentScale.Crop)
    } else {
        Artwork(state.artUrl, modifier.then(response), shape, state.title, px = px, uncropped = true)
    }
}

/** Small painted covers for the chooser's previews, so they look real with no network. */
object PreviewCovers {
    private var cache: List<ImageBitmap>? = null

    fun all(): List<ImageBitmap> = cache ?: listOf(dusk(), ember(), moss()).also { cache = it }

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
