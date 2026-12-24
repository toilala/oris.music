package com.orismusic.client.ui.screens

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.ui.theme.coverKey
import com.orismusic.client.ui.theme.sharedCover
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.components.pressClickable
import androidx.compose.foundation.background
import androidx.compose.ui.draw.shadow
import com.orismusic.client.ui.components.shimmer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import com.orismusic.client.ui.theme.OrisShapes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.models.YTItem
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

/** What a detail page is about. Serializable so it survives rotation. */
data class DetailTarget(
    val kind: String,
    val id: String,
    val title: String,
    val thumbnail: String?,
) : java.io.Serializable

fun YTItem.toDetailTarget(): DetailTarget? = when (this) {
    is AlbumItem -> DetailTarget("album", browseId, title, thumbnail)
    is ArtistItem -> DetailTarget("artist", id, title, thumbnail)
    is PlaylistItem -> DetailTarget("playlist", id, title, thumbnail)
    else -> null
}

internal class DetailContent(
    val title: String,
    val subtitle: String?,
    val thumbnail: String?,
    val songs: List<SongItem>,
    val more: List<Pair<String, List<YTItem>>>,
    /** whether the signed-in account follows this artist; null when the page does not say */
    val subscribed: Boolean? = null,
)

internal sealed interface DetailState {
    data object Loading : DetailState
    class Ready(val content: DetailContent) : DetailState
    data object Failed : DetailState
}

/** Album, artist and playlist pages: header, play buttons, songs, and related items. */
@Composable
fun DetailScreen(
    target: DetailTarget,
    connection: PlayerConnection?,
    onBack: () -> Unit,
    onOpen: (DetailTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    var attempt by remember { mutableIntStateOf(0) }
    val state by produceState<DetailState>(DetailState.Loading, target, attempt) {
        value = DetailState.Loading
        val result: Result<DetailContent> = when (target.kind) {
            "album" -> YouTube.album(target.id).map { page ->
                val artists = page.album.artists?.joinToString { it.name }.orEmpty()
                DetailContent(
                    title = page.album.title,
                    subtitle = listOf(artists, page.album.year?.toString().orEmpty()).filter { it.isNotBlank() }
                        .joinToString(" - ").ifBlank { null },
                    thumbnail = page.album.thumbnail,
                    songs = page.songs,
                    more = listOf("Other versions" to page.otherVersions).filter { it.second.isNotEmpty() },
                )
            }
            "artist" -> YouTube.artist(target.id).map { page ->
                val songSection = page.sections.firstOrNull { section -> section.items.any { it is SongItem } }
                DetailContent(
                    title = page.artist.title,
                    subtitle = page.subscriberCountText,
                    thumbnail = page.artist.thumbnail,
                    songs = songSection?.items?.filterIsInstance<SongItem>().orEmpty(),
                    more = page.sections.filter { it !== songSection }
                        .map { section -> section.title to section.items.filter { it.toDetailTarget() != null } }
                        .filter { it.second.isNotEmpty() },
                    subscribed = page.subscribed,
                )
            }
            else -> YouTube.playlist(target.id).map { page ->
                DetailContent(
                    title = page.playlist.title,
                    subtitle = listOfNotNull(page.playlist.author?.name, page.playlist.songCountText).joinToString(" - ")
                        .ifBlank { null },
                    thumbnail = page.playlist.thumbnail,
                    songs = page.songs,
                    more = emptyList(),
                )
            }
        }
        value = result.fold(
            onSuccess = { DetailState.Ready(it) },
            onFailure = {
                if (it is CancellationException) throw it
                DetailState.Failed
            },
        )
    }

    DetailPage(target, state, connection, onBack, onOpen, onRetry = { attempt++ }, modifier = modifier)
}

/** The page for one loading state. The cover is registered once, whatever the state, so a load finishing mid-flight does not replace it. */
@Composable
internal fun DetailPage(
    target: DetailTarget,
    state: DetailState,
    connection: PlayerConnection?,
    onBack: () -> Unit,
    onOpen: (DetailTarget) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ready = (state as? DetailState.Ready)?.content
    // The control mirrors the account: the page says whether he follows this artist, the toggle
    // writes through to the endpoint the app already uses, and the library list is refreshed so
    // the two cannot drift apart.
    val subscribeScope = androidx.compose.runtime.rememberCoroutineScope()
    var subscribeOverride by androidx.compose.runtime.remember(target) { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
    var subscribeBusy by androidx.compose.runtime.remember(target) { androidx.compose.runtime.mutableStateOf(false) }
    val subscribedNow = subscribeOverride ?: ready?.subscribed
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    remember { com.orismusic.client.playback.OfflineAudio.load(appContext) }
    val savedOffline by com.orismusic.client.playback.OfflineAudio.downloaded.collectAsState()
    val offlineBusy by com.orismusic.client.playback.OfflineAudio.inProgress.collectAsState()
    val offlineFailed by com.orismusic.client.playback.OfflineAudio.failed.collectAsState()
    val offlineStatus by com.orismusic.client.playback.OfflineAudio.status.collectAsState()
    fun SongItem.asSaved() = com.orismusic.client.library.SavedSong(id, title, artists.joinToString { it.name }, thumbnail, duration ?: 0, album?.name.orEmpty(), album?.id)
    fun statusOf(song: SongItem) = com.orismusic.client.playback.offlineRowStatus(
        song.id, savedOffline.any { it.id == song.id }, offlineBusy, offlineFailed, offlineStatus)
    val waiting by com.orismusic.client.playback.OfflineBatch.waiting.collectAsState()
    var confirmSave by remember { mutableStateOf(false) }
    // A song on this page answers the same way a library row does. Without this the rows here
    // only played: a track on an album could not be liked, queued or saved without leaving the
    // page and finding it again somewhere else.
    val menuLibrary = remember { com.orismusic.client.library.LibraryStore.get(appContext) }
    val menuLiked by menuLibrary.liked.collectAsState()
    val menuPlaylists = remember { com.orismusic.client.library.PlaylistStore.get(appContext) }
    val menuUserPlaylists by menuPlaylists.playlists.collectAsState()
    var songMenu by remember { mutableStateOf<SongItem?>(null) }
    var newPlaylistFor by remember { mutableStateOf<SongItem?>(null) }
    val coverUrl = target.thumbnail ?: ready?.thumbnail
    val isArtist = target.kind == "artist"
    val coverShape = OrisShapes.Panel
    fun play(content: DetailContent, start: Int, shuffle: Boolean = false) {
        val c = connection ?: return
        val ordered = if (shuffle) content.songs.shuffled() else content.songs
        c.playQueue(ListQueue(title = content.title, items = ordered.map { it.toMediaItem() },
            startIndex = if (shuffle) 0 else start))
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }
    // A single or one-track release is just a song: play it now instead of showing a page.
    androidx.compose.runtime.LaunchedEffect(ready) {
        if (ready != null && target.kind != "artist" && ready.songs.size == 1 && connection != null) {
            play(ready, 0)
            onBack()
        }
    }
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = com.orismusic.client.ui.components.rememberArtworkColor(target.thumbnail)
            ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = OrisMotion.slow(),
        label = "detail tint",
    )
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        // The second language gives a release its own page: the title is the page, the tracks are a
        // numbered column of rules, and there is no cover banner or gradient to carry it.
        BrutalistDetail(
            target = target,
            ready = ready,
            connection = connection,
            onBack = onBack,
            onOpen = onOpen,
            play = { content, start, shuffle -> play(content, start, shuffle) },
            modifier = modifier,
        )
        return
    }
    Column(
        modifier = modifier
            .background(if (isArtist) androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background))
            else androidx.compose.ui.graphics.Brush.verticalGradient(
                listOf(tint.copy(alpha = 0.65f), MaterialTheme.colorScheme.background), endY = 1400f)),
    ) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = com.orismusic.client.ui.bottomInsetPadding()) {
            if (isArtist) item(key = "hero") {
                ArtistHero(
                    imageUrl = coverUrl,
                    title = ready?.title ?: target.title,
                    subtitle = ready?.subtitle,
                    songs = ready?.songs.orEmpty(),
                    connection = connection,
                    onBack = onBack,
                    onPlay = { ready?.let { play(it, 0) } },
                    onShuffle = { ready?.let { play(it, 0, shuffle = true) } },
                    subscribed = subscribedNow,
                    subscribeBusy = subscribeBusy,
                    onToggleSubscribe = if (subscribedNow == null) null else {
                        {
                            val want = !subscribedNow
                            subscribeBusy = true
                            subscribeScope.launch {
                                val ok = YouTube.subscribeChannel(target.id, want).isSuccess
                                if (ok) {
                                    subscribeOverride = want
                                    val store = com.orismusic.client.library.LibraryStore.get(appContext)
                                    store.invalidateAccountArtists()
                                    store.syncAccountArtists()
                                }
                                subscribeBusy = false
                            }
                        }
                    },
                )
            }
            item(key = "header") {
                if (!isArtist) {
                    // Full-bleed banner: the cover runs edge to edge and melts into the page,
                    // with the kind label, a heavy display title and the play pills over its foot.
                    Box(Modifier.fillMaxWidth().height(400.dp)) {
                        if (coverUrl != null) com.orismusic.client.ui.components.Artwork(
                            url = coverUrl,
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            px = 1000,
                            modifier = Modifier.fillMaxSize().sharedCover(coverKey(target)).testTag("detail-cover"),
                            uncropped = true,
                        ) else Box(Modifier.fillMaxSize().shimmer())
                        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.3f),
                            0.35f to androidx.compose.ui.graphics.Color.Transparent,
                            1f to MaterialTheme.colorScheme.background,
                        )))
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp).size(40.dp)
                                .clip(CircleShape).background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.35f)),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = androidx.compose.ui.graphics.Color.White)
                        }
                        if (ready != null) {
                            Column(
                                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(if (target.kind == "playlist") "Playlist" else "Album",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(2.dp))
                                Text(ready.title, style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Bold, fontFamily = com.orismusic.client.ui.theme.DisplayHeavy,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                                ready.subtitle?.let {
                                    Text(it, style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.height(12.dp))
                                if (ready.songs.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    com.orismusic.client.ui.components.PlayPill(onClick = { play(ready, 0) }, enabled = connection != null)
                                    com.orismusic.client.ui.components.ShufflePill(onClick = { play(ready, 0, shuffle = true) }, enabled = connection != null)
                                }
                            }
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    if (ready != null) {
                        if (ready.songs.isNotEmpty()) {
                            val statuses = ready.songs.map { statusOf(it) }
                            val total = statuses.size
                            val done = statuses.count { it == com.orismusic.client.playback.OfflineStatus.READY }
                            val busy = ready.songs.count { statusOf(it) == com.orismusic.client.playback.OfflineStatus.DOWNLOADING || it.id in waiting }
                            val broken = statuses.count { it == com.orismusic.client.playback.OfflineStatus.FAILED }
                            Spacer(Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    when {
                                        busy > 0 -> com.orismusic.client.playback.OfflineBatch.cancel(appContext, ready.songs.map { it.id })
                                        broken > 0 -> com.orismusic.client.playback.OfflineBatch.enqueue(appContext,
                                            ready.songs.filter { statusOf(it) == com.orismusic.client.playback.OfflineStatus.FAILED }.map { it.asSaved() })
                                        done < total -> confirmSave = true
                                    }
                                },
                                enabled = done < total || busy > 0,
                                modifier = Modifier.testTag("detail-save-all"),
                            ) {
                                Icon(if (done == total) com.orismusic.client.ui.theme.OrisIcons.Check else com.orismusic.client.ui.theme.OrisIcons.Download, null)
                                Spacer(Modifier.width(6.dp))
                                Text(when {
                                    busy > 0 -> "Saving $done of $total, tap to cancel"
                                    broken > 0 -> "$broken failed, retry"
                                    done == total -> "Saved for offline"
                                    done > 0 -> "Save the other ${total - done} for offline"
                                    else -> "Save all for offline"
                                })
                            }
                            if (confirmSave) {
                                val todo = ready.songs.filter { it.id !in waiting }.filter { statusOf(it) == null || statusOf(it) == com.orismusic.client.playback.OfflineStatus.PARTIAL || statusOf(it) == com.orismusic.client.playback.OfflineStatus.UNKNOWN }
                                androidx.compose.material3.AlertDialog(
                                    onDismissRequest = { confirmSave = false },
                                    title = { Text("Save ${todo.size} songs for offline?") },
                                    text = { Text("They download one after another and use storage on this phone. Cancel here stops the one running and all still waiting. They keep going if you leave this page, and any still waiting are dropped if the app closes.") },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            com.orismusic.client.playback.OfflineBatch.enqueue(appContext, todo.map { it.asSaved() })
                                            confirmSave = false
                                        }) { Text("Save") }
                                    },
                                    dismissButton = { TextButton(onClick = { confirmSave = false }) { Text("Not now") } },
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    } else if (state is DetailState.Loading) {
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.width(200.dp).height(20.dp).clip(RoundedCornerShape(10.dp)).shimmer())
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
            when (state) {
                DetailState.Loading -> items(5, key = { "loading-$it" }) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(com.orismusic.client.ui.theme.OrisDimens.ListThumb).clip(OrisShapes.Thumb).shimmer())
                        Spacer(Modifier.width(14.dp))
                        Box(Modifier.width(170.dp).height(14.dp).clip(RoundedCornerShape(7.dp)).shimmer())
                    }
                }
                DetailState.Failed -> item(key = "failed") {
                    com.orismusic.client.ui.components.AsyncError(
                        title = "This page could not load",
                        body = "Check your connection and try again.",
                        onRetry = onRetry,
                    )
                }
                is DetailState.Ready -> {
                    val content = state.content
                    if (isArtist && content.songs.isNotEmpty()) item(key = "top-songs") {
                        Text("Top songs", style = MaterialTheme.typography.titleLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            modifier = Modifier.padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 4.dp))
                    }
                    itemsIndexed(content.songs, key = { index, song -> "song-$index-${song.id}" }) { index, song ->
                        Box(Modifier.animateItem().entrance(index)) {
                        // Play counts come off the phone's own log, so a track shows what this
                        // listener has actually played, not a number from the service.
                        val plays = com.orismusic.client.library.LibraryStore.get(appContext)
                            .playCounts.collectAsState().value[song.id] ?: 0
                        DetailRow(
                            // On an album the page's own track number leads the title, so a
                            // record reads in the order it was pressed. No disc split: the
                            // source does not carry one, so none is invented.
                            title = if (target.kind == "album") {
                                song.trackNumber?.let { "$it.  ${song.title}" } ?: song.title
                            } else if (isArtist && index < 5) {
                                // The first five are the artist's top songs, numbered the way every
                                // artist page numbers them, so the order is read at a glance.
                                "${index + 1}.  ${song.title}"
                            } else song.title,
                            subtitle = song.artists.joinToString { it.name } + when {
                                plays <= 0 -> ""
                                plays == 1 -> " - 1 play"
                                else -> " - $plays plays"
                            },
                            thumbnail = song.thumbnail,
                            onClick = { play(content, index) },
                            offline = statusOf(song),
                            waiting = song.id in waiting,
                            onLongClick = { songMenu = song },
                            onMore = { songMenu = song },
                        )
                        }
                    }
                    content.more.forEachIndexed { sectionIndex, (heading, items) ->
                        // Only what this app can open gets a row: an item with no page behind it
                        // would ripple and do nothing, and an empty shelf leaves a heading over
                        // nothing. Both are dropped here rather than drawn.
                        val rows = items.filter { it.toDetailTarget() != null }
                        if (rows.isEmpty()) return@forEachIndexed
                        item(key = "heading-$sectionIndex") {
                            Text(heading, style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 4.dp))
                        }
                        // A shelf of covers, not a list of rows: a page of albums and artists
                        // is read by its artwork, and a row of titles says nothing a cover does
                        // not say faster.
                        item(key = "shelf-$sectionIndex") {
                            androidx.compose.foundation.lazy.LazyRow(
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                itemsIndexed(rows, key = { index, item -> "more-$sectionIndex-$index-${item.id}" }) { _, item ->
                                    val next = item.toDetailTarget()
                                    CoverShelfCard(
                                        title = item.title,
                                        subtitle = when (item) {
                                            is AlbumItem -> item.year?.toString().orEmpty()
                                            is ArtistItem -> "Artist"
                                            is PlaylistItem -> "Playlist"
                                            else -> ""
                                        },
                                        thumbnail = item.thumbnail,
                                        onClick = { next?.let(onOpen) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    // The same sheet the library and search open: this page's rows used to answer only a tap.
    songMenu?.let { song ->
        com.orismusic.client.ui.components.SongActionsSheet(
            title = song.title,
            subtitle = song.artists.joinToString { it.name },
            thumbnail = song.thumbnail,
            actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                add(com.orismusic.client.ui.components.SongAction(
                    if (menuLiked.any { it.id == song.id }) "Remove from liked" else "Like",
                ) { menuLibrary.toggleLike(song.asSaved()); songMenu = null })
                connection?.let { c ->
                    add(com.orismusic.client.ui.components.SongAction("Play next") { c.playNext(song.toMediaItem()); songMenu = null })
                    add(com.orismusic.client.ui.components.SongAction("Add to queue") { c.addToQueue(song.toMediaItem()); songMenu = null })
                }
                when (statusOf(song)) {
                    com.orismusic.client.playback.OfflineStatus.DOWNLOADING ->
                        add(com.orismusic.client.ui.components.SongAction("Cancel download") {
                            com.orismusic.client.playback.OfflineAudio.cancel(appContext, song.id); songMenu = null
                        })
                    com.orismusic.client.playback.OfflineStatus.FAILED ->
                        add(com.orismusic.client.ui.components.SongAction("Retry download") {
                            com.orismusic.client.playback.OfflineAudio.download(appContext, song.asSaved()); songMenu = null
                        })
                    com.orismusic.client.playback.OfflineStatus.READY ->
                        add(com.orismusic.client.ui.components.SongAction("Remove from offline",
                            tint = MaterialTheme.colorScheme.error) {
                            com.orismusic.client.playback.OfflineAudio.remove(appContext, song.id); songMenu = null
                        })
                    com.orismusic.client.playback.OfflineStatus.PARTIAL,
                    com.orismusic.client.playback.OfflineStatus.UNKNOWN -> {
                        add(com.orismusic.client.ui.components.SongAction("Retry download") {
                            com.orismusic.client.playback.OfflineAudio.download(appContext, song.asSaved()); songMenu = null
                        })
                        add(com.orismusic.client.ui.components.SongAction("Remove from offline",
                            tint = MaterialTheme.colorScheme.error) {
                            com.orismusic.client.playback.OfflineAudio.remove(appContext, song.id); songMenu = null
                        })
                    }
                    null ->
                        add(com.orismusic.client.ui.components.SongAction("Save for offline") {
                            com.orismusic.client.playback.OfflineAudio.download(appContext, song.asSaved()); songMenu = null
                        })
                }
                add(com.orismusic.client.ui.components.SongAction("New playlist") { newPlaylistFor = song; songMenu = null })
                menuUserPlaylists.forEach { pl ->
                    add(com.orismusic.client.ui.components.SongAction(pl.name) {
                        menuPlaylists.add(pl.id, song.asSaved()); songMenu = null
                    })
                }
            },
            onDismiss = { songMenu = null },
        )
    }
    newPlaylistFor?.let { song ->
        com.orismusic.client.ui.components.CreatePlaylistDialog(
            onCreate = { name ->
                val id = menuPlaylists.create(name)
                menuPlaylists.add(id, song.asSaved())
                newPlaylistFor = null
            },
            onDismiss = { newPlaylistFor = null },
        )
    }
}

/** One cover on a shelf: the artwork carries it, the title sits under it. */
@Composable
private fun CoverShelfCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    onClick: () -> Unit,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Column(
        Modifier
            .width(132.dp)
            .clip(shape)
            .pressClickable(onClick, 0.97f),
    ) {
        com.orismusic.client.ui.components.Artwork(
            url = thumbnail,
            modifier = Modifier.size(132.dp),
            shape = shape,
        )
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp, start = 2.dp, end = 2.dp),
        )
        if (subtitle.isNotBlank()) Text(
            subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 1.dp, start = 2.dp, end = 2.dp),
        )
    }
}

@Composable
private fun DetailRow(
    title: String, subtitle: String, thumbnail: String?, onClick: () -> Unit,
    offline: com.orismusic.client.playback.OfflineStatus? = null,
    waiting: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    onMore: (() -> Unit)? = null,
) {
    com.orismusic.client.ui.components.SongRow(
        title = title, subtitle = subtitle, thumbnail = thumbnail, onClick = onClick,
        onLongClick = onLongClick,
    ) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        if (waiting && offline == null) Icon(Icons.Filled.Schedule, contentDescription = "Waiting to download", tint = MaterialTheme.colorScheme.outline)
        when (offline) {
            com.orismusic.client.playback.OfflineStatus.DOWNLOADING ->
                CircularProgressIndicator(
                    Modifier.size(22.dp).semantics { contentDescription = "Downloading" },
                    strokeWidth = 3.dp,
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                )
            com.orismusic.client.playback.OfflineStatus.FAILED ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Close, contentDescription = "Offline download failed", tint = MaterialTheme.colorScheme.error)
            com.orismusic.client.playback.OfflineStatus.READY ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Check, contentDescription = "Saved for offline", tint = MaterialTheme.colorScheme.primary)
            com.orismusic.client.playback.OfflineStatus.PARTIAL ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Warning, contentDescription = "Only partly saved for offline", tint = MaterialTheme.colorScheme.outline)
            com.orismusic.client.playback.OfflineStatus.UNKNOWN ->
                Icon(com.orismusic.client.ui.theme.OrisIcons.Info, contentDescription = "Offline copy not verified yet", tint = MaterialTheme.colorScheme.outline)
            null -> Unit
        }
        if (onMore != null) IconButton(onClick = onMore) {
            Icon(com.orismusic.client.ui.theme.OrisIcons.MoreVert, contentDescription = "Song actions",
                tint = MaterialTheme.colorScheme.outline)
        }
      }
    }
}


/**
 * Opens an album or playlist page, except a one-track release (a single), which just plays.
 * Decided before any page shows, so there is no flash of an empty album.
 */
suspend fun openOrPlay(target: DetailTarget, connection: PlayerConnection?, onOpen: (DetailTarget) -> Unit) {
    if (target.kind == "album" && connection != null) {
        val songs = YouTube.album(target.id).getOrNull()?.songs.orEmpty()
        if (songs.size == 1) {
            connection.playQueue(ListQueue(title = target.title, items = songs.map { it.toMediaItem() }, startIndex = 0))
            return
        }
    }
    onOpen(target)
}
