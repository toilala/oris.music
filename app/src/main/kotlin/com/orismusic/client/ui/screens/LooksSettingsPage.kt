package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.AppearanceSettings
import com.orismusic.client.settings.PlayerSettings
import org.json.JSONArray
import org.json.JSONObject

/**
 * A Look keeps the theme, colour and player settings together so the whole app
 * can switch style with one tap. Three presets ship with the app; your own saves
 * sit above them. Values are stored per preference file, typed with a prefix.
 */
private const val LOOKS_PREFS = "looks"
private val SNAPSHOT_FILES = listOf("appearance", "player_look")

private data class Look(val name: String, val builtin: Boolean, val data: Map<String, Map<String, String>>)

private fun presetLooks(): List<Look> = listOf(
    Look("Oris", true, mapOf("appearance" to mapOf(
        "theme" to "s:System", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Rose", "artwork_color" to "b:true", "hide_status" to "b:false"))),
    Look("Midnight", true, mapOf("appearance" to mapOf(
        "theme" to "s:Dark", "dynamic" to "b:false", "amoled" to "b:true", "adaptive" to "b:true",
        "mode" to "s:Solid", "accent" to "s:Violet", "artwork_color" to "b:true", "hide_status" to "b:true"))),
    Look("Brutalist", true, mapOf("appearance" to mapOf(
        "theme" to "s:Light", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:false",
        "mode" to "s:Solid", "accent" to "s:Amber", "artwork_color" to "b:false", "hide_status" to "b:false",
        "brutalist" to "b:true"))),
    Look("Paper", true, mapOf("appearance" to mapOf(
        "theme" to "s:Light", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Amber", "artwork_color" to "b:false", "hide_status" to "b:false"))),
)

private fun readSavedLooks(context: android.content.Context): List<Look> {
    val raw = context.getSharedPreferences(LOOKS_PREFS, android.content.Context.MODE_PRIVATE).getString("list", "[]") ?: "[]"
    val out = mutableListOf<Look>()
    runCatching {
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val data = mutableMapOf<String, Map<String, String>>()
            val filesObj = o.getJSONObject("data")
            filesObj.keys().forEach { file ->
                val values = filesObj.getJSONObject(file)
                val m = mutableMapOf<String, String>()
                values.keys().forEach { k -> m[k] = values.getString(k) }
                data[file] = m
            }
            out += Look(o.getString("name"), false, data)
        }
    }
    return out
}

private fun writeSavedLooks(context: android.content.Context, looks: List<Look>) {
    val arr = JSONArray()
    looks.filter { !it.builtin }.forEach { look ->
        val o = JSONObject()
        o.put("name", look.name)
        val filesObj = JSONObject()
        look.data.forEach { (file, values) ->
            val v = JSONObject()
            values.forEach { (k, value) -> v.put(k, value) }
            filesObj.put(file, v)
        }
        o.put("data", filesObj)
        arr.put(o)
    }
    context.getSharedPreferences(LOOKS_PREFS, android.content.Context.MODE_PRIVATE).edit().putString("list", arr.toString()).apply()
}

private fun snapshotCurrent(context: android.content.Context): Map<String, Map<String, String>> {
    val data = mutableMapOf<String, Map<String, String>>()
    SNAPSHOT_FILES.forEach { file ->
        val prefs = context.getSharedPreferences(file, android.content.Context.MODE_PRIVATE)
        val m = mutableMapOf<String, String>()
        prefs.all.forEach { (k, v) ->
            when (v) {
                is String -> m[k] = "s:$v"
                is Boolean -> m[k] = "b:$v"
                is Int -> m[k] = "i:$v"
                is Float -> m[k] = "f:$v"
                is Long -> m[k] = "l:$v"
            }
        }
        data[file] = m
    }
    return data
}

private fun applyLook(context: android.content.Context, look: Look) {
    look.data.forEach { (file, values) ->
        val editor = context.getSharedPreferences(file, android.content.Context.MODE_PRIVATE).edit()
        editor.clear()
        values.forEach { (k, raw) ->
            when (raw.substringBefore(":")) {
                "s" -> editor.putString(k, raw.substringAfter(":"))
                "b" -> editor.putBoolean(k, raw.substringAfter(":").toBoolean())
                "i" -> editor.putInt(k, raw.substringAfter(":").toInt())
                "f" -> editor.putFloat(k, raw.substringAfter(":").toFloat())
                "l" -> editor.putLong(k, raw.substringAfter(":").toLong())
            }
        }
        editor.apply()
    }
    AppearanceSettings.reload(context)
    PlayerSettings.reload(context)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LooksSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var saved by remember { mutableStateOf(readSavedLooks(context)) }
    var nameInput by remember { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    val looks = saved + presetLooks()
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Looks", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("A look keeps your theme, colours and player style together. Tap one to switch to it, or save your own below.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            looks.forEach { look ->
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text(look.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { applyLook(context, look); note = "Switched to " + look.name + "." }) { Text("Apply") }
                        if (!look.builtin) {
                            TextButton(onClick = {
                                val next = saved.filter { it.name != look.name }
                                saved = next
                                writeSavedLooks(context, next)
                            }) { Text("Delete") }
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                singleLine = true,
                placeholder = { Text("Name this look") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = {
                val name = nameInput.trim()
                if (name.isNotEmpty()) {
                    val next = saved.filter { it.name != name } + Look(name, false, snapshotCurrent(context))
                    saved = next
                    writeSavedLooks(context, next)
                    nameInput = ""
                    note = "Saved " + name + " from your current settings."
                }
            }) { Text("Save this look") }
            note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Spacer(Modifier.height(24.dp))
        }
    }
}
