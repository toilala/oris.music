package com.orismusic.client.scrobble

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Listen scrobbling options. Compose state, saved in their own preferences file, same
 * pattern as PlayerSettings.
 */
object ScrobbleSettings {
    private var store: android.content.SharedPreferences? = null

    var enabled by mutableStateOf(false)
    var token by mutableStateOf("")
    var username by mutableStateOf("")
    var useNowPlaying by mutableStateOf(true)
    var apiRoot by mutableStateOf("")
    var minDurationSeconds by mutableStateOf(30)
    var delayPercent by mutableStateOf(0.5f)
    var maxDelaySeconds by mutableStateOf(180)

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("scrobbling", Context.MODE_PRIVATE)
        store = p
        enabled = p.getBoolean("enabled", false)
        token = p.getString("token", "") ?: ""
        username = p.getString("username", "") ?: ""
        useNowPlaying = p.getBoolean("use_now_playing", true)
        apiRoot = p.getString("api_root", "") ?: ""
        minDurationSeconds = p.getInt("min_duration_seconds", 30)
        delayPercent = p.getFloat("delay_percent", 0.5f)
        maxDelaySeconds = p.getInt("max_delay_seconds", 180)
    }

    fun save() {
        store?.edit()
            ?.putBoolean("enabled", enabled)
            ?.putString("token", token)
            ?.putString("username", username)
            ?.putBoolean("use_now_playing", useNowPlaying)
            ?.putString("api_root", apiRoot)
            ?.putInt("min_duration_seconds", minDurationSeconds)
            ?.putFloat("delay_percent", delayPercent)
            ?.putInt("max_delay_seconds", maxDelaySeconds)
            ?.apply()
    }
}
