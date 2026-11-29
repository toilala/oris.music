package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class MotionSpeed(val label: String, val factor: Float) {
    Snappy("Snappy", 0.75f), Standard("Standard", 1f), Relaxed("Relaxed", 1.4f)
}

enum class PlayerFeel(val label: String) { Smooth("Smooth"), Springy("Springy") }

/** How fast and how bouncy the app moves. Defaults match the original feel exactly. */
object MotionSettings {
    private var store: android.content.SharedPreferences? = null

    var speed by mutableStateOf(MotionSpeed.Standard)
    var playerFeel by mutableStateOf(PlayerFeel.Smooth)
    var miniGestures by mutableStateOf(true)

    fun init(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("motion", Context.MODE_PRIVATE)
        store = prefs
        speed = MotionSpeed.entries.firstOrNull { it.name == prefs.getString("speed", "") } ?: MotionSpeed.Standard
        playerFeel = PlayerFeel.entries.firstOrNull { it.name == prefs.getString("player_feel", "") } ?: PlayerFeel.Smooth
        miniGestures = prefs.getBoolean("mini_gestures", true)
    }

    fun save() {
        store?.edit()
            ?.putString("speed", speed.name)
            ?.putString("player_feel", playerFeel.name)
            ?.putBoolean("mini_gestures", miniGestures)
            ?.apply()
    }

    fun reset() {
        speed = MotionSpeed.Standard; playerFeel = PlayerFeel.Smooth; miniGestures = true
        save()
    }
}
