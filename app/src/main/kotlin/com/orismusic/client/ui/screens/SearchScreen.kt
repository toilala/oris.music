package com.orismusic.client.ui.screens

import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.isUnmatchedImport
import com.orismusic.client.library.matchedForPlayback
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.playback.OfflineAudio
import com.orismusic.client.playback.OfflineStatus
import com.orismusic.client.playback.queues.ListQueue
import android.content.Context
import org.json.JSONArray
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.layout.onGloballyPositioned
import com.orismusic.client.ui.glass.glassRoot
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import com.orismusic.client.ui.theme.OrisShapes
import com.orismusic.client.ui.theme.coverKey
import com.orismusic.client.ui.theme.sharedCover
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.music.innertube.pages.MoodAndGenres
import com.music.innertube.pages.SearchSummary
import com.music.innertube.pages.SearchSummaryPage
import com.orismusic.client.music.MusicCandidates
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.MusicRadioQueue
import com.orismusic.client.search.rememberQuery
import com.orismusic.client.search.suggestionsStillWanted
import com.orismusic.client.ui.bottomInsetPadding
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.SongRow
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.shimmer
import com.orismusic.client.ui.navigation.PlayerLaunch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface SearchState {
    data object Idle : SearchState
    data object Loading : SearchState
    data class Ready(val page: SearchSummaryPage) : SearchState
    data class Failed(val message: String) : SearchState
    data class Empty(val query: String) : SearchState
}

/**
 * The last page a search produced, kept outside the screen. The query itself survives in
 * saved state, but the results only ever lived inside the screen's composition, so coming
 * back re-ran the whole search and made the user wait for what they had already seen.
 */
private object SearchMemory {
    var key: String = ""
    var state: SearchState = SearchState.Idle
}

private fun searchKey(query: String, tab: SearchTab) = query + "|" + tab.name

private enum class SearchTab(val label: String) {
    All("All"), Songs("Songs"), Albums("Albums"), Artists("Artists"), Playlists("Playlists"),
    Podcasts("Podcasts"),
}

/** A search another screen wants the Search tab to run. */
object SearchRequest {
    var pending by mutableStateOf<String?>(null)
}

/**
 * Online YouTube Music search. A pill field with live suggestions, filter chips, a
 * top-result card, song rows with a playing marker, and entrance motion. The look
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
    onOpen: (DetailTarget) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var submittedQuery by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(SearchTab.All) }
    val scope = rememberCoroutineScope()
    val preferences = LocalContext.current.getSharedPreferences("oris-search", Context.MODE_PRIVATE)
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current
    val appContext = LocalContext.current
    val libraryStore = remember { LibraryStore.get(appContext) }
    val playlistStore = remember { PlaylistStore.get(appContext) }
    remember { OfflineAudio.load(appContext) }
    val liked by libraryStore.liked.collectAsState()
    val history by libraryStore.history.collectAsState()
    val userPlaylists by playlistStore.playlists.collectAsState()
    val savedOffline by OfflineAudio.downloaded.collectAsState()
    val offlineStatus by OfflineAudio.status.collectAsState()
    val offlineBusy by OfflineAudio.inProgress.collectAsState()
    val offlineFailed by OfflineAudio.failed.collectAsState()
    var menuFor by remember { androidx.compose.runtime.mutableStateOf<SavedSong?>(null) }
    var creatingFor by remember { androidx.compose.runtime.mutableStateOf<SavedSong?>(null) }
    // The badge follows validated cache coverage, never mere membership in the saves list.
    val readyOffline = remember(savedOffline, offlineStatus) {
        savedOffline.mapNotNull { s -> s.id.takeIf { offlineStatus[it] == OfflineStatus.READY } }.toSet()
    }
    menuFor?.let { sg ->
        val unmatched = sg.isUnmatchedImport()
        com.orismusic.client.ui.components.SongActionsSheet(
            title = sg.title, subtitle = sg.artist, thumbnail = sg.thumbnail,
            actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                add(com.orismusic.client.ui.components.SongAction(
                    if (liked.any { it.id == sg.id }) "Remove from liked" else "Like",
                ) { libraryStore.toggleLike(sg); menuFor = null })
                // The two rows a library row offers, so a song found by search can be queued
                // without going back to the library to find it again.
                if (!unmatched) connection?.let { c ->
                    add(com.orismusic.client.ui.components.SongAction("Play next") { c.playNext(sg.toPlayableItem()); menuFor = null })
                    add(com.orismusic.client.ui.components.SongAction("Add to queue") { c.addToQueue(sg.toPlayableItem()); menuFor = null })
                }
                if (!unmatched) when (com.orismusic.client.playback.offlineRowStatus(
                    sg.id, savedOffline.any { it.id == sg.id }, offlineBusy, offlineFailed, offlineStatus)) {
                    com.orismusic.client.playback.OfflineStatus.DOWNLOADING ->
                        add(com.orismusic.client.ui.components.SongAction("Cancel download") { OfflineAudio.cancel(appContext, sg.id); menuFor = null })
                    com.orismusic.client.playback.OfflineStatus.FAILED ->
                        add(com.orismusic.client.ui.components.SongAction("Retry download") { OfflineAudio.download(appContext, sg); menuFor = null })
                    com.orismusic.client.playback.OfflineStatus.READY ->
                        add(com.orismusic.client.ui.components.SongAction("Remove from offline",
                            tint = MaterialTheme.colorScheme.error) { OfflineAudio.remove(appContext, sg.id); menuFor = null })
                    com.orismusic.client.playback.OfflineStatus.PARTIAL,
                    com.orismusic.client.playback.OfflineStatus.UNKNOWN -> {
                        add(com.orismusic.client.ui.components.SongAction("Retry download") { OfflineAudio.download(appContext, sg); menuFor = null })
                        add(com.orismusic.client.ui.components.SongAction("Remove from offline",
                            tint = MaterialTheme.colorScheme.error) { OfflineAudio.remove(appContext, sg.id); menuFor = null })
                    }
                    null ->
                        add(com.orismusic.client.ui.components.SongAction("Save for offline") { OfflineAudio.download(appContext, sg); menuFor = null })
                }
                add(com.orismusic.client.ui.components.SongAction("New playlist") { creatingFor = sg; menuFor = null })
                userPlaylists.forEach { pl ->
                    add(com.orismusic.client.ui.components.SongAction(pl.name) { playlistStore.add(pl.id, sg); menuFor = null })
                }
            },
            onDismiss = { menuFor = null },
        )
    }
    creatingFor?.let { sg ->
        com.orismusic.client.ui.components.CreatePlaylistDialog(
            onCreate = { name ->
                val id = playlistStore.create(name)
                playlistStore.add(id, sg)
                creatingFor = null
            },
            onDismiss = { creatingFor = null },
        )
    }
    val moods by produceState<List<MoodAndGenres.Item>>(emptyList()) {
        value = YouTube.explore().getOrNull()?.moodAndGenres.orEmpty()
    }
    var recent by remember {
        mutableStateOf(runCatching {
            val values = JSONArray(preferences.getString("recent", "[]"))
            (0 until values.length()).map { values.getString(it) }
        }.getOrDefault(emptyList<String>()))
    }
    var attempts by remember { mutableIntStateOf(0) }
    var suggestions by remember { mutableStateOf(emptyList<String>()) }

    // The song that is loaded right now, so its row can wear the playing marker.
    val mediaIndex = connection?.currentMediaItemIndex?.collectAsState()?.value ?: -1
    val isPlaying = connection?.isPlaying?.collectAsState()?.value ?: false
    val currentId = remember(mediaIndex, connection) {
        runCatching { connection?.player?.currentMediaItem?.mediaId }.getOrNull()
    }

    fun submit(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        query = clean
        submittedQuery = clean
        attempts++
        // A new query or a retry must actually fetch; only a return to an unchanged query reuses the page.
        SearchMemory.key = ""
        suggestions = emptyList()
        recent = rememberQuery(recent, clean)
        preferences.edit().putString("recent", JSONArray(recent).toString()).apply()
        keyboard?.hide()
        focus.clearFocus()
    }

    LaunchedEffect(query) {
        suggestions = emptyList()
        val clean = query.trim()
        if (clean.length < 2 || clean == submittedQuery) return@LaunchedEffect
        delay(320)
        val response = YouTube.searchSuggestions(clean)
        response.exceptionOrNull()?.let { if (it is CancellationException) throw it }
        // A search submitted while this request was in flight must not get stale suggestions laid over its results.
        if (!suggestionsStillWanted(clean, query, submittedQuery)) return@LaunchedEffect
        // The list stays while he is choosing; the search itself runs when he picks a row or
        // presses search, not on a timer that would replace the suggestions under his finger.
        suggestions = response.getOrNull()?.queries.orEmpty().take(6)
    }

    // Mood chips on Home hand their search over through here.
    val handoff = SearchRequest.pending
    LaunchedEffect(handoff) {
        if (handoff != null) { SearchRequest.pending = null; submit(handoff) }
    }

    val results by produceState<SearchState>(
        if (submittedQuery.isNotBlank() && SearchMemory.key == searchKey(submittedQuery, tab)) SearchMemory.state else SearchState.Idle,
        submittedQuery, attempts, tab,
    ) {
        if (submittedQuery.isBlank()) {
            value = SearchState.Idle
        } else if (SearchMemory.key == searchKey(submittedQuery, tab) &&
            (SearchMemory.state is SearchState.Ready || SearchMemory.state is SearchState.Empty)) {
            // Already have this page: show it at once instead of loading it again.
            value = SearchMemory.state
        } else {
            value = SearchState.Loading
            val response: Result<SearchSummaryPage> = coroutineScope {
                when (tab) {
                    SearchTab.All -> {
                        val summary = async { YouTube.searchSummary(submittedQuery) }
                        val catalog = async { YouTube.search(submittedQuery, YouTube.SearchFilter.FILTER_SONG) }
                        val summaryResult = summary.await()
                        val songResult = catalog.await()
                        summaryResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                        songResult.exceptionOrNull()?.let { if (it is CancellationException) throw it }
                        if (summaryResult.isFailure && songResult.isFailure) {
                            summaryResult.map { SearchSummaryPage(emptyList()) }
                        } else {
                            val groups = summaryResult.getOrNull()?.summaries.orEmpty()
                            val songs = MusicCandidates.select(
                                songResult.getOrNull()?.items.orEmpty().filterIsInstance<SongItem>() +
                                    groups.flatMap { it.items }.filterIsInstance<SongItem>(),
                            )
                            Result.success(
                                SearchSummaryPage(
                                    listOf(SearchSummary("Songs", songs)) + groups.map { group ->
                                        group.copy(items = group.items.filter { it is AlbumItem || it is ArtistItem || it is PlaylistItem })
                                    }.filter { it.items.isNotEmpty() },
                                ),
                            )
                        }
                    }
                    else -> {
                        val filter = when (tab) {
                            SearchTab.Songs -> YouTube.SearchFilter.FILTER_SONG
                            SearchTab.Albums -> YouTube.SearchFilter.FILTER_ALBUM
                            SearchTab.Artists -> YouTube.SearchFilter.FILTER_ARTIST
                            SearchTab.Podcasts -> YouTube.SearchFilter.FILTER_PODCAST
                            else -> YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST
                        }
                        YouTube.search(submittedQuery, filter).map { result ->
                            val items: List<YTItem> = when (tab) {
                                SearchTab.Songs -> MusicCandidates.select(result.items.filterIsInstance<SongItem>())
                                SearchTab.Albums -> result.items.filterIsInstance<AlbumItem>()
                                SearchTab.Artists -> result.items.filterIsInstance<ArtistItem>()
                                // A podcast show is a playlist in this catalogue, so it opens as one.
                                SearchTab.Podcasts -> result.items.filterIsInstance<PlaylistItem>()
                                else -> result.items.filterIsInstance<PlaylistItem>()
                            }
                            SearchSummaryPage(listOf(SearchSummary(tab.label, items)))
                        }
                    }
                }
            }
            value = response.fold(
                onSuccess = { page ->
                    if (page.summaries.any { it.items.isNotEmpty() }) {
                        SearchState.Ready(page)
                    } else {
                        SearchState.Empty(submittedQuery)
                    }
                },
                onFailure = {
                    if (it is CancellationException) throw it
                    SearchState.Failed("Search could not load. Check your connection and try again.")
                },
            )
            val settled = value
            if (settled is SearchState.Ready || settled is SearchState.Empty) {
                SearchMemory.key = searchKey(submittedQuery, tab)
                SearchMemory.state = settled
            }
        }
    }

    fun playSong(groupTitle: String, groupSongs: List<SongItem>, song: SongItem) {
        val c = connection ?: return
        scope.launch { c.playQueue(MusicRadioQueue(groupTitle, groupSongs, song.id)) }
        PlayerLaunch.maybeOpen()
    }

    // Search wears the same page as Home, by the same rule: what is playing, then the last song
    // played, then the first real cover in the library, held for the session so the page does not
    // walk through colours while the lists arrive. It is never the theme's black, and it is the
    // scaffold's own colour, so the page reaches the status bar instead of stopping under it.
    val playingArt = connection?.currentMetadata?.collectAsState()?.value?.artworkUri?.toString()
    val lastPlayedArt = history.firstOrNull()?.thumbnail
    val shelfArt = liked.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
    val chosenArt = playingArt ?: lastPlayedArt ?: shelfArt
    val heldArt = remember { mutableStateOf<String?>(null) }
    LaunchedEffect(chosenArt, playingArt) {
        if (heldArt.value == null) heldArt.value = chosenArt
        else if (playingArt != null && playingArt != heldArt.value) heldArt.value = playingArt
    }
    val pageColor = com.orismusic.client.ui.player.skin.rememberContentPage(heldArt.value ?: chosenArt)
    Scaffold(modifier = modifier, containerColor = pageColor) { innerPadding ->
        val searchGlass = remember { com.orismusic.client.ui.glass.GlassState() }
        val suggestState = androidx.compose.foundation.lazy.rememberLazyListState()
        val onlineState = androidx.compose.foundation.lazy.rememberLazyListState()
        val barFade by remember {
            androidx.compose.runtime.derivedStateOf {
                val s = when {
                    suggestions.isNotEmpty() -> suggestState
                    results is SearchState.Ready -> onlineState
                    else -> null
                } ?: return@derivedStateOf 0f
                if (s.firstVisibleItemIndex > 0) 1f
                else (s.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val titleShown by remember { androidx.compose.runtime.derivedStateOf { barFade > 0.5f } }
        Box(Modifier.fillMaxSize().background(pageColor).padding(innerPadding)) {
        // In the Look the lists end above the two bands instead of running under them, so no row
        // is ever sliced by the mini player.
        val searchLook = com.orismusic.client.settings.AppearanceSettings.brutalist
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (searchLook) 150.dp else 0.dp)
                .glassRoot(searchGlass, isActive = { barFade > 0.01f }),
        ) {
            // room for the pinned bar, the field and the chip rows; the lists scroll under them
            val searchTop = EchoDims.AppBar + 120.dp + (if (submittedQuery.isNotBlank()) 48.dp else 0.dp)
            // The look ends its lists above the two bands rather than under them.
            val searchBottom = bottomInsetPadding().calculateBottomPadding() +
                (if (searchLook) 24.dp else 0.dp)

            if (suggestions.isNotEmpty()) {
                LazyColumn(Modifier.fillMaxSize(), state = suggestState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = searchTop, bottom = searchBottom)) {
                    item(key = "sug-head") {
                        Text(
                            "Suggestions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                        )
                    }
                    items(suggestions.size, key = { "sug-$it" }) { i ->
                        val suggestion = suggestions[i]
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .entrance(i)
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable {
                                    // A row opens the song it names; if the catalogue has nothing
                                    // for it, the same text still runs as a search.
                                    scope.launch {
                                        val songs = YouTube.search(suggestion, YouTube.SearchFilter.FILTER_SONG)
                                            .getOrNull()?.items?.filterIsInstance<SongItem>().orEmpty()
                                        val first = songs.firstOrNull()
                                        if (first != null) playSong("Suggestions", songs, first) else submit(suggestion)
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                suggestion,
                                style = MaterialTheme.typography.bodyLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(12.dp))
                            Icon(
                                Icons.Rounded.NorthEast,
                                contentDescription = "Open",
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                return@Column
            }

            when (val state = results) {
                SearchState.Idle -> Column(
                    Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = searchTop, start = 20.dp, end = 20.dp),
                ) {
                    if (recent.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Recent searches", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = {
                                recent = emptyList(); preferences.edit().remove("recent").apply()
                            }) { Text("Clear") }
                        }
                        recent.take(6).forEach { text ->
                            Row(
                                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                    .clip(OrisShapes.Row)
                                    .clickable { submit(text) }
                                    .padding(horizontal = 4.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(com.orismusic.client.ui.theme.OrisIcons.History, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.width(16.dp))
                                Text(text, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    val yourArtists = remember(liked) {
                        liked.groupingBy { it.artist }.eachCount().entries
                            .filter { it.key.isNotBlank() }
                            .sortedByDescending { it.value }
                            .take(6)
                    }
                    if (yourArtists.isNotEmpty()) {
                        val searchLook = com.orismusic.client.settings.AppearanceSettings.brutalist
                        // The field closes on a rule; the label needs air under it before the rows start.
                        Spacer(Modifier.height(if (searchLook) 26.dp else 16.dp))
                        Text(
                            if (searchLook) "YOUR ARTISTS" else "Your artists",
                            style = if (searchLook) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                            fontFamily = if (searchLook) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                            fontWeight = if (searchLook) androidx.compose.ui.text.font.FontWeight.Bold else null,
                            color = if (searchLook) androidx.compose.ui.graphics.Color(0xFFC6321B) else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        yourArtists.forEach { (artist, _) ->
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { submit(artist) }
                                        .padding(horizontal = if (searchLook) 4.dp else 4.dp, vertical = if (searchLook) 14.dp else 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (!searchLook) {
                                        val artistArt = liked.firstOrNull { it.artist == artist }?.thumbnail
                                        if (!artistArt.isNullOrBlank()) Artwork(artistArt, Modifier.size(36.dp), CircleShape, artist, px = 200)
                                        else Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                                            // No picture is a bare initial on the page, never a tile
                                            // with a note in it: a placeholder tile reads as unfinished.
                                            Text(
                                                artist.take(1).uppercase(),
                                                fontSize = 17.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                                            )
                                        }
                                        Spacer(Modifier.width(14.dp))
                                    }
                                    Text(
                                        artist,
                                        style = if (searchLook) MaterialTheme.typography.bodyLarge.copy(
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                        ) else MaterialTheme.typography.bodyLarge,
                                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                if (searchLook) Box(
                                    Modifier.fillMaxWidth().height(1.dp)
                                        .background(androidx.compose.ui.graphics.Color(0xFF101010)),
                                )
                            }
                        }
                    }
                    if (moods.isNotEmpty()) {
                        // The field closes on its own rule; the label takes its air below it, the
                        // same as the artists label above.
                        Spacer(Modifier.height(if (com.orismusic.client.settings.AppearanceSettings.brutalist) 30.dp else 16.dp))
                        Text(
                            if (com.orismusic.client.settings.AppearanceSettings.brutalist) "MOODS AND GENRES" else "Moods & genres",
                            style = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                                MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                            fontFamily = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                                androidx.compose.ui.text.font.FontFamily.Monospace else null,
                            fontWeight = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                                androidx.compose.ui.text.font.FontWeight.Bold else null,
                            color = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                                androidx.compose.ui.graphics.Color(0xFFC6321B) else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(10.dp))
                        if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
                            // A mood is a ruled row of type with a red dot, not a tinted tile. The
                            // list runs past the fold on purpose: a row cut by the bottom of the
                            // page is the only hint the page has that there are more moods below.
                            moods.take(14).forEach { mood ->
                                Column(Modifier.fillMaxWidth()) {
                                    Row(
                                        // 16dp of padding either side of a 12sp line clears 48dp on
                                        // its own, so the row meets the floor however the tap area is
                                        // measured.
                                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                            .clickable { submit(mood.title) }
                                            .padding(vertical = 16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            Modifier.size(7.dp).clip(CircleShape)
                                                .background(androidx.compose.ui.graphics.Color(0xFFC6321B)),
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Text(
                                            mood.title,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            ),
                                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Box(
                                        Modifier.fillMaxWidth().height(1.dp)
                                            .background(androidx.compose.ui.graphics.Color(0xFF101010)),
                                    )
                                }
                            }
                        } else {
                        // The same tile Home already wears: the mood's own cover with its name at
                        // the foot, and its stripe colour standing in until that cover arrives.
                        moods.take(8).chunked(2).forEach { pair ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                pair.forEach { mood ->
                                    EchoMoodTile(
                                        label = mood.title,
                                        stripe = mood.stripeColor,
                                        browseId = mood.endpoint.browseId,
                                        params = mood.endpoint.params,
                                        onClick = { submit(mood.title) },
                                        modifier = Modifier.weight(1f).height(96.dp),
                                    )
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }
                SearchState.Loading -> Column(Modifier.fillMaxWidth().padding(top = searchTop + 12.dp, start = 20.dp, end = 20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Searching \"$submittedQuery\"", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(12.dp))
                    repeat(6) {
                        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(com.orismusic.client.ui.theme.OrisDimens.ListThumb).clip(OrisShapes.Thumb).shimmer())
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Box(Modifier.width(180.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).shimmer())
                                Spacer(Modifier.height(8.dp))
                                Box(Modifier.width(110.dp).height(11.dp).clip(RoundedCornerShape(6.dp)).shimmer())
                            }
                        }
                    }
                }
                is SearchState.Failed -> Column(Modifier.fillMaxSize().padding(top = searchTop)) {
                    com.orismusic.client.ui.components.AsyncError(
                        title = "Search could not load",
                        body = state.message,
                        onRetry = { attempts++ },
                    )
                }
                is SearchState.Empty -> Column(
                    Modifier.fillMaxWidth().padding(top = searchTop + 24.dp, start = 24.dp, end = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("No results for \"${state.query}\"", style = MaterialTheme.typography.titleMedium)
                    Text("Check the spelling, or try different words.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
                }
                is SearchState.Ready -> LazyColumn(modifier = Modifier.fillMaxSize(), state = onlineState,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = searchTop, bottom = searchBottom)) {
                    val songsGroup = state.page.summaries.firstOrNull { g -> g.title == "Songs" }
                    val topSong = if (tab == SearchTab.All) songsGroup?.items?.filterIsInstance<SongItem>()?.firstOrNull() else null
                    var rowNumber = 0

                    if (topSong != null && songsGroup != null) {
                        item(key = "top-result") {
                            TopResultCard(
                                song = topSong,
                                playing = currentId == topSong.id,
                                modifier = Modifier.entrance(rowNumber++),
                                onClick = { playSong("Top result", songsGroup.items.filterIsInstance<SongItem>(), topSong) },
                            )
                        }
                    }

                    state.page.summaries.forEachIndexed { groupIndex, summary ->
                        if (summary.items.isEmpty()) return@forEachIndexed
                        val groupSongs = summary.items.filterIsInstance<SongItem>()
                        item(key = "header-$groupIndex") {
                            Text(
                                text = summary.title,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                            )
                        }
                        summary.items.forEachIndexed { rowIndex, result ->
                            val n = rowNumber++
                            item(key = "result-$groupIndex-$rowIndex-${result.id}") {
                                when (result) {
                                    is SongItem -> SongRow(
                                        title = result.title,
                                        subtitle = result.artists.joinToString { it.name }.ifBlank { "Song" },
                                        thumbnail = result.thumbnail,
                                        highlight = currentId == result.id,
                                        modifier = Modifier.entrance(n),
                                        onClick = { playSong(summary.title, groupSongs, result) },
                                        trailing = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (currentId == result.id) PlayingBars(isPlaying)
                                                IconButton(onClick = {
                                                    menuFor = SavedSong(result.id, result.title,
                                                        result.artists.joinToString { it.name }.ifBlank { "Song" }, result.thumbnail, result.duration ?: 0)
                                                }) {
                                                    Icon(com.orismusic.client.ui.theme.OrisIcons.MoreVert, contentDescription = "Song actions",
                                                        tint = MaterialTheme.colorScheme.outline)
                                                }
                                            }
                                        },
                                    )
                                    else -> SongRow(
                                        title = result.title,
                                        thumbModifier = Modifier.sharedCover(result.toDetailTarget()?.let { coverKey(it) }),
                                        subtitle = when (result) {
                                            is AlbumItem -> "Album" + (result.artists?.firstOrNull()?.name?.let { " - $it" } ?: "")
                                            is ArtistItem -> "Artist"
                                            is PlaylistItem -> "Playlist" + (result.author?.name?.let { " - $it" } ?: "")
                                            else -> "Result"
                                        },
                                        thumbnail = result.thumbnail,
                                        modifier = Modifier.entrance(n),
                                        onClick = { result.toDetailTarget()?.let(onOpen) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // The pinned bar frosts only what the list recorded; it never records itself.
        Box(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            if (barFade > 0.01f) EchoGlassBackdrop(searchGlass, { barFade }, pageColor, Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth()) {
            EchoTitleBar("Search", titleShown, restLabel = "Search")
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    // The page inset every other screen uses, so the field lines up with the type
                    // above and below it instead of floating on a margin of its own.
                    .padding(horizontal = 36.dp, vertical = 6.dp),
                placeholder = { Text("Songs, albums, artists") },
                leadingIcon = { Icon(com.orismusic.client.ui.theme.OrisIcons.Search, null) },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = {
                        query = ""; submittedQuery = ""; suggestions = emptyList()
                        keyboard?.hide(); focus.clearFocus()
                    }) { Icon(Icons.Filled.Clear, "Clear search") }
                },
                singleLine = true,
                // A hairline capsule, the same edge as the mood chips: 1dp of ink at 14%, no fill,
                // 17dp radius. The field is part of the page's language now rather than a form
                // control sitting on top of it.
                shape = RoundedCornerShape(17.dp),
                colors = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                    OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = androidx.compose.ui.graphics.Color(0xFFF7F4EE),
                        unfocusedContainerColor = androidx.compose.ui.graphics.Color(0xFFF7F4EE),
                        focusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                        unfocusedBorderColor = androidx.compose.ui.graphics.Color(0xFF101010),
                    )
                // No border and no fill: the placeholder, the caret and one rule under it. A shape
                // closed around the text is a box, and this Look has no boxes on the page.
                else OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        submit(query)
                    },
                ),
            )
            // The rule under the field is gone: the capsule carries its own edge now, and a line
            // under a bordered field drew the same boundary twice.

            androidx.compose.animation.AnimatedVisibility(visible = submittedQuery.isNotBlank() && barFade < 0.5f) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 36.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SearchTab.entries.forEach { option ->
                        SearchTabLabel(option.label, tab == option) { tab = option }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            }
        }
        }
    }
}

/**
 * A search tab as a bare label with a rule under the active one: the same family as the faces,
 * where a control is a mark on the page and nothing is a pill.
 */
@Composable
private fun SearchTabLabel(text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier.clickable(onClick = onClick).padding(horizontal = 6.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            letterSpacing = (-0.2).sp,
            color = if (selected) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
        )
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.width(if (selected) 18.dp else 0.dp).height(2.dp)
                .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent),
        )
    }
}

/** Big card for the closest match: larger artwork, the title and a play key. */
@Composable
private fun TopResultCard(song: SongItem, playing: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
        Text("Top result", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        // No panel behind the closest match: the artwork and the words are the card.
        Row(
            modifier
                .fillMaxWidth()
                .pressClickable(onClick, 0.98f)
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(song.thumbnail, Modifier.size(96.dp), OrisShapes.Card, song.title, px = 500)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    song.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    song.artists.joinToString { it.name }.ifBlank { "Song" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.tertiary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(com.orismusic.client.ui.theme.OrisIcons.PlayArrow, contentDescription = "Play", tint = MaterialTheme.colorScheme.onTertiary)
            }
        }
    }
}

/** Little equalizer bars on the row of the song that is loaded. */
@Composable
private fun PlayingBars(playing: Boolean) {
    val transition = rememberInfiniteTransition(label = "bars")
    Row(
        Modifier.padding(end = 8.dp).height(16.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        repeat(3) { i ->
            val level by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    tween(OrisMotion.Standard + i * 130),
                    androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "bar$i",
            )
            val h = if (playing) level else 0.3f
            Box(
                Modifier
                    .width(3.dp)
                    .height((4 + 12 * h).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
    }
}
