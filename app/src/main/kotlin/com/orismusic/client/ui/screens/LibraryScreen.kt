@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.layout.onGloballyPositioned
import com.orismusic.client.ui.glass.glassRoot
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.roundToInt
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
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.folders
import com.orismusic.client.library.withTags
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
    onReplay: () -> Unit = {},
    onOpen: (com.orismusic.client.ui.screens.DetailTarget) -> Unit = {},
) {
    val store = LibraryStore.get(LocalContext.current)
    val liked by store.liked.collectAsState()
    val accountLiked by store.accountLiked.collectAsState()
    val accountArtists by store.accountArtists.collectAsState()
    val accountAlbums by store.accountAlbums.collectAsState()
    val history by store.history.collectAsState()
    val appContext = LocalContext.current
    remember { OfflineAudio.load(appContext) }
    androidx.compose.runtime.LaunchedEffect(Unit) { store.syncAccountLikes(); store.syncAccountArtists(); store.syncAccountAlbums() }
    val saved by OfflineAudio.downloaded.collectAsState()
    val offlineBusy by OfflineAudio.inProgress.collectAsState()
    val offlineFailed by OfflineAudio.failed.collectAsState()
    val offlineStatus by OfflineAudio.status.collectAsState()
    val offlineQuality by OfflineAudio.quality.collectAsState()
    val playlistStore = PlaylistStore.get(LocalContext.current)
    val playlists by playlistStore.playlists.collectAsState()
    val viewPrefs = remember { appContext.getSharedPreferences("library_view", android.content.Context.MODE_PRIVATE) }
    // sections: 0 songs, 1 history, 2 playlists, 3 downloads, 4 artists, 5 albums
    var section by rememberSaveable { mutableIntStateOf(viewPrefs.getInt("tab", viewPrefs.getInt("start_tab", 2))) }
    var openGroup by rememberSaveable { mutableStateOf<String?>(null) }
    var albumSort by remember { mutableStateOf(viewPrefs.getString("sort_albums", "LIBRARY") ?: "LIBRARY") }
    var gridTabs by remember { mutableStateOf((0..5).filter { viewPrefs.getBoolean("grid_$it", false) }.toSet()) }
    var dlOnly by remember { mutableStateOf(emptySet<Int>()) }
    var pins by remember { mutableStateOf(viewPrefs.getString("pins", "").orEmpty().split("\n").filter { it.isNotBlank() }) }
    val log by store.playLog.collectAsState()
    var searching by rememberSaveable { mutableStateOf(false) }
    var songSort by remember { mutableStateOf(viewPrefs.getString("sort_songs", "RECENT") ?: "RECENT") }
    var playlistSort by remember { mutableStateOf(viewPrefs.getString("sort_playlists", "YOURS") ?: "YOURS") }
    var artistSort by remember { mutableStateOf(viewPrefs.getString("sort_artists", "LIBRARY") ?: "LIBRARY") }
    var openPlaylist by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var importing by remember { mutableStateOf(false) }
    var localOpen by rememberSaveable { mutableStateOf(false) }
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
    BackHandler(enabled = openGroup != null && (section == 4 || section == 5)) { openGroup = null; query = "" }
    val opened = playlists.firstOrNull { it.id == openPlaylist }
    val savedIds = remember(saved) { saved.map { it.id }.toSet() }
    val everySong = remember(liked, history, saved) {
        (liked + history + saved).sortedByDescending { it.album.isNotBlank() }.distinctBy { it.id }
    }
    fun firstArtist(song: SavedSong) = song.artist.split(",", "&").first().trim().ifBlank { "Unknown artist" }
    val artistGroups = remember(everySong) { everySong.groupBy { firstArtist(it) } }
    val albumGroups = remember(everySong) {
        everySong.filter { it.album.isNotBlank() }.groupBy { it.albumId ?: it.album }
    }
    fun plural(n: Int) = "$n ${if (n == 1) "song" else "songs"}"
    fun pin(tab: Int, key: String) {
        val tag = "$tab|$key"
        pins = if (tag in pins) pins - tag else listOf(tag) + pins
        viewPrefs.edit().putString("pins", pins.joinToString("\n")).apply()
    }
    fun pinnedFirst(tab: Int, list: List<LibItem>): List<LibItem> {
        val rank = pins.filter { it.startsWith("$tab|") }.map { it.substringAfter("|") }
        if (rank.isEmpty()) return list
        val (top, rest) = list.partition { it.key in rank }
        return top.sortedBy { rank.indexOf(it.key) }.map { it.copy(pinned = true) } + rest
    }
    fun matchesQuery(text: String) = query.isBlank() || text.contains(query, ignoreCase = true)
    val allLiked = (liked + accountLiked).distinctBy { it.id }
    val sortedLiked = when (songSort) {
        "TITLE" -> allLiked.sortedBy { it.title.lowercase() }
        "ARTIST" -> allLiked.sortedBy { it.artist.lowercase() }
        "ALBUM" -> allLiked.sortedBy { it.album.lowercase() }
        else -> allLiked
    }
    // Downloads sort the same way songs do, so the tab behaves like a library and not a dump.
    val sortedSaved = when (songSort) {
        "TITLE" -> saved.sortedBy { it.title.lowercase() }
        "ARTIST" -> saved.sortedBy { it.artist.lowercase() }
        "ALBUM" -> saved.sortedBy { it.album.lowercase() }
        else -> saved
    }
    // What the downloads really occupy on disk, re-read whenever the downloaded list changes.
    val downloadsBytes by androidx.compose.runtime.produceState(0L, saved) {
        value = if (saved.isEmpty()) 0L else OfflineAudio.bytesOnDisk(appContext, saved.map { it.id })
    }
    var confirmingClear by remember { androidx.compose.runtime.mutableStateOf(false) }
    // Playlist folders double as a filter over the playlists tab; a folder that no longer
    // holds anything drops back to All rather than leaving an empty list behind.
    var folderFilter by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    // Multi-select: a long press starts a selection, taps add to it, and one bar acts on
    // everything picked instead of a menu per song.
    var selecting by remember { androidx.compose.runtime.mutableStateOf(false) }
    val chosen = remember { androidx.compose.runtime.mutableStateMapOf<String, SavedSong>() }
    var bulkPlaylist by remember { androidx.compose.runtime.mutableStateOf(false) }
    var bulkNewName by remember { androidx.compose.runtime.mutableStateOf("") }
    remember(appContext) { com.orismusic.client.library.TagOverrides.init(appContext) }
    val tagOverrides by com.orismusic.client.library.TagOverrides.overrides.collectAsState()
    var tagTargets by remember { androidx.compose.runtime.mutableStateOf<List<SavedSong>>(emptyList()) }
    val toggleChosen: (SavedSong) -> Unit = { song ->
        if (chosen.containsKey(song.id)) chosen.remove(song.id) else chosen[song.id] = song
        if (chosen.isEmpty()) selecting = false
    }
    val playlistFolders = playlists.folders()
    val activeFolder = folderFilter?.takeIf { it in playlistFolders }
    val playlistItems = run {
        val base = playlists.filter { activeFolder == null || it.folder == activeFolder }.map { p ->
            val line = buildString {
                append(plural(p.songs.size))
                p.folder?.let { append(" \u00b7 "); append(it) }
                if (p.tags.isNotEmpty()) { append(" \u00b7 #"); append(p.tags.joinToString(" #")) }
            }
            LibItem(p.id, p.name, line, p.songs.firstOrNull()?.thumbnail, p.songs.size,
                downloaded = p.songs.count { it.id in savedIds })
        }
        val sorted = when (playlistSort) {
            "TITLE" -> base.sortedBy { it.title.lowercase() }
            "RECENT" -> base.reversed()
            else -> base
        }
        pinnedFirst(2, sorted.filter { matchesQuery(it.title) && (2 !in dlOnly || (it.count > 0 && it.downloaded == it.count)) })
    }
    val albumItems = run {
        val local = albumGroups.map { (key, list) ->
            LibItem(key, list.first().album, firstArtist(list.first()) + " \u00b7 " + plural(list.size), list.first().thumbnail,
                list.size, list.maxOf { it.addedAt }, list.count { it.id in savedIds }, firstArtist(list.first()))
        }
        val remote = accountAlbums.filter { a -> albumGroups[a.id] == null && local.none { it.title.equals(a.title, ignoreCase = true) && it.artist.equals(a.artist.split(",").first().trim(), ignoreCase = true) } }
            .map { LibItem("@album:" + it.id, it.title, it.artist + " \u00b7 Saved", it.thumbnail, artist = it.artist) }
        val base = local + remote
        val sorted = when (albumSort) {
            "DOWNLOADED" -> base.sortedByDescending { it.downloaded }
            "MOST" -> base.sortedByDescending { it.count }
            "TITLE" -> base.sortedBy { it.title.lowercase() }
            "ARTIST" -> base.sortedBy { it.artist.lowercase() }
            "RECENT" -> base.sortedByDescending { it.recent }
            else -> base
        }
        pinnedFirst(5, sorted.filter { (matchesQuery(it.title) || matchesQuery(it.artist)) && (5 !in dlOnly || it.downloaded > 0) })
    }
    val artistItems = run {
        val local = artistGroups.map { (name, list) -> LibItem(name, name, plural(list.size), list.first().thumbnail, list.size) }
        val remote = accountArtists.filter { a -> local.none { it.title.equals(a.name, ignoreCase = true) } }
            .map { LibItem("@artist:" + it.id, it.name, "Subscribed", it.thumbnail) }
        val base = local + remote
        val sorted = when (artistSort) {
            "NAME" -> base.sortedBy { it.title.lowercase() }
            "MOST" -> base.sortedByDescending { it.count }
            else -> base
        }
        pinnedFirst(4, sorted.filter { matchesQuery(it.title) })
    }
    fun pickTab(i: Int) {
        section = i; openPlaylist = null; openGroup = null; query = ""; searching = false
        viewPrefs.edit().putInt("tab", i).apply()
    }
    // A shortcut tapped on Home arrives as a key in HomeShortcuts. Read it once, on the way in,
    // and open the same section the library's own band opens for that key.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val want = com.orismusic.client.ui.screens.HomeShortcuts.pending ?: return@LaunchedEffect
        com.orismusic.client.ui.screens.HomeShortcuts.pending = null
        when (want) {
            "@liked" -> pickTab(0)
            "@downloads" -> pickTab(3)
            "@local" -> localOpen = true
            "@replay" -> onReplay()
        }
    }
    val entries = if (section == 2 && query.isBlank() && 2 !in dlOnly) listOfNotNull(
        LibItem("@liked", "Liked", plural(liked.size), null, icon = com.orismusic.client.ui.theme.OrisIcons.Favorite),
        LibItem("@downloads", "Downloaded", plural(saved.size), null, icon = com.orismusic.client.ui.theme.OrisIcons.Download),
        LibItem("@local", "Local", "On this device", null, icon = com.orismusic.client.ui.theme.LibraryIcons.Phone),
        LibItem("@replay", "Replay", "Your listening recap", null, icon = com.orismusic.client.ui.theme.OrisIcons.Replay),
        LibItem("@new", "New playlist", "Kept on this phone", null, icon = com.orismusic.client.ui.theme.LibraryIcons.Plus),
        LibItem("@import", "Import playlist", "CSV, paste or m3u", null, icon = com.orismusic.client.ui.theme.LibraryIcons.Import),
        // The queue is a screen, so it gets a door here in every look. It used to be reachable only
        // from the player, which meant a queue with nothing playing could not be opened at all.
        LibItem("@queue", "Queue", "What plays next", null, icon = com.orismusic.client.ui.theme.OrisIcons.QueueMusic),
    ) else emptyList()
    val songs = when {
        section == 0 -> sortedLiked
        section == 4 -> openGroup?.let { artistGroups[it] }.orEmpty()
        section == 5 -> openGroup?.let { albumGroups[it] }.orEmpty()
        section == 1 -> history
        section == 3 -> sortedSaved
        else -> opened?.songs.orEmpty()
    }
    val title = when {
        section == 0 -> "Songs"
        section == 1 -> "History"
        section == 3 -> "Downloads"
        section == 4 -> openGroup ?: "Artists"
        section == 5 -> openGroup?.let { k -> albumGroups[k]?.firstOrNull()?.album } ?: "Albums"
        else -> opened?.name ?: "Playlists"
    }
    val isCollection = opened == null && ((section == 2) || ((section == 4 || section == 5) && openGroup == null))
    val listStates = remember { List(6) { androidx.compose.foundation.lazy.LazyListState() } }
    val gridStates = remember { List(6) { androidx.compose.foundation.lazy.grid.LazyGridState() } }
    fun toggleGrid(tab: Int) {
        val on = tab !in gridTabs
        gridTabs = if (on) gridTabs + tab else gridTabs - tab
        viewPrefs.edit().putBoolean("grid_$tab", on).apply()
    }
    fun toggleDownloaded(tab: Int) { dlOnly = if (tab in dlOnly) dlOnly - tab else dlOnly + tab }

    fun play(list: List<SavedSong>, start: Int, shuffle: Boolean = false) {
        val c = connection ?: return
        val ordered = if (shuffle) list.shuffled() else list
        c.playQueue(ListQueue(title = title, items = ordered.map { it.toPlayableItem() },
            startIndex = if (shuffle) 0 else start))
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }

    if (tagTargets.isNotEmpty()) {
        TagEditDialog(
            initial = tagTargets.first(),
            many = tagTargets.size,
            onSave = { o ->
                tagTargets.forEach { song ->
                    val old = com.orismusic.client.library.TagOverrides.of(song.id)
                    com.orismusic.client.library.TagOverrides.set(song.id, com.orismusic.client.library.TagOverride(
                        title = o.title ?: old?.title,
                        artist = o.artist ?: old?.artist,
                        album = o.album ?: old?.album,
                        cover = o.cover ?: old?.cover,
                    ))
                }
                tagTargets = emptyList(); chosen.clear(); selecting = false
            },
            onDismiss = { tagTargets = emptyList() },
        )
    }
    if (bulkPlaylist) {
        AlertDialog(
            onDismissRequest = { bulkPlaylist = false },
            title = { Text(if (chosen.size == 1) "Add 1 song to" else "Add ${chosen.size} songs to") },
            text = {
                Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                    playlists.forEach { p ->
                        TextButton(onClick = {
                            chosen.values.forEach { playlistStore.add(p.id, it) }
                            chosen.clear(); selecting = false; bulkPlaylist = false
                        }) { Text(p.name) }
                    }
                    OutlinedTextField(value = bulkNewName, onValueChange = { bulkNewName = it }, singleLine = true,
                        label = { Text("New playlist") })
                    TextButton(
                        onClick = {
                            val id = playlistStore.create(bulkNewName)
                            chosen.values.forEach { playlistStore.add(id, it) }
                            chosen.clear(); selecting = false; bulkPlaylist = false; bulkNewName = ""
                        },
                        enabled = bulkNewName.isNotBlank(),
                    ) { Text("Create and add") }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { bulkPlaylist = false }) { Text("Cancel") } },
        )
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

    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text("Clear downloads?") },
            text = { Text("This removes the audio for ${plural(saved.size)} from this phone. The songs stay in your library and play again when you have a connection.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmingClear = false
                    com.orismusic.client.playback.OfflineAudio.removeAll(appContext)
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmingClear = false }) { Text("Keep") } },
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
                        label = { Text("Songs as Title - Artist, one per line, a CSV export, or an m3u file") },
                        minLines = 4,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    TextButton(onClick = {
                        importFilePicker.launch(
                            arrayOf(
                                "text/*", "text/csv", "application/octet-stream",
                                // m3u files are not text/* to Android: without these the
                                // picker greys out the very export this import reads.
                                "audio/x-mpegurl", "audio/mpegurl", "application/vnd.apple.mpegurl",
                            ),
                        )
                    }) { Text("Choose a file instead") }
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
    // The page is what is playing: the same colour the player builds from the cover, so the library
    // is the same surface as Home and the player instead of the theme's near-black.
    // The library wears the same page as Home, by the same rule: what is playing, then the last song
    // played, then the first real cover in the library. Asking only the player left the page a
    // near-grey whenever nothing was playing, which is not a colour from any cover.
    val playingLibArt = connection?.currentMetadata?.collectAsState()?.value?.artworkUri?.toString()
    val libArt = playingLibArt ?: history.firstOrNull()?.thumbnail
        ?: liked.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
    // An album, artist or playlist page wears that page's own sleeve, not the library's held one:
    // a green album on a purple page was reading its colour from somewhere else entirely.
    val groupArt = when {
        openGroup != null && (section == 4 || section == 5) ->
            songs.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
        openPlaylist != null -> opened?.songs?.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
        else -> null
    }
    val pageColor = com.orismusic.client.ui.player.skin.rememberContentPage(groupArt ?: libArt)
    // Read once, above both the list and the pinned bar: the tab strip and the list both ask it.
    val lookNow = com.orismusic.client.settings.AppearanceSettings.brutalist
    val playlistsState = androidx.compose.foundation.lazy.rememberLazyListState()
    val openedState = androidx.compose.foundation.lazy.rememberLazyListState()
    val songsState = androidx.compose.foundation.lazy.rememberLazyListState()
    val barFade by remember {
        androidx.compose.runtime.derivedStateOf {
            if (isCollection && section in gridTabs) {
                val g = gridStates[section]
                if (g.firstVisibleItemIndex > 0) 1f else (g.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            } else {
                val s = when {
                    isCollection -> listStates[section]
                    section == 2 -> openedState
                    else -> songsState
                }
                if (s.firstVisibleItemIndex > 0) 1f
                else (s.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
    }
    val titleShown by remember { androidx.compose.runtime.derivedStateOf { barFade > 0.5f } }
    Box(modifier = modifier) {
        // the page is one flat colour from the held cover, the same at the top as at the bottom: the
        // old artwork wash painted the cover's tint over it and walked the page to black by mid-list
        Box(Modifier.fillMaxSize().background(pageColor))
        // In the Look the list's own viewport ends above the two bands, so no row is ever sliced
        // by the mini player; the default look still scrolls under the frost.
        // The strip of paper between the end of the list and the band is what stops a cut row
        // reading as the band eating it, so it is wider here than the band itself.
        val bandRoom = if (com.orismusic.client.settings.AppearanceSettings.brutalist) 292.dp else 0.dp
        Box(
            Modifier.fillMaxSize()
                .padding(bottom = bandRoom)
                .glassRoot(libGlass, isActive = { barFade > 0.01f }),
        ) {
        // The Look's pinned bar is a mark, a rule, a big title and the tabs, so the list has to
        // start below all of it; the glass bar it replaces was only 56dp tall.
        val listTop = if (lookNow) (if (openGroup != null) 132.dp else 192.dp)
            else EchoDims.AppBar + 60.dp
        // In the brutalist Look the list ends above the two bands instead of running under them,
        // so the last row is never sliced by the mini player.
        val listBottom = com.orismusic.client.ui.bottomInsetPadding().calculateBottomPadding() +
            (if (lookNow) 24.dp else 0.dp)
        if (isCollection) {
            val items = when (section) { 2 -> playlistItems; 5 -> albumItems; else -> artistItems }
            CollectionView(
                items = items, lead = entries, grid = section in gridTabs, round = section == 4,
                listState = listStates[section], gridState = gridStates[section],
                top = listTop, bottom = listBottom,
                onOpen = {
                    when (it.key) {
                        "@liked" -> pickTab(0)
                        "@downloads" -> pickTab(3)
                        "@new" -> creating = true
                        "@import" -> importing = true
                        "@local" -> localOpen = true
                        "@replay" -> onReplay()
                        "@queue" -> onQueue()
                        else -> if (section == 2) openPlaylist = it.key
                            else if (it.key.startsWith("@artist:")) onOpen(com.orismusic.client.ui.screens.DetailTarget("artist", it.key.removePrefix("@artist:"), it.title, it.thumb))
                            else if (it.key.startsWith("@album:")) onOpen(com.orismusic.client.ui.screens.DetailTarget("album", it.key.removePrefix("@album:"), it.title, it.thumb))
                            else { openGroup = it.key; query = ""; searching = false }
                    }
                },
                onPin = { pin(section, it.key) },
                header = {
                    Column {
                        // The library opens the same way Home does: a statement and a real number,
                        // at the display size, on the page inset. Only on the playlists tab, which is
                        // the one this screen opens on and the only count in scope here.
                        if (section == 2) {
                            HomeMasthead(title = "Your library", line = "${playlists.size} playlists")
                        }
                        when (section) {
                            2 -> Column {
                                LibraryTools(
                                    sortLabel = mapOf("YOURS" to "Your order", "RECENT" to "Recent activity", "TITLE" to "Title")[playlistSort],
                                    options = listOf("YOURS" to "Your order", "RECENT" to "Recent activity", "TITLE" to "Title"),
                                    onPick = { playlistSort = it; viewPrefs.edit().putString("sort_playlists", it).apply() },
                                    searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                                    downloaded = 2 in dlOnly, onDownloaded = { toggleDownloaded(2) })
                                if (playlistFolders.isNotEmpty()) {
                                    Row(
                                        Modifier.fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 16.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        PillTab("All ${playlists.size}", activeFolder == null) { folderFilter = null }
                                        playlistFolders.forEach { folder ->
                                            PillTab(folder, activeFolder == folder) {
                                                folderFilter = if (activeFolder == folder) null else folder
                                            }
                                        }
                                    }
                                }
                            }
                            5 -> LibraryTools(
                                sortLabel = mapOf("LIBRARY" to "Library order", "DOWNLOADED" to "Downloaded", "MOST" to "Most songs",
                                    "TITLE" to "Title", "ARTIST" to "Artist", "RECENT" to "Recently added")[albumSort],
                                options = listOf("LIBRARY" to "Library order", "DOWNLOADED" to "Downloaded", "MOST" to "Most songs",
                                    "TITLE" to "Title", "ARTIST" to "Artist", "RECENT" to "Recently added"),
                                onPick = { albumSort = it; viewPrefs.edit().putString("sort_albums", it).apply() },
                                searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                                downloaded = 5 in dlOnly, onDownloaded = { toggleDownloaded(5) })
                            else -> LibraryTools(
                                sortLabel = mapOf("LIBRARY" to "Library order", "MOST" to "Most songs", "NAME" to "Name")[artistSort],
                                options = listOf("LIBRARY" to "Library order", "MOST" to "Most songs", "NAME" to "Name"),
                                onPick = { artistSort = it; viewPrefs.edit().putString("sort_artists", it).apply() },
                                searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },)
                        }
                    }
                },
                empty = {
                    when (section) {
                        2 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.QueueMusic, "No playlists yet", "Make one, then add songs from any song's menu.")
                        5 -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Favorite, "No albums yet", "Songs you like or play bring their albums here.")
                        else -> com.orismusic.client.ui.components.EmptyState(com.orismusic.client.ui.theme.OrisIcons.Favorite, "No artists yet", "Like or play a few songs and their artists show up here.")
                    }
                },
            )
        } else if (section == 2 && opened != null) {
            var renaming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            var organizing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            var folderText by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            var tagText by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            var renameText by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
            val view = androidx.compose.ui.platform.LocalView.current
            if (renaming) {
                AlertDialog(
                    onDismissRequest = { renaming = false },
                    title = { Text("Rename playlist") },
                    text = {
                        OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true,
                            label = { Text("Name") })
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { playlistStore.rename(opened.id, renameText); renaming = false },
                            enabled = renameText.isNotBlank(),
                        ) { Text("Rename") }
                    },
                    dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
                )
            }
            if (organizing) {
                AlertDialog(
                    onDismissRequest = { organizing = false },
                    title = { Text("Folder and tags") },
                    text = {
                        Column {
                            OutlinedTextField(value = folderText, onValueChange = { folderText = it }, singleLine = true,
                                label = { Text("Folder") }, placeholder = { Text("None") })
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = tagText, onValueChange = { tagText = it }, singleLine = true,
                                label = { Text("Tags") }, placeholder = { Text("road trip, night") })
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            playlistStore.setFolder(opened.id, folderText)
                            playlistStore.setTags(opened.id, tagText.split(","))
                            organizing = false
                        }) { Text("Save") }
                    },
                    dismissButton = { TextButton(onClick = { organizing = false }) { Text("Cancel") } },
                )
            }
            val shown = songs
            val playable = shown.matchedForPlayback()
            val known = shown.filter { it.durationSec > 0 }
            val totalMin = (known.sumOf { it.durationSec.toLong() } + 30L) / 60L
            val length = when {
                known.isEmpty() -> ""
                totalMin >= 60L -> "${totalMin / 60L} h ${totalMin % 60L} min"
                else -> "$totalMin min"
            }
            val playlistHero = !lookNow
            LazyColumn(modifier = Modifier.fillMaxSize().then(
                    if (playlistHero) Modifier else Modifier.stableStatusBarsPadding()), state = openedState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = if (playlistHero) 0.dp else listTop, bottom = listBottom)) {
                if (playlistHero) item(key = "hero") {
                    GroupHero(
                        art = shown.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                        kind = "PLAYLIST",
                        title = opened.name,
                        subtitle = countAndLength(shown),
                        pageColor = pageColor,
                        onPlay = { play(playable, 0) },
                        onShuffle = { play(playable, 0, shuffle = true) },
                        enabled = connection != null && playable.isNotEmpty(),
                        actions = {
                            IconButton(onClick = { renameText = opened.name; renaming = true }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Rename playlist")
                            }
                            IconButton(onClick = { playlistStore.delete(opened.id); openPlaylist = null }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                            }
                        },
                    )
                }
                if (!playlistHero) item {
                    Row(Modifier.padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { openPlaylist = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "All playlists")
                        }
                        Text(opened.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { renameText = opened.name; renaming = true }) {
                            Icon(Icons.Filled.Edit, contentDescription = "Rename playlist")
                        }
                        IconButton(onClick = { playlistStore.delete(opened.id); openPlaylist = null }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete playlist")
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            buildString {
                                append(opened.folder ?: "No folder")
                                if (opened.tags.isNotEmpty()) { append(" \u00b7 #"); append(opened.tags.joinToString(" #")) }
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = {
                            folderText = opened.folder ?: ""
                            tagText = opened.tags.joinToString(", ")
                            organizing = true
                        }) { Text("Organize") }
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
                    if (!playlistHero) item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                    PlayShuffleRow(
                        onPlay = { play(playable, 0) },
                        onShuffle = { play(playable, 0, shuffle = true) },
                        enabled = connection != null && playable.isNotEmpty(),
                    )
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
                        var dragY by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                        val rowPx = with(androidx.compose.ui.platform.LocalDensity.current) { 64.dp.toPx() }
                        Row(
                            modifier = Modifier.animateItem().fillMaxWidth().entrance(index)
                                .graphicsLayer { translationY = dragY }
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
                            Box(
                                Modifier.size(44.dp).pointerInput(index) {
                                    detectDragGestures(
                                        onDragStart = { if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS) },
                                        onDragEnd = {
                                            val target = (index + (dragY / rowPx).roundToInt()).coerceIn(0, shown.size - 1)
                                            dragY = 0f
                                            // Map through the song ids: with a search filter active,
                                            // shown is a subset and its indexes are not the playlist's.
                                            if (target != index) {
                                                val from = songs.indexOfFirst { it.id == song.id }
                                                val to = songs.indexOfFirst { it.id == shown[target].id }
                                                if (from >= 0 && to >= 0) playlistStore.move(opened.id, from, to)
                                            }
                                        },
                                        onDragCancel = { dragY = 0f },
                                    ) { change, amount -> change.consume(); dragY += amount.y }
                                },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(androidx.compose.material.icons.Icons.Rounded.DragHandle, contentDescription = "Move song", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { playlistStore.remove(opened.id, song.id) }) {
                                Icon(com.orismusic.client.ui.theme.OrisIcons.Close, contentDescription = "Remove from playlist")
                            }
                        }
                    }
                    item {
                        SuggestedSongs(
                            pool = shown.filter { !it.isUnmatchedImport() },
                            onAdd = { playlistStore.add(opened.id, it) },
                            onPlay = { play(listOf(it), 0) },
                        )
                    }
                }
            }
        } else if (section == 1 && history.isNotEmpty()) {
            val entries = if (log.isEmpty()) history else log
            val rows = remember(entries, query) { historyRows(entries.matching(query)) }
            val playable = entries.matching(query).matchedForPlayback()
            LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = songsState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(top = listTop, bottom = listBottom)) {
                item {
                    LibraryTools(
                        sortLabel = null, options = emptyList(), onPick = {},
                        searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PlayShuffleRow(
                            onPlay = { play(playable.distinctBy { it.id }, 0) },
                            onShuffle = { play(playable.distinctBy { it.id }, 0, shuffle = true) },
                            enabled = connection != null && playable.isNotEmpty(),
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { store.clearHistory() }) { Text("Clear") }
                    }
                }
                itemsIndexed(rows, key = { i, _ -> "h$i" }) { index, row ->
                    when (row) {
                        is HistoryRow.Day -> Text(
                            row.label, style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.animateItem().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
                        )
                        is HistoryRow.Play -> Box(Modifier.animateItem()) {
                            val song = row.song
                            val shownSong = if (row.times > 1) song.copy(artist = listOf(song.artist, "×${row.times}").filter { it.isNotBlank() }.joinToString(" · ")) else song
                            val playableIndex = playable.indexOfFirst { it.id == song.id }
                            SavedSongRow(
                                song = shownSong,
                                liked = liked.any { it.id == song.id },
                                onClick = { if (playableIndex >= 0) play(playable, playableIndex) },
                                onToggleLike = { store.toggleLike(song) },
                                playlists = playlists.map { it.id to it.name },
                                onAddToPlaylist = { id -> playlistStore.add(id, song) },
                                onCreatePlaylist = { name -> val id = playlistStore.create(name); playlistStore.add(id, song) },
                                offline = com.orismusic.client.playback.offlineRowStatus(
                                    song.id, saved.any { it.id == song.id }, offlineBusy, offlineFailed, offlineStatus),
                                onSaveOffline = { OfflineAudio.download(appContext, song) },
                                onCancelOffline = { OfflineAudio.cancel(appContext, song.id) },
                                onRemoveOffline = { OfflineAudio.remove(appContext, song.id) },
                                quality = offlineQuality[song.id],
                                onQuality = { q -> OfflineAudio.setQuality(appContext, song.id, q) },
                                overrides = tagOverrides,
                                selecting = selecting,
                                selected = chosen.containsKey(song.id),
                                onLongPress = { selecting = true; chosen[song.id] = song },
                                onToggle = { toggleChosen(song) },
                            )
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
            val shown = (if (section == 0 && 0 in dlOnly) songs.filter { it.id in savedIds } else songs).matching(query)
            val playable = shown.matchedForPlayback()
            // An album or an artist opens on its own cover. The cover starts under the tab strip
            // rather than behind it: art under the title bar and the tabs made both unreadable.
            val groupHero = openGroup != null && (section == 4 || section == 5) && !lookNow
            LazyColumn(modifier = Modifier.fillMaxSize().then(
                    if (groupHero) Modifier else Modifier.stableStatusBarsPadding()), state = songsState,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                    top = if (groupHero) 0.dp else listTop, bottom = listBottom)) {
                if (groupHero) item(key = "hero") {
                    GroupHero(
                        art = shown.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                        kind = if (section == 5) "ALBUM" else "ARTIST",
                        title = title,
                        subtitle = countAndLength(shown),
                        pageColor = pageColor,
                        onPlay = { play(playable, 0) },
                        onShuffle = { play(playable, 0, shuffle = true) },
                        enabled = connection != null && playable.isNotEmpty(),
                    )
                }
                item {
                    LibraryTools(
                        sortLabel = if (section == 0 || section == 3) mapOf("RECENT" to "Recently liked", "TITLE" to "Title", "ARTIST" to "Artist", "ALBUM" to "Album")[songSort] else null,
                        options = listOf("RECENT" to "Recently liked", "TITLE" to "Title", "ARTIST" to "Artist", "ALBUM" to "Album"),
                        onPick = { songSort = it; viewPrefs.edit().putString("sort_songs", it).apply() },
                        searching = searching, onSearching = { searching = it }, query = query, onQuery = { query = it },
                        downloaded = if (section == 0) 0 in dlOnly else null, onDownloaded = { toggleDownloaded(0) },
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
                    if (!groupHero) item {
                        Text(
                            text = when {
                                section == 3 -> "$title  \u00b7  ${countAndLength(shown)}  \u00b7  ${com.orismusic.client.playback.formatBytes(downloadsBytes)} on this phone"
                                // The page header already says the name, so the line under it is
                                // the count alone rather than the name a second time.
                                lookNow && section == 4 -> countAndLength(shown)
                                else -> "$title  \u00b7  ${countAndLength(shown)}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp),
                        )
                    }
                    if (!groupHero) item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                PlayShuffleRow(
                    onPlay = { play(playable, 0) },
                    onShuffle = { play(playable, 0, shuffle = true) },
                    enabled = connection != null && playable.isNotEmpty(),
                )
                Spacer(Modifier.weight(1f))
                if (section == 0) {
                    val unsaved = shown.filter { s -> !s.isUnmatchedImport() && saved.none { it.id == s.id } }
                    if (unsaved.isNotEmpty()) TextButton(onClick = {
                        com.orismusic.client.playback.OfflineBatch.enqueue(appContext, unsaved)
                    }) { Text("Save all") }
                }
                if (section == 1) TextButton(onClick = { store.clearHistory() }) { Text("Clear") }
                if (section == 3 && saved.isNotEmpty()) TextButton(onClick = { confirmingClear = true }) { Text("Clear downloads") }
                        }
                    }
                    if (selecting) item(key = "selection-bar") {
                        SelectionBar(
                            count = chosen.size,
                            onAddToPlaylist = { bulkPlaylist = true },
                            onEditTags = { tagTargets = chosen.values.toList() },
                            onRemoveFromPlaylist = null,
                            onDownload = { chosen.values.forEach { OfflineAudio.download(appContext, it) }; chosen.clear(); selecting = false },
                            onClear = { chosen.clear(); selecting = false },
                        )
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
                        quality = offlineQuality[song.id],
                        onQuality = { q -> OfflineAudio.setQuality(appContext, song.id, q) },
                        overrides = tagOverrides,
                        selecting = selecting,
                        selected = chosen.containsKey(song.id),
                        onLongPress = { selecting = true; chosen[song.id] = song },
                        onToggle = { toggleChosen(song) },
                        onPlayNext = connection?.let { c -> { c.playNext(song.toPlayableItem()) } },
                        onAddToQueue = connection?.let { c -> { c.addToQueue(song.toPlayableItem()) } },
                    )
                    }
                }
                }
            }
        }
        }
        // the pinned bar and tabs frost over whatever scrolls under them
        Box(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            // In the Look the bar is paper and a rule; the frost under it would only paint a grey
            // band over the page, so it is not drawn at all.
            if (barFade > 0.01f && !com.orismusic.client.settings.AppearanceSettings.brutalist)
                EchoGlassBackdrop(libGlass, { barFade }, pageColor, Modifier.matchParentSize())
            // An album, artist or playlist page is its own page: it carries its own bar with the way
            // back, and the library's title and tabs do not appear over its art at all.
            val ownBar = !lookNow && (openGroup != null || openPlaylist != null)
            // The bar sits on the sleeve, so it carries its own shade: a pale cover would otherwise
            // swallow the back arrow, which is the one control on the page.
            if (ownBar) Box(
                Modifier.matchParentSize().background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f),
                        1f to androidx.compose.ui.graphics.Color.Transparent,
                    ),
                ),
            )
            Column(
                Modifier.fillMaxWidth().stableStatusBarsPadding()
                    // With the frost gone the pinned bar has to paint its own paper, or the window
                    // background shows through above the list.
                    .background(
                        if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                            androidx.compose.ui.graphics.Color(0xFFF7F4EE)
                        else androidx.compose.ui.graphics.Color.Transparent,
                    ),
            ) {
                if (ownBar) {
                    Row(
                        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = { openGroup = null; openPlaylist = null; query = "" }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to the library")
                        }
                    }
                }
                // An opened artist or album is the page, so its name is the page title and the
                // library's own title steps aside: one header, not two.
                if (!ownBar) EchoTitleBar(
                    if (lookNow && openGroup != null) openGroup.orEmpty() else "Library",
                    titleShown,
                    restLabel = "Library",
                    leading = when {
                        lookNow && openGroup != null -> {
                            {
                                Text(
                                    "BACK",
                                    color = androidx.compose.ui.graphics.Color(0xFF101010),
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    letterSpacing = 2.sp,
                                    modifier = Modifier
                                        .clickable { openGroup = null; query = "" }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                        }
                        // An opened album, artist or playlist is one step into the library, so the
                        // way back is the bar's own mark. A control floating over the bar was an
                        // overlap, not a button.
                        openGroup != null || openPlaylist != null -> {
                            {
                                IconButton(onClick = { openGroup = null; openPlaylist = null; query = "" }) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to the library")
                                }
                            }
                        }
                        else -> null
                    },
                    trailing = {
                    IconButton(onClick = { searching = !searching; if (!searching) query = "" }) {
                        Icon(com.orismusic.client.ui.theme.OrisIcons.Search, contentDescription = "Search this tab")
                    }
                    // Only when there is something it can lay out: on an empty tab the grid
                    // toggle changed a preference and nothing else, which read as a dead button.
                    val layOut = when (section) { 2 -> playlistItems; 5 -> albumItems; else -> artistItems }
                    if (isCollection && layOut.isNotEmpty()) IconButton(onClick = { toggleGrid(section) }) {
                        Icon(if (section in gridTabs) com.orismusic.client.ui.theme.LibraryIcons.Rows else com.orismusic.client.ui.theme.LibraryIcons.Grid,
                            contentDescription = if (section in gridTabs) "Show as list" else "Show as grid")
                    }
                    IconButton(onClick = onSettings) {
                        Icon(com.orismusic.client.ui.theme.OrisIcons.Settings, contentDescription = "Settings")
                    }
                })
        // An opened artist or album is its own page in the Look, so the tab strip goes with the
        // list it belongs to instead of sitting over the page as a second header.
        if (!(lookNow && openGroup != null) && !(!lookNow && (openGroup != null || openPlaylist != null))) {
            // The six labels fit the width, so the strip does not scroll and nothing is ever cut
            // at the edge. Clipped to its own bounds as a guard: a wider phone or a longer label
            // can then never paint past the strip.
            Box(Modifier.fillMaxWidth().clipToBounds()) {
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .then(
                            // Six pills do not fit a phone, so the strip scrolls the way Home's
                            // ribbon does. The Look keeps its spread-out labels on rules.
                            if (lookNow) Modifier else Modifier.horizontalScroll(rememberScrollState()),
                        )
                        .padding(horizontal = if (lookNow) 10.dp else 16.dp, vertical = if (lookNow) 6.dp else 8.dp),
                    horizontalArrangement = if (lookNow) Arrangement.SpaceBetween else Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LibraryTab("Playlists", playlists.size, section == 2) { pickTab(2) }
                    LibraryTab("Songs", allLiked.size, section == 0) { pickTab(0) }
                    LibraryTab("Albums", albumGroups.size, section == 5) { pickTab(5) }
                    LibraryTab("Artists", artistGroups.size, section == 4) { pickTab(4) }
                    LibraryTab("History", history.size, section == 1) { pickTab(1) }
                    LibraryTab("Downloads", saved.size, section == 3) { pickTab(3) }
                }
            }
        }
            }
        }
        // The queue's door is in the shortcut block above, in every look.
        // Local files opens as a page over the library, like a drill-in.
        if (localOpen) {
            Box(Modifier.fillMaxSize().background(pageColor)) {
                LocalFilesScreen(connection = connection, onBack = { localOpen = false })
            }
        }
    }
}

private data class LibItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val thumb: String?,
    val count: Int = 0,
    val recent: Long = 0L,
    val downloaded: Int = 0,
    val artist: String = "",
    val pinned: Boolean = false,
    val icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
)

private sealed interface HistoryRow {
    data class Day(val label: String) : HistoryRow
    data class Play(val song: SavedSong, val times: Int) : HistoryRow
}

private fun dayLabel(ts: Long): String {
    if (ts <= 0L) return "Earlier"
    val zone = java.util.TimeZone.getDefault()
    fun dayNo(t: Long) = (t + zone.getOffset(t)) / 86_400_000L
    val diff = dayNo(System.currentTimeMillis()) - dayNo(ts)
    return when {
        diff <= 0L -> "Today"
        diff == 1L -> "Yesterday"
        diff < 7L -> java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(java.util.Date(ts))
        else -> java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault()).format(java.util.Date(ts))
    }
}

/** Newest first, a heading per day, and the same song played again and again folded into one row. */
private fun historyRows(entries: List<SavedSong>): List<HistoryRow> {
    val out = mutableListOf<HistoryRow>()
    var lastDay: String? = null
    var i = 0
    while (i < entries.size) {
        val song = entries[i]
        val day = dayLabel(song.addedAt)
        if (day != lastDay) { out += HistoryRow.Day(day); lastDay = day }
        var times = 1
        while (i + times < entries.size && entries[i + times].id == song.id && dayLabel(entries[i + times].addedAt) == day) times++
        out += HistoryRow.Play(song, times)
        i += times
    }
    return out
}

/** An Echo-style library shortcut: a tonal pill card with an icon and a bold label, two across. */
@Composable
private fun ShortcutCard(item: LibItem, modifier: Modifier = Modifier, onOpen: (LibItem) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val icon = item.icon ?: return
    // No tile, no fill, nothing rounded: the icon and the word sit on the page, which is the same
    // language as the faces, where a control is a mark and never a box.
    Column(
        modifier
            .clickable { onOpen(item) }
            .padding(horizontal = 2.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp), tint = scheme.onSurface.copy(alpha = 0.9f))
        Spacer(Modifier.height(6.dp))
        Text(
            item.title,
            color = scheme.onSurface.copy(alpha = 0.92f),
            fontSize = 12.sp,
            lineHeight = 14.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            letterSpacing = (-0.1).sp,
            maxLines = 2,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The shortcut cards as two columns, so the lead entries read as tiles instead of rows. */
@Composable
private fun ShortcutGrid(lead: List<LibItem>, onOpen: (LibItem) -> Unit) {
    // In the brutalist Look these are ruled rows: the label in the bold face, the count in mono on
    // the right, a hairline under each. No tonal tile, no icon, no two-across grid.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        Column(Modifier.fillMaxWidth()) {
            lead.forEach { entry ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(entry) }
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        entry.title.uppercase(),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = 0.5.sp,
                        color = androidx.compose.ui.graphics.Color(0xFF101010),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        entry.subtitle.uppercase(),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        color = androidx.compose.ui.graphics.Color(0xFF565350),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 12.dp).widthIn(max = 190.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)))
            }
        }
        return
    }
    // One band of bare marks, the word under the icon: the shortcuts are a way in, not a menu that
    // pushes the music below the fold. Six fit a row only while the longest word still fits its
    // column; when it does not, three across, so no word is ever broken in half.
    val labelStyle = androidx.compose.ui.text.TextStyle(
        fontSize = 12.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.1).sp,
    )
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val sixAcross = (screenWidth - 44) / 6f
    val widestWord = lead.maxOfOrNull { entry ->
        entry.title.split(' ').maxOfOrNull { word -> measurer.measure(text = word, style = labelStyle).size.width } ?: 0
    } ?: 0
    val columns = if (widestWord / density.density <= sixAcross) 6 else 3
    Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        lead.chunked(columns).forEachIndexed { row, group ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                group.forEachIndexed { i, e ->
                    Box(Modifier.weight(1f).entrance(row * columns + i)) { ShortcutCard(e, Modifier.fillMaxWidth(), onOpen) }
                }
                repeat(columns - group.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun EntryTile(item: LibItem, index: Int, grid: Boolean, onOpen: (LibItem) -> Unit) {
    // A playlist, album or artist in the brutalist Look is a ruled row of type, coverless: the
    // title in the bold face, the second line in mono, a hairline under it.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        Column(Modifier.fillMaxWidth().clickable { onOpen(item) }) {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.2).sp,
                        color = androidx.compose.ui.graphics.Color(0xFF101010),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.subtitle.isNotBlank()) Text(
                        item.subtitle.uppercase(),
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        fontSize = 10.sp,
                        letterSpacing = 1.5.sp,
                        color = androidx.compose.ui.graphics.Color(0xFF565350),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)))
        }
        return
    }
    val scheme = MaterialTheme.colorScheme
    val shape = com.orismusic.client.ui.theme.OrisShapes.Card
    val icon = item.icon ?: return
    if (grid) {
        Column(
            Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row).clickable { onOpen(item) }.padding(4.dp),
        ) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(44.dp), tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.subtitle, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp)
                .clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                .clickable { onOpen(item) }
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(58.dp).clip(shape).background(scheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp), tint = scheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Playlists, albums and artists: a list of rows or a grid of covers. Long press pins an item to the top. */
@Composable
private fun CollectionView(
    items: List<LibItem>,
    lead: List<LibItem> = emptyList(),
    grid: Boolean,
    round: Boolean,
    listState: androidx.compose.foundation.lazy.LazyListState,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState,
    top: androidx.compose.ui.unit.Dp,
    bottom: androidx.compose.ui.unit.Dp,
    onOpen: (LibItem) -> Unit,
    onPin: (LibItem) -> Unit,
    header: @Composable () -> Unit,
    empty: @Composable () -> Unit,
) {
    val cover = if (round) androidx.compose.foundation.shape.CircleShape else com.orismusic.client.ui.theme.OrisShapes.Card
    val pad = androidx.compose.foundation.layout.PaddingValues(top = top, bottom = bottom)
    if (grid) {
        androidx.compose.foundation.lazy.grid.LazyVerticalGrid(
            columns = androidx.compose.foundation.lazy.grid.GridCells.Adaptive(150.dp),
            state = gridState,
            modifier = Modifier.fillMaxSize().stableStatusBarsPadding(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 12.dp, end = 12.dp, top = top, bottom = bottom),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { header() }
            if (lead.isNotEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { ShortcutGrid(lead, onOpen) }
            if (items.isEmpty() && lead.isEmpty()) item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) { empty() }
            gridItemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                var menu by remember { mutableStateOf(false) }
                Box(Modifier.animateItem().entrance(i)) {
                    Column(
                        Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                            .combinedClickable(onClick = { onOpen(item) }, onLongClick = { menu = true })
                            .padding(4.dp),
                    ) {
                        Artwork(item.thumb, Modifier.fillMaxWidth().aspectRatio(1f).clip(cover), cover, px = 400, uncropped = true)
                        Spacer(Modifier.height(6.dp))
                        Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text((if (item.pinned) "Pinned \u00b7 " else "") + item.subtitle, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (item.pinned) "Unpin" else "Pin to top") },
                            onClick = { menu = false; onPin(item) })
                    }
                }
            }
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize().stableStatusBarsPadding(), state = listState, contentPadding = pad) {
            item { header() }
            if (lead.isNotEmpty()) item(key = "lead") { ShortcutGrid(lead, onOpen) }
            if (items.isEmpty() && lead.isEmpty()) item { empty() }
            itemsIndexed(items, key = { _, it -> it.key }) { i, item ->
                var menu by remember { mutableStateOf(false) }
                Box(Modifier.animateItem().entrance(i)) {
                    // A playlist, album or artist row in the brutalist Look is a ruled line of type
                    // with no cover: the title in the bold face, the count in mono, a hairline under.
                    val libLook = com.orismusic.client.settings.AppearanceSettings.brutalist
                    Column(Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = if (libLook) 20.dp else 12.dp, vertical = if (libLook) 0.dp else 2.dp)
                            .clip(com.orismusic.client.ui.theme.OrisShapes.Row)
                            .combinedClickable(onClick = { onOpen(item) }, onLongClick = { menu = true })
                            .padding(horizontal = if (libLook) 0.dp else 8.dp, vertical = if (libLook) 14.dp else 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!libLook) {
                            Artwork(item.thumb, Modifier.size(58.dp).clip(cover), cover, px = 300)
                            Spacer(Modifier.width(14.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                item.title,
                                style = if (libLook) MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                ) else MaterialTheme.typography.titleMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                (if (item.pinned) "Pinned \u00b7 " else "") + item.subtitle,
                                style = if (libLook) MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                ) else MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (libLook) Box(
                        Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)),
                    )
                    }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        androidx.compose.material3.DropdownMenuItem(
                            text = { Text(if (item.pinned) "Unpin" else "Pin to top") },
                            onClick = { menu = false; onPin(item) })
                    }
                }
            }
        }
    }
}

/** The page an album, artist or playlist opens: its cover at the top, bleeding down into the
 *  page colour, the name over the fade and the two marks under it. An album page with no artwork
 *  on it read as empty rather than designed, so the cover is the page. */
@Composable
private fun GroupHero(
    art: String?,
    kind: String,
    title: String,
    subtitle: String,
    pageColor: androidx.compose.ui.graphics.Color,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    enabled: Boolean,
    actions: @Composable () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(380.dp)) {
            if (art != null) com.orismusic.client.ui.components.Artwork(
                url = art,
                shape = androidx.compose.ui.graphics.RectangleShape,
                px = 1000,
                modifier = Modifier.fillMaxSize(),
            ) else Box(Modifier.fillMaxSize().background(pageColor))
            // The cover melts into the page instead of sitting on it as a picture, and the top of
            // it carries a shade so the bar's own mark stays legible over a pale sleeve.
            Box(Modifier.matchParentSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.28f),
                0.16f to androidx.compose.ui.graphics.Color.Transparent,
                0.5f to androidx.compose.ui.graphics.Color.Transparent,
                1f to pageColor,
            )))
            Column(Modifier.align(Alignment.BottomStart).fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, bottom = 4.dp)) {
                Text(
                    kind,
                    fontSize = 11.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    title,
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = com.orismusic.client.ui.theme.DisplayHeavy,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 18.dp, end = 12.dp, top = 2.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlayShuffleRow(onPlay = onPlay, onShuffle = onShuffle, enabled = enabled)
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
}

/** The row above a Library list: how it is sorted, and a search for this tab only. */
/** Play and Shuffle in the Look: two words on a rule, not two rounded pills. */
@Composable
private fun PlayShuffleRow(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    enabled: Boolean,
) {
    if (!com.orismusic.client.settings.AppearanceSettings.brutalist) {
        com.orismusic.client.ui.components.PlayPill(onClick = onPlay, enabled = enabled)
        com.orismusic.client.ui.components.ShufflePill(onClick = onShuffle, enabled = enabled)
        return
    }
    val ink = androidx.compose.ui.graphics.Color(0xFF101010)
    val soft = androidx.compose.ui.graphics.Color(0xFF565350)
    val loud = androidx.compose.ui.graphics.Color(0xFFC6321B)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            "PLAY",
            color = if (enabled) ink else soft,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            modifier = Modifier
                .clickable(enabled = enabled) { onPlay() }
                .padding(vertical = 10.dp, horizontal = 2.dp),
        )
        Spacer(Modifier.width(22.dp))
        Text(
            "SHUFFLE",
            color = if (enabled) loud else soft,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 2.sp,
            modifier = Modifier
                .clickable(enabled = enabled) { onShuffle() }
                .padding(vertical = 10.dp, horizontal = 2.dp),
        )
    }
}

@Composable
private fun LibraryTools(
    sortLabel: String?,
    options: List<Pair<String, String>>,
    onPick: (String) -> Unit,
    searching: Boolean,
    onSearching: (Boolean) -> Unit,
    query: String,
    onQuery: (String) -> Unit,
    downloaded: Boolean? = null,
    onDownloaded: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (sortLabel != null) {
                var open by remember { mutableStateOf(false) }
                Box {
                    ControlChip("Sort: $sortLabel", false, chevron = true) { open = true }
                    androidx.compose.material3.DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        options.forEach { (key, label) ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(label) }, onClick = { open = false; onPick(key) })
                        }
                    }
                }
            }
            if (downloaded != null) ControlChip("Downloaded", downloaded, chevron = false, onClick = onDownloaded)
            }
        }
        if (searching) {
            OutlinedTextField(
                value = query, onValueChange = onQuery, singleLine = true,
                placeholder = { Text("Search") },
                shape = if (com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.graphics.RectangleShape else RoundedCornerShape(28.dp),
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
    quality: com.orismusic.client.settings.StreamQuality? = null,
    onQuality: (com.orismusic.client.settings.StreamQuality?) -> Unit = {},
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    selecting: Boolean = false,
    selected: Boolean = false,
    onLongPress: () -> Unit = {},
    onToggle: () -> Unit = {},
    overrides: Map<String, com.orismusic.client.library.TagOverride> = emptyMap(),
) {
    var menu by remember { mutableStateOf(false) }
    var editingTags by remember { mutableStateOf(false) }
    val view = song.withTags(overrides[song.id])
    var creating by remember { mutableStateOf(false) }
    val unmatched = song.isUnmatchedImport()
    SongRow(title = view.title,
        subtitle = if (unmatched) listOf(view.artist, "Metadata only, can't play").filter { it.isNotBlank() }.joinToString(" \u00b7 ") else view.artist,
        thumbnail = view.thumbnail,
        highlight = selected,
        onClick = if (selecting) onToggle else onClick,
        onLongClick = if (selecting) onToggle else onLongPress) {
        if (selecting && selected) {
            Icon(com.orismusic.client.ui.theme.OrisIcons.Check, contentDescription = "Selected",
                tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(end = 8.dp))
        }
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
        if (!selecting) IconButton(onClick = { menu = true }) {
            Icon(com.orismusic.client.ui.theme.OrisIcons.MoreVert, contentDescription = "Song actions",
                tint = MaterialTheme.colorScheme.outline)
        }
        if (editingTags) {
            TagEditDialog(
                initial = view,
                onSave = { o -> com.orismusic.client.library.TagOverrides.set(song.id, o); editingTags = false },
                onDismiss = { editingTags = false },
            )
        }
        if (menu) {
            val songContext = androidx.compose.ui.platform.LocalContext.current
            val actions = mutableListOf<com.orismusic.client.ui.components.SongAction>()
            if (!unmatched) {
                if (onPlayNext != null) actions += com.orismusic.client.ui.components.SongAction("Play next") { onPlayNext(); menu = false }
                if (onAddToQueue != null) actions += com.orismusic.client.ui.components.SongAction("Add to queue") { onAddToQueue(); menu = false }
            }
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
            // A saved song can hold its own download quality; the chosen tier is marked, and
            // picking another fetches the audio again at that tier.
            if (!unmatched && (offline == com.orismusic.client.playback.OfflineStatus.READY ||
                    offline == com.orismusic.client.playback.OfflineStatus.PARTIAL)) {
                fun qualityLabel(q: com.orismusic.client.settings.StreamQuality?, text: String) =
                    if (quality == q) "$text  \u2713" else text
                actions += com.orismusic.client.ui.components.SongAction(
                    qualityLabel(null, "Download quality: follow streaming")) { onQuality(null); menu = false }
                actions += com.orismusic.client.ui.components.SongAction(
                    qualityLabel(com.orismusic.client.settings.StreamQuality.High, "Download quality: high")) {
                    onQuality(com.orismusic.client.settings.StreamQuality.High); menu = false }
                actions += com.orismusic.client.ui.components.SongAction(
                    qualityLabel(com.orismusic.client.settings.StreamQuality.DataSaver, "Download quality: data saver")) {
                    onQuality(com.orismusic.client.settings.StreamQuality.DataSaver); menu = false }
            }
            actions += com.orismusic.client.ui.components.SongAction("Edit tags") { editingTags = true; menu = false }
            actions += com.orismusic.client.ui.components.SongAction("New playlist") { creating = true }
            playlists.forEach { (id, name) ->
                actions += com.orismusic.client.ui.components.SongAction(name) { onAddToPlaylist(id); menu = false }
            }
            com.orismusic.client.ui.components.SongActionsSheet(
                title = song.title,
                subtitle = song.artist,
                thumbnail = song.thumbnail,
                actions = actions,
                meta = playCountLabel(
                    com.orismusic.client.library.LibraryStore.get(songContext).playCounts
                        .collectAsState().value[song.id] ?: 0,
                ),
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
        if (!com.orismusic.client.settings.AppearanceSettings.brutalist) IconButton(onClick = onToggleLike) {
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
    // Six tabs and their counts never fit one line, and a strip that scrolls ends on half a word
    // at the edge however the fade is drawn. The labels carry the tabs; the counts live on the
    // rows themselves, where they belong to the thing being counted.
    PillTab(title, selected, onClick)

/** A control, not a tab. The sort row used the tab switcher's language, a bare label with a rule
 *  under the active one, so "Sort: Your order" read as a heading with nothing to press. This is
 *  the same shape as the app's other chips: an outline you can see, and a chevron when it opens
 *  something. The brutalist Look keeps its bare rule style. */
@Composable
internal fun ControlChip(text: String, selected: Boolean, chevron: Boolean, onClick: () -> Unit) {
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        PillTab(text, selected, onClick)
        return
    }
    val ink = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.Row(
        Modifier.clip(RoundedCornerShape(50))
            .border(1.dp, ink.copy(alpha = if (selected) 0.55f else 0.22f), RoundedCornerShape(50))
            .background(if (selected) ink.copy(alpha = 0.07f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ink else ink.copy(alpha = 0.82f),
            maxLines = 1,
        )
        if (chevron) {
            Spacer(Modifier.width(6.dp))
            Icon(
                com.orismusic.client.ui.theme.OrisIcons.KeyboardArrowDown,
                contentDescription = null,
                tint = ink.copy(alpha = 0.6f),
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/** The compact rounded pill used for tab and mode switchers. */
@Composable
internal fun PillTab(text: String, selected: Boolean, onClick: () -> Unit) {
    // In the brutalist Look a switcher is a row of mono labels with one red rule under the active
    // one: no pill, no fill, nothing rounded.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        androidx.compose.foundation.layout.Column(
            Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text.uppercase(),
                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 10.sp,
                color = if (selected) androidx.compose.ui.graphics.Color(0xFF101010) else androidx.compose.ui.graphics.Color(0xFF565350),
            )
            androidx.compose.foundation.layout.Spacer(Modifier.height(4.dp))
            androidx.compose.foundation.layout.Box(
                Modifier.width(if (selected) 18.dp else 0.dp).height(2.dp)
                    .background(if (selected) androidx.compose.ui.graphics.Color(0xFFC6321B) else androidx.compose.ui.graphics.Color.Transparent),
            )
        }
        return
    }
    // The app's chip, the same shape as the sort and filter controls beside it: a hairline capsule
    // that fills when it is the one you are on. A bare label with a rule under it read as a heading
    // with nothing to press.
    val ink = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.Row(
        Modifier.clip(RoundedCornerShape(50))
            .border(1.dp, ink.copy(alpha = if (selected) 0.55f else 0.22f), RoundedCornerShape(50))
            .background(if (selected) ink.copy(alpha = 0.07f) else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ink else ink.copy(alpha = 0.82f),
            maxLines = 1,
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

/** Suggested songs at the bottom of an open playlist, like the streaming apps do: seeded
 *  from the playlist's own songs through the related-songs call; refresh rotates the seed.
 *  Add drops the song into the playlist. Offline or an empty answer reads as no suggestions. */
@Composable
private fun SuggestedSongs(
    pool: List<SavedSong>,
    onAdd: (SavedSong) -> Unit,
    onPlay: (SavedSong) -> Unit,
) {
    var refresh by remember { mutableIntStateOf(0) }
    var suggestions by remember { mutableStateOf<List<SavedSong>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    val poolIds = pool.map { it.id }.toSet()
    androidx.compose.runtime.LaunchedEffect(poolIds, refresh) {
        if (pool.isEmpty()) { suggestions = emptyList(); return@LaunchedEffect }
        loading = true
        val seed = pool[refresh % pool.size]
        suggestions = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                com.music.innertube.YouTube.next(com.music.innertube.models.WatchEndpoint(videoId = seed.id)).getOrThrow().items
                    .asSequence()
                    .filter { it.id !in poolIds }
                    .distinctBy { it.id }
                    .take(6)
                    .map { s ->
                        SavedSong(
                            id = s.id, title = s.title,
                            artist = s.artists.joinToString(", ") { it.name },
                            thumbnail = s.thumbnail,
                            durationSec = s.duration ?: 0,
                            album = s.album?.name ?: "", albumId = s.album?.id,
                            addedAt = System.currentTimeMillis(),
                        )
                    }.toList()
            }.getOrElse { emptyList() }
        }
        loading = false
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Suggested songs", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { refresh++ }) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh suggestions")
            }
        }
        val suggestState = when {
            loading -> 0
            suggestions.isEmpty() -> 1
            else -> 2
        }
        androidx.compose.animation.Crossfade(targetState = suggestState, animationSpec = OrisMotion.quick(), label = "suggestions") { state ->
        when (state) {
            0 -> Text(
                "Finding songs...", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
            )
            1 -> Text(
                "No suggestions right now.", style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp),
            )
            else -> Column {
            suggestions.forEachIndexed { rowIndex, s ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPlay(s) }.padding(vertical = 8.dp).entrance(rowIndex),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(s.thumbnail, Modifier.size(48.dp), com.orismusic.client.ui.theme.OrisShapes.Thumb, px = 150)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            s.artist, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { onAdd(s) }) {
                        Icon(com.orismusic.client.ui.theme.LibraryIcons.Plus, contentDescription = "Add to playlist")
                    }
                }
            }
            }
        }
        }
    }
}

/** The bar that stands in for a menu per song: how many are picked, and what can be done to all of them. */
@Composable
private fun SelectionBar(
    count: Int,
    onAddToPlaylist: () -> Unit,
    onEditTags: () -> Unit = {},
    onRemoveFromPlaylist: (() -> Unit)?,
    onDownload: () -> Unit,
    onClear: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (count == 1) "1 song selected" else "$count songs selected",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAddToPlaylist) { Text("Add to playlist") }
        TextButton(onClick = onEditTags) { Text("Edit tags") }
        if (onRemoveFromPlaylist != null) TextButton(onClick = onRemoveFromPlaylist) { Text("Remove") }
        TextButton(onClick = onDownload) { Text("Download") }
        IconButton(onClick = onClear) {
            Icon(com.orismusic.client.ui.theme.OrisIcons.Close, contentDescription = "Stop selecting")
        }
    }
}

/** Fixes a wrong title, artist, album or cover on this phone. Blank fields keep what is there. */
@Composable
private fun TagEditDialog(
    initial: SavedSong,
    many: Int = 1,
    onSave: (com.orismusic.client.library.TagOverride) -> Unit,
    onDismiss: () -> Unit,
) {
    val existing = com.orismusic.client.library.TagOverrides.of(initial.id)
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var artist by remember { mutableStateOf(existing?.artist.orEmpty()) }
    var album by remember { mutableStateOf(existing?.album.orEmpty()) }
    var cover by remember { mutableStateOf(existing?.cover.orEmpty()) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // The system photo picker: the chosen image is copied into the app's own files so the cover
    // survives a restart and needs no permission to read later.
    val pickCover = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            val dir = java.io.File(context.filesDir, "tagcovers").apply { mkdirs() }
            val file = java.io.File(dir, initial.id + "-" + System.currentTimeMillis() + ".jpg")
            val copied = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }.isSuccess && file.length() > 0L
            if (copied) cover = android.net.Uri.fromFile(file).toString()
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (many > 1) "Edit tags for $many songs" else "Edit tags") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (many > 1) Text(
                    "Only the fields you fill in are changed; the rest of each song stays as it is.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(value = title, onValueChange = { title = it }, singleLine = true,
                    label = { Text("Title") }, placeholder = { Text(if (many > 1) "Leave blank to keep" else initial.title) })
                OutlinedTextField(value = artist, onValueChange = { artist = it }, singleLine = true,
                    label = { Text("Artist") }, placeholder = { Text(initial.artist) })
                OutlinedTextField(value = album, onValueChange = { album = it }, singleLine = true,
                    label = { Text("Album") }, placeholder = { Text(initial.album) })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(cover.ifBlank { initial.thumbnail }, Modifier.size(48.dp), RoundedCornerShape(8.dp), initial.title, px = 300)
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = {
                        pickCover.launch(androidx.activity.result.PickVisualMediaRequest(
                            androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ))
                    }) { Text(if (cover.isBlank()) "Choose cover image" else "Change cover image") }
                    if (cover.isNotBlank()) TextButton(onClick = { cover = "" }) { Text("Clear") }
                }
                TextButton(onClick = {
                    onSave(com.orismusic.client.library.TagOverride(
                        title = title.trim().takeIf { it.isNotEmpty() },
                        artist = artist.trim().takeIf { it.isNotEmpty() },
                        album = album.trim().takeIf { it.isNotEmpty() },
                        cover = cover.trim().takeIf { it.isNotEmpty() },
                    ))
                }) { Text("Save") }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** How often a song has been played on this phone, in words. */
internal fun playCountLabel(count: Int): String = when {
    count <= 0 -> "Not played yet"
    count == 1 -> "Played once"
    else -> "Played $count times"
}
