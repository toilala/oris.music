
//
// The edge-to-edge cover mirrored under itself, heavily blurred and fading out downward, so the
// cover seems to spill into the moving backdrop. The picture is blurred once, small, off the main
// thread, and drawn stretched as one mesh whose vertex colours do the fade: no live blur and no
// offscreen layer, on every Android version.

package com.orismusic.client.ui.player

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.request.transformations
import coil3.size.Size as CoilSize
import coil3.toBitmap
import com.orismusic.client.extensions.resize
import kotlin.math.max
import kotlin.math.roundToInt

// the picture is this small before it's blurred; stretched over the screen that's a soft, heavy blur for almost nothing
internal const val ReflectionPx = 96

// blur radius in those small pixels, roughly 95px on a phone screen
internal const val ReflectionBlurPx = 6

// how strong the mirror is where it meets the cover
private const val ReflectionStrength = 0.92f

// fully faded this far down its height, so it's gone well before the screen's bottom edge
private const val ReflectionFadeEnd = 0.9f

// rows in the mesh, spread over the whole picture; the fade is eased between them
private const val MeshRows = 32

// the cover's picture flipped under it; size this to start at the cover's bottom edge and as wide as the cover
@Composable
internal fun CoverReflection(
    url: String?,
    // the cover's height right now, px, so the mirror crops exactly as the cover does
    coverHeight: () -> Float,
    // how much the cover is zoomed about its centre (1.05 while playing)
    magnify: () -> Float,
    // 0 to 1, read while drawing, so fading it never needs a layer
    alpha: () -> Float,
    modifier: Modifier = Modifier,
    // the new flagship's: kept whole all the way down, the cover's own picture blurred under the controls
    steady: Boolean = false,
    // the box can start above the cover's bottom so the dissolving edge lands on the mirror;
    // the mesh itself still begins where the cover ends
    topPad: () -> Float = { 0f },
    // the mirror fades in over this many px below the cover's bottom edge, so the cover's own
    // dissolve lands on the bare backdrop alone and no band boundary shows where the mirror starts
    fadeIn: () -> Float = { 0f },
) {
    if (url == null) return
    val context = LocalContext.current
    val request = remember(context, url) {
        ImageRequest.Builder(context)
            .data(url.resize(ReflectionPx, ReflectionPx))
            .allowHardware(false)
            .transformations(BackdropBlurTransformation(radiusPx = ReflectionBlurPx))
            .crossfade(false)
            .size(CoilSize(ReflectionPx, ReflectionPx))
            .build()
    }
    val picture by produceState<Bitmap?>(null, request) {
        value = runCatching { context.imageLoader.execute(request).image?.toBitmap() }.getOrNull()
    }
    val mesh = remember { ReflectionMesh() }
    Spacer(
        modifier = modifier.drawBehind {
            val bitmap = picture ?: return@drawBehind
            val a = alpha().coerceIn(0f, 1f)
            if (a <= 0.004f) return@drawBehind
            mesh.draw(this, bitmap, coverHeight(), magnify(), a, steady, topPad(), fadeIn())
        },
    )
}

// The whole backdrop is the cover under a heavy blur: the same small off-thread blur the
// mirror uses, stretched over the screen with a dark wash so the controls stay readable.
/** How bright a picture is, sampled coarsely: only decides how hard its wash has to be. */
private fun averageLuma(bitmap: Bitmap): Float {
    val stepX = (bitmap.width / 24).coerceAtLeast(1)
    val stepY = (bitmap.height / 24).coerceAtLeast(1)
    var sum = 0f
    var n = 0
    var y = 0
    while (y < bitmap.height) {
        var x = 0
        while (x < bitmap.width) {
            val c = bitmap.getPixel(x, y)
            sum += (0.2126f * android.graphics.Color.red(c) + 0.7152f * android.graphics.Color.green(c) + 0.0722f * android.graphics.Color.blue(c)) / 255f
            n++
            x += stepX
        }
        y += stepY
    }
    return if (n == 0) 0f else sum / n
}

/**
 * The artwork wash behind a face. A cover that is missing or still loading used to leave the face
 * with no backdrop at all, so the player's always-white ink could land on the app background; a
 * [preview] bitmap gives the style picker the same wash the player gets, and a bright picture is
 * washed harder so the ink stays readable on it either way.
 */
@Composable
internal fun CoverBlurBackdrop(
    url: String?,
    modifier: Modifier = Modifier,
    dim: Float = 0.45f,
    glare: () -> Float = { 0f },
    preview: androidx.compose.ui.graphics.ImageBitmap? = null,
) {
    if (url == null && preview == null) return
    val context = LocalContext.current
    val request = remember(context, url) {
        if (url == null) null else ImageRequest.Builder(context)
            .data(url.resize(ReflectionPx, ReflectionPx))
            .allowHardware(false)
            .transformations(BackdropBlurTransformation(radiusPx = ReflectionBlurPx))
            .crossfade(false)
            .size(CoilSize(ReflectionPx, ReflectionPx))
            .build()
    }
    val picture by produceState<Pair<Bitmap, Float>?>(null, request) {
        val req = request ?: return@produceState
        value = runCatching {
            val bmp = context.imageLoader.execute(req).image?.toBitmap() ?: return@runCatching null
            bmp to averageLuma(bmp)
        }.getOrNull()
    }
    val previewLuma = remember(preview) { preview?.let { averageLuma(it.asAndroidBitmap()) } }
    Spacer(modifier.drawBehind {
        val loaded = picture?.first
        val luma = if (loaded != null) picture?.second ?: 0f else previewLuma ?: 0f
        if (loaded != null) {
            val scale = max(size.width / loaded.width, size.height / loaded.height)
            val w = loaded.width * scale
            val h = loaded.height * scale
            val left = (size.width - w) / 2f
            val top = (size.height - h) / 2f
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawBitmap(loaded, null, android.graphics.RectF(left, top, left + w, top + h), null)
            }
        } else {
            val art = preview ?: return@drawBehind
            val bmp = art.asAndroidBitmap()
            val scale = max(size.width / bmp.width, size.height / bmp.height)
            val w = bmp.width * scale
            val h = bmp.height * scale
            val left = (size.width - w) / 2f
            val top = (size.height - h) / 2f
            drawIntoCanvas { canvas ->
                canvas.nativeCanvas.drawBitmap(bmp, null, android.graphics.RectF(left, top, left + w, top + h), null)
            }
        }
        // bright covers get a little more wash so the controls stay readable
        val wash = (dim + 0.2f * glare() + (luma - 0.5f).coerceIn(0f, 0.4f)).coerceIn(0f, 0.85f)
        drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = wash))
    })
}

// reused every frame: the vertices and their colours are only rewritten, never reallocated
private class ReflectionMesh {
    private val verts = FloatArray((MeshRows + 1) * 2 * 2)
    private val colors = IntArray((MeshRows + 1) * 2)
    private val paint = android.graphics.Paint().apply { isFilterBitmap = true }

    fun draw(scope: DrawScope, bitmap: Bitmap, coverHeight: Float, magnify: Float, alpha: Float, steady: Boolean, topPad: Float = 0f, fadeIn: Float = 0f): Unit = with(scope) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f || coverHeight <= 0f) return
        val bw = bitmap.width.toFloat()
        val bh = bitmap.height.toFloat()

        // the cover crops its picture to fill its box, so the mirror crops the same way, then zooms with it
        val fit = max(w / bw, coverHeight / bh)
        val srcLeft = (bw - w / fit) / 2f
        val srcBottom = (bh + coverHeight / fit) / 2f
        val scale = fit * magnify

        for (row in 0..MeshRows) {
            val v = bh * row / MeshRows
            // flipped: the cover's bottom row sits at the top, and rows further up the picture go further down
            val y = topPad + (srcBottom - v) * scale
            val ramp = if (fadeIn > 0f) ((y - topPad) / fadeIn).coerceIn(0f, 1f) else 1f
            val fade = (if (steady) 1f else fadeAt(y / h)) * ramp * alpha
            val colour = android.graphics.Color.argb((fade * 255f).roundToInt().coerceIn(0, 255), 255, 255, 255)
            for (col in 0..1) {
                val u = bw * col
                val x = w / 2f + ((u - srcLeft) * fit - w / 2f) * magnify
                val i = row * 2 + col
                verts[i * 2] = x
                verts[i * 2 + 1] = y
                colors[i] = colour
            }
        }
        drawIntoCanvas { canvas ->
            val native = canvas.nativeCanvas
            val saved = native.save()
            native.clipRect(0f, 0f, w, h)
            native.drawBitmapMesh(bitmap, 1, MeshRows, verts, 0, colors, 0, paint)
            native.restoreToCount(saved)
        }
    }

    // strong where it meets the cover, easing out to nothing toward the bottom
    private fun fadeAt(t: Float): Float {
        val x = (t.coerceIn(0f, 1f) / ReflectionFadeEnd).coerceIn(0f, 1f)
        val eased = x * x * (3f - 2f * x)
        return ReflectionStrength * (1f - eased)
    }
}
