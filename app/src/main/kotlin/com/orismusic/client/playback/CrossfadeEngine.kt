package com.orismusic.client.playback

import android.os.SystemClock
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.orismusic.client.settings.PlayerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A real crossfade: for the last [PlayerSettings.songCrossfadeMs] of a song a second
 * player starts the next song, the outgoing one falls as the incoming one rises, and
 * the main player then takes the next song over at the point the blend reached.
 *
 * One player renders one queue item at a time, so at a boundary its only choices are
 * full volume and silence: a volume ramp on it dips to silence at the join and climbs
 * back, a hole where the blend should be. The overlap needs a second decoder.
 *
 * The aux player never owns the session, the notification or audio focus; it exists
 * only for the seconds of the blend, then the main player seeks to where the blend
 * reached and the aux is released.
 */
class CrossfadeEngine(
    private val service: OrisMediaService,
    private val main: ExoPlayer,
    private val scope: CoroutineScope,
) {
    private var aux: ExoPlayer? = null
    private var watchJob: Job? = null
    private var rampJob: Job? = null

    private var preparedForId: String? = null
    private var firedForId: String? = null
    private var inBlend = false

    /** True while the aux player sounds: its playback configuration is our own, not noise. */
    internal val blending: Boolean get() = inBlend

    private val mainListener = object : Player.Listener {
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            // A seek lands outside the blend window; drop the blend and put the volume back.
            if (reason == Player.DISCONTINUITY_REASON_SEEK && inBlend) cancelBlend()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Any transition the blend did not drive (skip, natural end) resets it.
            if (!inBlend) {
                firedForId = null
                if (preparedForId != null && preparedForId != mediaItem?.mediaId) {
                    preparedForId = null
                    releaseAux()
                }
            }
        }
    }

    fun start() {
        if (watchJob?.isActive == true) return
        main.addListener(mainListener)
        watchJob = scope.launch {
            while (isActive) {
                delay(100)
                runCatching { tick() }.onFailure { Timber.tag(TAG).w(it, "crossfade tick") }
            }
        }
    }

    /**
     * A new queue replaces the old one. A blend in flight belongs to the old queue: the aux
     * player is still sounding the next song of a list that no longer exists, so it stops here
     * and the main player takes back the volume for the song that has just become current.
     */
    fun onQueueReplaced() {
        if (inBlend || preparedForId != null) cancelBlend()
    }

    fun release() {
        watchJob?.cancel()
        rampJob?.cancel()
        runCatching { main.removeListener(mainListener) }
        releaseAux()
    }

    private fun tick() {
        val ms = PlayerSettings.songCrossfadeMs.toLong()
        if (ms <= 0L) {
            if (inBlend || preparedForId != null) cancelBlend()
            return
        }
        if (inBlend) {
            // Pausing mid-blend must not leave the main volume stuck part-way down.
            if (!main.playWhenReady) cancelBlend()
            return
        }
        if (service.castConnectionHandler?.isCasting?.value == true) return
        if (!main.isPlaying) return
        if (main.repeatMode == Player.REPEAT_MODE_ONE) return
        if (!main.hasNextMediaItem()) return
        val duration = main.duration
        if (duration <= 0L || duration == C.TIME_UNSET) return
        val remaining = duration - main.currentPosition
        if (remaining < 0L) return
        val current = main.currentMediaItem ?: return
        val nextIndex = main.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET) return
        val next = main.getMediaItemAt(nextIndex)
        // Open the next song a few seconds before the blend so it is buffered and
        // ready to sound the moment the overlap starts.
        if (remaining <= ms + PREPARE_MS && preparedForId != next.mediaId) {
            prepareAux(next)
        }
        if (remaining in 1..ms && firedForId != current.mediaId) {
            firedForId = current.mediaId
            // Ramp over the time actually left, not the full setting: a tick that lands at
            // 3s remaining on an 8s blend must hand over exactly at the natural end, or the
            // main player auto-advances mid-blend and the handover skips or replays songs.
            beginBlend(next, remaining)
        }
    }

    private val auxListener = object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
            // The next song would not resolve; let the natural transition play out.
            Timber.tag(TAG).w(error, "crossfade aux failed")
            cancelBlend()
        }
    }

    private fun prepareAux(item: MediaItem) {
        try {
            val a = aux ?: service.newAuxPlayer().also { it.addListener(auxListener); aux = it }
            a.setMediaItem(item)
            a.volume = 0f
            a.prepare()
            preparedForId = item.mediaId
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "crossfade prepare failed")
            preparedForId = null
            releaseAux()
        }
    }

    private fun beginBlend(next: MediaItem, ms: Long) {
        val a = aux ?: return
        inBlend = true
        val outFrom = main.volume
        val inTo = EvenVolume.gainFor(next.mediaId)
        a.playWhenReady = true
        rampJob?.cancel()
        rampJob = scope.launch {
            val t0 = SystemClock.elapsedRealtime()
            try {
                while (true) {
                    val p = ((SystemClock.elapsedRealtime() - t0).toFloat() / ms).coerceIn(0f, 1f)
                    // Equal-power: the pair sums to constant loudness through the blend.
                    main.volume = outFrom * cos(p * PI / 2.0).toFloat()
                    a.volume = inTo * sin(p * PI / 2.0).toFloat()
                    if (p >= 1f) break
                    delay(33)
                }
                handover(a, next)
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "crossfade blend failed; restoring")
                runCatching { a.pause() }
                runCatching { main.volume = outFrom }
            } finally {
                inBlend = false
            }
        }
    }

    /** The main player takes the next song over where the aux blend reached. */
    private fun handover(a: ExoPlayer, next: MediaItem) {
        val reached = a.currentPosition.coerceAtLeast(0L)
        runCatching { a.pause() }
        inBlend = false
        if (main.currentMediaItem?.mediaId == next.mediaId) {
            // The natural end beat the ramp: main is already on the next song, so only
            // catch it up to where the blend reached. A blind seekToNextMediaItem here
            // would skip a whole song.
            if (reached > 0L) main.seekTo(reached)
        } else {
            main.seekToNextMediaItem()
            if (reached > 0L) main.seekTo(reached)
        }
        main.playWhenReady = true
        main.volume = EvenVolume.gainFor(next.mediaId)
        BlendSignals.swapAtMs.value = SystemClock.elapsedRealtime()
        preparedForId = null
        releaseAux()
    }

    private fun cancelBlend() {
        rampJob?.cancel()
        inBlend = false
        firedForId = null
        preparedForId = null
        runCatching { main.volume = EvenVolume.gainFor(main.currentMediaItem?.mediaId) }
        releaseAux()
    }

    private fun releaseAux() {
        runCatching { aux?.removeListener(auxListener) }
        runCatching { aux?.release() }
        aux = null
    }

    companion object {
        private const val TAG = "Crossfade"
        private const val PREPARE_MS = 4_000L
    }
}

/** The moment the blend last handed the next song to the main player; the player art reveals with it. */
object BlendSignals {
    val swapAtMs = kotlinx.coroutines.flow.MutableStateFlow(0L)
}
