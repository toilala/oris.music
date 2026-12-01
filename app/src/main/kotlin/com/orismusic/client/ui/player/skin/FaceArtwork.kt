package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
@Composable
fun FaceArtwork(state: PlayerFaceState, shape: Shape, modifier: Modifier, px: Int = 1200) {
    val preview = state.previewArt
    if (preview != null) {
        Image(preview, state.title, modifier.clip(shape), contentScale = ContentScale.Crop)
    } else {
        Artwork(state.artUrl, modifier, shape, state.title, px = px)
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
        drawRect(Color(0xCC0E1220), topLeft = Offset(0f, 480f), size = androidx.compose.ui.geometry.Size(640f, 160f))
        drawRect(Color(0xFFE9E4DC), topLeft = Offset(64f, 528f), size = androidx.compose.ui.geometry.Size(220f, 14f))
        drawRect(Color(0x88E9E4DC), topLeft = Offset(64f, 560f), size = androidx.compose.ui.geometry.Size(140f, 10f))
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
