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
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.wrapContentHeight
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
    Look("Default", true, mapOf("appearance" to mapOf(
        "look" to "s:Default",
        "theme" to "s:System", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Rose", "artwork_color" to "b:true", "hide_status" to "b:false"))),
    Look("Material You", true, mapOf("appearance" to mapOf(
        "look" to "s:MaterialYou",
        "theme" to "s:System", "dynamic" to "b:true", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Rose", "artwork_color" to "b:true", "hide_status" to "b:false"))),
    Look("Liquid Glass", true, mapOf("appearance" to mapOf(
        "look" to "s:LiquidGlass",
        "theme" to "s:System", "dynamic" to "b:false", "amoled" to "b:false", "adaptive" to "b:true",
        "mode" to "s:Gradient", "accent" to "s:Rose", "artwork_color" to "b:true", "hide_status" to "b:false"))),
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
            // One look to a row, each drawn at the size of a phone screen rather than a postage
            // stamp: a picture you can read is the only picture worth showing.
            looks.forEach { look ->
                LookTile(
                    look = look,
                    selected = false,
                    onClick = { applyLook(context, look); note = "Switched to " + look.name + "." },
                    // A saved look carries its own Delete, on the picture's own label band, so the
                    // name and the way to remove it travel with the picture instead of sitting
                    // somewhere below the fold.
                    onDelete = if (look.builtin) null else ({
                        val next = saved.filter { it.name != look.name }
                        saved = next
                        writeSavedLooks(context, next)
                    }),
                )
                Spacer(Modifier.height(14.dp))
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
                    cursorColor = androidx.compose.ui.graphics.Color(0xFFC6321B),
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

/** A look drawn as a picture of its own Home, at the size of a phone screen rather than a
 *  postage stamp: the default one with its wordmark, its chips, its mood cards and its cover
 *  shelf; the second language with its rules, its numbers and its red. Two looks that would look
 *  different on the phone have to look different here, or the picture is a lie. Words that are
 *  part of the app's own furniture are drawn as words; a song's title is drawn as a bar, because
 *  a preview has no song and inventing one would be the lie. */
@Composable
private fun LookTile(look: Look, selected: Boolean, onClick: () -> Unit, onDelete: (() -> Unit)? = null) {
    val appearance = look.data["appearance"].orEmpty()
    val dark = appearance["theme"] == "s:Dark"
    val brutalist = appearance["brutalist"] == "b:true"
    val accentName = appearance["accent"]?.removePrefix("s:")
    val seed = com.orismusic.client.settings.AccentSeed.entries.firstOrNull { it.label == accentName }
    // The preview has to be the look it is selling. Three tiles that draw the same picture tell the
    // listener nothing on the one page whose whole job is to show the difference, so the paper, the
    // accent and the ink come from the look itself.
    val kind = appearance["look"]?.removePrefix("s:") ?: "Default"
    val accent = when {
        kind == "MaterialYou" -> androidx.compose.ui.graphics.Color(0xFF6750A4)
        kind == "LiquidGlass" -> androidx.compose.ui.graphics.Color(0xFF9EC5FF)
        brutalist -> androidx.compose.ui.graphics.Color(0xFFC6321B)
        seed == null -> androidx.compose.ui.graphics.Color(0xFF9A8F86)
        dark -> seed.accent
        else -> seed.lightAccent
    }
    val paper = when {
        kind == "MaterialYou" -> androidx.compose.ui.graphics.Color(0xFFF3EDF7)
        kind == "LiquidGlass" -> androidx.compose.ui.graphics.Color(0xFF11141B)
        brutalist -> androidx.compose.ui.graphics.Color(0xFFF7F4EE)
        dark -> androidx.compose.ui.graphics.Color(0xFF121114)
        else -> androidx.compose.ui.graphics.Color(0xFFF7F4F1)
    }
    val ink = when {
        kind == "LiquidGlass" -> androidx.compose.ui.graphics.Color(0xFFF3F6FC)
        kind == "MaterialYou" -> androidx.compose.ui.graphics.Color(0xFF1D1B20)
        dark && !brutalist -> androidx.compose.ui.graphics.Color(0xFFF2EFE9)
        else -> androidx.compose.ui.graphics.Color(0xFF101010)
    }
    val soft = ink.copy(alpha = 0.55f)
    val mono = androidx.compose.ui.text.font.FontFamily.Monospace
    val bold = androidx.compose.ui.text.font.FontWeight.Bold
    val black = androidx.compose.ui.text.font.FontWeight.Black
    val band = 34.dp
    // Measured on the first layout pass, kept here rather than inside the box so the fitted
    // scale survives the box being re-laid out.
    var drawnH by remember { mutableStateOf(0) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().height(360.dp).clickable(onClick = onClick).background(
            if (kind == "LiquidGlass") androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(
                    androidx.compose.ui.graphics.Color(0xFF2B3A55),
                    androidx.compose.ui.graphics.Color(0xFF11141B),
                ),
            ) else androidx.compose.ui.graphics.Brush.verticalGradient(listOf(paper, paper)),
        )
            .border(1.dp, if (selected) accent else ink.copy(alpha = 0.16f)),
    ) {
        // The whole picture, fitted to the box. Nothing here scrolls and nothing is cut off: a
        // preview that is sliced through the middle of the mini player reads as broken, and a
        // preview you have to scroll is not a preview. Each look is drawn at the box's own width
        // and, when it comes out taller than the room above the name band, shrunk by the one
        // factor that puts all of it in the box, centred, on the look's own paper.
        val pictureH = maxHeight - band
        val fit = if (drawnH > 0) {
            val drawn = with(density) { drawnH.toDp() }
            if (drawn > pictureH) (pictureH / drawn) else 1f
        } else 1f
        Box(
            Modifier.fillMaxWidth().height(pictureH).clipToBounds(),
            contentAlignment = androidx.compose.ui.Alignment.TopCenter,
        ) {
        Column(
            Modifier.fillMaxWidth()
                .wrapContentHeight(androidx.compose.ui.Alignment.Top, unbounded = true)
                .onSizeChanged { drawnH = it.height }
                .graphicsLayer {
                    scaleX = fit
                    scaleY = fit
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                }
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            if (brutalist) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("ORIS", color = ink, fontFamily = mono, fontWeight = bold, fontSize = 10.sp, letterSpacing = 2.sp)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(9.dp).background(accent))
                }
                Spacer(Modifier.height(12.dp))
                Text("HOME", color = ink, fontWeight = black, fontSize = 26.sp, letterSpacing = (-1).sp)
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
                Spacer(Modifier.height(10.dp))
                repeat(2) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Box(Modifier.fillMaxWidth(0.66f).height(9.dp).background(ink.copy(alpha = 0.82f)))
                            Spacer(Modifier.height(5.dp))
                            Box(Modifier.fillMaxWidth(0.42f).height(6.dp).background(ink.copy(alpha = 0.28f)))
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(ink.copy(alpha = 0.35f)))
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    listOf("01", "02", "03").forEachIndexed { i, n ->
                        Text(
                            n,
                            color = if (i == 0) accent else ink.copy(alpha = 0.6f),
                            fontFamily = mono,
                            fontWeight = if (i == 0) bold else null,
                            fontSize = if (i == 0) 16.sp else 12.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
                Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("NOW", color = accent, fontFamily = mono, fontWeight = bold, fontSize = 8.sp, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth(0.72f).height(9.dp).background(ink.copy(alpha = 0.82f)))
                    }
                    Text("PLAY", color = accent, fontFamily = mono, fontWeight = bold, fontSize = 9.sp, letterSpacing = 1.5.sp)
                }
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    listOf("HOME", "SEARCH", "LIBRARY").forEachIndexed { i, n ->
                        Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            Text(
                                String.format("%02d", i + 1),
                                color = if (i == 0) accent else ink,
                                fontFamily = mono,
                                fontWeight = if (i == 0) bold else null,
                                fontSize = 11.sp,
                            )
                            Text(n, color = if (i == 0) ink else soft, fontFamily = mono, fontSize = 7.sp, letterSpacing = 0.5.sp)
                        }
                    }
                }
                return@Column
            }
            // The default look: the wordmark and the avatar, the chips, the mood cards in its own
            // colour, the cover shelf, the two-column list, the mini player and the dock.
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Oris", color = ink, fontWeight = bold, fontSize = 15.sp)
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent.copy(alpha = 0.45f)))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Moods & genres", "Podcasts", "Energize").forEach { label ->
                    Box(
                        Modifier.height(24.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                            .background(ink.copy(alpha = 0.07f)).padding(horizontal = 9.dp),
                        contentAlignment = androidx.compose.ui.Alignment.Center,
                    ) { Text(label, color = soft, fontSize = 8.sp) }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Moods & genres", color = ink, fontWeight = bold, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.weight(1f).height(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(ink.copy(alpha = 0.06f)),
                    contentAlignment = androidx.compose.ui.Alignment.BottomStart,
                ) { Text("Chill", color = ink, fontSize = 10.sp, fontWeight = bold, modifier = Modifier.padding(8.dp)) }
                Box(
                    Modifier.weight(1f).height(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.34f)),
                    contentAlignment = androidx.compose.ui.Alignment.BottomStart,
                ) { Text("Christmas", color = ink, fontSize = 10.sp, fontWeight = bold, modifier = Modifier.padding(8.dp)) }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Quick picks", color = ink, fontWeight = bold, fontSize = 13.sp)
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(22.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink.copy(alpha = 0.10f)),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) { Box(Modifier.size(7.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink.copy(alpha = 0.55f))) }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(accent.copy(alpha = 0.62f), ink.copy(alpha = 0.20f), accent.copy(alpha = 0.30f)).forEach { tint ->
                    Box(
                        Modifier.weight(1f).height(46.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(tint, ink.copy(alpha = 0.10f)))),
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(2) { col ->
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        repeat(1) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(22.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                                        .background(if (col == 0) accent.copy(alpha = 0.45f) else ink.copy(alpha = 0.16f)),
                                )
                                Spacer(Modifier.width(7.dp))
                                Column(Modifier.weight(1f)) {
                                    Box(Modifier.fillMaxWidth(0.9f).height(7.dp).background(ink.copy(alpha = 0.72f)))
                                    Spacer(Modifier.height(4.dp))
                                    Box(Modifier.fillMaxWidth(0.6f).height(5.dp).background(ink.copy(alpha = 0.26f)))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // The mini player, then the floating dock, in the shapes the app draws them.
            Row(
                Modifier.fillMaxWidth().height(30.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                    .background(ink.copy(alpha = 0.10f)).padding(horizontal = 7.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Box(Modifier.size(18.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(accent.copy(alpha = 0.6f)))
                Spacer(Modifier.width(7.dp))
                Column(Modifier.weight(1f)) {
                    Box(Modifier.fillMaxWidth(0.55f).height(6.dp).background(ink.copy(alpha = 0.6f)))
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.fillMaxWidth(0.34f).height(4.dp).background(ink.copy(alpha = 0.28f)))
                }
                Box(Modifier.size(9.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink.copy(alpha = 0.65f)))
                Spacer(Modifier.width(10.dp))
                Box(Modifier.size(9.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp)).background(ink.copy(alpha = 0.45f)))
            }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.align(androidx.compose.ui.Alignment.CenterHorizontally).height(30.dp)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(15.dp))
                    .background(ink.copy(alpha = 0.08f)).padding(horizontal = 14.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(Modifier.size(12.dp).clip(androidx.compose.foundation.shape.CircleShape).background(accent))
                Box(Modifier.size(11.dp).clip(androidx.compose.foundation.shape.CircleShape).background(ink.copy(alpha = 0.35f)))
                Box(Modifier.size(11.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(3.dp)).background(ink.copy(alpha = 0.35f)))
            }
        }
        }
        // The name rides on the picture's own foot band, so it is at the same place in both
        // pictures and never below the fold, whatever the page is doing.
        Row(
            Modifier.align(androidx.compose.ui.Alignment.BottomStart).fillMaxWidth().height(band).background(paper)
                .padding(horizontal = 16.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            Text(
                look.name,
                color = ink,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontFamily = if (brutalist) mono else null,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f),
            )
            onDelete?.let { remove ->
                Text(
                    "DELETE",
                    color = accent,
                    fontFamily = mono,
                    fontSize = 10.sp,
                    letterSpacing = 1.5.sp,
                    modifier = Modifier.clickable { remove() },
                )
            }
        }
    }
}
