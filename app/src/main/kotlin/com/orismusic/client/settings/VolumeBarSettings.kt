package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** How heavy the volume fader's track is drawn. Regular is the seek bar's own 5dp. */
enum class VolumeBarWeight(val label: String) { Thin("Thin"), Regular("Regular"), Bold("Bold") }

/** How large the fader's thumb is drawn. Regular is the seek bar's own 5dp by 22dp bar. */
enum class VolumeBarThumb(val label: String) { None("None"), Small("Small"), Regular("Regular"), Large("Large") }

/**
 * The volume fader's own look. The defaults are the seek bar's own thickness and thumb, so the
 * two controls read as one family until he changes something here on purpose.
 */
object VolumeBarSettings {
    private var store: android.content.SharedPreferences? = null

    var weight by mutableStateOf(VolumeBarWeight.Regular)
    var thumb by mutableStateOf(VolumeBarThumb.None)
    var percent by mutableStateOf(true)
    var haptic by mutableStateOf(true)

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("volume_bar", Context.MODE_PRIVATE)
        store = p
        weight = enumValues<VolumeBarWeight>().firstOrNull { it.name == p.getString("weight", "") } ?: VolumeBarWeight.Regular
        thumb = enumValues<VolumeBarThumb>().firstOrNull { it.name == p.getString("thumb", "") } ?: VolumeBarThumb.None
        percent = p.getBoolean("percent", true)
        haptic = p.getBoolean("haptic", true)
    }

    fun save() {
        store?.edit()
            ?.putString("weight", weight.name)
            ?.putString("thumb", thumb.name)
            ?.putBoolean("percent", percent)
            ?.putBoolean("haptic", haptic)
            ?.apply()
    }
}
