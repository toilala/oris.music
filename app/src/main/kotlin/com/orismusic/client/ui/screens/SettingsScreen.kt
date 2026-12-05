package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Info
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
    var openPage by remember { mutableStateOf(if (ProfileLaunch.pending) SettingsFolder.Profile else SettingsFolder.None) }
    LaunchedEffect(Unit) { ProfileLaunch.pending = false }
    if (openPage != SettingsFolder.None) {
        // the folder pages have no scaffold of their own; without a page colour behind them the screen below shows through
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (openPage) {
                SettingsFolder.Profile -> ProfilePage(onBack = { openPage = SettingsFolder.None }, accountSection = { AccountCard(onSignIn = { openPage = SettingsFolder.Account }) })
                SettingsFolder.Account -> LoginScreen(onBack = { openPage = SettingsFolder.Profile }, onDone = { openPage = SettingsFolder.Profile })
                SettingsFolder.Appearance -> AppearanceSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Navigation -> NavigationSettings(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Motion -> MotionSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Player -> PlayerSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Home -> HomeSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Playback -> PlaybackSettingsPage(onBack = { openPage = SettingsFolder.None }, connection = connection)
                SettingsFolder.Lyrics -> LyricsProviderSettings(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Storage -> StorageSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.About -> AboutSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.None -> Unit
            }
        }
        return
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
            var settingsQuery by remember { mutableStateOf("") }
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                placeholder = { Text("Search settings") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            if (settingsQuery.isNotBlank()) {
                val matches = settingsIndex.filter { it.title.contains(settingsQuery, true) || it.folder.title.contains(settingsQuery, true) || it.folder.detail.contains(settingsQuery, true) }
                if (matches.isEmpty()) {
                    Text("Nothing matches.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (matches.isNotEmpty()) SettingsGroupCard {
                    matches.forEach { entry ->
                        SettingsLink(entry.title, entry.folder.title, entry.folder.icon) { openPage = entry.folder }
                    }
                }
            } else {
            SettingsGroupCard {
                Row(
                    Modifier.fillMaxWidth().clickable { openPage = SettingsFolder.Profile }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    ProfileDisc(com.orismusic.client.settings.ProfileSettings.display, 48.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(com.orismusic.client.settings.ProfileSettings.display, style = MaterialTheme.typography.titleMedium)
                        Text("Your orbit: name, listening and stats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
            Text("Customise", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp))
            SettingsGroupCard {
                SettingsFolder.entries.filter { it.customise && it != SettingsFolder.Profile }.forEach { folder ->
                    SettingsLink(folder.title, folder.detail, folder.icon) { openPage = folder }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("More", style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
            SettingsGroupCard {
                SettingsLink(SettingsFolder.Storage.title, SettingsFolder.Storage.detail, SettingsFolder.Storage.icon) { openPage = SettingsFolder.Storage }
                SettingsLink(SettingsFolder.About.title, SettingsFolder.About.detail, SettingsFolder.About.icon) { openPage = SettingsFolder.About }
            }
            }
        }
    }
}

private data class SettingEntry(val folder: SettingsFolder, val title: String)

// Every row in the folders above, so the settings home search can find it.
private val settingsIndex = listOf(
    SettingEntry(SettingsFolder.Appearance, "App theme"),
    SettingEntry(SettingsFolder.Appearance, "Pure black"),
    SettingEntry(SettingsFolder.Appearance, "Adaptive player background"),
    SettingEntry(SettingsFolder.Appearance, "Hide status bar"),
    SettingEntry(SettingsFolder.Navigation, "Selection effect"),
    SettingEntry(SettingsFolder.Navigation, "Bar style"),
    SettingEntry(SettingsFolder.Navigation, "Accent"),
    SettingEntry(SettingsFolder.Navigation, "Width"),
    SettingEntry(SettingsFolder.Navigation, "Icon size"),
    SettingEntry(SettingsFolder.Navigation, "Tap feedback"),
    SettingEntry(SettingsFolder.Navigation, "Distance from the bottom"),
    SettingEntry(SettingsFolder.Navigation, "Hide while scrolling"),
    SettingEntry(SettingsFolder.Motion, "Animation speed"),
    SettingEntry(SettingsFolder.Motion, "Player feel"),
    SettingEntry(SettingsFolder.Motion, "Mini player swipes"),
    SettingEntry(SettingsFolder.Player, "Background"),
    SettingEntry(SettingsFolder.Player, "Button size"),
    SettingEntry(SettingsFolder.Player, "Play glyph"),
    SettingEntry(SettingsFolder.Player, "Skip buttons"),
    SettingEntry(SettingsFolder.Player, "Transport buttons"),
    SettingEntry(SettingsFolder.Player, "Seek bar"),
    SettingEntry(SettingsFolder.Player, "Moving artwork"),
    SettingEntry(SettingsFolder.Player, "Format badge"),
    SettingEntry(SettingsFolder.Player, "Record, up or down"),
    SettingEntry(SettingsFolder.Player, "Tap the record to pause"),
    SettingEntry(SettingsFolder.Player, "Sample rate in badge"),
    SettingEntry(SettingsFolder.Player, "Status bar over player"),
    SettingEntry(SettingsFolder.Player, "Navigation bar under player"),
    SettingEntry(SettingsFolder.Player, "Artwork swipe sensitivity"),
    SettingEntry(SettingsFolder.Player, "Tapping a song"),
    SettingEntry(SettingsFolder.Player, "Time left"),
    SettingEntry(SettingsFolder.Player, "Vibration"),
    SettingEntry(SettingsFolder.Home, "Minimal Home"),
    SettingEntry(SettingsFolder.Home, "Top banner"),
    SettingEntry(SettingsFolder.Home, "Banner style"),
    SettingEntry(SettingsFolder.Home, "Oris logo"),
    SettingEntry(SettingsFolder.Home, "Cover size"),
    SettingEntry(SettingsFolder.Home, "Cover corners"),
    SettingEntry(SettingsFolder.Home, "Spacing"),
    SettingEntry(SettingsFolder.Home, "Motion"),
    SettingEntry(SettingsFolder.Home, "Jump back in layout"),
    SettingEntry(SettingsFolder.Home, "Recently played style"),
    SettingEntry(SettingsFolder.Home, "Artist shelves"),
    SettingEntry(SettingsFolder.Home, "Randomize home order"),
    SettingEntry(SettingsFolder.Home, "Quick picks source"),
    SettingEntry(SettingsFolder.Storage, "Clear play history"),
    SettingEntry(SettingsFolder.Storage, "Clear image cache"),
    SettingEntry(SettingsFolder.Storage, "Back up library and settings"),
    SettingEntry(SettingsFolder.Storage, "Restore from a backup"),
    SettingEntry(SettingsFolder.About, "Source code"),
    SettingEntry(SettingsFolder.About, "Credits"),
    SettingEntry(SettingsFolder.About, "Version"),
    SettingEntry(SettingsFolder.Appearance, "Colours from the song artwork"),
    SettingEntry(SettingsFolder.Home, "YouTube Music shelves"),
    SettingEntry(SettingsFolder.Playback, "Keep playing after app is removed from recents"),
    SettingEntry(SettingsFolder.Playback, "Swipe away stops only when paused"),
    SettingEntry(SettingsFolder.Playback, "Unrestricted battery use"),
    SettingEntry(SettingsFolder.Playback, "Playback notification"),
    SettingEntry(SettingsFolder.Playback, "Skip silence"),
    SettingEntry(SettingsFolder.Playback, "Transport fades"),
    SettingEntry(SettingsFolder.Playback, "Skip failed songs"),
    SettingEntry(SettingsFolder.Playback, "Audio offload"),
    SettingEntry(SettingsFolder.Playback, "Resume on Bluetooth"),
    SettingEntry(SettingsFolder.Playback, "Sleep timer"),
    SettingEntry(SettingsFolder.Playback, "Playback speed"),
    SettingEntry(SettingsFolder.Playback, "Scrobble to ListenBrainz"),
    SettingEntry(SettingsFolder.Lyrics, "Centre lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Follow the song"),
    SettingEntry(SettingsFolder.Lyrics, "Tap a line to seek"),
    SettingEntry(SettingsFolder.Lyrics, "Source button"),
    SettingEntry(SettingsFolder.Lyrics, "Hide controls while reading"),
    SettingEntry(SettingsFolder.Lyrics, "Tinted lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Line animation"),
    SettingEntry(SettingsFolder.Lyrics, "Strict timestamp matching"),
    SettingEntry(SettingsFolder.Lyrics, "Romanized lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Romanized as main text"),
    SettingEntry(SettingsFolder.Lyrics, "Text size"),
)

private enum class SettingsFolder(val title: String, val detail: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val customise: Boolean = true) {
    None("", "", null, false),
    Profile("Your orbit", "Your name, your listening and your stats", Icons.Rounded.Home, false),
    Account("Sign in", "Your YouTube Music account", Icons.Rounded.AccountCircle, false),
    Appearance("Appearance", "Colours, backgrounds and app icon", com.orismusic.client.ui.theme.OrisIcons.Palette),
    Navigation("Navigation", "Bottom bar: effect, style, accent, size, hiding", Icons.Rounded.LinearScale),
    Motion("Motion", "Animation speed, player feel and mini player swipes", com.orismusic.client.ui.theme.OrisIcons.Speed),
    Player("Player", "Look, controls and gestures", Icons.Rounded.PlayCircle),
    Home("Home", "A quieter feed, your way", com.orismusic.client.ui.theme.OrisIcons.Home),
    Playback("Playback", "Background play, silence, Bluetooth, speed, sleep timer", com.orismusic.client.ui.theme.OrisIcons.Tune),
    Lyrics("Lyrics", "Look, reading and sources", Icons.Rounded.Subject),
    Storage("Storage and backup", "Play history, image cache, backup and restore", Icons.Rounded.Storage, false),
    About("About Oris", "Version, source code and credits", Icons.Rounded.Info, false),
}

/** One rounded card holding a run of settings rows, the way grouped settings read elsewhere. */
@Composable
private fun SettingsGroupCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Surface(
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 6.dp), content = content)
    }
}

@Composable
private fun SettingsLink(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        if (icon != null) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) { Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer) }
            androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StorageSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Storage and backup", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToggleRow(
                "Save liked songs for offline",
                "Liking a song also downloads it, so new likes keep playing without a connection.",
                com.orismusic.client.settings.OfflineSettings.autoSaveLiked,
            ) { com.orismusic.client.settings.OfflineSettings.updateAutoSaveLiked(it) }
            Spacer(Modifier.height(4.dp))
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
            val storagePrefs = remember(context) { context.getSharedPreferences("storage", android.content.Context.MODE_PRIVATE) }
            var imageCacheMb by remember { mutableStateOf(storagePrefs.getInt("image_cache_mb", 256)) }
            val cacheSteps = listOf(128, 256, 512, 1024)
            OutlinedButton(onClick = {
                val next = cacheSteps[(cacheSteps.indexOf(imageCacheMb) + 1) % cacheSteps.size]
                imageCacheMb = next
                storagePrefs.edit().putInt("image_cache_mb", next).apply()
            }) { Text("Image cache limit: $imageCacheMb MB") }
            Text(
                "Covers keep their full quality; the oldest ones drop off past this limit. Applies on the next start.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(onClick = {
                val loader = coil3.SingletonImageLoader.get(context)
                loader.memoryCache?.clear(); loader.diskCache?.clear(); imagesCleared = true
            }) { Text("Clear image cache") }
            val cacheBytes = remember(imagesCleared) { coil3.SingletonImageLoader.get(context).diskCache?.size ?: 0L }
            Text(if (imagesCleared) "Image cache cleared." else "Covers use ${"%.1f".format(cacheBytes / 1_048_576.0)} MB so they load faster. Clearing is safe.",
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
            
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("About Oris", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
                    "Oris builds on open source work. Lyrics come from LRCLIB, Better Lyrics, Unison, YouLyPlus, PaxSenix " +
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
            
            Spacer(Modifier.height(24.dp))
        }
    }
}
