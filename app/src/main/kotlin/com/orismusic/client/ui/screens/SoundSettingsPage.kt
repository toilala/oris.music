package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.NetworkCell
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlaybackPreferences
import com.orismusic.client.settings.PlayerSettings
import androidx.datastore.preferences.core.edit
import com.orismusic.client.utils.dataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How the app sounds: equalizer, offload, fades and the on-screen format badge. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val preferences = remember(context) { PlaybackPreferences(context) }
    var offload by remember { mutableStateOf(preferences.audioOffload) }
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Sound & quality", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsGroup("Sound") {
            ToggleRow("Audio offload", "Let the chip play audio to save battery. Applies the next time the app starts.", offload, icon = Icons.Rounded.Memory, tint = MaterialTheme.colorScheme.primary) {
                preferences.audioOffload = it
                offload = it
            }
            ChoiceRow("Streaming on Wi-Fi", com.orismusic.client.settings.StreamQuality.entries, PlayerSettings.streamQuality, { it.label }, icon = Icons.Rounded.Wifi, tint = MaterialTheme.colorScheme.secondary, detail = "The quality used when you are on Wi-Fi.") { PlayerSettings.streamQuality = it; PlayerSettings.save() }
            ChoiceRow("Streaming on mobile data", com.orismusic.client.settings.StreamQuality.entries, PlayerSettings.streamQualityMobile, { it.label }, icon = Icons.Rounded.NetworkCell, tint = MaterialTheme.colorScheme.tertiary, detail = "The quality used on mobile data.") { PlayerSettings.streamQualityMobile = it; PlayerSettings.save() }
            ChoiceRow("Download quality", com.orismusic.client.settings.StreamQuality.entries, PlayerSettings.downloadQuality, { it.label }, icon = Icons.Rounded.Download, tint = MaterialTheme.colorScheme.primary, detail = "The quality saved for offline listening.") { PlayerSettings.downloadQuality = it; PlayerSettings.save() }
            Text(
                "Auto asks for the best stream the host has. Each connection has its own ceiling, and a download follows the download quality, or the stream it would have played at when that is Auto.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ChoiceRow("Fade between songs", com.orismusic.client.settings.FadeLength.entries, PlayerSettings.transportFade, { it.label }, icon = Icons.Rounded.Waves, tint = MaterialTheme.colorScheme.secondary, detail = "How long one song takes to give way to the next.") { PlayerSettings.transportFade = it; PlayerSettings.save() }
            val evScope = rememberCoroutineScope()
            val evenVolume by remember(context) {
                context.dataStore.data.map { it[com.orismusic.client.constants.AudioNormalizationKey] ?: false }
            }.collectAsState(initial = false)
            ToggleRow(
                "Even volume",
                "Songs play at the same loudness.",
                evenVolume,
            ) { v ->
                evScope.launch { context.dataStore.edit { it[com.orismusic.client.constants.AudioNormalizationKey] = v } }
                com.orismusic.client.playback.EvenVolume.enabled = v
            }
            // The phone's media volume belongs with the other device sound controls, not in the
            // player's column: there it sat as a full width twin of the seek bar, and a bar that
            // looks identical to the song's own position but moves the phone's loudness reads as
            // the wrong control in the wrong place.
            Column {
                Text("Media volume", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "The phone's media volume, the same thing the volume keys change.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                com.orismusic.client.ui.player.HorizontalVolumeSlider(
                    Modifier.padding(top = 6.dp),
                )
            }
            Column {
                Text("Crossfade between songs", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (PlayerSettings.songCrossfadeMs <= 0) "Off"
                    else "${(PlayerSettings.songCrossfadeMs / 100f).toInt() / 10f}s blend",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.Slider(
                    value = PlayerSettings.songCrossfadeMs / 1000f,
                    onValueChange = { PlayerSettings.songCrossfadeMs = (it * 2).toInt() * 500; PlayerSettings.save() },
                    valueRange = 0f..12f,
                    steps = 23,
                    modifier = Modifier.semantics {
                        contentDescription = "Crossfade between songs"
                        stateDescription = if (PlayerSettings.songCrossfadeMs <= 0) "Off" else "${PlayerSettings.songCrossfadeMs / 1000f} seconds"
                    },
                )
            }
            val eq by com.orismusic.client.playback.EqualizerController.state.collectAsState()
            if (!eq.available) {
                Column {
                    Text("Equalizer", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when (eq.unavailableReason) {
                            com.orismusic.client.playback.EqUnavailable.NoSession ->
                                "No audio session for it to work on right now."
                            com.orismusic.client.playback.EqUnavailable.InitFailed ->
                                "Could not start the equalizer on this output."
                            null -> "Unavailable right now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                ToggleRow(
                    "Equalizer",
                    // Stale means the shown values are the last verified ones and the
                    // platform could not be read back: never presented as confirmed.
                    if (eq.stale) "State could not be confirmed on this output."
                    else "",
                    eq.enabled,
                ) { com.orismusic.client.playback.EqualizerController.setEnabled(it) }
                Text(
                    "Editing the curve for " + eq.outputLabel.ifBlank { "this output" } + ".",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.material3.TextButton(
                    onClick = { com.orismusic.client.playback.EqualizerController.copyToAllOutputs() },
                ) { Text("Copy this curve to every output") }
                if (eq.enabled) {
                    val activePreset = com.orismusic.client.playback.eqPresetNameFor(
                        com.orismusic.client.playback.EqualizerController.presets,
                        eq.levels, eq.minLevel, eq.maxLevel,
                    )
                    // The active preset as one accessible state line: a single unambiguous
                    // anchor for the current mix, beyond each chip's own selected state.
                    Column(
                        Modifier.semantics {
                            contentDescription = "Active preset: " + (activePreset ?: "Custom")
                            stateDescription = "Active preset: " + (activePreset ?: "Custom")
                        },
                    ) {
                        Text("Presets", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        androidx.compose.foundation.layout.Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            com.orismusic.client.playback.EqualizerController.presets.forEach { (name, shape) ->
                                FilterChip(
                                    selected = activePreset == name,
                                    onClick = { com.orismusic.client.playback.EqualizerController.applyPreset(shape) },
                                    label = { Text(name) },
                                )
                            }
                            if (activePreset == null) {
                                // A state, not a control: the mix matches no preset. As a chip it
                                // looked tappable and did nothing when tapped, which reads as a
                                // broken button rather than a label.
                                androidx.compose.material3.Surface(
                                    shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    contentColor = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.semantics { contentDescription = "Custom mix" },
                                ) {
                                    Text(
                                        "Custom",
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                    // Mixes he saved himself sit beside the presets and apply the same way:
                    // a shape stretched across whatever bands this output has.
                    var mixName by remember { mutableStateOf("") }
                    var naming by remember { mutableStateOf(false) }
                    var mixTick by remember { mutableStateOf(0) }
                    val mixes = remember(eq.levels, mixTick) {
                        com.orismusic.client.playback.EqualizerController.savedMixes()
                    }
                    val activeMix = mixes.entries.firstOrNull { (_, shape) ->
                        com.orismusic.client.playback.presetLevels(shape, eq.levels.size, eq.minLevel, eq.maxLevel) == eq.levels
                    }?.key
                    if (mixes.isNotEmpty()) {
                        Column {
                            Text("Saved mixes", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            androidx.compose.foundation.layout.Row(
                                Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                mixes.forEach { (name, shape) ->
                                    FilterChip(
                                        selected = activeMix == name,
                                        onClick = { com.orismusic.client.playback.EqualizerController.applyPreset(shape) },
                                        label = { Text(name) },
                                    )
                                }
                            }
                            if (activeMix != null) {
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        com.orismusic.client.playback.EqualizerController.deleteMix(activeMix)
                                        mixTick++
                                    },
                                ) { Text("Delete " + activeMix) }
                            }
                        }
                    }
                    androidx.compose.material3.TextButton(onClick = { naming = true }) { Text("Save this mix") }
                    if (naming) {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = { naming = false },
                            title = { Text("Name this mix") },
                            text = {
                                androidx.compose.material3.OutlinedTextField(
                                    value = mixName,
                                    onValueChange = { mixName = it },
                                    singleLine = true,
                                    placeholder = { Text("Mix name") },
                                )
                            },
                            confirmButton = {
                                androidx.compose.material3.TextButton(
                                    onClick = {
                                        if (com.orismusic.client.playback.EqualizerController.saveMix(mixName)) mixTick++
                                        mixName = ""
                                        naming = false
                                    },
                                ) { Text("Save") }
                            },
                            dismissButton = {
                                androidx.compose.material3.TextButton(onClick = { naming = false }) { Text("Cancel") }
                            },
                        )
                    }
                    eq.levels.forEachIndexed { band, level ->
                        Column {
                            Text(
                                eqBandLabel(eq.centerHz.getOrNull(band) ?: 0),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            androidx.compose.material3.Slider(
                                value = level.toFloat(),
                                onValueChange = { com.orismusic.client.playback.EqualizerController.setLevel(band, it.toInt()) },
                                valueRange = eq.minLevel.toFloat()..eq.maxLevel.toFloat(),
                                modifier = Modifier.semantics {
                                    contentDescription = "Equalizer band ${eqBandLabel(eq.centerHz.getOrNull(band) ?: 0)}"
                                    stateDescription = eqLevelDescription(level)
                                },
                            )
                        }
                    }
                }
            }
            }
            SettingsGroup("Format badge") {
            ToggleRow("Format badge", "Codec and quality next to the song title.", PlayerSettings.showFormatBadge, icon = Icons.Rounded.HighQuality, tint = MaterialTheme.colorScheme.tertiary) { PlayerSettings.showFormatBadge = it; PlayerSettings.save() }
            // Only offered while the badge it belongs to is on, so the row is never inert.
            if (PlayerSettings.showFormatBadge) ToggleRow("Sample rate in badge", "Adds the rate or bitrate next to the codec.", PlayerSettings.showFormatSampleRate, icon = Icons.Rounded.Speed, tint = MaterialTheme.colorScheme.primary) { PlayerSettings.showFormatSampleRate = it; PlayerSettings.save() }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun eqBandLabel(centerHz: Int): String =
    if (centerHz < 1000) "$centerHz Hz"
    else if (centerHz % 1000 == 0) "${centerHz / 1000} kHz"
    else "${centerHz / 1000f} kHz"

/** Spoken slider value: platform levels are millibels, people hear decibels. */
private fun eqLevelDescription(levelMb: Int): String {
    val db = levelMb / 100.0
    val text = if (db == db.toLong().toDouble()) "${db.toLong()}"
    else java.lang.String.format(java.util.Locale.US, "%.1f", db)
    return (if (db > 0) "+$text" else text) + " decibels"
}
