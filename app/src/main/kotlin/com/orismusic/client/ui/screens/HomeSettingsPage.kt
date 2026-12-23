package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.HomeCorners
import com.orismusic.client.settings.HomeCoverSize
import com.orismusic.client.settings.HomeDensity
import com.orismusic.client.settings.HomeSection
import com.orismusic.client.settings.HomeSettings
import com.orismusic.client.settings.ShelfStyle
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisShapes

/** Everything about Home in one place. Changes apply as soon as you go back to Home. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val viewPrefs = remember(context) { context.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE) }
    val tabNames = listOf("Songs", "History", "Playlists", "Downloads", "Artists", "Albums")
    var startTab by remember { mutableIntStateOf(viewPrefs.getInt("start_tab", 2)) }
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Home & library", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomePreview()
            SettingsGroup("Home") {
                ToggleRow(
                    "Minimal Home",
                    "Continue listening, Quick picks and one discovery shelf. Off gives the full feed.",
                    HomeSettings.minimal,
                    icon = Icons.Rounded.Home,
                    tint = MaterialTheme.colorScheme.secondary,
                ) { HomeSettings.minimal = it; HomeSettings.save() }
                ToggleRow(
                    "Oris logo",
                    "A small mark in the top-left corner over the banner.",
                    HomeSettings.logo,
                    icon = Icons.Rounded.AutoAwesome,
                    tint = MaterialTheme.colorScheme.tertiary,
                ) { HomeSettings.logo = it; HomeSettings.save() }
                ChoiceRow(
                    "Start on this tab",
                    tabNames,
                    tabNames[startTab],
                    { it },
                    icon = Icons.Rounded.LibraryMusic,
                    tint = MaterialTheme.colorScheme.secondary,
                    detail = "The library tab the app opens on.",
                ) {
                    startTab = tabNames.indexOf(it)
                    viewPrefs.edit().putInt("start_tab", startTab).apply()
                }
            }
            SettingsGroup("Sections") {
                Text(
                    "These extra sections appear when Minimal Home is off.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                )
                ToggleRow(
                    "Top banner",
                    "The big artwork banner at the top. Off gives a plain header.",
                    HomeSettings.bannerOn,
                    icon = Icons.Rounded.Landscape,
                    tint = MaterialTheme.colorScheme.secondary,
                ) { HomeSettings.hero = it; if (it) HomeSettings.minimalBanner = true; HomeSettings.save() }
                ToggleRow(
                    "YouTube Music shelves",
                    "The shelves from YouTube Music below your own.",
                    HomeSettings.youtube,
                    icon = Icons.Rounded.OndemandVideo,
                    tint = MaterialTheme.colorScheme.tertiary,
                ) { HomeSettings.youtube = it; HomeSettings.save() }
                ToggleRow(
                    "Podcasts",
                    "Show podcasts on Home. Off hides them everywhere in the feed.",
                    HomeSettings.podcasts,
                    icon = Icons.Rounded.Radio,
                    tint = MaterialTheme.colorScheme.secondary,
                ) { HomeSettings.podcasts = it; HomeSettings.save() }
                Text(
                    "Order",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
                )
                Text(
                    "Switch a section off, or move it up and down.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                )
                HomeSettings.order.toList().forEach { sec -> SectionRow(sec) }
                ToggleRow(
                    "Randomize home order",
                    "Shuffle the sections each time the app starts. Continue listening stays on top.",
                    HomeSettings.randomOrder,
                    icon = Icons.Rounded.Shuffle,
                    tint = MaterialTheme.colorScheme.tertiary,
                ) { HomeSettings.randomOrder = it; HomeSettings.save() }
            }
            SettingsGroup("Layout") {
                ChoiceRow(
                    "Spacing",
                    HomeDensity.entries,
                    HomeSettings.density,
                    { it.label },
                    icon = Icons.Rounded.Tune,
                    tint = MaterialTheme.colorScheme.secondary,
                ) { HomeSettings.density = it; HomeSettings.save() }
                ChoiceRow(
                    "Cover size",
                    HomeCoverSize.entries,
                    HomeSettings.coverSize,
                    { it.label },
                    icon = Icons.Rounded.Photo,
                    tint = MaterialTheme.colorScheme.tertiary,
                ) { HomeSettings.coverSize = it; HomeSettings.save() }
                ChoiceRow(
                    "Cover corners",
                    HomeCorners.entries,
                    HomeSettings.corners,
                    { it.label },
                    icon = Icons.Rounded.Style,
                    tint = MaterialTheme.colorScheme.secondary,
                ) { HomeSettings.corners = it; HomeSettings.save() }
                ChoiceRow(
                    "Recently played style",
                    ShelfStyle.entries,
                    HomeSettings.shelfStyle,
                    { it.label },
                    icon = Icons.Rounded.QueueMusic,
                    tint = MaterialTheme.colorScheme.tertiary,
                ) { HomeSettings.shelfStyle = it; HomeSettings.save() }
                ChoiceRow(
                    "Artist shelves",
                    listOf(1, 2, 3, 4, 5),
                    HomeSettings.becauseCount,
                    { "$it" },
                    icon = Icons.Rounded.Waves,
                    tint = MaterialTheme.colorScheme.secondary,
                    detail = "How many because-you-listen-to shelves to show.",
                ) { HomeSettings.becauseCount = it; HomeSettings.save() }
            }
            SettingsGroup("Reset") {
                Row(
                    Modifier.fillMaxWidth().clip(OrisShapes.Row)
                        .pressClickable({ HomeSettings.reset() }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.Refresh, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Reset Home", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Puts every setting on this page back to its default.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text("Reset", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@Composable
private fun SectionRow(sec: HomeSection) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(sec.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = { HomeSettings.move(sec, -1) }) { Text("Up") }
        TextButton(onClick = { HomeSettings.move(sec, 1) }) { Text("Down") }
        Switch(checked = HomeSettings.visible(sec), onCheckedChange = { HomeSettings.setVisible(sec, it) })
    }
}

/** A small sample of a shelf. It follows the cover size, corners, spacing and shelf style chosen below. */
@Composable
private fun HomePreview() {
    val k = HomeSettings.coverSize.k
    val side = (64 * k).dp
    val colors = listOf(0xFF8E5B52, 0xFF4F6B5E, 0xFF6C5A86, 0xFF8A7A52)
    androidx.compose.material3.Surface(
        shape = com.orismusic.client.ui.theme.OrisShapes.Panel,
        color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy((HomeSettings.density.gap / 2).dp)) {
            if (HomeSettings.bannerOn) {
                val deck = HomeSettings.heroStyle == com.orismusic.client.settings.HeroStyle.Deck
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().height(if (deck) 70.dp else 54.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(if (deck) 20.dp else 6.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF5B4A47), androidx.compose.ui.graphics.Color(0xFF2D2625)))),
                    contentAlignment = Alignment.Center,
                ) { Text(if (deck) "Deck" else "Banner", style = MaterialTheme.typography.labelMedium, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f)) }
            }
            Text(if (HomeSettings.minimal) "Continue listening" else "Recently played", style = MaterialTheme.typography.titleSmall, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.9f))
            val scatter = HomeSettings.shelfStyle == com.orismusic.client.settings.ShelfStyle.Scatter
            Row(horizontalArrangement = Arrangement.spacedBy(if (scatter) (-8).dp else 10.dp)) {
                colors.take(4).forEachIndexed { i, c ->
                    androidx.compose.foundation.layout.Box(
                        Modifier.size(side)
                            .androidx_graphics(if (scatter) (if (i % 2 == 0) -3.5f else 3f) else 0f, if (scatter && i % 2 == 1) 6f else 0f)
                            .clip(HomeSettings.corners.shape(16))
                            .background(androidx.compose.ui.graphics.Color(c)),
                    )
                }
            }
        }
    }
}

private fun Modifier.androidx_graphics(rotation: Float, shiftDp: Float): Modifier =
    this.graphicsLayer { rotationZ = rotation; translationY = shiftDp.dp.toPx() }
