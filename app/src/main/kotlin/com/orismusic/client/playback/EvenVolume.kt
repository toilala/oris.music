package com.orismusic.client.playback

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

/**
 * Even volume: every song plays at the same loudness, using the loudness figure the
 * stream carries. The gain math is adapted from Metrolist (GPL-3.0, see the README
 * credits) and applied through the player volume at each track boundary, where a gain
 * change is inaudible. Boosts are capped at +3 dB so quiet songs never clip badly;
 * cuts are free. Songs without a loudness figure play untouched.
 */
object EvenVolume {
    /** Spotify-style reference level. */
    const val TARGET_LUFS = -14.0

    @Volatile
    var enabled: Boolean = false

    private val gains = ConcurrentHashMap<String, Float>()

    /** Remember the gain a freshly resolved stream needs, keyed by song id. */
    fun remember(mediaId: String, loudnessDb: Double?, perceptualLoudnessDb: Double?) {
        val measured = perceptualLoudnessDb?.takeIf { it.isFinite() }
            ?: loudnessDb?.takeIf { it.isFinite() }?.let { it + TARGET_LUFS }
        if (measured == null) {
            gains.remove(mediaId)
            return
        }
        val gainMb = ((TARGET_LUFS - measured) * 100.0).toInt().coerceIn(-1500, 300)
        gains[mediaId] = 10.0.pow(gainMb / 2000.0).toFloat()
    }

    fun gainFor(mediaId: String?): Float =
        if (!enabled || mediaId == null) 1f else gains[mediaId] ?: 1f
}
