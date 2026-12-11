package com.orismusic.client.constants

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.media3.common.Player

enum class AudioQuality {
    AUTO,
    LOW,
    MEDIUM,
    HIGH,
    LOSSLESS,
    HI_RES_LOSSLESS,
    DOLBY_ATMOS;

    val permitsHigh: Boolean
        get() = this != LOW && this != MEDIUM

    val maxKbps: Int
        get() = when (this) {
            LOW -> 64
            MEDIUM -> 128
            HIGH -> 256
            LOSSLESS -> 1411
            HI_RES_LOSSLESS -> 9216
            DOLBY_ATMOS -> 768
            AUTO -> Int.MAX_VALUE
        }

    companion object {
        fun fromString(value: String?): AudioQuality {
            return value?.let { AudioQuality.entries.find { it.name == value } } ?: AUTO
        }
    }
}

// Audio focus and behavior
val MixWithOtherAppsKey = booleanPreferencesKey("mixWithOtherApps")
val ResumeOnBluetoothConnectKey = booleanPreferencesKey("resumeOnBluetoothConnect")

// Queue preferences
val RememberShuffleAndRepeatKey = booleanPreferencesKey("rememberShuffleAndRepeat")
val ShuffleModeKey = booleanPreferencesKey("shuffleMode")
val RepeatModeKey = intPreferencesKey("repeatMode")

// Audio normalization
val AudioNormalizationKey = booleanPreferencesKey("audioNormalization")

const val TransportFadeDefaultSeconds = 2f
const val TransportFadeMinSeconds = 0.5f
const val TransportFadeMaxSeconds = 10f

enum class TransportEffect(val label: String) {
    OFF("None"),
    ECHO("Echo"),
    REWIND("Rewind"),
    TAPE_STOP("Tape stop"),
    FAR_AWAY("Fade to far"),
    REVERB("Reverb wash"),
    FILTER("Filter sweep"),
}

// Skip blend
const val SkipBlendAheadMax = 4

enum class DownloadQuality(val title: String, val description: String) {
    HIGH("High", "The best YouTube has: ~160 kbps Opus"),
    MEDIUM("Medium", "Around 128 kbps, half the space"),
    LOW("Low", "The smallest files, ~50–70 kbps"),
}

// Default values
const val DEFAULT_PLAYER_VOLUME = 1f
const val DEFAULT_REPEAT_MODE = Player.REPEAT_MODE_OFF
const val DEFAULT_SCRUBBLE_DELAY_PERCENT = 0.5f
const val DEFAULT_SCRUBBLE_DELAY_SECONDS = 30
const val DEFAULT_SCRUBBLE_MIN_SONG_DURATION = 30
const val DEFAULT_AUDIO_QUALITY = "AUTO"
const val DEFAULT_IP_VERSION = "AUTO"