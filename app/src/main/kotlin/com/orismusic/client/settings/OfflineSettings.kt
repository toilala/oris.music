package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Switches for saving songs on the phone. */
object OfflineSettings {
    private var store: android.content.SharedPreferences? = null

    /** When on, liking a song also saves it for offline. */
    var autoSaveLiked by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("offline", Context.MODE_PRIVATE)
        store = prefs
        autoSaveLiked = prefs.getBoolean("auto_save_liked", false)
    }

    fun updateAutoSaveLiked(on: Boolean) {
        autoSaveLiked = on
        store?.edit()?.putBoolean("auto_save_liked", on)?.apply()
    }
}
