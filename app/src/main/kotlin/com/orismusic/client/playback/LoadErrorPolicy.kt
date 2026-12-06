package com.orismusic.client.playback

import androidx.media3.common.C
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.orismusic.client.utils.hasGuestRefusal
import com.orismusic.client.utils.mediaRefusalFeedback

/** Load-error policy for streamed tracks. A resolve-time refusal (bot check) stops
 *  loader retries; a media-fetch refusal feeds back into the resolver so the bounded
 *  retry re-resolves with the refused client profile excluded. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class OrisLoadErrorPolicy : DefaultLoadErrorHandlingPolicy() {
    override fun getRetryDelayMsFor(info: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        if (hasGuestRefusal(info.exception)) return C.TIME_UNSET
        mediaRefusalFeedback(info.exception)
        // A stream the network could not pull gets stepped down a tier, so the retry
        // re-resolves smaller instead of failing the same way again on weak data.
        val uri = info.loadEventInfo.dataSpec.uri
        (uri.getQueryParameter("v") ?: uri.getQueryParameter("id"))?.let { videoId ->
            StreamQualityPicker.noteFailure(videoId)
            com.orismusic.client.utils.YTPlayerUtils.evict(videoId)
        }
        return super.getRetryDelayMsFor(info)
    }
}
