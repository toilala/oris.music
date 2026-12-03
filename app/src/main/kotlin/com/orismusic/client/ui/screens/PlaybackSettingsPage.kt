package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import com.orismusic.client.settings.PlaybackPreferences
import com.orismusic.client.utils.dataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** How playback behaves: background play, silence, Bluetooth, speed and sleep. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaybackSettingsPage(onBack: () -> Unit, connection: com.orismusic.client.playback.PlayerConnection?) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val preferences = remember(context) { PlaybackPreferences(context) }
    var keepPlaying by remember { mutableStateOf(preferences.keepPlayingAfterTaskRemoval) }
    var skipSilence by remember { mutableStateOf(preferences.skipSilence) }
    var skipFailed by remember { mutableStateOf(preferences.skipFailedSongs) }
    var offload by remember { mutableStateOf(preferences.audioOffload) }
    var playbackNotification by remember { mutableStateOf(preferences.playbackNotification) }
    var stopOnlyWhenPaused by remember { mutableStateOf(preferences.stopOnlyWhenPaused) }
    var persistentQueue by remember { mutableStateOf(preferences.persistentQueue) }
    var keepSimilar by remember { mutableStateOf(preferences.keepPlayingSimilar) }
    var speed by remember { mutableStateOf(preferences.playbackSpeed) }
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Playback", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup("Background") {
            ToggleRow(
                "Keep playing after app is removed from recents",
                if (keepPlaying) "On: music can continue after you swipe the app away."
                else "Off: swiping the app away stops playback and removes the player notification.",
                keepPlaying,
            ) {
                preferences.keepPlayingAfterTaskRemoval = it
                keepPlaying = it
            }
            ToggleRow(
                "Swipe away stops only when paused",
                if (stopOnlyWhenPaused) "On: swiping the app away stops music only if it is already paused."
                else "Off: swiping the app away always stops playback.",
                stopOnlyWhenPaused,
            ) {
                preferences.stopOnlyWhenPaused = it
                stopOnlyWhenPaused = it
            }
            run {
                val powerManager = remember(context) { context.getSystemService(android.os.PowerManager::class.java) }
                val batteryExempt = powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).clickable(
                        indication = null,
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    ) { openBackgroundBatterySettings(context) },
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Unrestricted battery use", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (batteryExempt) "On: Android will not limit the app in the background."
                        else "Off: some phones stop music in the background to save battery. Tap to allow unrestricted background use.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    }
                    Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            run {
                val notifGranted = android.os.Build.VERSION.SDK_INT < 33 ||
                    context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                androidx.compose.foundation.layout.Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp).clickable(
                        indication = null,
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    ) {
                        context.startActivity(
                            android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    },
                ) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                    Text("Player controls in notifications", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (notifGranted) "On: Android lets the app show the player notification."
                        else "Off: the player notification is blocked, which makes background playback fragile. Tap to allow it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    }
                    Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            ToggleRow(
                "Playback notification",
                if (playbackNotification) "On: the player controls show in your notifications."
                else "Off: minimized, tucked at the bottom of the shade. Android still needs it while music plays. Applies on the next play or skip.",
                playbackNotification,
            ) {
                preferences.playbackNotification = it
                playbackNotification = it
            }
            }
            SettingsGroup("Queue") {
            ToggleRow(
                "Remember the queue",
                if (persistentQueue) "On: reopening the app brings back your last queue, paused where you left it."
                else "Off: the app starts empty every time.",
                persistentQueue,
            ) {
                preferences.persistentQueue = it
                persistentQueue = it
            }
            ToggleRow(
                "Keep playing similar songs",
                if (keepSimilar) "On: when your queue ends, similar songs are added instead of stopping."
                else "Off: playback stops when the queue ends.",
                keepSimilar,
            ) {
                preferences.keepPlayingSimilar = it
                keepSimilar = it
            }
            val modesScope = rememberCoroutineScope()
            val rememberModes by remember(context) {
                context.dataStore.data.map { it[com.orismusic.client.constants.RememberShuffleAndRepeatKey] ?: true }
            }.collectAsState(initial = true)
            ToggleRow(
                "Remember shuffle and repeat",
                if (rememberModes) "On: a restored queue comes back with the same shuffle and repeat."
                else "Off: a restored queue always starts with shuffle and repeat off.",
                rememberModes,
            ) { v ->
                modesScope.launch { com.orismusic.client.playback.ShuffleRepeatMemory.setRemember(context, v) }
            }
            }
            SettingsGroup("Listening") {
            ToggleRow("Skip silence", "Jumps over quiet gaps in songs and between tracks.", skipSilence) {
                preferences.skipSilence = it
                skipSilence = it
                preferences.applyTo(connection)
            }
            ToggleRow("Skip failed songs", "Walk to the next song when one fails for good. Off pauses on the failed song instead.", skipFailed) {
                preferences.skipFailedSongs = it
                skipFailed = it
            }
            ToggleRow("Audio offload", "Let the chip play audio to save battery. Applies the next time the app starts.", offload) {
                preferences.audioOffload = it
                offload = it
            }
            ChoiceRow("Transport fades", com.orismusic.client.settings.FadeLength.entries, com.orismusic.client.settings.PlayerSettings.transportFade, { it.label }) { com.orismusic.client.settings.PlayerSettings.transportFade = it; com.orismusic.client.settings.PlayerSettings.save() }
            val btScope = rememberCoroutineScope()
            val resumeBt by remember(context) {
                context.dataStore.data.map { it[com.orismusic.client.constants.ResumeOnBluetoothConnectKey] ?: false }
            }.collectAsState(initial = false)
            ToggleRow("Resume on Bluetooth", "Start playing again when a Bluetooth speaker or headphones connect.", resumeBt) { v ->
                btScope.launch { context.dataStore.edit { it[com.orismusic.client.constants.ResumeOnBluetoothConnectKey] = v } }
            }
            ToggleRow(
                "Sleep timer",
                if (com.orismusic.client.settings.AppearanceSettings.sleepTimerButton) "On: the player shows a sleep timer button."
                else "Off: no sleep timer button on the player.",
                com.orismusic.client.settings.AppearanceSettings.sleepTimerButton,
            ) {
                com.orismusic.client.settings.AppearanceSettings.sleepTimerButton = it
                com.orismusic.client.settings.AppearanceSettings.save()
                if (!it) com.orismusic.client.playback.SleepTimer.cancel()
            }
            val scrobbleSettings = com.orismusic.client.scrobble.ScrobbleSettings
            ToggleRow("Scrobble to ListenBrainz", "Send what you play to ListenBrainz.", scrobbleSettings.enabled) {
                scrobbleSettings.enabled = it
                scrobbleSettings.save()
                com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
            }
            var tokenInput by remember { mutableStateOf(scrobbleSettings.token) }
            var tokenBusy by remember { mutableStateOf(false) }
            var tokenError by remember { mutableStateOf<String?>(null) }
            val tokenScope = rememberCoroutineScope()
            Column {
                Text("ListenBrainz token", style = MaterialTheme.typography.bodyLarge)
                Text("From listenbrainz.org, your profile's settings page.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    singleLine = true,
                    enabled = !tokenBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = !tokenBusy && tokenInput.isNotBlank(),
                        onClick = {
                            tokenScope.launch {
                                tokenBusy = true
                                tokenError = null
                                val root = com.orismusic.client.scrobble.ListenBrainz.normalizeApiRoot(scrobbleSettings.apiRoot)
                                    ?: com.orismusic.client.scrobble.ListenBrainz.DEFAULT_API_ROOT
                                val result = com.orismusic.client.scrobble.ListenBrainz.validateToken(tokenInput.trim(), root)
                                tokenBusy = false
                                result.onSuccess { user ->
                                    scrobbleSettings.token = tokenInput.trim()
                                    scrobbleSettings.username = user.username
                                    scrobbleSettings.save()
                                    com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
                                }.onFailure { tokenError = it.message ?: "Could not check the token" }
                            }
                        },
                    ) { Text(if (tokenBusy) "Checking..." else "Save and check") }
                    if (scrobbleSettings.username.isNotBlank()) {
                        Text("Signed in as ${'$'}{scrobbleSettings.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                tokenError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            ToggleRow("Now playing", "Show the song you are playing on your ListenBrainz profile.", scrobbleSettings.useNowPlaying) {
                scrobbleSettings.useNowPlaying = it
                scrobbleSettings.save()
                com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
            }
            Column {
                Text("Playback speed", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(8.dp))
                androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlaybackPreferences.SPEEDS.forEach { option ->
                        FilterChip(
                            selected = speed == option,
                            onClick = {
                                preferences.playbackSpeed = option
                                speed = option
                                preferences.applyTo(connection)
                            },
                            label = { Text(if (option == 1f) "1x" else "${option}x") },
                        )
                    }
                }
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
                    if (eq.stale) "Unknown: the equalizer state could not be confirmed on this output."
                    else if (eq.enabled) "On: shaping the sound of the current output."
                    else "Off: sound passes through unchanged.",
                    eq.enabled,
                ) { com.orismusic.client.playback.EqualizerController.setEnabled(it) }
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
                                FilterChip(
                                    selected = true,
                                    onClick = { },
                                    label = { Text("Custom") },
                                )
                            }
                        }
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

/** Best-effort path to the phone's battery allowlist: the standard battery-optimization
 *  exemption first, then the list page when a build refuses the direct request. */
private fun openBackgroundBatterySettings(context: android.content.Context) {
    val pkg = context.packageName
    val candidates = mutableListOf<android.content.Intent>()
    candidates += android.content.Intent(
        android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
        android.net.Uri.parse("package:" + pkg),
    )
    candidates += android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    for (intent in candidates) {
        try {
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return
        } catch (_: Exception) {
        }
    }
}
