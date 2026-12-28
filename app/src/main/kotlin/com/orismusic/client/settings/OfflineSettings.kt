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
        offlineOnly = prefs.getBoolean("offline_only", false)
        storageCapMb = prefs.getInt("storage_cap_mb", 0)
    }

    fun updateAutoSaveLiked(on: Boolean) {
        autoSaveLiked = on
        store?.edit()?.putBoolean("auto_save_liked", on)?.apply()
    }

    /**
     * When on, the app plays only what is already on the phone and refuses to reach the network for
     * playback, so a saved library keeps working with no connection and nothing else starts.
     */
    var offlineOnly by mutableStateOf(false)
        private set

    /** The most the saved songs may take on disk, in MB. Zero means no limit. */
    var storageCapMb by mutableStateOf(0)
        private set

    fun updateOfflineOnly(on: Boolean) {
        offlineOnly = on
        store?.edit()?.putBoolean("offline_only", on)?.apply()
    }

    fun updateStorageCapMb(mb: Int) {
        storageCapMb = mb.coerceAtLeast(0)
        store?.edit()?.putInt("storage_cap_mb", storageCapMb)?.apply()
    }
}
