package com.orismusic.client.ui.screens

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.clip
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

// A look is a whole language, not a colourway: two of these are the same app in different
// colours, and listing those beside a language made the list read as three of one thing.
private fun presetLooks(): List<Look> = listOf(
    Look("Oris", true, mapOf("appearance" to mapOf(
        "theme" to "s:System", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Rose", "artwork_color" to "b:true", "hide_status" to "b:false"))),
    Look("Brutalist", true, mapOf("appearance" to mapOf(
        "theme" to "s:Light", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:false",
        "mode" to "s:Solid", "accent" to "s:Amber", "artwork_color" to "b:false", "hide_status" to "b:false",
        "brutalist" to "b:true"))),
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
            val lookPage = com.orismusic.client.settings.AppearanceSettings.brutalist
            Text("A look keeps your theme, colours and player style together. Tap one to switch to it, or save your own below.",
                style = MaterialTheme.typography.bodySmall,
                color = if (lookPage) androidx.compose.ui.graphics.Color(0xFF565350) else MaterialTheme.colorScheme.onSurfaceVariant,
                fontFamily = if (lookPage) androidx.compose.ui.text.font.FontFamily.Monospace else null)
            // Every look is shown as a picture of the app in it, and tapping the picture switches
            // to it at once: there is no Apply to press and nothing to imagine.
            looks.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { look ->
                        Column(Modifier.weight(1f)) {
                            LookTile(
                                look = look,
                                selected = false,
                                onClick = { applyLook(context, look); note = "Switched to " + look.name + "." },
                            )
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Text(
                                    if (lookPage) look.name.uppercase() else look.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (lookPage) androidx.compose.ui.graphics.Color(0xFF101010) else MaterialTheme.colorScheme.onSurface,
                                    fontFamily = if (lookPage) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                                    fontWeight = if (lookPage) androidx.compose.ui.text.font.FontWeight.Bold else null,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!look.builtin) {
                                    TextButton(onClick = {
                                        val next = saved.filter { it.name != look.name }
                                        saved = next
                                        writeSavedLooks(context, next)
                                    }) {
                                        Text(
                                            if (lookPage) "DELETE" else "Delete",
                                            color = if (lookPage) androidx.compose.ui.graphics.Color(0xFFE8452B) else MaterialTheme.colorScheme.primary,
                                            fontFamily = if (lookPage) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                                            fontSize = if (lookPage) 10.5.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                                            letterSpacing = if (lookPage) 1.6.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it },
                singleLine = true,
                placeholder = { Text("Name this look") },
                shape = if (lookPage) androidx.compose.ui.graphics.RectangleShape else androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                colors = if (lookPage) androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                    cursorColor = androidx.compose.ui.graphics.Color(0xFFE8452B),
                ) else androidx.compose.material3.OutlinedTextFieldDefaults.colors(),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(shape = if (lookPage) androidx.compose.ui.graphics.RectangleShape else androidx.compose.foundation.shape.CircleShape, onClick = {
                val name = nameInput.trim()
                if (name.isNotEmpty()) {
                    val next = saved.filter { it.name != name } + Look(name, false, snapshotCurrent(context))
                    saved = next
                    writeSavedLooks(context, next)
                    nameInput = ""
                    note = "Saved " + name + " from your current settings."
                }
            }) {
                Text(
                    if (lookPage) "SAVE THIS LOOK" else "Save this look",
                    fontFamily = if (lookPage) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                    fontSize = if (lookPage) 11.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                    letterSpacing = if (lookPage) 1.6.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                )
            }
            note?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (lookPage) androidx.compose.ui.graphics.Color(0xFF565350) else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontFamily = if (lookPage) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** A look drawn as a picture of its own Home: the default one with its chips, its cards and its
 *  colour, the second language with its rules, its numbers and its red. Two looks that would look
 *  different on the phone have to look different here, or the picture is a lie. */
@Composable
private fun LookTile(look: Look, selected: Boolean, onClick: () -> Unit) {
    val appearance = look.data["appearance"].orEmpty()
    val dark = appearance["theme"] == "s:Dark"
    val brutalist = appearance["brutalist"] == "b:true"
    val accentName = appearance["accent"]?.removePrefix("s:")
    val seed = com.orismusic.client.settings.AccentSeed.entries.firstOrNull { it.label == accentName }
    val accent = when {
        brutalist -> androidx.compose.ui.graphics.Color(0xFFE8452B)
        seed == null -> androidx.compose.ui.graphics.Color(0xFF9A8F86)
        dark -> seed.accent
        else -> seed.lightAccent
    }
    val paper = when {
        brutalist -> androidx.compose.ui.graphics.Color(0xFFF7F4EE)
        dark -> androidx.compose.ui.graphics.Color(0xFF121114)
        else -> androidx.compose.ui.graphics.Color(0xFFF7F4F1)
    }
    val ink = if (dark && !brutalist) androidx.compose.ui.graphics.Color(0xFFF2EFE9) else androidx.compose.ui.graphics.Color(0xFF101010)
    // Both previews take the same box, so the two pictures sit level with each other whatever
    // their own Home happens to need.
    Column(
        Modifier.fillMaxWidth()
            .height(178.dp)
            .clickable(onClick = onClick)
            .background(paper)
            .border(1.dp, if (selected) accent else ink.copy(alpha = 0.2f))
            .padding(10.dp),
    ) {
        if (brutalist) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("ORIS", color = ink, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 6.sp, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(5.dp).background(accent))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "HOME",
                color = ink,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontSize = 17.sp,
                letterSpacing = (-0.5).sp,
            )
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.7f)))
            Spacer(Modifier.height(5.dp))
            repeat(2) {
                Box(Modifier.fillMaxWidth(0.8f).height(3.dp).background(ink.copy(alpha = 0.35f)))
                Spacer(Modifier.height(5.dp))
            }
            Spacer(Modifier.height(4.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                listOf("01", "02", "03").forEachIndexed { i, n ->
                    Text(
                        n,
                        color = if (i == 0) accent else ink.copy(alpha = 0.6f),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 7.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            return@Column
        }
        // The default look: a wordmark and an avatar, a row of chips, mood cards in its colour,
        // square covers on the shelf, and the mini player floating over the bottom.
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Oris", color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 9.sp)
            Spacer(Modifier.weight(1f))
            Box(Modifier.size(9.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent.copy(alpha = 0.55f)))
        }
        Spacer(Modifier.height(5.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Box(Modifier.width(26.dp).height(9.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(ink.copy(alpha = 0.10f)))
            Box(Modifier.width(20.dp).height(9.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(ink.copy(alpha = 0.10f)))
            Box(Modifier.width(24.dp).height(9.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(ink.copy(alpha = 0.10f)))
        }
        Spacer(Modifier.height(6.dp))
        Text("Moods & genres", color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 6.sp)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).height(26.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp)).background(ink.copy(alpha = 0.07f)))
            Box(Modifier.weight(1f).height(26.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp)).background(accent.copy(alpha = 0.35f)))
        }
        Spacer(Modifier.height(6.dp))
        Text("Quick picks", color = ink, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 6.sp)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Box(Modifier.weight(1f).height(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(accent.copy(alpha = 0.55f)))
            Box(Modifier.weight(1f).height(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(4.dp)).background(ink.copy(alpha = 0.18f)))
        }
        Spacer(Modifier.height(7.dp))
        Row(
            Modifier.fillMaxWidth().height(13.dp)
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(7.dp))
                .background(ink.copy(alpha = 0.10f))
                .padding(horizontal = 4.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent))
            Spacer(Modifier.width(4.dp))
            Box(Modifier.weight(1f).height(2.dp).background(ink.copy(alpha = 0.35f)))
            Spacer(Modifier.width(4.dp))
            Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink.copy(alpha = 0.45f)))
        }
    }
}
