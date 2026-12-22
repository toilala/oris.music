package com.orismusic.client.playback

import android.content.Context
import android.net.ConnectivityManager
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.StreamQuality
import java.util.concurrent.ConcurrentHashMap

/**
 * Turns the stream-quality setting into the bitrate cap a song resolves at.
 *
 * Auto is no cap at all: the resolver hands back the best stream the host offers. An earlier
 * version picked the tier from ExoPlayer's measured downstream speed, but that meter reads
 * small audio segments, so a healthy connection measured low and songs sat on the 64 kbps
 * rung while the host had 256 kbps to give. The only thing that lowers the cap now is real
 * evidence: a load error for the song itself steps it one tier down for a while, so a
 * connection that genuinely cannot pull the best stream still ends up on one it can.
 * The pure decision lives in [capFor] so the tier boundaries stay unit-testable.
 */
object StreamQualityPicker {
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

    /** The bitrate cap a chosen download quality resolves at; 0 means let the host decide. */
    fun capForTier(quality: StreamQuality): Int = when (quality) {
        StreamQuality.High -> HIGH_CAP
        StreamQuality.Low -> LOW_CAP
        StreamQuality.DataSaver -> SAVER_CAP
        StreamQuality.Auto -> 0
    }

    /** The ceiling in force right now: mobile data has its own, so a cap set for a metered line
     *  never quietly slows a Wi-Fi stream down and the other way round. */
    fun settingFor(context: Context): StreamQuality =
        if (onMeteredNetwork(context)) PlayerSettings.streamQualityMobile else PlayerSettings.streamQuality

    /** Whether the line carrying playback is metered. A failed read counts as unmetered, which
     *  keeps the Wi-Fi ceiling rather than capping a connection we could not identify. */
    fun onMeteredNetwork(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        manager.isActiveNetworkMetered
    }.getOrDefault(false)

    /** The bitrate cap (kbps) a fresh resolve for [videoId] should use right now: the ceiling for
     *  this connection, stepped down by this song's own recent failures. */
    fun maxKbps(context: Context, videoId: String): Int =
        capFor(settingFor(context), failSteps(videoId))

    /** How many tiers this song has recently been stepped down, 0 to 2. */
    fun failSteps(videoId: String): Int =
        failures[videoId]?.takeIf { System.currentTimeMillis() - it.at < FAIL_WINDOW_MS }?.count ?: 0

    /** Pure tier decision: the setting's own cap, stepped down by this song's recent
     *  failures. [failSteps] counts failures, 0 to 2. */
    fun capFor(setting: StreamQuality, failSteps: Int): Int {
        var cap = capForTier(setting)
        repeat(failSteps) { cap = if (cap == 0 || cap > MEDIUM_CAP) MEDIUM_CAP else SAVER_CAP }
        return cap
    }
}
