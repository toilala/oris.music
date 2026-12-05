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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.onGloballyPositioned
import com.orismusic.client.ui.glass.glassRoot
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.orismusic.client.library.isUnmatchedImport
import com.orismusic.client.library.matchedForPlayback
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
    val viewPrefs = remember { appContext.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE) }
    var section by rememberSaveable { mutableIntStateOf(viewPrefs.getInt("tab", 2)) }
    var openArtist by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var songSort by remember { mutableStateOf(viewPrefs.getString("sort_songs", "RECENT") ?: "RECENT") }
    var playlistSort by remember { mutableStateOf(viewPrefs.getString("sort_playlists", "YOURS") ?: "YOURS") }
    var artistSort by remember { mutableStateOf(viewPrefs.getString("sort_artists", "MOST") ?: "MOST") }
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
    // System Back walks out one level at a time: playlist detail -> the list it came from.
    BackHandler(enabled = openPlaylist != null) { openPlaylist = null }
    BackHandler(enabled = openArtist != null && section == 4) { openArtist = null; query = "" }
    val opened = playlists.firstOrNull { it.id == openPlaylist }
    val everySong = remember(liked, history, saved) { (liked + history + saved).distinctBy { it.id } }
    val artistGroups = remember(everySong) {
        everySong.groupBy { it.artist.split(",", "&").first().trim().ifBlank { "Unknown artist" } }
    }
    val sortedLiked = when (songSort) {
        "TITLE" -> liked.sortedBy { it.title.lowercase() }
        "ARTIST" -> liked.sortedBy { it.artist.lowercase() }
        else -> liked
    }
    val shownPlaylists = when (playlistSort) {
        "TITLE" -> playlists.sortedBy { it.name.lowercase() }
        "MOST" -> playlists.sortedByDescending { it.songs.size }
        else -> playlists
    }.filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    val shownArtists = artistGroups.entries.map { it.key to it.value.size }.let { list ->
        if (artistSort == "NAME") list.sortedBy { it.first.lowercase() } else list.sortedByDescending { it.second }
    }.filter { query.isBlank() || it.first.contains(query, ignoreCase = true) }
    fun pickTab(i: Int) {
        section = i; openPlaylist = null; openArtist = null; query = ""; searching = false
        viewPrefs.edit().putInt("tab", i).apply()
    }
    val songs = when {
        section == 0 -> sortedLiked
        section == 4 -> openArtist?.let { artistGroups[it] }.orEmpty()
        section == 1 -> history
        section == 3 -> saved
        else -> opened?.songs.orEmpty()
    }
    val title = when {
        section == 0 -> "Songs"
        section == 1 -> "History"
        section == 3 -> "Downloads"
        section == 4 -> openArtist ?: "Artists"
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
    val libGlass = remember { com.orismusic.client.ui.glass.GlassState() }
    val pageColor = MaterialTheme.colorScheme.background
    val playlistsState = androidx.compose.foundation.lazy.rememberLazyListState()
    val openedState = androidx.compose.foundation.lazy.rememberLazyListState()
    val songsState = androidx.compose.foundation.lazy.rememberLazyListState()
    val artistsState = androidx.compose.foundation.lazy.rememberLazyListState()
    val barFade by remember {
        androidx.compose.runtime.derivedStateOf {
            val s = when {
                section == 2 && opened == null -> playlistsState
                section == 4 && openArtist == null -> artistsState
                section == 2 -> openedState
                else -> songsState
            }
            if (s.firstVisibleItemIndex > 0) 1f
            else (s.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
        }
    }
    val titleShown by remember { androidx.compose.runtime.derivedStateOf { barFade > 0.5f } }
    Box(modifier = modifier) {
        // the tint of the last played song paints the page, only the list records into the glass
        Box(Modifier.fillMaxSize().background(pageColor).artworkTintBackdrop(history.firstOrNull()?.thumbnail))
        Box(Modifier.fillMaxSize().glassRoot(libGlass, isActive = { barFade > 0.01f })) {
        val listTop = EchoDims.AppBar + 60.dp
        val listBottom = com.orismusic.client.ui.bottomInsetPadding().calculateBottomPadding()
        if (section == 2 && opened == null) {
            LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = playlistsState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = listTop, bottom = listBottom)) {
                item {
                    Row {
                        TextButton(onClick = { creating = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                            Text("New playlist")
                        }
                        TextButton(onClick = { importing = true }) { Text("Import playlist") }
                    }
                }
                item {
                    LibraryTools(
                        sortLabel = mapOf("YOURS" to "Your order", "TITLE" to "Title", "MOST" to "Most songs")[playlistSort],
                        options = listOf("YOURS" to "Your order", "TITLE" to "Title", "MOST" to "Most songs"),
                        onPick = { playlistSort = it; viewPrefs.edit().putString("sort_playlists", it).apply() },
                        searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                    )
                }
                if (playlists.isEmpty()) {
                    item {
                        com.orismusic.client.ui.components.EmptyState(
                            com.orismusic.client.ui.theme.OrisIcons.QueueMusic, "No playlists yet",
                            "Make one, then add songs from any song's menu.",
                        )
                    }
                } else {
                    itemsIndexed(shownPlaylists, key = { _, p -> p.id }) { i, p ->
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
                                Text("${p.songs.size} ${if (p.songs.size == 1) "song" else "songs"}", style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else if (section == 2 && opened != null) {
            val shown = songs
            val playable = shown.matchedForPlayback()
            val known = shown.filter { it.durationSec > 0 }
            val totalMin = (known.sumOf { it.durationSec.toLong() } + 30L) / 60L
            val length = when {
                known.isEmpty() -> ""
                totalMin >= 60L -> "${totalMin / 60L} h ${totalMin % 60L} min"
                else -> "$totalMin min"
            }
            LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = openedState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = listTop, bottom = listBottom)) {
                item {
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
                }
                if (songs.isEmpty()) {
                    item {
                        Text("Nothing here yet. Open a song's player and add it to this playlist.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp))
                    }
                } else if (shown.isEmpty()) {
                    item {
                        Text("No matches.", style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp))
                    }
                } else {
                    item {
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
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                    com.orismusic.client.ui.components.PlayPill(onClick = { play(playable, 0) }, enabled = connection != null && playable.isNotEmpty())
                    com.orismusic.client.ui.components.ShufflePill(onClick = { play(playable, 0, shuffle = true) }, enabled = connection != null && playable.isNotEmpty())
                    val unsaved = shown.filter { s -> !s.isUnmatchedImport() && saved.none { it.id == s.id } }
                    if (unsaved.isNotEmpty()) TextButton(onClick = {
                        com.orismusic.client.playback.OfflineBatch.enqueue(appContext, unsaved)
                    }) { Text("Save all for offline") }
                        }
                    }
                    if (playable.size < shown.size) {
                        item {
                            Text(
                                "Play and Shuffle skip the ${shown.size - playable.size} metadata-only ${if (shown.size - playable.size == 1) "entry" else "entries"}; ${if (shown.size - playable.size == 1) "it" else "they"} can't play.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp),
                            )
                        }
                    }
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
        } else if (section == 4 && openArtist == null) {
            if (artistGroups.isEmpty()) {
                Column(Modifier.fillMaxSize().stableStatusBarsPadding().padding(top = listTop)) {
                    com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Favorite, "No artists yet", "Like or play a few songs and their artists show up here.")
                }
            } else LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = artistsState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = listTop, bottom = listBottom)) {
                item {
                    LibraryTools(
                        sortLabel = mapOf("MOST" to "Most songs", "NAME" to "Name")[artistSort],
                        options = listOf("MOST" to "Most songs", "NAME" to "Name"),
                        onPick = { artistSort = it; viewPrefs.edit().putString("sort_artists", it).apply() },
                        searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                    )
                }
                itemsIndexed(shownArtists, key = { _, a -> a.first }) { i, a ->
                    Row(
                        modifier = Modifier.animateItem().fillMaxWidth().entrance(i).padding(horizontal = 12.dp, vertical = 2.dp)
                            .clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                            .pressClickable({ openArtist = a.first; query = ""; searching = false }, 0.98f)
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(artistGroups[a.first]?.firstOrNull()?.thumbnail, Modifier.size(58.dp).clip(androidx.compose.foundation.shape.CircleShape),
                            androidx.compose.foundation.shape.CircleShape, px = 300)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.first, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${a.second} ${if (a.second == 1) "song" else "songs"}", style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else if (songs.isEmpty()) {
            Column(Modifier.fillMaxSize().stableStatusBarsPadding().padding(top = listTop)) {
                when (section) {
                    0 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Favorite, "No songs yet", "Tap the heart on the player to keep a song here.")
                    3 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Download, "Nothing downloaded", "In the player, tap More, then Save for offline.")
                    else -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.History, "Nothing played yet", "Songs you play will show up here.")
                }
            }
        } else {
            val shown = songs.matching(query)
            val playable = shown.matchedForPlayback()
            LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = songsState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = listTop, bottom = listBottom)) {
                item {
                    LibraryTools(
                        sortLabel = if (section == 0) mapOf("RECENT" to "Recently liked", "TITLE" to "Title", "ARTIST" to "Artist")[songSort] else null,
                        options = listOf("RECENT" to "Recently liked", "TITLE" to "Title", "ARTIST" to "Artist"),
                        onPick = { songSort = it; viewPrefs.edit().putString("sort_songs", it).apply() },
                        searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                    )
                }
                if (shown.isEmpty()) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(64.dp), contentAlignment = Alignment.Center) {
                            Text("No matches.", style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    item {
                        Text(
                            text = "$title  \u00b7  ${countAndLength(shown)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                        )
                    }
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                com.orismusic.client.ui.components.PlayPill(onClick = { play(playable, 0) }, enabled = connection != null && playable.isNotEmpty())
                com.orismusic.client.ui.components.ShufflePill(onClick = { play(playable, 0, shuffle = true) }, enabled = connection != null && playable.isNotEmpty())
                Spacer(Modifier.weight(1f))
                if (section == 0) {
                    val unsaved = shown.filter { s -> !s.isUnmatchedImport() && saved.none { it.id == s.id } }
                    if (unsaved.isNotEmpty()) TextButton(onClick = {
                        com.orismusic.client.playback.OfflineBatch.enqueue(appContext, unsaved)
                    }) { Text("Save all") }
                }
                if (section == 1) TextButton(onClick = { store.clearHistory() }) { Text("Clear") }
                        }
                    }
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
        // the pinned bar and tabs frost over whatever scrolls under them
        Box(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            if (barFade > 0.01f) EchoGlassBackdrop(libGlass, { barFade }, pageColor, Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().stableStatusBarsPadding()) {
                EchoTitleBar("Library", titleShown, restLabel = "Library", trailing = {
                    IconButton(onClick = onQueue) {
                        Icon(com.orismusic.client.ui.theme.OrisIcons.QueueMusic, contentDescription = "Queue")
                    }
                    IconButton(onClick = onSettings) {
                        Icon(com.orismusic.client.ui.theme.OrisIcons.Settings, contentDescription = "Settings")
                    }
                })
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LibraryTab("Playlists", playlists.size, section == 2) { pickTab(2) }
            LibraryTab("Songs", liked.size, section == 0) { pickTab(0) }
            LibraryTab("Artists", artistGroups.size, section == 4) { pickTab(4) }
            LibraryTab("History", history.size, section == 1) { pickTab(1) }
            LibraryTab("Downloads", saved.size, section == 3) { pickTab(3) }
        }
            }
        }
    }
}

/** The row above a Library list: how it is sorted, and a search for this tab only. */
@Composable
private fun LibraryTools(
    sortLabel: String?,
    options: List<Pair<String, String>>,
    onPick: (String) -> Unit,
    searching: Boolean,
    onSearching: (Boolean) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sortLabel != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    PillTab("Sort: $sortLabel", false) { open = true }
                    androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        options.forEach { (key, label) ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(key) })
                        }
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { onSearching(!searching); if (searching) onQuery("") }) {
                Icon(com.orismusic.client.ui.theme.OrisIcons.Search, contentDescription = "Search this tab")
            }
        }
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                placeholder = { Text("Search") }, shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth(),
            )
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
