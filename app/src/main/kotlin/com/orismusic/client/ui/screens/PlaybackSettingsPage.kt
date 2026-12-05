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
            }
            Spacer(Modifier.height(24.dp))
        }
    }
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
