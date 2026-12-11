/*
 * The cover the app has already decoded, kept where the media session can reach it.
 *
 * The session and the notification ask for artwork through CoilBitmapLoader, which used to mean
 * a fresh network fetch at publish time: a slow or refused thumbnail left the card with no cover
 * even though the player screen was showing the same picture. Every cover the UI decodes lands
 * here instead, so the session answers from memory, and the item can carry the same bytes as
 * MediaMetadata.artworkData so the card never depends on a fetch at all.
 */

package com.orismusic.client.playback

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

internal object SessionArtCache {
    private const val MAX_ENTRIES = 6
    private const val MAX_SIDE = 512
    private const val JPEG_QUALITY = 85

    private val bitmaps =
        object : LinkedHashMap<String, Bitmap>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>) = size > MAX_ENTRIES
        }
    private val artworkData =
        object : LinkedHashMap<String, ByteArray>(MAX_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>) = size > MAX_ENTRIES
        }

    /**
     * Bumped every time a cover lands. The media notification's cache key includes it, so a
     * rebuild after the art arrives really rebuilds instead of handing back the icon-less
     * notification that was posted first.
     */
    @Volatile
    private var version = 0L

    fun artVersion(): Long = version

    /** Told the url whenever a cover lands, so the service can repost the card for that song. */
    @Volatile
    var onArtworkReady: ((String) -> Unit)? = null

    /**
     * The one cover worth keeping for the session: the picture the player is showing. Every other
     * image the UI draws is left alone, so a scroll through Home no longer copies dozens of
     * bitmaps into memory and pushes the caches over their limit.
     */
    @Volatile
    private var wanted: String? = null

    fun want(rawUrl: String?) {
        wanted = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
    }

    fun wants(rawUrl: String?): Boolean {
        val url = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
        return url != null && url == wanted
    }

    /** Keeps a decoded cover under [url], with the compressed bytes the session can carry. */
    fun remember(rawUrl: String?, bitmap: Bitmap) {
        val url = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
        if (url.isNullOrBlank()) return
        val scaled =
            if (bitmap.width > MAX_SIDE || bitmap.height > MAX_SIDE) {
                val ratio = MAX_SIDE.toFloat() / maxOf(bitmap.width, bitmap.height)
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt(), true)
            } else {
                bitmap
            }
        val bytes = runCatching {
            ByteArrayOutputStream().use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        }.getOrNull()
        synchronized(bitmaps) {
            bitmaps[url] = scaled
            bytes?.let { artworkData[url] = it }
        }
        version++
        onArtworkReady?.invoke(url)
    }

    fun bitmap(rawUrl: String?): Bitmap? {
        val url = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
        return url?.let { synchronized(bitmaps) { bitmaps[it] } }
    }

    /** Artwork bytes for MediaMetadata.artworkData, when this cover has already been decoded. */
    fun bytes(rawUrl: String?): ByteArray? {
        val url = MediaArtworkProvider.httpUrl(rawUrl) ?: rawUrl
        return url?.let { synchronized(artworkData) { artworkData[it] } }
    }

    /** Bytes decoded straight from a stored blob, for an item that carries artworkData. */
    fun decode(data: ByteArray): Bitmap? = runCatching { BitmapFactory.decodeByteArray(data, 0, data.size) }.getOrNull()

    fun clear() {
        synchronized(bitmaps) { bitmaps.clear(); artworkData.clear() }
        version++
    }
}
