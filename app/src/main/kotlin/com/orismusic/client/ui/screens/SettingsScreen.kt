package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.foundation.layout.*
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.PlaybackPreferences
import kotlinx.coroutines.launch

/** Applies saved playback settings to the live player. Safe to call any time. */
fun PlaybackPreferences.applyTo(connection: PlayerConnection?) {
    val c = connection ?: return
    runCatching {
        c.player.skipSilenceEnabled = skipSilence
        c.player.setPlaybackSpeed(playbackSpeed)
    }
}

/**
 * Settings home: one card per folder. Detail lives inside the folders so this page
 * stays a short, scannable list.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    connection: PlayerConnection? = null,
) {
    var openPage by remember { mutableStateOf(SettingsFolder.None) }
    when (openPage) {
        SettingsFolder.Appearance -> { AppearanceSettingsPage(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.Navigation -> { NavigationSettings(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.Motion -> { MotionSettingsPage(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.Player -> { PlayerSettingsPage(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.Home -> { HomeSettingsPage(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.Playback -> { PlaybackSettingsPage(onBack = { openPage = SettingsFolder.None }, connection = connection); return }
        SettingsFolder.Lyrics -> { LyricsProviderSettings(onBack = { openPage = SettingsFolder.None }); return }
        SettingsFolder.None -> Unit
    }
    BackHandler(onBack = onBack)
    Scaffold(
        modifier = modifier,
        topBar = {
            com.orismusic.client.ui.components.ScreenHeader(
                "Settings",
                Modifier.stableStatusBarsPadding(),
                leading = {
                    androidx.compose.material3.IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SettingsFolder.entries.filter { it != SettingsFolder.None }.forEach { folder ->
                SettingsLink(folder.title, folder.detail, folder.icon) { openPage = folder }
            }
            Spacer(Modifier.height(4.dp))
            val context = LocalContext.current
            SettingsFold("Storage and history") {
            val libraryStore = remember(context) { com.orismusic.client.library.LibraryStore.get(context) }
            val historyCount by libraryStore.history.collectAsState()
            var cleared by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { libraryStore.clearHistory(); cleared = true },
                enabled = historyCount.isNotEmpty(),
            ) { Text("Clear play history") }
            Text(
                if (cleared && historyCount.isEmpty()) "Play history cleared. Liked songs and playlists are untouched."
                else "${historyCount.size} recently played songs are kept on this phone only.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var imagesCleared by remember { mutableStateOf(false) }
            OutlinedButton(onClick = {
                val loader = coil3.SingletonImageLoader.get(context)
                loader.memoryCache?.clear(); loader.diskCache?.clear(); imagesCleared = true
            }) { Text("Clear image cache") }
            Text(if (imagesCleared) "Image cache cleared." else "Covers are cached so they load faster. Clearing is safe.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
            val backupScope = rememberCoroutineScope()
            var backupNote by remember { mutableStateOf<String?>(null) }
            var backupBusy by remember { mutableStateOf(false) }
            val backupWriter = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                if (uri != null) backupScope.launch {
                    backupBusy = true
                    val ok = com.orismusic.client.library.Backup.write(context, uri)
                    backupBusy = false
                    backupNote = if (ok) "Backup saved." else "The backup could not be written."
                }
            }
            val backupReader = androidx.activity.compose.rememberLauncherForActivityResult(
                androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
            ) { uri ->
                if (uri != null) backupScope.launch {
                    backupBusy = true
                    backupNote = runCatching { com.orismusic.client.library.Backup.restore(context, uri) + " Restart Oris to apply everything." }
                        .getOrElse { it.message ?: "The backup could not be read." }
                    backupBusy = false
                }
            }
            OutlinedButton(
                onClick = { backupWriter.launch("oris-backup.json") },
                enabled = !backupBusy,
            ) { Text("Back up library and settings") }
            OutlinedButton(
                onClick = { backupReader.launch(arrayOf("application/json", "text/*")) },
                enabled = !backupBusy,
            ) { Text("Restore from a backup") }
            Text(
                backupNote ?: "One JSON file: songs, playlists, settings and the queue. Downloads and your ListenBrainz token's privacy are yours to keep - the file is not encrypted.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            }
            SettingsFold("About Oris") {
            val versionName = remember(context) {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "dev"
            }
            Text("Oris Music $versionName", style = MaterialTheme.typography.bodyMedium)
            Text("Made by ${com.orismusic.client.settings.Support.AUTHOR}", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Free software under GPL-3.0. No ads, no tracking, no account.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            var showCredits by remember { mutableStateOf(false) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/toilala/oris.music"))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Source code") }
                OutlinedButton(onClick = { showCredits = !showCredits }) { Text(if (showCredits) "Hide credits" else "Credits") }
            }
            if (showCredits) {
                Text(
                    "Oris builds on open source work: the innertube client and parts of the queue and theme code come from Mochy Music, " +
                        "stream extraction from Metrolist / InnerTubeX. Lyrics come from LRCLIB, Better Lyrics, Unison, YouLyPlus, PaxSenix " +
                        "and YouTube where available; lyrics belong to their owners. Full notices are in the repository (LICENSE and README).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (com.orismusic.client.settings.Support.TIP_URL.isNotBlank()) {
                FilledTonalButton(onClick = {
                    runCatching {
                        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(com.orismusic.client.settings.Support.TIP_URL))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) { Text("Buy me a momo") }
            }
            }
        }
    }
}

private enum class SettingsFolder(val title: String, val detail: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    None("", ""),
    Appearance("Appearance", "Colours, backgrounds and app icon", com.orismusic.client.ui.theme.OrisIcons.Palette),
    Navigation("Navigation", "Bottom bar: effect, style, accent, size, hiding", Icons.Rounded.LinearScale),
    Motion("Motion", "Animation speed, player feel and mini player swipes", com.orismusic.client.ui.theme.OrisIcons.Speed),
    Player("Player", "Look, controls and gestures", Icons.Rounded.PlayCircle),
    Home("Home", "A quieter feed, your way", com.orismusic.client.ui.theme.OrisIcons.Home),
    Playback("Playback", "Background play, silence, Bluetooth, speed, sleep timer", com.orismusic.client.ui.theme.OrisIcons.Tune),
    Lyrics("Lyrics", "Look, reading and sources", Icons.Rounded.Subject),
}

@Composable
private fun SettingsLink(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            if (icon != null) {
                androidx.compose.foundation.layout.Box(
                    Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
                androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 12.dp),
    )
}
