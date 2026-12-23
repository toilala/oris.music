package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.HomeSettings
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisShapes

/** What the app recommends, and the history it learns from. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecsSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Recommendations & history", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsGroup("Quick picks") {
                ChoiceRow(
                    "Quick picks source",
                    com.orismusic.client.settings.QuickPicksSource.entries,
                    HomeSettings.quickPicks,
                    { it.label },
                    icon = Icons.Rounded.AutoAwesome,
                    tint = MaterialTheme.colorScheme.secondary,
                    detail = "Where the songs on the first shelf come from.",
                ) { HomeSettings.quickPicks = it; HomeSettings.save() }
            }
            SettingsGroup("Play history") {
                val libraryStore = remember(context) { com.orismusic.client.library.LibraryStore.get(context) }
                val historyCount by libraryStore.history.collectAsState()
                val empty = historyCount.isEmpty()
                Row(
                    Modifier.fillMaxWidth().clip(OrisShapes.Row)
                        .pressClickable({ if (!empty) libraryStore.clearHistory() }, 0.98f)
                        .padding(horizontal = 4.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SettingsRowIcon(Icons.Rounded.History, MaterialTheme.colorScheme.tertiary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Clear play history", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (empty) "Nothing played yet. Liked songs and playlists are never touched."
                            else "${historyCount.size} recently played songs, kept on this phone only.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        "Clear",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (empty) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
            }
            SettingsGroup("Discovery filters") {
                Text(
                    "Hidden and disliked songs and blocked artists stay out of Quick picks. Remove one to bring it back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                )
                DiscoveryFiltersSection()
            }
        }
    }
}

@Composable
private fun DiscoveryFiltersSection() {
    val store = com.orismusic.client.library.DiscoveryFilterStore.get(androidx.compose.ui.platform.LocalContext.current)
    val filters = store.filters.collectAsState().value
    FilterGroup("Hidden songs", filters.hidden.map { it.id to listOf(it.title, it.artist) }, "Nothing hidden yet.") { store.unhide(it) }
    FilterGroup("Disliked songs", filters.disliked.map { it.id to listOf(it.title, it.artist) }, "Nothing disliked yet.") { store.undislike(it) }
    FilterGroup("Blocked artists", filters.blockedArtists.map { it to listOf(it, "") }, "No blocked artists yet.") { store.unblockArtist(it) }
}

@Composable
private fun FilterGroup(
    title: String,
    entries: List<Pair<String, List<String>>>,
    emptyText: String,
    onRemove: (String) -> Unit,
) {
    Text(
        "$title (${entries.size})",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
    )
    if (entries.isEmpty()) {
        Text(
            emptyText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        return
    }
    entries.forEach { (key, label) ->
        Row(
            Modifier.fillMaxWidth().clip(OrisShapes.Row)
                .pressClickable({ onRemove(key) }, 0.98f)
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(label[0], style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                if (label[1].isNotEmpty()) Text(
                    label[1],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Text("Remove", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
