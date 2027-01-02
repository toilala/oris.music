package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Download
import androidx.compose.foundation.layout.*
import com.orismusic.client.ui.components.pressClickable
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
 * Settings home: five groups, one card each, every page one tap away.
 * Detail lives inside the pages so this stays a short, scannable list.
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
                SettingsFolder.Customization -> CustomizationScreen(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Looks -> LooksSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Theme -> AppearanceSettingsPage(onBack = { openPage = SettingsFolder.None }, connection = connection)
                SettingsFolder.TextIcons -> TextIconsSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Player -> PlayerSettingsPage(onBack = { openPage = SettingsFolder.None }, connection = connection)
                SettingsFolder.Lyrics -> LyricsProviderSettings(onBack = { openPage = SettingsFolder.None }, connection = connection)
                SettingsFolder.Home -> HomeSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Tabs -> NavigationSettings(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Playback -> PlaybackSettingsPage(onBack = { openPage = SettingsFolder.None }, connection = connection)
                SettingsFolder.Sound -> SoundSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Gestures -> GesturesSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Downloads -> DownloadsSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Recommendations -> RecsSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Accounts -> AccountsSettingsPage(onBack = { openPage = SettingsFolder.None }, onSignIn = { openPage = SettingsFolder.Account })
                SettingsFolder.Backup -> BackupAboutSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Guide -> GuidePage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.Widgets -> WidgetSettingsPage(onBack = { openPage = SettingsFolder.None })
                SettingsFolder.None -> Unit
            }
        }
        return
    }
    // Settings is a page like any other, so it takes the app's one deep page colour instead of
    // sitting on the theme's black.
    val page = com.orismusic.client.ui.player.skin.rememberContentPage(null)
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
            Modifier.fillMaxSize().background(page).padding(padding)
                .verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            var settingsQuery by remember { mutableStateOf("") }
            val fieldLook = com.orismusic.client.settings.AppearanceSettings.brutalist
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                placeholder = { Text("Search settings") },
                singleLine = true,
                shape = if (fieldLook) androidx.compose.ui.graphics.RectangleShape else androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
                colors = if (fieldLook) OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                    unfocusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                    cursorColor = androidx.compose.ui.graphics.Color(0xFFC6321B),
                ) else OutlinedTextFieldDefaults.colors(),
                modifier = Modifier.fillMaxWidth(),
            )
            if (settingsQuery.isNotBlank()) {
                // Ranked, not index order: a row whose own name matches comes before one that
                // only matched a keyword, and rows that match the same way read alphabetically.
                val query = settingsQuery.trim()
                val matches = settingsIndex
                    .mapNotNull { entry ->
                        val score = when {
                            entry.title.startsWith(query, true) -> 0
                            entry.title.contains(query, true) -> 1
                            entry.keywords.split(' ').any { it.startsWith(query, true) } -> 2
                            entry.keywords.contains(query, true) -> 3
                            entry.folder.title.contains(query, true) -> 4
                            entry.folder.detail.contains(query, true) -> 5
                            else -> return@mapNotNull null
                        }
                        score to entry
                    }
                    .sortedWith(compareBy({ it.first }, { it.second.title.lowercase() }))
                    .map { it.second }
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
                val profileLook = com.orismusic.client.settings.AppearanceSettings.brutalist
                val profileName = com.orismusic.client.settings.ProfileSettings.display
                Row(
                    Modifier.fillMaxWidth().clickable { openPage = SettingsFolder.Profile }.padding(horizontal = if (profileLook) 16.dp else 20.dp, vertical = 14.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    if (profileLook) {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(44.dp)
                                .border(1.dp, androidx.compose.ui.graphics.Color(0xFF101010)),
                            contentAlignment = androidx.compose.ui.Alignment.Center,
                        ) {
                            Text(
                                profileName.take(1).uppercase(),
                                color = androidx.compose.ui.graphics.Color(0xFF101010),
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                fontSize = 16.sp,
                            )
                        }
                    } else {
                        ProfileBadge(profileName, 48.dp)
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            profileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (profileLook) androidx.compose.ui.graphics.Color(0xFF101010) else MaterialTheme.colorScheme.onSurface,
                            fontWeight = if (profileLook) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        )
                        Text(
                            "Your orbit: name, listening and stats",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (profileLook) androidx.compose.ui.graphics.Color(0xFF565350) else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = if (profileLook) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                        )
                    }
                    if (!profileLook) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                }
            }
            for (group in 1..5) {
                if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
                    Text(
                        groupTitle(group).uppercase(),
                        color = androidx.compose.ui.graphics.Color(0xFFC6321B),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        fontSize = 10.5.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(start = 2.dp, top = 20.dp, bottom = 8.dp),
                    )
                } else {
                    Text(groupTitle(group), style = MaterialTheme.typography.titleSmall, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 4.dp))
                }
                SettingsGroupCard {
                    SettingsFolder.entries.filter { it.group == group }.forEach { folder ->
                        SettingsLink(folder.title, folder.detail, folder.icon) { openPage = folder }
                    }
                }
            }
            }
        }
    }
}

private fun groupTitle(group: Int): String = when (group) {
    1 -> "Make it yours"
    2 -> "Listening"
    3 -> "Your music"
    4 -> "Connections"
    else -> "App"
}

private data class SettingEntry(val folder: SettingsFolder, val title: String, val keywords: String = "")

// Every row in the pages above, so the settings home search can find it.
private val settingsIndex = listOf(
    SettingEntry(SettingsFolder.Customization, "Surface style"),
    SettingEntry(SettingsFolder.Looks, "Save this look"),
    SettingEntry(SettingsFolder.Theme, "App theme", "dark light theme colour color mode"),
    SettingEntry(SettingsFolder.Theme, "Pure black", "amoled black oled dark battery"),
    SettingEntry(SettingsFolder.Theme, "Adaptive player background", "player background artwork colour color"),
    SettingEntry(SettingsFolder.Theme, "Hide status bar", "status bar fullscreen full screen clock battery"),
    SettingEntry(SettingsFolder.Theme, "Wallpaper colours", "wallpaper colour color monet system"),
    SettingEntry(SettingsFolder.Theme, "Colours from the song artwork"),
    SettingEntry(SettingsFolder.TextIcons, "App icon", "icon logo launcher home screen"),
    SettingEntry(SettingsFolder.Tabs, "Selection effect"),
    SettingEntry(SettingsFolder.Tabs, "Bar style"),
    SettingEntry(SettingsFolder.Tabs, "Accent"),
    SettingEntry(SettingsFolder.Tabs, "Width"),
    SettingEntry(SettingsFolder.Tabs, "Icon size"),
    SettingEntry(SettingsFolder.Tabs, "Tap feedback"),
    SettingEntry(SettingsFolder.Tabs, "Distance from the bottom", "bottom bar position height raise"),
    SettingEntry(SettingsFolder.Tabs, "Hide while scrolling"),
    SettingEntry(SettingsFolder.Tabs, "Mini player swipes"),
    SettingEntry(SettingsFolder.Player, "Animation speed", "motion speed animation slow fast"),
    SettingEntry(SettingsFolder.Player, "Player animation", "motion feel movement speed animation"),
    SettingEntry(SettingsFolder.Player, "Player style", "style look theme player"),
    SettingEntry(SettingsFolder.Player, "Background"),
    SettingEntry(SettingsFolder.Player, "Button size"),
    SettingEntry(SettingsFolder.Player, "Play glyph"),
    SettingEntry(SettingsFolder.Player, "Skip buttons"),
    SettingEntry(SettingsFolder.Player, "Transport buttons"),
    SettingEntry(SettingsFolder.Player, "Seek bar", "seek bar scrub slider progress"),
    SettingEntry(SettingsFolder.Player, "Volume bar", "volume bar fader slider thickness weight level"),
    SettingEntry(SettingsFolder.Player, "Volume thumb", "volume thumb knob handle size fader"),
    SettingEntry(SettingsFolder.Player, "Volume vibration", "volume vibration haptics buzz fader"),
    SettingEntry(SettingsFolder.Player, "Video artwork", "moving canvas video animated loop artwork"),
    SettingEntry(SettingsFolder.Player, "Moving artist header"),
    SettingEntry(SettingsFolder.Player, "Status bar over player"),
    SettingEntry(SettingsFolder.Player, "Navigation bar under player"),
    SettingEntry(SettingsFolder.Player, "Time left"),
    SettingEntry(SettingsFolder.Sound, "Format badge"),
    SettingEntry(SettingsFolder.Sound, "Sample rate in badge"),
    SettingEntry(SettingsFolder.Sound, "Audio offload", "offload battery power sound"),
    SettingEntry(SettingsFolder.Sound, "Fade between songs", "fade crossfade gap silence transition between songs"),
    SettingEntry(SettingsFolder.Sound, "Equalizer", "eq bass treble bands sound"),
    SettingEntry(SettingsFolder.Gestures, "Artwork swipe sensitivity"),
    SettingEntry(SettingsFolder.Gestures, "Tapping a song"),
    SettingEntry(SettingsFolder.Gestures, "Vibration", "haptics vibration buzz"),
    SettingEntry(SettingsFolder.Home, "Minimal Home"),
    SettingEntry(SettingsFolder.Home, "Top banner"),
    SettingEntry(SettingsFolder.Home, "Oris logo"),
    SettingEntry(SettingsFolder.Home, "Cover size", "artwork cover size album art"),
    SettingEntry(SettingsFolder.Home, "Cover corners", "corners rounded radius artwork"),
    SettingEntry(SettingsFolder.Home, "Spacing", "spacing gap density compact"),
    SettingEntry(SettingsFolder.Home, "Recently played style", "history recently played row shelf"),
    SettingEntry(SettingsFolder.Home, "Artist shelves"),
    SettingEntry(SettingsFolder.Home, "Randomize home order"),
    SettingEntry(SettingsFolder.Home, "YouTube Music shelves"),
    SettingEntry(SettingsFolder.Home, "Start on this tab", "default start tab launch open"),
    SettingEntry(SettingsFolder.Downloads, "Save liked songs for offline", "download offline save liked songs"),
    SettingEntry(SettingsFolder.Downloads, "Clear image cache", "cache storage clear images space"),
    SettingEntry(SettingsFolder.Downloads, "Image cache limit"),
    SettingEntry(SettingsFolder.Recommendations, "Clear play history"),
    SettingEntry(SettingsFolder.Recommendations, "Quick picks source"),
    SettingEntry(SettingsFolder.Recommendations, "Hidden songs"),
    SettingEntry(SettingsFolder.Recommendations, "Blocked artists"),
    SettingEntry(SettingsFolder.Backup, "Back up library and settings"),
    SettingEntry(SettingsFolder.Backup, "Restore from a backup"),
    SettingEntry(SettingsFolder.Backup, "Source code"),
    SettingEntry(SettingsFolder.Backup, "Credits"),
    SettingEntry(SettingsFolder.Backup, "Playback diagnostics"),
    SettingEntry(SettingsFolder.Backup, "Version"),
    SettingEntry(SettingsFolder.Guide, "What's new", "guide release notes changelog what changed new"),
    SettingEntry(SettingsFolder.Guide, "What changed in the last few builds", "guide release notes builds"),
    SettingEntry(SettingsFolder.Widgets, "Widget cover", "widget home screen cover artwork art"),
    SettingEntry(SettingsFolder.Widgets, "Widget artist line", "widget artist subtitle"),
    SettingEntry(SettingsFolder.Widgets, "Widget controls", "widget buttons transport play pause next"),
    SettingEntry(SettingsFolder.Widgets, "Widget background", "widget background album art plain"),
    SettingEntry(SettingsFolder.Playback, "Keep playing after app is removed from recents"),
    SettingEntry(SettingsFolder.Playback, "Swipe away stops only when paused"),
    SettingEntry(SettingsFolder.Playback, "Unrestricted battery use"),
    SettingEntry(SettingsFolder.Playback, "Playback notification"),
    SettingEntry(SettingsFolder.Playback, "Skip silence"),
    SettingEntry(SettingsFolder.Playback, "Skip failed songs"),
    SettingEntry(SettingsFolder.Playback, "Hide explicit tracks", "explicit clean censored skip filter songs"),
    SettingEntry(SettingsFolder.Playback, "Resume on Bluetooth"),
    SettingEntry(SettingsFolder.Playback, "Sleep timer"),
    SettingEntry(SettingsFolder.Playback, "Playback speed"),
    SettingEntry(SettingsFolder.Accounts, "Scrobble to ListenBrainz"),
    SettingEntry(SettingsFolder.Accounts, "Now playing"),
    SettingEntry(SettingsFolder.Accounts, "Sign in"),
    SettingEntry(SettingsFolder.Lyrics, "Centre lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Follow the song"),
    SettingEntry(SettingsFolder.Lyrics, "Tap a line to seek"),
    SettingEntry(SettingsFolder.Lyrics, "Source button"),
    SettingEntry(SettingsFolder.Lyrics, "Hide controls while reading"),
    SettingEntry(SettingsFolder.Lyrics, "Lyrics colours"),
    SettingEntry(SettingsFolder.Lyrics, "Line animation"),
    SettingEntry(SettingsFolder.Lyrics, "Strict timestamp matching"),
    SettingEntry(SettingsFolder.Lyrics, "Romanized lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Romanized as main text"),
    SettingEntry(SettingsFolder.Lyrics, "Translated lyrics"),
    SettingEntry(SettingsFolder.Lyrics, "Text size"),
)

private enum class SettingsFolder(val title: String, val detail: String, val icon: androidx.compose.ui.graphics.vector.ImageVector? = null, val group: Int = 0) {
    None("", "", null, 0),
    Profile("Your orbit", "Your name, your listening and your stats", com.orismusic.client.ui.theme.OrisIcons.Home, 0),
    Account("Sign in", "Your YouTube Music account", Icons.Rounded.AccountCircle, 0),
    Customization("Customization", "The bar's style, glass, shape and selection", Icons.Rounded.Tune, 1),
    Looks("Looks", "Saved looks: switch the whole app's style with one tap", Icons.Rounded.Style, 1),
    Theme("Theme & colors", "App theme, accents and the player background", com.orismusic.client.ui.theme.OrisIcons.Palette, 1),
    TextIcons("Text & icons", "App icon and navigation labels", Icons.Rounded.TextFields, 1),
    Player("Player", "Look, controls and motion", Icons.Rounded.PlayCircle, 1),
    Lyrics("Lyrics & sing", "Look, reading and sources", Icons.Rounded.Subject, 1),
    Home("Home & library", "A quieter feed, your way", com.orismusic.client.ui.theme.OrisIcons.Home, 1),
    Tabs("Tabs & mini player", "Bottom bar: effect, style, accent, size, hiding", Icons.Rounded.LinearScale, 1),
    Playback("Playback", "Background play, silence, Bluetooth, speed, sleep timer", com.orismusic.client.ui.theme.OrisIcons.Tune, 2),
    Sound("Sound & quality", "Equalizer, offload, fades and the format badge", Icons.Rounded.Equalizer, 2),
    Gestures("Gestures & buttons", "Swipes, taps and vibration", Icons.Rounded.TouchApp, 2),
    Downloads("Downloads & data", "Offline saves and the image cache", Icons.Rounded.Download, 3),
    Recommendations("Recommendations & history", "Quick picks, filters and your play history", Icons.Rounded.AutoAwesome, 3),
    Accounts("Accounts & sharing", "YouTube Music and ListenBrainz", Icons.Rounded.AccountCircle, 4),
    Backup("Backup & about", "Backup, restore, version and credits", Icons.Rounded.Info, 5),
    Guide("Guide", "What changed in the last few builds", Icons.Rounded.Info, 5),
    Widgets("Widgets", "What the home-screen widgets show", com.orismusic.client.ui.theme.OrisIcons.Home, 5),
}

/** One rounded card holding a run of settings rows, the way grouped settings read elsewhere. */
@Composable
private fun SettingsGroupCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    // In the Look a group is a boxed sheet of paper ruled off from the next one, not a soft card.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        Column(
            Modifier.fillMaxWidth()
                .border(1.dp, androidx.compose.ui.graphics.Color(0xFF101010)),
            content = content,
        )
        return
    }
    // No card behind a group: the rows sit on the page itself, ruled off from one another, so
    // settings reads as a list rather than a stack of boxes.
    Column(Modifier.fillMaxWidth(), content = content)
}

@Composable
private fun SettingsLink(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        // A row here is a red mark, the name in ink, the detail in small mono, and a rule.
        Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.layout.Box(
                    Modifier.align(androidx.compose.ui.Alignment.Top)
                        .padding(top = 6.dp)
                        .size(6.dp)
                        .background(androidx.compose.ui.graphics.Color(0xFFC6321B)),
                )
                androidx.compose.foundation.layout.Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        color = androidx.compose.ui.graphics.Color(0xFF101010),
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        detail,
                        color = androidx.compose.ui.graphics.Color(0xFF565350),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.6.sp,
                    )
                }
            }
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)),
            )
        }
        return
    }
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 14.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f))
                androidx.compose.foundation.layout.Spacer(Modifier.width(16.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f))
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
        }
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DownloadsSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Downloads & data", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ToggleRow(
                "Save liked songs for offline",
                "Liking a song also downloads it, so new likes keep playing without a connection.",
                com.orismusic.client.settings.OfflineSettings.autoSaveLiked,
                icon = Icons.Rounded.Favorite,
                tint = MaterialTheme.colorScheme.primary,
            ) { com.orismusic.client.settings.OfflineSettings.updateAutoSaveLiked(it) }
            ToggleRow(
                "Offline only",
                "Play only what is already saved on the phone. Nothing reaches the network for playback, so a saved library keeps working with no connection.",
                com.orismusic.client.settings.OfflineSettings.offlineOnly,
                icon = Icons.Rounded.CloudOff,
                tint = MaterialTheme.colorScheme.tertiary,
            ) { com.orismusic.client.settings.OfflineSettings.updateOfflineOnly(it) }
            ChoiceRow(
                "Download storage limit",
                listOf(0, 1000, 2000, 5000, 10000),
                com.orismusic.client.settings.OfflineSettings.storageCapMb,
                { if (it == 0) "No limit" else if (it >= 1000) "${it / 1000} GB" else "$it MB" },
                icon = Icons.Rounded.Storage, tint = MaterialTheme.colorScheme.secondary,
                detail = "Saved songs stop growing at this size; nothing already saved is deleted.",
            ) { com.orismusic.client.settings.OfflineSettings.updateStorageCapMb(it) }
            // The cap is his own limit doing its job, so it says so and says where to change it,
            // rather than borrowing the word the app uses when something actually broke.
            val capReached by com.orismusic.client.playback.OfflineAudio.capBlocked.collectAsState()
            if (capReached) {
                Text(
                    "A download did not start because your saved songs are at the size limit. Raise the limit above to let new ones in; nothing already saved was deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                )
            }
            Spacer(Modifier.height(4.dp))
            var imagesCleared by remember { mutableStateOf(false) }
            val storagePrefs = remember(context) { context.getSharedPreferences("storage", android.content.Context.MODE_PRIVATE) }
            var imageCacheMb by remember { mutableStateOf(storagePrefs.getInt("image_cache_mb", 256)) }
            val cacheSteps = listOf(128, 256, 512, 1024)
            // Same row shape as the rest of settings: a mark, a title, one line saying what it
            // does, and the value on the right. The two buttons this page used to have read as a
            // different app next to every other page.
            ChoiceRow(
                "Image cache limit", cacheSteps, imageCacheMb, { "$it MB" },
                icon = Icons.Rounded.Photo, tint = MaterialTheme.colorScheme.secondary,
                detail = "Covers keep their quality; the oldest drop off past this.",
            ) { next ->
                imageCacheMb = next
                storagePrefs.edit().putInt("image_cache_mb", next).apply()
            }
            Row(
                Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                    .pressClickable({
                        val loader = coil3.SingletonImageLoader.get(context)
                        loader.memoryCache?.clear(); loader.diskCache?.clear(); imagesCleared = true
                    }, 0.98f)
                    .padding(horizontal = 4.dp, vertical = 14.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                SettingsRowIcon(Icons.Rounded.Delete, MaterialTheme.colorScheme.tertiary)
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text("Clear image cache", style = MaterialTheme.typography.bodyLarge)
                    Text("Removes the saved covers. Nothing you own is touched.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("Clear", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Text(" ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            val cacheBytes = remember(imagesCleared) { coil3.SingletonImageLoader.get(context).diskCache?.size ?: 0L }
            Text(if (imagesCleared) "Image cache cleared." else "Covers use ${"%.1f".format(cacheBytes / 1_048_576.0)} MB so they load faster. Clearing is safe.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * One build and the few things in it a listener would notice. Written the way he would say
 * them, and only for what actually shipped.
 */
private data class GuideBuild(val version: String, val lines: List<String>)

private val guideBuilds = listOf(
    GuideBuild(
        "3.2.6",
        listOf(
            "A cover you replace no longer leaves its old image sitting on the phone.",
            "In the queue, a drag can cross between the songs you added and the ones the list would play next.",
            "A track now shows how many times you have played it.",
        ),
    ),
    GuideBuild(
        "3.2.5",
        listOf(
            "A tag you correct shows on the player, the mini player and the tray, not just in the library.",
            "The cover field takes a photo from your phone instead of a link.",
        ),
    ),
    GuideBuild(
        "3.2.4",
        listOf(
            "Album pages number the tracks in the order the record was pressed.",
            "Title, artist, album and cover can be edited on one song or on many at once.",
        ),
    ),
    GuideBuild(
        "3.2.3",
        listOf(
            "Multi-select in the library, with bulk playlist and download.",
            "The sleep timer can pause, end the track, or fade out over twelve seconds.",
        ),
    ),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val settings = com.orismusic.client.playback.WidgetSettings.read(context)
    fun redraw() {
        settings.save()
        runCatching { com.orismusic.client.playback.OrisWidget.pushUpdate(context) }
    }
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Widgets", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                "The player widget shrinks and grows with the space you give it: small keeps the cover and one line, wider brings the artist and the buttons back.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ToggleRow("Show the cover", "The album art at the left of the widget.", settings.showCover) {
                settings.showCover = it; redraw()
            }
            ToggleRow("Show the title", "The song name.", settings.showTitle) {
                settings.showTitle = it; redraw()
            }
            ToggleRow("Show the artist", "The artist line under the title. Hidden automatically when the widget is small.", settings.showArtist) {
                settings.showArtist = it; redraw()
            }
            ToggleRow("Show the controls", "Previous, play or pause, and next. A small widget keeps only play.", settings.showControls) {
                settings.showControls = it; redraw()
            }
            ToggleRow("Background follows the cover", "The album art fills the widget behind the text, dimmed so the title stays readable. Off keeps the plain surface.", settings.artBackground) {
                settings.artBackground = it; redraw()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuidePage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("What's new", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                "The last few builds, and only the parts you would notice.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            guideBuilds.forEach { build ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        build.version,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    )
                    build.lines.forEach { line ->
                        Row {
                            Text("\u00b7  ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(line, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupAboutSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Backup & about", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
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
            var confirmRestore by remember { mutableStateOf(false) }
            OutlinedButton(
                onClick = { confirmRestore = true },
                enabled = !backupBusy,
            ) { Text("Restore from a backup") }
            if (confirmRestore) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { confirmRestore = false },
                    title = { Text("Replace what is on this phone?") },
                    text = {
                        Text(
                            "Restoring puts the file's songs, playlists, tag edits, play counts and settings over the ones on this phone. Anything you added since that backup is gone. Your account keys are not in the file and are left alone.",
                        )
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(onClick = {
                            confirmRestore = false
                            backupReader.launch(arrayOf("application/json", "text/*"))
                        }) { Text("Choose the file") }
                    },
                    dismissButton = {
                        androidx.compose.material3.TextButton(onClick = { confirmRestore = false }) { Text("Cancel") }
                    },
                )
            }
            Text(
                backupNote ?: "One JSON file: songs, playlists, tag edits, play counts and your settings. Account keys and downloads stay on the phone and are never written into it. The file is not encrypted, so keep it somewhere you trust.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            var diagnosticOpen by remember { mutableStateOf(false) }
            val failureActive by com.orismusic.client.utils.PlaybackDiagnostic.activeFailure.collectAsState()
            OutlinedButton(onClick = { diagnosticOpen = true }) {
                Text(if (failureActive != null) "Playback diagnostics - issue found" else "Playback diagnostics")
            }
            if (diagnosticOpen) com.orismusic.client.ui.components.DiagnosticHistoryDialog { diagnosticOpen = false }
            // Updates come from our own releases page, so nobody has to hunt for the APK.
            var updateState by remember { mutableStateOf<com.orismusic.client.utils.OrisUpdater.State>(com.orismusic.client.utils.OrisUpdater.State.Idle) }
            var updateSheet by remember { mutableStateOf<com.orismusic.client.utils.OrisUpdater.Release?>(null) }
            var updateProgress by remember { mutableStateOf<Int?>(null) }
            var updateNote by remember { mutableStateOf<String?>(null) }
            val updateScope = rememberCoroutineScope()
            OutlinedButton(
                enabled = updateState !is com.orismusic.client.utils.OrisUpdater.State.Checking,
                onClick = {
                    updateScope.launch {
                        updateState = com.orismusic.client.utils.OrisUpdater.State.Checking
                        updateState = com.orismusic.client.utils.OrisUpdater.check(context)
                        (updateState as? com.orismusic.client.utils.OrisUpdater.State.Newer)?.let { updateSheet = it.release }
                    }
                },
            ) {
                val label = (updateState as? com.orismusic.client.utils.OrisUpdater.State.Newer)?.let { "Update to ${it.release.version}" }
                Text(label ?: "Check for updates")
            }
            when (val s = updateState) {
                is com.orismusic.client.utils.OrisUpdater.State.Newer ->
                    Text("Version ${s.release.version} is available.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is com.orismusic.client.utils.OrisUpdater.State.Current ->
                    Text("You are on the latest version.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is com.orismusic.client.utils.OrisUpdater.State.Failed ->
                    Text("Could not check for updates: ${s.reason}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> Unit
            }
            updateNote?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            updateSheet?.let { release ->
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { updateSheet = null },
                    title = { Text("Oris ${release.version}") },
                    text = {
                        Column {
                            release.notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                            updateProgress?.let { Text("Downloading... $it%", style = MaterialTheme.typography.bodySmall) }
                        }
                    },
                    confirmButton = {
                        androidx.compose.material3.TextButton(
                            enabled = updateProgress == null,
                            onClick = {
                                updateScope.launch {
                                    updateProgress = 0
                                    val file = runCatching {
                                        com.orismusic.client.utils.OrisUpdater.download(context, release) { updateProgress = it }
                                    }.getOrNull()
                                    updateProgress = null
                                    when {
                                        file == null -> updateNote = "The download failed. Try again later."
                                        !com.orismusic.client.utils.OrisUpdater.canInstall(context) -> {
                                            updateNote = "Android needs your permission to install apps from Oris. Allow it on the page that just opened, then tap Update again."
                                            com.orismusic.client.utils.OrisUpdater.openInstallPermission(context)
                                        }
                                        !com.orismusic.client.utils.OrisUpdater.install(context, file) ->
                                            updateNote = "That file is not newer than the version you have, so it was not installed."
                                        else -> updateNote = "The system installer will ask you to confirm."
                                    }
                                }
                            },
                        ) { Text(if (updateProgress == null) "Download and install" else "Downloading") }
                    },
                    dismissButton = { androidx.compose.material3.TextButton(onClick = { updateSheet = null }) { Text("Not now") } },
                )
            }
            val versionName = remember(context) {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "dev"
            }
            Text(
                "Oris Music $versionName, ${com.orismusic.client.settings.PlayerSettings.skin.label} face",
                style = MaterialTheme.typography.bodyMedium,
            )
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
