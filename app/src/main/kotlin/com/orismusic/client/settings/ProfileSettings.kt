package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The name shown on the profile page and in greetings. Kept on the phone only. */
object ProfileSettings {
    private var store: android.content.SharedPreferences? = null

    var name by mutableStateOf("")
        private set

    fun init(context: Context) {
        if (store != null) return
        val prefs = context.applicationContext.getSharedPreferences("profile", Context.MODE_PRIVATE)
        store = prefs
        name = prefs.getString("name", "").orEmpty()
    }

    fun rename(value: String) {
        name = value.trim().take(24)
        store?.edit()?.putString("name", name)?.apply()
    }

    /** What to call the listener: their name, or a plain default. */
    val display: String get() = name.ifBlank { "Listener" }
}
