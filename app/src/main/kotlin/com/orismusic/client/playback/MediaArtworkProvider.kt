/*
 * Serves the current cover from the app itself, over a local content uri.
 *
 * Metrolist and the other players that survive OEM lockscreens do this: the session metadata
 * points at a content:// uri their own provider answers, so the system media card fetches the
 * picture from the app instead of from the internet. A card whose artwork uri is an https link
 * shows the generic note icon whenever the system process cannot or will not fetch it, which is
 * exactly what OriginOS does on his phone.
 *
 * The provider only serves image urls from YouTube's thumbnail hosts, and it caches what it
 * fetches under the app's own cache directory.
 */

package com.orismusic.client.playback

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Base64
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class MediaArtworkProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String = "image/jpeg"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? {
        val ctx = context ?: return null
        val http = httpUrl(uri) ?: return null
        val dir = File(ctx.cacheDir, "media-artwork").apply { mkdirs() }
        val file = File(dir, name(http))
        if (!file.exists() || file.length() == 0L) {
            val bytes = fetch(http) ?: return null
            val tmp = File(dir, file.name + ".part")
            runCatching {
                tmp.writeBytes(bytes)
                if (!tmp.renameTo(file)) {
                    file.writeBytes(bytes)
                    tmp.delete()
                }
            }.onFailure { return null }
        }
        return runCatching { ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    private fun fetch(url: String): ByteArray? = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 4_000
            readTimeout = 6_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Oris")
        }
        try {
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }.getOrNull()

    companion object {
        private const val AUTHORITY_SUFFIX = ".media-artwork"
        private val HOSTS = listOf("ytimg.com", "ggpht.com", "googleusercontent.com", "youtube.com")

        /** The picture url behind one of our content uris, or null when this is not one. */
        fun httpUrl(uri: Uri): String? {
            if (uri.scheme != "content") return null
            if (uri.authority?.endsWith(AUTHORITY_SUFFIX) != true) return null
            val key = uri.getQueryParameter("key") ?: return null
            return runCatching {
                String(Base64.decode(key, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))
            }.getOrNull()?.takeIf { it.startsWith("http") }
        }

        fun httpUrl(url: String?): String? {
            if (url.isNullOrBlank() || !url.startsWith("content:")) return null
            return runCatching { httpUrl(Uri.parse(url)) }.getOrNull()
        }

        /**
         * The uri the media session advertises for [url]. Falls back to null when the url is not
         * one the provider serves, so a caller keeps the plain https uri in that case.
         */
        fun artworkUri(packageName: String, url: String?): Uri? {
            if (url.isNullOrBlank()) return null
            val http = httpUrl(url) ?: url
            if (!http.startsWith("http")) return null
            if (HOSTS.none { http.contains(it) }) return null
            val key = Base64.encodeToString(
                http.toByteArray(),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
            )
            return Uri.Builder()
                .scheme("content")
                .authority(packageName + AUTHORITY_SUFFIX)
                .appendPath("artwork")
                .appendQueryParameter("key", key)
                .build()
        }

        private fun name(url: String): String =
            Integer.toHexString(url.hashCode()) + "-" + url.length + ".img"
    }
}
