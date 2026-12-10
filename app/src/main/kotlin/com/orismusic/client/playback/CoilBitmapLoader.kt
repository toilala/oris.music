package com.orismusic.client.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Feeds session and notification artwork through Coil, so any cover the app itself can
 * show (network covers included) also reaches the media notification and the platform
 * session. The default loader only understands local URIs, which left lockscreens and
 * cars with no art for streamed songs.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class CoilBitmapLoader(
    private val context: Context,
    private val scope: CoroutineScope,
) : BitmapLoader {

    override fun supportsMimeType(mimeType: String): Boolean {
        return mimeType.startsWith("image/")
    }

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        scope.launch {
            try {
                val bitmap = BitmapFactory.decodeByteArray(data, 0, data.size)
                    ?: throw IllegalArgumentException("undecodable artwork bytes")
                future.set(bitmap)
            } catch (t: Throwable) {
                future.setException(t)
            }
        }
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        // The session and the notification both get their art from here, and a silent failure
        // here is a lockscreen with no cover and nothing in the log to say why.
        val startedAt = System.currentTimeMillis()
        scope.launch {
            try {
                val request = ImageRequest.Builder(context)
                    .data(uri.toString())
                    .size(SESSION_ART_PIXELS)
                    .allowHardware(false)
                    .build()
                val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)
                    ?.image?.toBitmap()
                    ?: throw IllegalStateException("no artwork for $uri")
                Timber.tag(TAG).i("session art ok ${bitmap.width}x${bitmap.height} in ${System.currentTimeMillis() - startedAt}ms: $uri")
                future.set(bitmap)
            } catch (t: Throwable) {
                Timber.tag(TAG).w(t, "session art failed in ${System.currentTimeMillis() - startedAt}ms: $uri")
                future.setException(t)
            }
        }
        return future
    }

    private companion object {
        const val TAG = "CoilBitmapLoader"
        // Big enough for the shade, lockscreen and car head units without shipping the
        // full-res cover through the session binder on every song.
        const val SESSION_ART_PIXELS = 512
    }
}
