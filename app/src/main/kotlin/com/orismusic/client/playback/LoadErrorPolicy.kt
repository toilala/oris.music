package com.orismusic.client.playback

import androidx.media3.common.C
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.orismusic.client.utils.hasGuestRefusal
import com.orismusic.client.utils.mediaRefusalFeedback
import com.orismusic.client.utils.refusedMediaUrl

/** Load-error policy for streamed tracks. A resolve-time refusal (bot check) stops
 *  loader retries; a media-fetch refusal feeds back into the resolver so the bounded
 *  retry re-resolves with the refused client profile excluded. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class OrisLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        if (hasGuestRefusal(info.exception)) return C.TIME_UNSET
        val refused = refusedMediaUrl(info.exception)
        mediaRefusalFeedback(info.exception)
        val uri = info.loadEventInfo.dataSpec.uri
        val videoId = uri.getQueryParameter("v") ?: uri.getQueryParameter("id")
        if (videoId != null) {
            // A stream the network could not pull gets stepped down a tier, so the retry
            // re-resolves smaller instead of failing the same way again on weak data.
            StreamQualityPicker.noteFailure(videoId)
            com.orismusic.client.utils.YTPlayerUtils.evict(videoId)
            if (refused != null) {
                // The media host refused a freshly minted URL. That is the route's answer, not
                // the network's: the same route mints the same answer, so the retry has to be a
                // different route. Marking the direct route failed is what makes it different.
                com.orismusic.client.utils.YTPlayerUtils.markFetchFailed(videoId)
                val refusals = com.orismusic.client.utils.YTPlayerUtils.noteMediaRefusal(videoId)
                if (refusals >= 2) {
                    // Direct and catalog have both been refused for this track. Another attempt
                    // repeats one of them, so stop here and let the player say so once.
                    return C.TIME_UNSET
                }
            }
        }
        return super.getRetryDelayMsFor(info)
    }
}
