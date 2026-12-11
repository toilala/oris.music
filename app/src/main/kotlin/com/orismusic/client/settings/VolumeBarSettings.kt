package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The volume fader's settings. It is the seek bar's sibling now, so its thickness and thumb are
 * not choices any more; what is left is whether the steps are felt under the finger.
 */
object VolumeBarSettings {
    private var store: android.content.SharedPreferences? = null

    var haptic by mutableStateOf(true)

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("volume_bar", Context.MODE_PRIVATE)
        store = p
        haptic = p.getBoolean("haptic", true)
    }

    fun save() {
        store?.edit()
            ?.putBoolean("haptic", haptic)
            ?.apply()
    }
}
