package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.innertube.YouTube
import com.music.innertube.models.PlaylistItem
import com.music.innertube.models.SongItem
import com.music.innertube.pages.HomePage
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.library.DiscoveryFilters
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.rankedByTaste
import com.orismusic.client.library.withoutFiltered
import com.orismusic.client.music.MusicCandidates
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.playback.queues.MusicRadioQueue
import com.orismusic.client.settings.HomeSettings
import com.orismusic.client.settings.QuickPicksSource
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.SectionHeader
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisDimens
import com.orismusic.client.ui.theme.coverKey
import com.orismusic.client.ui.theme.sharedCover
import com.orismusic.client.ui.theme.OrisShapes
import com.orismusic.client.ui.components.pressCombinedClickable
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

private const val ROWS_PER_PAGE = 4
private const val PICKS_PER_PAGE = 6

// How a pick is weighed, taken from Echo Music's Quick picks (GetQuickPicksUseCase at HEAD): a like
// is worth 50 points and listening is worth 2 points per unit up to 60 units. Their unit is minutes
// played; ours is plays, because the phone counts plays and not minutes, so the shape is theirs and
// the unit is ours. Nothing unheard ever enters the row: their pool is only liked and recently
// played songs, which is what stops a pick he has never played from appearing.
private const val LIKE_BONUS = 50.0
private const val PLAY_WEIGHT = 2.0
private const val PLAYS_CAP = 60

/** A row of picks plus the shelf it came from, so that shelf is not repeated as cards below. */
class QuickPicks(
    val songs: List<SongItem>,
    val consumedShelf: String,
    /** True when his own history barely fills the row: the section says so instead of padding it. */
    val thin: Boolean = false,
)

/** Picks from his own songs only, the way Echo builds them: liked songs first, then the ones he
 *  plays most, then the ones he played most recently. No related-song expansion, so a pick is
 *  always something he has actually listened to. */
private fun picksFromHistory(taste: Taste, filters: DiscoveryFilters): List<SongItem> {
    if (taste.own.isEmpty()) return emptyList()
    val recentRank = taste.recentIds.withIndex().associate { it.value to it.index }
    val byMost = HomeSettings.quickPicks == QuickPicksSource.Most
    val scored = taste.own.map { (song: SavedSong, plays: Int) ->
        val liked = if (song.id in taste.likedIds) LIKE_BONUS else 0.0
        val heard = minOf(plays, PLAYS_CAP) * PLAY_WEIGHT
        ScoredPick(song, liked + heard, recentRank[song.id] ?: Int.MAX_VALUE)
    }
    val ordered = if (byMost) {
        scored.sortedWith(compareByDescending<ScoredPick> { it.score }.thenBy { it.recent })
    } else {
        scored.sortedWith(compareBy<ScoredPick> { it.recent }.thenByDescending { it.score })
    }
    return ordered
        .map { it.song.asSongItem() }
        .withoutFiltered(filters, { it.id }, { s -> s.artists.map { it.name } })
        .take(ROWS_PER_PAGE * 6)
}

private class ScoredPick(val song: SavedSong, val score: Double, val recent: Int)

/** The home feed's own song shelf to show as the Quick picks list: the shelf the feed
 * labels for quick listening when it carries one, else its strongest song shelf.
 * Returns the picks and the consumed shelf's title so it is not repeated as cards. */
fun chooseQuickPicks(page: HomePage, filters: DiscoveryFilters, tasteArtists: List<String>): Pair<List<SongItem>, String>? {
    val shelves = page.sections.filter { s -> s.items.count { it is SongItem } >= ROWS_PER_PAGE * 2 }
    val chosen = shelves.firstOrNull { it.title.contains("quick", ignoreCase = true) }
        ?: shelves.maxByOrNull { s -> s.items.count { it is SongItem } } ?: return null
    val raw = MusicCandidates.select(chosen.items.filterIsInstance<SongItem>()).distinctBy { it.id }
    if (raw.size < ROWS_PER_PAGE * 2) return null
    // The listener's filters run on the raw shelf; whatever survives, even nothing, is
    // what the section shows - filtered-out songs never come back through a fallback.
    val picks = raw
        .withoutFiltered(filters, { it.id }, { s -> s.artists.map { it.name } })
        .rankedByTaste(tasteArtists) { s -> s.artists.map { it.name } }
        .take(ROWS_PER_PAGE * 4)
    return picks to chosen.title
}

/** Quick picks from the listener's own history, the way Echo builds them. When the phone has no
 *  history to offer, the feed's strongest song shelf stands in and the section says the row will
 *  improve as he listens, rather than pretending a shelf of strangers is his taste. */
suspend fun loadQuickPicks(page: HomePage, filters: DiscoveryFilters, taste: com.orismusic.client.ui.screens.Taste): QuickPicks? {
    // His own songs first. A pick he has never played is the complaint, so history leads.
    val own = picksFromHistory(taste, filters)
    // Thin only when his own songs cannot fill a single row. Eight was too high a bar: a phone
    // with six or seven distinct plays was being told to keep playing.
    if (own.isNotEmpty()) return QuickPicks(own, "", thin = own.size < ROWS_PER_PAGE)
    chooseQuickPicks(page, filters, taste.artists)?.let { return QuickPicks(it.first, it.second, thin = true) }
    val playlists = page.sections.flatMap { it.items.filterIsInstance<PlaylistItem>() }
        .distinctBy { it.id }.take(3)
    for (playlist in playlists) {
        val songs = YouTube.playlist(playlist.id).getOrNull()?.songs.orEmpty()
        val picks = MusicCandidates.select(songs).distinctBy { it.id }
            .withoutFiltered(filters, { it.id }, { s -> s.artists.map { it.name } })
            .rankedByTaste(taste.artists) { s -> s.artists.map { it.name } }
            .take(16)
        if (picks.size >= ROWS_PER_PAGE) return QuickPicks(picks, "", thin = true)
    }
    return null
}

private fun mmss(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

/** Quick picks as one row of large cover cards. */
/**
 * The picks as a deck you swipe, not one card you look at.
 *
 * The single lead card was the whole shelf's front page and it told the listener nothing about
 * what came next; the row underneath then repeated the same shape at a third of the size. A deck
 * with the next card peeking says both things at once, and it is the one part of Home that moves
 * sideways under a thumb. Taken from Aeri's hero pager (ui/home/Hero.kt:197-246): a fixed-width
 * page, 16dp of inset, 12dp between pages, dots under it. Ours: the 36dp page inset, a wider peek,
 * and Oris's own card.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun QuickPickDeck(
    songs: List<SongItem>,
    onPlay: (Int) -> Unit,
    onMenu: (Int) -> Unit,
    pageColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    val pages = songs.take(5)
    val pager = androidx.compose.foundation.pager.rememberPagerState { pages.size }
    androidx.compose.foundation.layout.Column {
        androidx.compose.foundation.layout.BoxWithConstraints {
            // The next card shows a third of itself past the page's inset, which is what makes a
            // deck read as a deck rather than as a card that happens to be swipeable.
            val cardWidth = maxWidth - 96.dp
            androidx.compose.foundation.layout.Box {
            androidx.compose.foundation.pager.HorizontalPager(
                state = pager,
                pageSize = androidx.compose.foundation.pager.PageSize.Fixed(cardWidth),
                contentPadding = PaddingValues(start = 36.dp, end = 36.dp),
                pageSpacing = 15.dp,
            ) { index ->
                QuickPickHero(
                    song = pages[index],
                    onClick = { onPlay(index) },
                    onMenu = { onMenu(index) },
                    modifier = Modifier,
                )
            }
            // The peek dissolves into the page instead of being cut off: a chopped word at the
            // screen edge reads as a bug, a fade reads as "there is more".
            if (pageColor != androidx.compose.ui.graphics.Color.Unspecified) {
                androidx.compose.foundation.layout.Box(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .width(64.dp)
                        .background(
                            androidx.compose.ui.graphics.Brush.horizontalGradient(
                                0f to pageColor.copy(alpha = 0f),
                                0.45f to pageColor.copy(alpha = 0.88f),
                                1f to pageColor,
                            ),
                        ),
                )
            }
            }
        }
        if (pages.size > 1) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pages.indices.forEach { i ->
                    val on = pager.currentPage == i
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .height(5.dp)
                            .width(if (on) 18.dp else 5.dp)
                            .clip(androidx.compose.foundation.shape.CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 0.85f else 0.22f),
                            ),
                    )
                }
            }
        }
    }
}

/**
 * The shelf's lead: one song, the size of the page. A row of equal thumbnails tells the listener
 * nothing about where to start, so the first pick is drawn as the thing to play, with the label
 * that says why it is there, and the rest of the shelf follows under it.
 */
@Composable
private fun QuickPickHero(
    song: SongItem,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(18.dp)
    androidx.compose.foundation.layout.Box(
        modifier
            .fillMaxWidth()
            // The lead arrives like everything else on the page: it is the first thing the eye
            // lands on, so it cannot be the one element that is simply already there.
            .entrance(0)
            .aspectRatio(1f)
            .clip(shape)
            .pressClickable(onClick, 0.985f),
    ) {
        Artwork(song.thumbnail, Modifier.fillMaxSize(), shape, song.title, px = 900, deletterbox = true)
        // The art is the page here, so the words sit on it: a scrim only where they are, never a
        // card behind them, and the top of the picture stays clean.
        Box(
            Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0.42f to androidx.compose.ui.graphics.Color.Transparent,
                    0.74f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f),
                    1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.76f),
                ),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 90.dp, bottom = 18.dp)) {
            Text(
                "MADE FOR YOU",
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.82f),
                fontSize = 11.sp,
                letterSpacing = 1.5.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                song.title,
                color = androidx.compose.ui.graphics.Color.White,
                fontSize = 24.sp,
                lineHeight = 28.sp,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                letterSpacing = (-1.44).sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                song.artists.joinToString { it.name },
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.78f),
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = 16.dp)
                .size(54.dp)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .background(androidx.compose.ui.graphics.Color.White)
                .pressClickable(onClick, 0.92f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = "Play",
                tint = androidx.compose.ui.graphics.Color(0xFF101010),
                modifier = Modifier.size(30.dp),
            )
        }
        IconButton(
            onClick = onMenu,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .size(32.dp)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f), androidx.compose.foundation.shape.CircleShape),
        ) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun QuickPicksSection(
    songs: List<SongItem>,
    connection: PlayerConnection?,
    scope: CoroutineScope,
    onHide: (SongItem) -> Unit = {},
    onDislike: (SongItem) -> Unit = {},
    onBlockArtist: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    thin: Boolean = false,
    // The page's own colour, so the deck's fade dissolves into the page rather than into a guess.
    pageColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    fun playFrom(index: Int) {
        connection ?: return
        scope.launch {
            connection.playQueue(ListQueue("Quick picks", songs.map { it.toMediaItem() }, index))
        }
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }
    Column(modifier.fillMaxWidth()) {
        EchoTitle(
            title = "Quick picks",
            // No subtitle. "Keep playing and this gets better" was a note to the developer that
            // shipped as a note to the listener.
            onPlayAll = if (songs.isNotEmpty()) ({ playFrom(0) }) else null,
        )
        if (songs.isEmpty()) {
            Text(
                "Your filters hide these picks. Manage them in Home settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            return@Column
        }
        // The first pick is the page's lead; the rest of the shelf follows it as cards.
        // The deck owns the first five; the row under it is what is left, so the same five covers
        // are not shown twice on one page.
        val rest = if (songs.size > 5) songs.drop(5) else emptyList()
        if (songs.isNotEmpty()) {
            val lead = songs.first()
            var heroMenu by remember { mutableStateOf(false) }
            QuickPickDeck(
                songs = songs,
                onPlay = { index -> playFrom(index) },
                onMenu = { heroMenu = true },
                pageColor = pageColor,
            )
            if (heroMenu) {
                com.orismusic.client.ui.components.SongActionsSheet(
                    title = lead.title,
                    subtitle = lead.artists.joinToString { it.name },
                    thumbnail = lead.thumbnail,
                    actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                        connection?.let { c ->
                            add(com.orismusic.client.ui.components.SongAction("Play next") {
                                c.playNext(lead.toMediaItem()); heroMenu = false
                            })
                            add(com.orismusic.client.ui.components.SongAction("Add to queue") {
                                c.addToQueue(lead.toMediaItem()); heroMenu = false
                            })
                        }
                        add(com.orismusic.client.ui.components.SongAction("Start radio") {
                            connection?.let { c ->
                                scope.launch { c.playQueue(MusicRadioQueue("Quick picks", songs, lead.id)) }
                            }
                            heroMenu = false
                        })
                        add(com.orismusic.client.ui.components.SongAction("Hide song") { onHide(lead); heroMenu = false })
                    },
                    onDismiss = { heroMenu = false },
                )
            }
            Spacer(Modifier.height(16.dp))
        }
        if (rest.isNotEmpty()) LazyRow(
            // The row starts at the page's own margin. It used to start at the screen edge, so the
            // first cover was cut in half on every Home the app ever drew.
            contentPadding = PaddingValues(start = 36.dp, end = 36.dp),
            horizontalArrangement = Arrangement.spacedBy(15.dp),
        ) {
            // The index comes from the list, not from a search inside every item.
            itemsIndexed(rest, key = { _, s -> s.id }) { index, song ->
                QuickPickRow(
                    song = song,
                    cardWidth = 137.dp,
                    onClick = { playFrom(index + 5) },
                    onPlayNext = connection?.let { c -> { c.playNext(song.toMediaItem()) } },
                    onAddToQueue = connection?.let { c -> { c.addToQueue(song.toMediaItem()) } },
                    onStartRadio = connection?.let { c ->
                        {
                            scope.launch { c.playQueue(MusicRadioQueue("Quick picks", songs, song.id)) }
                            com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                        }
                    },
                    onHide = { onHide(song) },
                    onDislike = { onDislike(song) },
                    onBlockArtist = song.artists.firstOrNull()?.name?.let { name -> { onBlockArtist(name) } },
                )
            }
        }
    }
}

/** One quick pick. Tap plays it; a long press or the more button opens its menu. */
@Composable
private fun QuickPickRow(
    song: SongItem,
    modifier: Modifier = Modifier,
    cardWidth: androidx.compose.ui.unit.Dp = 208.dp,
    onClick: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onStartRadio: (() -> Unit)?,
    onHide: (() -> Unit)?,
    onDislike: (() -> Unit)?,
    onBlockArtist: (() -> Unit)?,
) {
    var menu by remember { mutableStateOf(false) }
    // The card carries its own more key: a long press was the only way in, and nothing on the card
    // said so. It sits on the cover's top corner, on a scrim dark enough for a pale sleeve.
    androidx.compose.foundation.layout.Box(modifier) {
        EchoGridItem(
            title = song.title,
            subtitle = song.artists.joinToString { it.name },
            thumbnail = song.thumbnail,
            cardWidth = cardWidth,
            titleLines = 2,
            modifier = Modifier,
            onLongClick = { menu = true },
            onClick = onClick,
        )
        IconButton(
            onClick = { menu = true },
            // The card draws the cover inside its own 12dp padding, so the mark is inset by the
            // same amount plus a little: pinned to the box's corner it sat on a disc hanging off
            // the artwork, which read as a smudge on the page rather than a control on the card.
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 20.dp, end = 20.dp)
                .size(28.dp)
                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.34f), androidx.compose.foundation.shape.CircleShape),
        ) {
            Icon(
                Icons.Rounded.MoreVert,
                contentDescription = "More",
                tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    if (menu) {
        com.orismusic.client.ui.components.SongActionsSheet(
            title = song.title,
            subtitle = song.artists.joinToString { it.name },
            thumbnail = song.thumbnail,
            actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                if (onPlayNext != null) add(com.orismusic.client.ui.components.SongAction("Play next") { onPlayNext(); menu = false })
                if (onAddToQueue != null) add(com.orismusic.client.ui.components.SongAction("Add to queue") { onAddToQueue(); menu = false })
                if (onStartRadio != null) add(com.orismusic.client.ui.components.SongAction("Start radio") { onStartRadio(); menu = false })
                if (onHide != null) add(com.orismusic.client.ui.components.SongAction("Hide song") { onHide(); menu = false })
                if (onDislike != null) add(com.orismusic.client.ui.components.SongAction("Dislike song") { onDislike(); menu = false })
                if (onBlockArtist != null) add(com.orismusic.client.ui.components.SongAction("Block ${song.artists.first().name}",
                    tint = MaterialTheme.colorScheme.error) { onBlockArtist(); menu = false })
            },
            onDismiss = { menu = false },
        )
    }
}

private val communityCache = HashMap<String, List<PlaylistItem>>()

/** Community playlists about the listener's top artists, from real playlist search. */
suspend fun loadCommunityPlaylists(artists: List<String>): List<PlaylistItem> = coroutineScope {
    artists.take(3).map { name ->
        async {
            communityCache[name] ?: runCatching {
                YouTube.search(name, YouTube.SearchFilter.FILTER_COMMUNITY_PLAYLIST).getOrNull()
                    ?.items?.filterIsInstance<PlaylistItem>()?.take(6).orEmpty()
            }.getOrDefault(emptyList()).also { communityCache[name] = it }
        }
    }.awaitAll().flatten().distinctBy { it.id }.take(10)
}

/** A row of community playlists tied to what the listener actually plays. */
@Composable
fun CommunityPlaylistsSection(
    playlists: List<PlaylistItem>,
    onOpen: (DetailTarget) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        EchoTitle(title = "Community playlists")
        LazyRow {
            items(playlists, key = { it.id }) { playlist ->
                EchoGridItem(
                    title = playlist.title,
                    subtitle = playlist.author?.name ?: playlist.songCountText.orEmpty(),
                    thumbnail = playlist.thumbnail,
                    thumbModifier = Modifier.sharedCover(playlist.toDetailTarget()?.let { coverKey(it) }),
                    onClick = { playlist.toDetailTarget()?.let(onOpen) },
                )
            }
        }
    }
}
