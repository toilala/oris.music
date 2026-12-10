package com.orismusic.client.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.net.toUri
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.google.common.util.concurrent.Futures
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
        // Artwork bytes already in hand decode locally in a few milliseconds. Media3 only takes
        // the fast path when the future is done the moment it asks, so decode inline instead of
        // handing back a future that lands a frame too late for the notification and the card.
        return try {
            val bitmap = SessionArtCache.decode(data)
                ?: throw IllegalArgumentException("undecodable artwork bytes")
            Futures.immediateFuture(bitmap)
        } catch (t: Throwable) {
            Futures.immediateFailedFuture(t)
        }
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        // The session advertises the app's own content uri for the cover; the picture itself
        // still comes from the network, and every cache here stays keyed by that picture url.
        val uri = MediaArtworkProvider.httpUrl(uri.toString())?.toUri() ?: uri
        // A cover the app has already shown is an instant hit here, which lets Media3 set the
        // notification large icon and the platform card art on its first pass instead of
        // rebuilding the notification when the load finishes.
        // A cover the player screen already shows is an instant hit: no fetch at publish time.
        SessionArtCache.bitmap(uri.toString())?.let {
            Timber.tag(TAG).i("session art from memory ${it.width}x${it.height}: $uri")
            com.orismusic.client.utils.PlaybackDiagnostic.note("cover art: from memory ${it.width}x${it.height}")
            return Futures.immediateFuture(it)
        }
        val future = SettableFuture.create<Bitmap>()
        // The session and the notification both get their art from here, and a silent failure
        // here is a lockscreen with no cover and nothing in the log to say why.
        val startedAt = System.currentTimeMillis()
        scope.launch {
            try {
                // No explicit size: the open-source players ask Coil for the cover the same way
                // their UI does, so the session hits Coil's own cache instead of starting a second
                // fetch that lands after the notification is already posted.
                val request = ImageRequest.Builder(context)
                    .data(uri.toString())
                    .allowHardware(false)
                    .build()
                val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)
                    ?.image?.toBitmap()
                    ?: throw IllegalStateException("no artwork for $uri")
                val took = System.currentTimeMillis() - startedAt
                Timber.tag(TAG).i("session art ok ${bitmap.width}x${bitmap.height} in ${took}ms: $uri")
                com.orismusic.client.utils.PlaybackDiagnostic.note("cover art: fetched ${bitmap.width}x${bitmap.height} in ${took}ms")
                SessionArtCache.remember(uri.toString(), bitmap)
                future.set(bitmap)
            } catch (t: Throwable) {
                Timber.tag(TAG).w(t, "session art failed in ${System.currentTimeMillis() - startedAt}ms: $uri")
                // The card shows nothing when this fails, so the on-device diagnostic says so
                // instead of leaving a bare lockscreen as the only evidence.
                com.orismusic.client.utils.PlaybackDiagnostic.note(
                    "cover art: failed " + (t.message ?: t.javaClass.simpleName)
                )
                future.setException(t)
            }
        }
        return future
    }

    companion object {
        const val TAG = "CoilBitmapLoader"
        const val REMEMBERED = 4
        // Small on purpose: the session asks for the same cover repeatedly (card, shade, car),
        // and four entries cover the current song plus the artwork shown just before it.
        private val remembered = object : LinkedHashMap<String, Bitmap>(REMEMBERED, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>) = size > REMEMBERED
        }

        private fun remember(uri: Uri, bitmap: Bitmap) {
            synchronized(remembered) { remembered[uri.toString()] = bitmap }
        }

        private fun remembered(uri: Uri): Bitmap? = synchronized(remembered) { remembered[uri.toString()] }

        /**
         * Starts the cover load the moment a song becomes current, before the notification is
         * first built, so the large icon usually exists by the time the card is posted. When it
         * lands late, SessionArtCache tells the service and the card is reposted with the art.
         */
        fun prefetch(context: Context, scope: CoroutineScope, rawUrl: String?) {
            val url = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
            if (url.isNullOrBlank()) return
            if (SessionArtCache.bitmap(url) != null) return
            scope.launch {
                runCatching {
                    val request = ImageRequest.Builder(context)
                        .data(url)
                        .allowHardware(false)
                        .build()
                    val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)
                        ?.image?.toBitmap()
                        ?: throw IllegalStateException("no artwork for $url")
                    SessionArtCache.remember(url, bitmap)
                    Timber.tag(TAG).i("session art prefetched ${bitmap.width}x${bitmap.height}: $url")
                }.onFailure { Timber.tag(TAG).w(it, "session art prefetch failed: $url") }
            }
        }
    }
}
