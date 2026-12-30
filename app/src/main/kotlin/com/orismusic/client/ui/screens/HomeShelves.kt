package com.orismusic.client.ui.screens

import com.orismusic.client.settings.HomeSection
import com.orismusic.client.settings.JumpStyle
import com.orismusic.client.settings.ShelfStyle
import com.orismusic.client.settings.HomeSettings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.music.innertube.YouTube
import com.music.innertube.models.AlbumItem
import com.music.innertube.models.ArtistItem
import com.music.innertube.models.SongItem
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.isUnmatchedImport
import com.orismusic.client.library.matchedForPlayback
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.music.MusicCandidates
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.playback.queues.MusicRadioQueue
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.OrbitRow
import com.orismusic.client.ui.components.SectionHeader
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisDimens
import com.orismusic.client.ui.theme.coverKey
import com.orismusic.client.ui.theme.sharedCover
import com.orismusic.client.ui.theme.OrisShapes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** What the phone knows about the listener: ranked songs and artists, from real plays and likes. */
class Taste(
    val mostPlayed: List<Pair<SavedSong, Int>>,
    val artists: List<String>,
    /** Every song the phone knows, ranked by plays then by recency, for picks that must not invent songs. */
    val own: List<Pair<SavedSong, Int>> = mostPlayed,
    /** The songs he liked, which outrank plain plays when a pick is chosen. */
    val likedIds: Set<String> = emptySet(),
    /** Recently played ids, most recent first. */
    val recentIds: List<String> = emptyList(),
) {
    companion object {
        fun from(history: List<SavedSong>, liked: List<SavedSong>, counts: Map<String, Int>): Taste {
            val known = (history + liked).distinctBy { it.id }
            val ranked = known.withIndex()
                .sortedWith(compareByDescending<IndexedValue<SavedSong>> { counts[it.value.id] ?: 1 }.thenBy { it.index })
                .map { it.value to (counts[it.value.id] ?: 1) }
            val weight = linkedMapOf<String, Int>()
            val shown = HashMap<String, String>()
            known.forEach { s ->
                val n = counts[s.id] ?: 1
                s.artist.split(", ").map { it.trim() }.filter { it.isNotBlank() }
                    .forEach { name ->
                        val k = name.lowercase()
                        shown.getOrPut(k) { name }
                        weight[k] = (weight[k] ?: 0) + n
                    }
            }
            val artists = weight.entries.sortedByDescending { it.value }.map { shown.getValue(it.key) }.take(8)
            return Taste(
                mostPlayed = ranked.take(5),
                artists = artists,
                own = ranked.take(60),
                likedIds = liked.map { it.id }.toSet(),
                recentIds = history.map { it.id },
            )
        }
    }
}

class ArtistShelf(val artist: ArtistItem, val songs: List<SongItem>, val albums: List<AlbumItem>)

private val shelfCache = HashMap<String, ArtistShelf?>()

/** Looks each artist up on YouTube Music. Only an exact name match counts, so a shelf is never about someone else. */
suspend fun loadArtistShelves(names: List<String>): List<ArtistShelf> = coroutineScope {
    names.map { n ->
        async {
            if (shelfCache.containsKey(n)) return@async shelfCache[n]
            val found = YouTube.search(n, YouTube.SearchFilter.FILTER_ARTIST).getOrNull()?.items
                ?.filterIsInstance<ArtistItem>()?.firstOrNull { it.title.equals(n, ignoreCase = true) }
            val page = found?.let { YouTube.artist(it.id).getOrNull() }
            val all = page?.sections?.flatMap { it.items }.orEmpty()
            val shelf = if (found == null || page == null) null else
                ArtistShelf(found, MusicCandidates.select(all.filterIsInstance<SongItem>()), all.filterIsInstance<AlbumItem>())
            if (found != null) shelfCache[n] = shelf
            shelf
        }
    }.awaitAll().filterNotNull().distinctBy { it.artist.id }
}

private fun playHistory(c: PlayerConnection?, title: String, songs: List<SavedSong>, song: SavedSong) {
    if (song.isUnmatchedImport()) return
    val playable = songs.matchedForPlayback()
    val start = playable.indexOfFirst { it.id == song.id }
    if (start < 0) return
    c?.playQueue(ListQueue(title = title, items = playable.map { it.toPlayableItem() }, startIndex = start))
    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
}

fun LazyListScope.listeningShelves(
    history: List<SavedSong>,
    taste: Taste,
    shelves: List<ArtistShelf>,
    connection: PlayerConnection?,
    onOpen: (DetailTarget) -> Unit,
    scope: CoroutineScope,
    // What Quick picks is already showing above this. Two shelves with the same three songs in
    // the same order make Home look broken and make the second one pointless.
    alreadyShown: Set<String> = emptySet(),
    // The page's ink, when the page is the cover's colour rather than the theme's surface.
    ink: androidx.compose.ui.graphics.Color? = null,
) {
    val blocks = HashMap<HomeSection, LazyListScope.() -> Unit>()
    val uniqueShelves = shelves.distinctBy { it.artist.id }
    blocks[HomeSection.Jump] = {
        if (history.isNotEmpty()) {
            val pool = if (HomeSettings.quickPicks == com.orismusic.client.settings.QuickPicksSource.Most && taste.mostPlayed.isNotEmpty())
                taste.mostPlayed.map { it.first } else history
            val tiles = pool.filterNot { it.id in alreadyShown }.take(8)
            // Nothing left that Quick picks has not already shown: no shelf at all, heading
            // included. The heading used to be drawn outside this guard, so Home kept an empty
            // "Jump back in" with nothing under it.
            if (tiles.isNotEmpty()) item(key = "jump") {
                // Its own heading: without one the row sat directly under Quick picks and read as
                // the same shelf drawing its songs twice.
                EchoTitle(title = "Jump back in")
                EchoShortcuts(tiles.map { s -> Triple(s.title, s.thumbnail, { playHistory(connection, "Jump back in", tiles, s) }) })
            }
        }
    }
    blocks[HomeSection.Recent] = {
        val older = history.drop(8).take(12)
        if (older.isNotEmpty()) item(key = "recent") {
            Column {
                EchoTitle(title = "Recently played")
                val scatter = HomeSettings.shelfStyle == ShelfStyle.Scatter
                LazyRow(horizontalArrangement = Arrangement.spacedBy(if (scatter) (-8).dp else 0.dp)) {
                    itemsIndexed(older, key = { _, s -> "rp-${s.id}" }) { i, s ->
                        EchoGridItem(
                            s.title, s.artist, s.thumbnail,
                            ink = ink,
                            modifier = if (!scatter) Modifier else Modifier.graphicsLayer {
                                rotationZ = if (i % 2 == 0) -3.5f else 3f
                                translationY = if (i % 2 == 1) 6f.dp.toPx() else 0f
                            },
                            onClick = { playHistory(connection, "Recently played", older, s) },
                        )
                    }
                }
            }
        }
    }
    blocks[HomeSection.Most] = {
        // Only the songs Quick picks has not already shown, and no play count: a number under a
        // row is a diagnostics view, not something to read on the page. Same rule as Jump back in,
        // so a thin history drops the row instead of repeating the one above it.
        val top = taste.mostPlayed.filterNot { it.first.id in alreadyShown }
        if (top.isNotEmpty() && top.first().second > 1) item(key = "most") {
            Column {
                EchoTitle(title = "Most played", subtitle = "Counted on this phone")
                top.forEach { (s, _) ->
                    EchoListItem(
                        title = s.title,
                        subtitle = s.artist,
                        thumbnail = s.thumbnail,
                        onClick = { playHistory(connection, "Most played", top.map { it.first }, s) },
                    )
                }
            }
        }
    }
    blocks[HomeSection.Because] = {
        uniqueShelves.take(HomeSettings.becauseCount).filter { it.songs.isNotEmpty() }.forEach { shelf ->
            item(key = "because-${shelf.artist.id}") {
                Column {
                    // The plain shelf title: "Because you listen to" with nothing after it is a sentence that
                    // stops, and the artist's name above it already says whose shelf this is.
                    EchoTitle(title = shelf.artist.title)
                    LazyRow {
                        items(shelf.songs.distinctBy { it.id }.take(12), key = { "bc-${shelf.artist.id}-${it.id}" }) { s ->
                            EchoGridItem(s.title, s.artists.joinToString { it.name }, s.thumbnail, ink = ink, onClick = {
                                val c = connection
                                if (c != null) scope.launch { c.playQueue(MusicRadioQueue(shelf.artist.title, shelf.songs, s.id)) }
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            })
                        }
                    }
                }
            }
        }
    }
    blocks[HomeSection.History] = {
        val rows = history.drop(20).take(5)
        if (rows.isNotEmpty()) item(key = "history") {
            Column {
                EchoTitle(title = "History")
                rows.forEach { s ->
                    EchoListItem(s.title, s.artist, s.thumbnail, onClick = { playHistory(connection, "History", rows, s) })
                }
            }
        }
    }
    blocks[HomeSection.FromArtists] = {
        val releases = uniqueShelves.flatMap { it.albums }.distinctBy { it.browseId }.take(12)
        if (releases.isNotEmpty()) item(key = "from-artists") {
            Column {
                EchoTitle(title = "New from your artists", subtitle = "Albums and singles from artists you play")
                LazyRow {
                    items(releases, key = { "na-${it.browseId}" }) { a ->
                        EchoGridItem(
                            a.title, a.artists?.joinToString { it.name }.orEmpty(), a.thumbnail,
                            thumbModifier = Modifier.sharedCover(a.toDetailTarget()?.let { coverKey(it) }),
                            onClick = { a.toDetailTarget()?.let(onOpen) },
                        )
                    }
                }
            }
        }
    }
    blocks[HomeSection.Artists] = {
        if (uniqueShelves.isNotEmpty()) item(key = "artist-list") {
            Column {
                EchoTitle(title = "Your artists")
                LazyRow {
                    items(uniqueShelves, key = { "al-${it.artist.id}" }) { shelf ->
                        EchoGridItem(
                            shelf.artist.title, null, shelf.artist.thumbnail, circle = true,
                            onClick = { onOpen(DetailTarget("artist", shelf.artist.id, shelf.artist.title, shelf.artist.thumbnail)) },
                        )
                    }
                }
            }
        }
    }
    (if (HomeSettings.randomOrder) HomeSettings.shuffled else HomeSettings.order.toList()).forEach { sec -> if (HomeSettings.visible(sec) && (!HomeSettings.minimal || sec == HomeSection.Jump)) blocks[sec]?.invoke(this) }
}
