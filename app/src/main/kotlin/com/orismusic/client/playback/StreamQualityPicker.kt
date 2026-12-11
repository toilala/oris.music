package com.orismusic.client.playback

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.StreamQuality
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns the stream-quality setting into the bitrate cap a song resolves at.
 *
 * Auto watches two signals: the measured downstream speed (ExoPlayer's bandwidth meter,
 * then the OS link speed as a hint before anything has played) and recent load failures
 * for the song itself. An unmeasured connection starts on the smallest tier so playback
 * begins quickly; later songs step up when the measurement says the network is good.
 * Each failure steps the song one tier down for a while, so a weak connection ends up on
 * a stream it can pull instead of retrying one it cannot. The pure decision lives in
 * [capFor] so the tier boundaries stay unit-testable without Android.
 */
object StreamQualityPicker {
    /** Measured downstream kbps ceilings for Auto: below SLOW the smallest tier, below
     *  MEDIUM the 128 kbps tier, otherwise the best available. */
    const val SLOW_KBPS = 700L
    const val MEDIUM_KBPS = 2500L

    private const val LOW_CAP = 64
    private const val SAVER_CAP = 48
    private const val MEDIUM_CAP = 128
    private const val HIGH_CAP = 256

    private data class Fail(val count: Int, val at: Long)
    private val failures = ConcurrentHashMap<String, Fail>()
    private const val FAIL_WINDOW_MS = 10 * 60 * 1000L

    /** A load error for this song: the next resolve steps one tier down. */
    fun noteFailure(videoId: String) {
        val now = System.currentTimeMillis()
        val prev = failures[videoId]?.takeIf { now - it.at < FAIL_WINDOW_MS }
        failures[videoId] = Fail(minOf(2, (prev?.count ?: 0) + 1), now)
    }

    /** Real playback started: the tier this song resolved at works, keep it. */
    fun noteSuccess(videoId: String) {
        failures.remove(videoId)
    }

    /** The bitrate cap a chosen download quality resolves at; 0 means let the network decide. */
    fun capForTier(quality: StreamQuality): Int = when (quality) {
        StreamQuality.High -> HIGH_CAP
        StreamQuality.Low -> LOW_CAP
        StreamQuality.DataSaver -> SAVER_CAP
        StreamQuality.Auto -> 0
    }

    /** The bitrate cap (kbps) a fresh resolve for [videoId] should use right now. */
    fun maxKbps(context: Context, videoId: String): Int {
        val steps = failures[videoId]
            ?.takeIf { System.currentTimeMillis() - it.at < FAIL_WINDOW_MS }?.count ?: 0
        return capFor(PlayerSettings.streamQuality, bandwidthKbps(context), steps)
    }

    /** Pure tier decision. [bwKbps] is the measured downstream speed, negative when
     *  nothing has been measured yet; [failSteps] counts this song's recent failures. */
    fun capFor(setting: StreamQuality, bwKbps: Long, failSteps: Int): Int {
        val base = when (setting) {
            StreamQuality.High -> HIGH_CAP
            StreamQuality.Low -> LOW_CAP
            StreamQuality.DataSaver -> SAVER_CAP
            StreamQuality.Auto -> when {
                bwKbps < 0 -> LOW_CAP
                bwKbps < SLOW_KBPS -> LOW_CAP
                bwKbps < MEDIUM_KBPS -> MEDIUM_CAP
                else -> HIGH_CAP
            }
        }
        var cap = base
        repeat(failSteps) { cap = if (cap > MEDIUM_CAP) MEDIUM_CAP else SAVER_CAP }
        return cap
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun bandwidthKbps(context: Context): Long {
        val estimate = androidx.media3.exoplayer.upstream.DefaultBandwidthMeter
            .getSingletonInstance(context).bitrateEstimate
        if (estimate > 0) return estimate / 1000
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return -1
        val active = cm.activeNetwork ?: return -1
        val caps = cm.getNetworkCapabilities(active) ?: return -1
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return -1
        val down = caps.linkDownstreamBandwidthKbps
        return if (down > 0) down.toLong() else -1
    }
}
