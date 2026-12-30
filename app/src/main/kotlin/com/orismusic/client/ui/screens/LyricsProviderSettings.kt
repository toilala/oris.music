package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.orismusic.client.lyrics.*
import com.orismusic.client.settings.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsProviderSettings(onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { LyricsPreferences(context) }
    var options by remember { mutableStateOf(preferences.read()) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val uri = LocalUriHandler.current
    fun save(next: LyricsOptions) { preferences.save(next); options = next }
    BackHandler(onBack = onBack)
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Lyrics & sing", onBack) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = com.orismusic.client.ui.theme.OrisShapes.Panel, color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val align = if(PlayerSettings.lyricsCentered) androidx.compose.ui.text.style.TextAlign.Center else androidx.compose.ui.text.style.TextAlign.Start
                    // No invented lyrics. Two made-up lines used to sit here, which reads as filler
                    // to anyone who knows the song they are looking at. Until a song is playing
                    // there is nothing true to draw, so the card says exactly that.
                    Text("No song playing", Modifier.fillMaxWidth(), style = com.orismusic.client.ui.player.lyricReadingStyle(),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .45f), textAlign = align)
                }
            }
            Text("Lyrics preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsGroup("Reading") {
                ChoiceRow("Text size", LyricSize.entries, PlayerSettings.lyricSize, { it.label }) { PlayerSettings.lyricSize = it; PlayerSettings.save() }
                ToggleRow("Centre lyrics", "", PlayerSettings.lyricsCentered) { PlayerSettings.lyricsCentered = it; PlayerSettings.save() }
                ToggleRow("Follow the song", "Scroll with the music.", PlayerSettings.lyricsAutoScroll) { PlayerSettings.lyricsAutoScroll = it; PlayerSettings.save() }
                ToggleRow("Tap a line to seek", "Synced lyrics only.", PlayerSettings.lyricsTapSeek) { PlayerSettings.lyricsTapSeek = it; PlayerSettings.save() }
                ToggleRow("Source button", "A small button on the lyrics page to pick where the lyrics come from.", PlayerSettings.lyricsSourceChip) { PlayerSettings.lyricsSourceChip = it; PlayerSettings.save() }
                ToggleRow("Hide controls while reading", "Scrolling the lyrics slides the player controls away.", PlayerSettings.lyricsImmersive) { PlayerSettings.lyricsImmersive = it; PlayerSettings.save() }
                ChoiceRow("Lyrics colours", com.orismusic.client.settings.LyricsColourMode.entries, PlayerSettings.lyricsColourMode, { it.label }) { PlayerSettings.lyricsColourMode = it; PlayerSettings.save() }
                if (PlayerSettings.lyricsColourMode == com.orismusic.client.settings.LyricsColourMode.FromTheCover) {
                    ToggleRow("Lighter cover colours", "Lifts the cover's colour toward white when the artwork reads too dark.", PlayerSettings.lyricsLighter) { PlayerSettings.lyricsLighter = it; PlayerSettings.save() }
                }
                if (PlayerSettings.lyricsColourMode == com.orismusic.client.settings.LyricsColourMode.Custom) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf(0xFFFFC857, 0xFFFF8A80, 0xFFB39DDB, 0xFF80D8FF, 0xFFA7FFEB, 0xFFB0FF57, 0xFFF8BBD0, 0xFFFFFFFF).forEach { swatch ->
                            val picked = PlayerSettings.lyricsCustomColour == swatch.toInt()
                            Box(
                                Modifier.size(36.dp).clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(androidx.compose.ui.graphics.Color(swatch))
                                    .then(if (picked) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.CircleShape) else Modifier.border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), androidx.compose.foundation.shape.CircleShape))
                                    .clickable { PlayerSettings.lyricsCustomColour = swatch.toInt(); PlayerSettings.save() },
                            )
                        }
                    }
                }
                ToggleRow("Dark lyrics backdrop", "Deepen the shade behind the words. Off lets the artwork glow carry the page.", PlayerSettings.lyricsDarkTreatment) { PlayerSettings.lyricsDarkTreatment = it; PlayerSettings.save() }
                com.orismusic.client.ui.screens.ChoiceRow("Lyrics font", com.orismusic.client.ui.theme.AppFonts.keys, PlayerSettings.lyricsFont, { com.orismusic.client.ui.theme.AppFonts.labelFor(it) }) { PlayerSettings.lyricsFont = it; PlayerSettings.save() }
                ChoiceRow("Line animation", LyricAnim.entries, PlayerSettings.lyricsLineAnim, { it.label }) { PlayerSettings.lyricsLineAnim = it; PlayerSettings.save() }
                ToggleRow("Strict timestamp matching", "Only accept lyrics within two seconds of the song's length.", PlayerSettings.lyricsStrictMatch) { PlayerSettings.lyricsStrictMatch = it; PlayerSettings.save() }
                ToggleRow("Romanized lyrics", "A reading aid: a Latin-script reading under lines in other scripts. Devanagari is read on the phone with no download; other scripts fetch a small dictionary once.", PlayerSettings.lyricsRomanize) { PlayerSettings.lyricsRomanize = it; PlayerSettings.save() }
                ToggleRow("Romanized as main text", "Show the Latin reading in place of the original where it can.", PlayerSettings.lyricsRomanizeAsMain) { PlayerSettings.lyricsRomanizeAsMain = it; PlayerSettings.save() }
                ToggleRow("Translated lyrics", "A translation under each line, from youtube's own translation of the song's captions.", PlayerSettings.lyricsTranslate) { PlayerSettings.lyricsTranslate = it; PlayerSettings.save() }
                if (PlayerSettings.lyricsTranslate) {
                    ChoiceRow("Translation language", TranslateLanguageCodes, PlayerSettings.lyricsTranslateLanguage, { TranslateLanguageNames[it] ?: it }) { PlayerSettings.lyricsTranslateLanguage = it; PlayerSettings.save() }
                }
            }
            SettingsFold("Sources and priority") {
                Text("Enabled sources are tried in order. Synced lyrics are preferred.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                options.ordered().forEachIndexed { index, source ->
                    Column {
                        Row(Modifier.fillMaxWidth().clickable { expanded = if(expanded == source.id) null else source.id }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${index+1}", Modifier.width(26.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                            Text(source.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = source.available && source.id !in options.disabled, enabled = source.available,
                                modifier = Modifier.semantics { contentDescription = "${source.name} enabled" },
                                onCheckedChange = { save(options.enable(source.id, it)) })
                        }
                        if(expanded == source.id) {
                            if(source.note.isNotBlank()) Text(source.note, style = MaterialTheme.typography.bodySmall)
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { uri.openUri(source.website) }) { Text("Website") }
                                Spacer(Modifier.weight(1f))
                                IconButton(enabled = index > 0, onClick = { save(options.move(source.id, -1)) }) { Icon(Icons.Default.ArrowUpward, "Move ${source.name} up") }
                                IconButton(enabled = index < options.order.lastIndex, onClick = { save(options.move(source.id, 1)) }) { Icon(Icons.Default.ArrowDownward, "Move ${source.name} down") }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .3f))
                    }
                }
                TextButton(onClick = { save(restoreLyricsOptions(emptyList(), null)) }) { Text("Restore sources") }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/** Languages a translation can be asked for; blank follows the phone. */
private val TranslateLanguageCodes = listOf("", "en", "es", "fr", "de", "pt", "it", "ru", "ar", "hi", "ne", "ja", "ko", "zh")

private val TranslateLanguageNames = mapOf(
    "" to "Phone language",
    "en" to "English",
    "es" to "Spanish",
    "fr" to "French",
    "de" to "German",
    "pt" to "Portuguese",
    "it" to "Italian",
    "ru" to "Russian",
    "ar" to "Arabic",
    "hi" to "Hindi",
    "ne" to "Nepali",
    "ja" to "Japanese",
    "ko" to "Korean",
    "zh" to "Chinese",
)
