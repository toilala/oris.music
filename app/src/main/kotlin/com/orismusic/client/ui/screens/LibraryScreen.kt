package com.orismusic.client.ui.screens

import com.orismusic.client.ui.theme.OrisMotion
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.orismusic.client.ui.components.SongRow
import com.orismusic.client.ui.components.artworkTintBackdrop
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.ImportPreview
import com.orismusic.client.library.ListeningStats
import com.orismusic.client.library.isUnmatchedImport
import com.orismusic.client.library.matchedForPlayback
import com.orismusic.client.library.listeningStats
import com.orismusic.client.library.matching
import com.orismusic.client.library.parsePlaylistImport
import com.orismusic.client.library.toSavedSong
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.playback.OfflineAudio
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue

/** Liked songs and recently played, both kept on the phone. */
@Composable
fun LibraryScreen(
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
    onQueue: () -> Unit = {},
    onSettings: () -> Unit = {},
) {
    val store = LibraryStore.get(LocalContext.current)
    val liked by store.liked.collectAsState()
    val history by store.history.collectAsState()
    val appContext = LocalContext.current
    remember { OfflineAudio.load(appContext) }
    val saved by OfflineAudio.downloaded.collectAsState()
    val offlineBusy by OfflineAudio.inProgress.collectAsState()
    val offlineFailed by OfflineAudio.failed.collectAsState()
    val offlineStatus by OfflineAudio.status.collectAsState()
    val playlistStore = PlaylistStore.get(LocalContext.current)
    val playlists by playlistStore.playlists.collectAsState()
    val playCounts by store.playCounts.collectAsState()
    var section by rememberSaveable { mutableIntStateOf(0) }
    var showStats by rememberSaveable { mutableStateOf(false) }
    var openPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var importText by rememberSaveable { mutableStateOf("") }
    var importName by rememberSaveable { mutableStateOf("") }
    var importPreview by remember { mutableStateOf<ImportPreview?>(null) }
    var importMatching by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val importScope = rememberCoroutineScope()
    val importFilePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                appContext.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()?.let { importText = it; importPreview = null }
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    BackHandler(enabled = showStats) { showStats = false }
    // System Back walks out one level at a time: playlist detail -> the list it came from.
    BackHandler(enabled = openPlaylist != null) { openPlaylist = null }
    val opened = playlists.firstOrNull { it.id == openPlaylist }
    val stats = listeningStats(playCounts, history + liked + saved + playlists.flatMap { it.songs })
    val songs = when {
        section == 0 -> liked
        section == 1 -> history
        section == 3 -> saved
        else -> opened?.songs.orEmpty()
    }
    val title = when {
        section == 0 -> "Liked songs"
        section == 1 -> "Recently played"
        section == 3 -> "Saved for offline"
        else -> opened?.name ?: "Playlists"
    }

    fun play(list: List<SavedSong>, start: Int, shuffle: Boolean = false) {
        val c = connection ?: return
        val ordered = if (shuffle) list.shuffled() else list
        c.playQueue(ListQueue(title = title, items = ordered.map { it.toPlayableItem() },
            startIndex = if (shuffle) 0 else start))
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }

    if (creating) {
        AlertDialog(
            onDismissRequest = { creating = false; newName = "" },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true,
                    label = { Text("Name") })
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = playlistStore.create(newName)
                        creating = false; newName = ""
                        openPlaylist = id
                    },
                    enabled = newName.isNotBlank(),
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creating = false; newName = "" }) { Text("Cancel") } },
        )
    }

    if (importing) {
        AlertDialog(
            onDismissRequest = { importing = false },
            title = { Text("Import playlist") },
            text = {
                Column {
                    OutlinedTextField(value = importName, onValueChange = { importName = it },
                        singleLine = true, label = { Text("Name") })
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it; importPreview = null },
                        label = { Text("Songs as Title - Artist, one per line, or a CSV export") },
                        minLines = 4,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    TextButton(onClick = { importFilePicker.launch(arrayOf("text/*", "text/csv", "application/octet-stream")) }) { Text("Choose a file instead") }
                    importPreview?.let { p ->
                        val playableCount = p.songs.count { it.videoId != null }
                        val metaCount = p.songs.size - playableCount
                        val summary = mutableListOf<String>()
                        summary += "${p.songs.size} ${if (p.songs.size == 1) "entry" else "entries"} ready to import" +
                            (if (p.duplicates > 0) ", ${p.duplicates} ${if (p.duplicates == 1) "duplicate" else "duplicates"} collapsed" else "") +
                            (if (p.skipped.isNotEmpty()) ", ${p.skipped.size} ${if (p.skipped.size == 1) "line" else "lines"} couldn't be read" else "")
                        if (playableCount > 0) summary += "$playableCount ${if (playableCount == 1) "entry has" else "entries have"} a video id; playback depends on availability"
                        if (metaCount > 0) summary += "$metaCount ${if (metaCount == 1) "entry is" else "entries are"} metadata only: listed in the playlist, but the app can't match ${if (metaCount == 1) "it" else "them"} to playable audio, so ${if (metaCount == 1) "it" else "they"} can't play"
                        Text(
                            text = p.unsupportedReason ?: (summary.joinToString(". ") + "."),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (p.unsupportedReason != null) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                val p = importPreview
                if (p == null) {
                    TextButton(onClick = { importPreview = parsePlaylistImport(importText) }) { Text("Preview") }
                } else {
                    TextButton(
                        onClick = {
                            importScope.launch {
                                // Entries without a video id are matched to a playable song one
                                // search at a time; misses stay as metadata-only listings.
                                val resolved = p.songs.toMutableList()
                                val unmatched = resolved.withIndex().filter { it.value.videoId == null }
                                if (unmatched.isNotEmpty()) {
                                    importMatching = 0 to unmatched.size
                                    unmatched.forEachIndexed { order, indexed ->
                                        val song = indexed.value
                                        val query = listOf(song.title, song.artist).filter { it.isNotBlank() }.joinToString(" ")
                                        val hit = runCatching {
                                            YouTube.search(query, YouTube.SearchFilter.FILTER_SONG).getOrNull()
                                                ?.items?.filterIsInstance<SongItem>()?.firstOrNull()
                                        }.getOrNull()
                                        if (hit != null) resolved[indexed.index] = song.copy(videoId = hit.id)
                                        importMatching = (order + 1) to unmatched.size
                                        delay(200)
                                    }
                                }
                                val id = playlistStore.create(importName.ifBlank { "Imported playlist" })
                                resolved.forEach { playlistStore.add(id, it.toSavedSong()) }
                                importMatching = null
                                importing = false; importText = ""; importName = ""; importPreview = null
                                section = 2; openPlaylist = id
                            }
                        },
                        enabled = p.songs.isNotEmpty() && importMatching == null,
                    ) { Text(importMatching?.let { "Matching ${'$'}{it.first}/${'$'}{it.second}..." } ?: "Import") }
                }
            },
            dismissButton = { TextButton(onClick = { importing = false }) { Text("Cancel") } },
        )
    }
    Column(modifier = modifier.artworkTintBackdrop(history.firstOrNull()?.thumbnail).stableStatusBarsPadding()) {
        com.orismusic.client.ui.components.ScreenHeader("Library") {
            IconButton(onClick = { showStats = !showStats }) {
                Icon(
                    Icons.Rounded.Insights,
                    contentDescription = "Listening stats",
                    tint = if (showStats) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onQueue) {
                Icon(com.orismusic.client.ui.theme.OrisIcons.QueueMusic, contentDescription = "Queue")
            }
            IconButton(onClick = onSettings) {
                Icon(com.orismusic.client.ui.theme.OrisIcons.Settings, contentDescription = "Settings")
            }
        }
        if (showStats) {
            TextButton(onClick = { showStats = false }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Back to Library")
            }
            StatsContent(stats)
        } else {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab("Liked", liked.size, section == 0) { section = 0 }
            LibraryTab("Recent", history.size, section == 1) { section = 1 }
            LibraryTab("Playlists", playlists.size, section == 2) { section = 2; openPlaylist = null }
            LibraryTab("Saved", saved.size, section == 3) { section = 3 }
        }
        val filterField: @androidx.compose.runtime.Composable () -> Unit = {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Filter this list") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
        }
        if (section == 2 && opened == null) {
            Row {
                TextButton(onClick = { creating = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                    Text("New playlist")
                }
                TextButton(onClick = { importing = true }) { Text("Import playlist") }
            }
            if (playlists.isEmpty()) {
                com.orismusic.client.ui.components.EmptyState(
                    com.orismusic.client.ui.theme.OrisIcons.QueueMusic, "No playlists yet",
                    "Make one, then add songs from any song's menu.",
                )
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = com.orismusic.client.ui.bottomInsetPadding()) {
                    itemsIndexed(playlists, key = { _, p -> p.id }) { i, p ->
                        Row(
                            modifier = Modifier.animateItem().fillMaxWidth().entrance(i).padding(horizontal = 12.dp, vertical = 2.dp)
                                .clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                                .pressClickable({ openPlaylist = p.id }, 0.98f)
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Artwork(p.songs.firstOrNull()?.thumbnail, Modifier.size(58.dp), com.orismusic.client.ui.theme.OrisShapes.Row, px = 300)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text("${p.songs.size} songs", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else if (section == 2 && opened != null) {
            Row(Modifier.padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { openPlaylist = null }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All playlists")
                }
                Text(opened.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = { playlistStore.delete(opened.id); openPlaylist = null }) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                }
            }
            val shown = songs
            val playable = shown.matchedForPlayback()
            if (songs.isEmpty()) {
                Text("Nothing here yet. Open a song's player and add it to this playlist.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp))
            } else if (shown.isEmpty()) {
                Text("No matches.", style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp))
            } else {
                val known = shown.filter { it.durationSec > 0 }
                val totalMin = (known.sumOf { it.durationSec.toLong() } + 30L) / 60L
                val length = when {
                    known.isEmpty() -> ""
                    totalMin >= 60L -> "${totalMin / 60L} h ${totalMin % 60L} min"
                    else -> "$totalMin min"
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(shown.firstOrNull()?.thumbnail, Modifier.size(96.dp), com.orismusic.client.ui.theme.OrisShapes.Card, px = 400)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(opened.name, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${shown.size} ${if (shown.size == 1) "song" else "songs"}" +
                                when {
                                    known.isEmpty() -> ""
                                    known.size == shown.size -> " · $length"
                                    else -> " · at least $length"
                                },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.orismusic.client.ui.components.PlayPill(onClick = { play(playable, 0) }, enabled = connection != null && playable.isNotEmpty())
                    com.orismusic.client.ui.components.ShufflePill(onClick = { play(playable, 0, shuffle = true) }, enabled = connection != null && playable.isNotEmpty())
                }
                if (playable.size < shown.size) {
                    Text(
                        "Play and Shuffle skip the ${shown.size - playable.size} metadata-only ${if (shown.size - playable.size == 1) "entry" else "entries"}; ${if (shown.size - playable.size == 1) "it" else "they"} can't play.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = com.orismusic.client.ui.bottomInsetPadding()) {
                    itemsIndexed(shown, key = { _, song -> song.id }) { index, song ->
                        val playableIndex = playable.indexOfFirst { it.id == song.id }
                        Row(
                            modifier = Modifier.animateItem().fillMaxWidth().entrance(index)
                                .clickable(enabled = playableIndex >= 0) { play(playable, playableIndex) }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            com.orismusic.client.ui.components.Artwork(
                                song.thumbnail, Modifier.size(48.dp),
                                com.orismusic.client.ui.theme.OrisShapes.Thumb, px = 150)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (song.isUnmatchedImport())
                                        listOf(song.artist, "Metadata only, can't play").filter { it.isNotBlank() }.joinToString(" · ")
                                    else song.artist,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { playlistStore.remove(opened.id, song.id) }) {
                                Icon(com.orismusic.client.ui.theme.OrisIcons.Close, contentDescription = "Remove from playlist")
                            }
                        }
                    }
                }
            }
        } else if (songs.isEmpty()) {
            when (section) {
                0 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Favorite, "No liked songs yet", "Tap the heart on the player to keep a song here.")
                3 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Download, "Nothing saved offline", "In the player, tap More, then Save for offline.")
                else -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.History, "Nothing played yet", "Songs you play will show up here.")
            }
        } else {
            val shown = songs.matching(query)
            val playable = shown.matchedForPlayback()
            if (shown.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No matches.", style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(32.dp))
                }
                return@Column
            }
            Text(
                text = "$title  \u00b7  ${countAndLength(shown)}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.orismusic.client.ui.components.PlayPill(onClick = { play(playable, 0) }, enabled = connection != null && playable.isNotEmpty())
                com.orismusic.client.ui.components.ShufflePill(onClick = { play(playable, 0, shuffle = true) }, enabled = connection != null && playable.isNotEmpty())
                Spacer(Modifier.weight(1f))
                if (section == 1) TextButton(onClick = { store.clearHistory() }) { Text("Clear") }
            }
            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = com.orismusic.client.ui.bottomInsetPadding()) {
                itemsIndexed(shown, key = { _, song -> song.id }) { index, song ->
                    Box(Modifier.animateItem().entrance(index)) {
                    val playableIndex = playable.indexOfFirst { it.id == song.id }
                    SavedSongRow(
                        song = song,
                        liked = liked.any { it.id == song.id },
                        onClick = { if (playableIndex >= 0) play(playable, playableIndex) },
                        onToggleLike = { store.toggleLike(song) },
                        playlists = playlists.map { it.id to it.name },
                        onAddToPlaylist = { id -> playlistStore.add(id, song) },
                        onCreatePlaylist = { name ->
                            val id = playlistStore.create(name)
                            playlistStore.add(id, song)
                        },
                        offline = com.orismusic.client.playback.offlineRowStatus(
                            song.id, saved.any { it.id == song.id }, offlineBusy, offlineFailed, offlineStatus),
                        onSaveOffline = { OfflineAudio.download(appContext, song) },
                        onCancelOffline = { OfflineAudio.cancel(appContext, song.id) },
                        onRemoveOffline = { OfflineAudio.remove(appContext, song.id) },
                    )
                    }
                }
            }
        }
        }
    }
}

/** Recorded listening totals and rankings, kept on the phone. */
@Composable
private fun StatsContent(stats: ListeningStats) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 4.dp)
            .padding(com.orismusic.client.ui.bottomInsetPadding()),
    ) {
        Text("Listening stats", style = MaterialTheme.typography.titleLarge)
        if (stats.totalStarts == 0) {
            Text(
                "Play some songs and your counts will show up here.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
            return@Column
        }
        Text(
            "${stats.totalStarts} recorded starts · ${stats.countedSongs} ${if (stats.countedSongs == 1) "song" else "songs"}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        val unnamed = stats.countedSongs - stats.namedSongs
        Text(
            "A start is counted each time a song began playing; back to back repeats of the same song count once. Recording began with the version that added counting, and clearing the library history resets it, so this is what this phone has recorded since then, not an all time history." +
                if (unnamed > 0) " $unnamed counted ${if (unnamed == 1) "song no longer has" else "songs no longer have"} details here, so ${if (unnamed == 1) "it adds" else "they add"} to the totals but cannot appear below." else "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (stats.topSongs.isNotEmpty()) {
            Text("Top songs", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            stats.topSongs.forEachIndexed { i, sp ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                    Column(Modifier.weight(1f)) {
                        Text(sp.song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                        Text(sp.song.artist, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            overflow = TextOverflow.Ellipsis)
                    }
                    Text(
                        if (sp.starts == 1) "1 start" else "${sp.starts} starts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (stats.topArtists.isNotEmpty()) {
            Text("Top artists", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp))
            stats.topArtists.forEachIndexed { i, ap ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
                    Text(ap.artist, style = MaterialTheme.typography.bodyLarge, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text(
                        if (ap.starts == 1) "1 start" else "${ap.starts} starts",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedSongRow(
    song: SavedSong,
    liked: Boolean,
    onClick: () -> Unit,
    onToggleLike: () -> Unit,
    playlists: List<Pair<String, String>> = emptyList(),
    onAddToPlaylist: (String) -> Unit = {},
    onCreatePlaylist: (String) -> Unit = {},
    offline: com.orismusic.client.playback.OfflineStatus? = null,
    onSaveOffline: () -> Unit = {},
    onCancelOffline: () -> Unit = {},
    onRemoveOffline: () -> Unit = {},
) {
    var menu by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val unmatched = song.isUnmatchedImport()
    SongRow(title = song.title,
        subtitle = if (unmatched) listOf(song.artist, "Metadata only, can't play").filter { it.isNotBlank() }.joinToString(" \u00b7 ") else song.artist,
        thumbnail = song.thumbnail, onClick = onClick) {
        when (offline) {
            com.orismusic.client.playback.OfflineStatus.DOWNLOADING ->
                androidx.compose.material3.CircularProgressIndicator(
                    Modifier.size(18.dp), strokeWidth = 2.dp)
            com.orismusic.client.playback.OfflineStatus.FAILED ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Close, contentDescription = "Offline download failed",
                    tint = MaterialTheme.colorScheme.error)
            com.orismusic.client.playback.OfflineStatus.READY ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Check, contentDescription = "Saved for offline",
                    tint = MaterialTheme.colorScheme.primary)
            com.orismusic.client.playback.OfflineStatus.PARTIAL ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Warning, contentDescription = "Only partly saved for offline",
                    tint = MaterialTheme.colorScheme.outline)
            com.orismusic.client.playback.OfflineStatus.UNKNOWN ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Info, contentDescription = "Offline copy not verified yet",
                    tint = MaterialTheme.colorScheme.outline)
            null -> Unit
        }
        IconButton(onClick = { menu = true }) {
            Icon(com.orismusic.client.ui.theme.OrisIcons.MoreVert, contentDescription = "Song actions",
                tint = MaterialTheme.colorScheme.outline)
        }
        if (menu) {
            val actions = mutableListOf<com.orismusic.client.ui.components.SongAction>()
            if (!unmatched) when (offline) {
                com.orismusic.client.playback.OfflineStatus.DOWNLOADING ->
                    actions += com.orismusic.client.ui.components.SongAction("Cancel download") { onCancelOffline(); menu = false }
                com.orismusic.client.playback.OfflineStatus.FAILED ->
                    actions += com.orismusic.client.ui.components.SongAction("Retry download") { onSaveOffline(); menu = false }
                com.orismusic.client.playback.OfflineStatus.READY ->
                    actions += com.orismusic.client.ui.components.SongAction("Remove from offline",
                        tint = MaterialTheme.colorScheme.error) { onRemoveOffline(); menu = false }
                com.orismusic.client.playback.OfflineStatus.PARTIAL,
                com.orismusic.client.playback.OfflineStatus.UNKNOWN -> {
                    actions += com.orismusic.client.ui.components.SongAction("Retry download") { onSaveOffline(); menu = false }
                    actions += com.orismusic.client.ui.components.SongAction("Remove from offline",
                        tint = MaterialTheme.colorScheme.error) { onRemoveOffline(); menu = false }
                }
                null ->
                    actions += com.orismusic.client.ui.components.SongAction("Save for offline") { onSaveOffline(); menu = false }
            }
            actions += com.orismusic.client.ui.components.SongAction("New playlist") { creating = true }
            playlists.forEach { (id, name) ->
                actions += com.orismusic.client.ui.components.SongAction(name) { onAddToPlaylist(id); menu = false }
            }
            com.orismusic.client.ui.components.SongActionsSheet(
                title = song.title,
                subtitle = song.artist,
                thumbnail = song.thumbnail,
                actions = actions,
                onDismiss = { menu = false },
            )
        }
        if (creating) {
            com.orismusic.client.ui.components.CreatePlaylistDialog(
                onCreate = { name -> onCreatePlaylist(name); creating = false; menu = false },
                onDismiss = { creating = false },
            )
        }
        val heart by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (liked) 1.15f else 1f,
            animationSpec = OrisMotion.press(),
            label = "heart",
        )
        IconButton(onClick = onToggleLike) {
            Icon(
                com.orismusic.client.ui.theme.OrisIcons.Favorite,
                contentDescription = if (liked) "Remove from liked songs" else "Like song",
                tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.graphicsLayer { scaleX = heart; scaleY = heart },
            )
        }
    }
}


/** One tab in the library's switcher: a compact pill that fills when picked. */
@Composable
private fun LibraryTab(title: String, count: Int, selected: Boolean, onClick: () -> Unit) =
    PillTab("$title $count", selected, onClick)

/** The compact rounded pill used for tab and mode switchers. */
@Composable
internal fun PillTab(text: String, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(if (selected) scheme.primaryContainer else scheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .heightIn(min = 32.dp)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
        )
    }
}

/** "6 songs · 19 min", or "at least" when some lengths are not known yet. */
internal fun countAndLength(list: List<SavedSong>): String {
    val known = list.filter { it.durationSec > 0 }
    val totalMin = (known.sumOf { it.durationSec.toLong() } + 30L) / 60L
    val length = when {
        known.isEmpty() -> ""
        totalMin >= 60L -> "${totalMin / 60L} h ${totalMin % 60L} min"
        else -> "$totalMin min"
    }
    return "${list.size} ${if (list.size == 1) "song" else "songs"}" + when {
        known.isEmpty() -> ""
        known.size == list.size -> " \u00b7 $length"
        else -> " \u00b7 at least $length"
    }
}
