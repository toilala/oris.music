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

    // Last.fm runs on his own registered application: the key and secret come from
    // last.fm/api/account/create, and the session key only exists after he authorises Oris there.
    var lastFmEnabled by mutableStateOf(false)
    var lastFmApiKey by mutableStateOf("")
    var lastFmApiSecret by mutableStateOf("")
    var lastFmToken by mutableStateOf("")
    var lastFmSessionKey by mutableStateOf("")
    var lastFmUsername by mutableStateOf("")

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
        lastFmEnabled = p.getBoolean("lastfm_enabled", false)
        lastFmApiKey = p.getString("lastfm_api_key", "") ?: ""
        lastFmApiSecret = p.getString("lastfm_api_secret", "") ?: ""
        lastFmToken = p.getString("lastfm_token", "") ?: ""
        lastFmSessionKey = p.getString("lastfm_session_key", "") ?: ""
        lastFmUsername = p.getString("lastfm_username", "") ?: ""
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
            ?.putBoolean("lastfm_enabled", lastFmEnabled)
            ?.putString("lastfm_api_key", lastFmApiKey)
            ?.putString("lastfm_api_secret", lastFmApiSecret)
            ?.putString("lastfm_token", lastFmToken)
            ?.putString("lastfm_session_key", lastFmSessionKey)
            ?.putString("lastfm_username", lastFmUsername)
            ?.apply()
    }
}
