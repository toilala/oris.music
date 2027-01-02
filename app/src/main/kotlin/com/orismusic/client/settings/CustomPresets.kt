package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

/** One saved look: a name and the whole set of values it was saved with. */
data class CustomPreset(val name: String, val values: CustomValues)

/**
 * The looks someone kept. A preset is the whole customization rather than a patch on it, so
 * applying one gives exactly what was saved - the same way their garage's saved looks do - and
 * the built-ins are the styles themselves, so the list always has something in it.
 */
object CustomPresets {
    private const val FILE = "oris_custom_presets"
    private const val KEY = "saved"

    private var context: Context? = null

    var saved by mutableStateOf<List<CustomPreset>>(emptyList())
        private set

    fun load(ctx: Context) {
        if (context != null) return
        context = ctx.applicationContext
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        saved = runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                CustomPreset(o.optString("name"), CustomSettings.decode(JSONObject(o.getString("values"))))
            }
        }.getOrElse { emptyList() }
    }

    /** Keeps [values] - the app's own by default - under [name], replacing a save of that name. */
    fun save(name: String, values: CustomValues = CustomSettings.values) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val preset = CustomPreset(clean, values)
        saved = saved.filterNot { it.name.equals(clean, ignoreCase = true) } + preset
        write()
    }

    fun apply(preset: CustomPreset) {
        CustomSettings.set { preset.values }
    }

    fun delete(name: String) {
        saved = saved.filterNot { it.name == name }
        write()
    }

    private fun write() {
        val array = JSONArray()
        saved.forEach { preset ->
            array.put(
                JSONObject().apply {
                    put("name", preset.name)
                    put("values", CustomSettings.encode(preset.values).toString())
                },
            )
        }
        context?.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY, array.toString())?.apply()
    }
}
