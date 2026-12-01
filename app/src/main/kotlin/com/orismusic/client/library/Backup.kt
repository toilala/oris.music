package com.orismusic.client.library

import android.content.Context
import android.net.Uri
import com.orismusic.client.utils.dataStore
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Single-file backup of the library and settings, as one JSON document the user keeps.
 * Preferences are dumped with their types so a restore rebuilds them exactly; the queue
 * snapshot rides along as a file. Downloads and cached artwork stay out on purpose.
 * Restored values apply in full after an app restart, which the restore flow says.
 */
object Backup {
    private const val FORMAT = 1

    // User state only. Device-bound config (stream extraction, downloads registry) stays out.
    private val PREFS = listOf(
        "oris-library",
        "player_look",
        "playback_behavior",
        "appearance",
        "home",
        "motion",
        "navigation",
        "lyrics_sources",
        "lyrics_timing",
        "oris-filters",
        "oris-eq",
        "oris-search",
        "oris_first_run",
        "scrobbling",
    )

    private val FILES = listOf("queue_snapshot.json")

    suspend fun build(context: Context): JSONObject = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val root = JSONObject()
            .put("app", "oris.music")
            .put("format", FORMAT)
            .put("createdAt", System.currentTimeMillis())

        val prefsOut = JSONObject()
        PREFS.forEach { name ->
            val all = app.getSharedPreferences(name, Context.MODE_PRIVATE).all
            if (all.isEmpty()) return@forEach
            val entries = JSONObject()
            all.forEach { (key, value) ->
                when (value) {
                    is Boolean -> entries.put(key, JSONObject().put("type", "boolean").put("value", value))
                    is Int -> entries.put(key, JSONObject().put("type", "int").put("value", value))
                    is Long -> entries.put(key, JSONObject().put("type", "long").put("value", value))
                    is Float -> entries.put(key, JSONObject().put("type", "float").put("value", value.toDouble()))
                    is String -> entries.put(key, JSONObject().put("type", "string").put("value", value))
                    is Set<*> -> {
                        val arr = JSONArray()
                        value.filterIsInstance<String>().forEach { arr.put(it) }
                        entries.put(key, JSONObject().put("type", "stringset").put("value", arr))
                    }
                }
            }
            if (entries.length() > 0) prefsOut.put(name, entries)
        }
        root.put("sharedPrefs", prefsOut)

        val dsOut = JSONObject()
        runCatching {
            val snapshot = app.dataStore.data.first()
            snapshot.asMap().forEach { (key, value) ->
                when (value) {
                    is Boolean -> dsOut.put(key.name, JSONObject().put("type", "boolean").put("value", value))
                    is Int -> dsOut.put(key.name, JSONObject().put("type", "int").put("value", value))
                    is Long -> dsOut.put(key.name, JSONObject().put("type", "long").put("value", value))
                    is Float -> dsOut.put(key.name, JSONObject().put("type", "float").put("value", value.toDouble()))
                    is Double -> dsOut.put(key.name, JSONObject().put("type", "double").put("value", value))
                    is String -> dsOut.put(key.name, JSONObject().put("type", "string").put("value", value))
                    is Set<*> -> {
                        val arr = JSONArray()
                        value.filterIsInstance<String>().forEach { arr.put(it) }
                        dsOut.put(key.name, JSONObject().put("type", "stringset").put("value", arr))
                    }
                }
            }
        }
        if (dsOut.length() > 0) root.put("datastore", dsOut)

        val filesOut = JSONObject()
        FILES.forEach { name ->
            val f = File(app.filesDir, name)
            if (f.exists()) runCatching { filesOut.put(name, f.readText()) }
        }
        if (filesOut.length() > 0) root.put("files", filesOut)

        root
    }

    suspend fun write(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                out.write(build(context).toString(2).toByteArray(Charsets.UTF_8))
            } != null
        }.getOrDefault(false)
    }

    /** Applies a backup. Returns a short human summary, or throws on an unreadable file. */
    suspend fun restore(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: throw IllegalArgumentException("The file could not be opened.")
        val root = runCatching { JSONObject(text) }.getOrElse { throw IllegalArgumentException("This file is not an Oris backup.") }
        if (root.optInt("format", -1) != FORMAT) throw IllegalArgumentException("This backup version is not supported.")

        val app = context.applicationContext
        var prefCount = 0
        val prefsIn = root.optJSONObject("sharedPrefs") ?: JSONObject()
        prefsIn.keys().forEach { name ->
            val entries = prefsIn.getJSONObject(name)
            val edit = app.getSharedPreferences(name, Context.MODE_PRIVATE).edit()
            edit.clear()
            entries.keys().forEach { key ->
                val e = entries.getJSONObject(key)
                when (e.getString("type")) {
                    "boolean" -> edit.putBoolean(key, e.getBoolean("value"))
                    "int" -> edit.putInt(key, e.getInt("value"))
                    "long" -> edit.putLong(key, e.getLong("value"))
                    "float" -> edit.putFloat(key, e.getDouble("value").toFloat())
                    "string" -> edit.putString(key, e.getString("value"))
                    "stringset" -> {
                        val arr = e.getJSONArray("value")
                        edit.putStringSet(key, (0 until arr.length()).map { arr.getString(it) }.toSet())
                    }
                }
                prefCount++
            }
            edit.apply()
        }

        var dsCount = 0
        val dsIn = root.optJSONObject("datastore")
        if (dsIn != null) {
            app.dataStore.edit { prefs ->
                prefs.clear()
                dsIn.keys().forEach { key ->
                    val e = dsIn.getJSONObject(key)
                    when (e.getString("type")) {
                        "boolean" -> prefs[androidx.datastore.preferences.core.booleanPreferencesKey(key)] = e.getBoolean("value")
                        "int" -> prefs[androidx.datastore.preferences.core.intPreferencesKey(key)] = e.getInt("value")
                        "long" -> prefs[androidx.datastore.preferences.core.longPreferencesKey(key)] = e.getLong("value")
                        "float" -> prefs[androidx.datastore.preferences.core.floatPreferencesKey(key)] = e.getDouble("value").toFloat()
                        "double" -> prefs[androidx.datastore.preferences.core.doublePreferencesKey(key)] = e.getDouble("value")
                        "string" -> prefs[androidx.datastore.preferences.core.stringPreferencesKey(key)] = e.getString("value")
                        "stringset" -> {
                            val arr = e.getJSONArray("value")
                            prefs[androidx.datastore.preferences.core.stringSetPreferencesKey(key)] =
                                (0 until arr.length()).map { arr.getString(it) }.toSet()
                        }
                    }
                    dsCount++
                }
            }
        }

        var fileCount = 0
        val filesIn = root.optJSONObject("files")
        if (filesIn != null) {
            filesIn.keys().forEach { name ->
                if (name in FILES) {
                    runCatching {
                        File(app.filesDir, name).writeText(filesIn.getString(name))
                        fileCount++
                    }
                }
            }
        }

        "Restored $prefCount settings, $dsCount preferences and $fileCount files."
    }
}
