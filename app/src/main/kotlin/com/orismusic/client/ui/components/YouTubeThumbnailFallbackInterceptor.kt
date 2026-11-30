// Ported from Echo Music (https://github.com/EchoMusicApp/Echo-Music), GPL-3.0:
// YouTubeThumbnailFallbackInterceptor + ytimgFallbackUrl.

package com.orismusic.client.ui.components

import coil3.intercept.Interceptor
import coil3.network.HttpException
import coil3.request.ErrorResult
import coil3.request.ImageResult

/**
 * The next variant to try when a YouTube video thumbnail is missing, or null when [url] is not one.
 *
 * The ladder goes through `hq720` before `hqdefault` on purpose: `hq720` is 1280x720, the same 16:9
 * frame as `maxresdefault`, while `hqdefault` is 480x360 with the 16:9 picture letterboxed inside a
 * 4:3 canvas. Jumping straight to `hqdefault` is what made a cover that starts sharp turn soft.
 */
private fun ytimgFallbackUrl(url: String): String? {
    if (!url.contains("ytimg.com")) return null
    val path = url.substringBefore('?')
    val next = when {
        path.endsWith("/maxresdefault.jpg") || path.endsWith("/sddefault.jpg") -> "hq720.jpg"
        path.endsWith("/hq720.jpg") -> "hqdefault.jpg"
        else -> return null
    }
    return path.substringBeforeLast('/') + "/" + next
}

/**
 * Retries a missing YouTube video thumbnail with the next larger variant that exists.
 * `maxresdefault` / `sddefault` do not exist for many videos; without this the affected songs
 * show a 480x360 still blown up to full screen.
 */
class YouTubeThumbnailFallbackInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        var current = chain.request.data.toString()
        var result = chain.proceed()
        var attempts = 0
        while (attempts < MAX_FALLBACK_STEPS && isNotFound(result)) {
            val fallback = ytimgFallbackUrl(current) ?: break
            val request = chain.request.newBuilder()
                .data(fallback)
                // Cache the variant under its own URL; keying it to the original would pin the
                // 480x360 fallback to the 1200px request and the cover would stay soft for good.
                .diskCacheKey(fallback)
                .build()
            result = chain.withRequest(request).proceed()
            current = fallback
            attempts += 1
        }
        return result
    }

    /** Only a missing variant (404) is fixed by another URL; a network error or timeout is not. */
    private fun isNotFound(result: ImageResult): Boolean =
        result is ErrorResult && (result.throwable as? HttpException)?.response?.code == HTTP_NOT_FOUND

    private companion object {
        const val HTTP_NOT_FOUND = 404
        const val MAX_FALLBACK_STEPS = 2
    }
}
