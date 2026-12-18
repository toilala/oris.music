package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.HomeSettings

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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceRow("Quick picks source", com.orismusic.client.settings.QuickPicksSource.entries, HomeSettings.quickPicks, { it.label }) { HomeSettings.quickPicks = it; HomeSettings.save() }
            Spacer(Modifier.height(8.dp))
            Text("Play history", style = MaterialTheme.typography.titleMedium)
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
            Spacer(Modifier.height(8.dp))
            Text("Discovery filters", style = MaterialTheme.typography.titleMedium)
            DiscoveryFiltersSection()
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DiscoveryFiltersSection() {
    val store = com.orismusic.client.library.DiscoveryFilterStore.get(androidx.compose.ui.platform.LocalContext.current)
    val filters = store.filters.collectAsState().value
    Text("Hidden and disliked songs and blocked artists stay out of Quick picks. Remove one to bring it back.",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
    Spacer(Modifier.height(10.dp))
    Text("$title (${entries.size})", style = MaterialTheme.typography.titleSmall)
    if (entries.isEmpty()) {
        Text(emptyText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    entries.forEach { (key, label) ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(label[0], style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                if (label[1].isNotEmpty()) Text(label[1], style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            TextButton(onClick = { onRemove(key) }) { Text("Remove") }
        }
    }
}
