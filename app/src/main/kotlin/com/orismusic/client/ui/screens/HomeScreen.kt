/*
 * Oris Music home screen.
 *
 * Genuine Oris implementation: loads the real YouTube Music home feed through
 * the app's innertube engine and queues tapped songs through the app's own
 * playback layer.
 */
package com.orismusic.client.ui.screens

import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.ui.theme.coverKey
import com.orismusic.client.ui.theme.sharedCover
import com.orismusic.client.settings.HomeSettings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.artworkTintBackdrop
import com.orismusic.client.ui.components.DiagnosticHistoryDialog
import com.orismusic.client.ui.components.SectionHeader
import com.orismusic.client.ui.components.SkeletonCard
import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.shimmer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.animateContentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.pages.HomePage
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.MusicRadioQueue
import com.orismusic.client.music.MusicCandidates
import com.orismusic.client.library.DiscoveryFilterStore
import com.orismusic.client.library.FilteredSong
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.matchedForPlayback
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.playback.queues.ListQueue
import timber.log.Timber
import kotlinx.coroutines.launch

private sealed interface HomeFeedState {
    data object Loading : HomeFeedState
    data class Ready(val page: HomePage) : HomeFeedState
    data class Failed(val message: String) : HomeFeedState
}

/** Kept for the process so coming back to Home shows the shelves at once instead of reloading. */
private var cachedFeed: HomeFeedState.Ready? = null
private var cachedAlbums: List<com.music.innertube.models.AlbumItem> = emptyList()
private var feedGeneration = 0
private val entranceSeen = com.orismusic.client.ui.components.EntranceSeen()
private var feedGenerationLoaded = -1
private var albumsGenerationLoaded = -1
private var feedSessionLoaded = ""
private var albumsSessionLoaded = ""

/** What the feed was requested as: a different account or visitor is a different feed. */
private fun feedSession() = "${YouTube.cookie}|${YouTube.visitorData}"

/** One finished load, remembered with what it was built from so a re-entry reuses it. */
private class Snapshot<K, V> {
    var key: K? = null
    var value: V? = null
    fun peek(k: K): V? = if (key == k) value else null
    fun store(k: K, v: V) { key = k; value = v }
}
private val quickSnapshot = Snapshot<List<Any?>, Pair<List<SongItem>, String>?>()
private val shelvesSnapshot = Snapshot<List<Any?>, List<ArtistShelf>>()
private val communitySnapshot = Snapshot<List<Any?>, List<com.music.innertube.models.PlaylistItem>>()

private suspend fun loadHomeFeed(generation: Int, session: String): HomeFeedState =
    YouTube.home().fold(
        onSuccess = { page ->
            // YouTube rotates anonymous home shelves; some rounds carry no song
            // shelves at all. Show whatever came back - playlists included -
            // and only call it empty when nothing parseable arrived.
            if (page.sections.any { section -> section.items.isNotEmpty() }) {
                HomeFeedState.Ready(page).also { if (generation == feedGeneration) { cachedFeed = it; feedGenerationLoaded = generation; feedSessionLoaded = session } }
            } else {
                HomeFeedState.Failed("The feed came back empty")
            }
        },
        onFailure = { HomeFeedState.Failed(it.message ?: "Could not reach YouTube Music") },
    )

/** True while the banner sits under the status bar, so the system icons need to be light. */
object HeroBars { var over by androidx.compose.runtime.mutableStateOf(false) }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpen: (DetailTarget) -> Unit = {},
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection? = null,
    onSearch: () -> Unit = {},
    onSettings: () -> Unit = {},
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    var showDiagnostic by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (showDiagnostic) DiagnosticHistoryDialog { showDiagnostic = false }
    var refreshTick by remember { androidx.compose.runtime.mutableIntStateOf(feedGeneration) }
    var refreshing by remember { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(refreshing) { if (refreshing) { kotlinx.coroutines.delay(1400); refreshing = false } }
    val feed by produceState<HomeFeedState>(cachedFeed ?: HomeFeedState.Loading, refreshTick) {
        val session = feedSession()
        if (cachedFeed != null && feedGenerationLoaded == refreshTick && feedSessionLoaded == session) { value = cachedFeed!!; return@produceState }
        val fresh = loadHomeFeed(refreshTick, session)
        // A failed refresh keeps what is already on screen.
        value = if (fresh is HomeFeedState.Failed && cachedFeed != null) cachedFeed!! else fresh
    }

    val newAlbums by produceState<List<com.music.innertube.models.AlbumItem>>(cachedAlbums, refreshTick) {
        val session = feedSession()
        if (cachedAlbums.isNotEmpty() && albumsGenerationLoaded == refreshTick && albumsSessionLoaded == session) { value = cachedAlbums; return@produceState }
        val fresh = YouTube.explore().getOrNull()?.newReleaseAlbums.orEmpty()
        if (fresh.isNotEmpty() && refreshTick == feedGeneration) { cachedAlbums = fresh; albumsGenerationLoaded = refreshTick; albumsSessionLoaded = session }
        value = fresh.ifEmpty { cachedAlbums }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = LibraryStore.get(context)
    val history = store.history.collectAsState().value
    val liked = store.liked.collectAsState().value
    val counts = store.playCounts.collectAsState().value
    val taste = remember(history, liked, counts) { Taste.from(history, liked, counts) }
    val filterStore = DiscoveryFilterStore.get(context)
    val filters = filterStore.filters.collectAsState().value
    val shelvesKey = listOf(taste.artists, refreshTick, feedSession())
    val shelves by produceState<List<ArtistShelf>>(shelvesSnapshot.peek(shelvesKey) ?: emptyList(), shelvesKey) {
        shelvesSnapshot.peek(shelvesKey)?.let { value = it; return@produceState }
        value = if (taste.artists.isEmpty()) emptyList() else loadArtistShelves(taste.artists.take(6))
        if (refreshTick == feedGeneration) shelvesSnapshot.store(shelvesKey, value)
    }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val scroll: () -> Int = { if (listState.firstVisibleItemIndex == 0) listState.firstVisibleItemScrollOffset else 4000 }
    val scope = rememberCoroutineScope()
    val heroOn = HomeSettings.bannerOn
    val quickKey = listOf((feed as? HomeFeedState.Ready)?.page, refreshTick, filters, taste.artists, feedSession())
    val quickResult by produceState<QuickResult?>(quickSnapshot.peek(quickKey)?.let { QuickResult(it) }, quickKey) {
        quickSnapshot.peek(quickKey)?.let { value = QuickResult(it); return@produceState }
        val page = (feed as? HomeFeedState.Ready)?.page
        if (page == null) { value = null; return@produceState }
        val picks = loadQuickPicks(page, filters, taste.artists)
        value = QuickResult(picks)
        if (picks != null && refreshTick == feedGeneration) quickSnapshot.store(quickKey, picks)
    }
    val quickPicks = quickResult?.picks
    val phase = when (feed) {
        HomeFeedState.Loading -> FeedPhase.Loading
        is HomeFeedState.Failed -> FeedPhase.Failed
        is HomeFeedState.Ready -> FeedPhase.Ready
    }
    val feedSongs = remember(feed) {
        (feed as? HomeFeedState.Ready)?.page?.sections?.flatMap { it.items.filterIsInstance<SongItem>() }.orEmpty()
    }
    val communityArtists = remember(taste.artists, feedSongs) {
        taste.artists.ifEmpty { feedSongs.flatMap { it.artists }.map { it.name }.distinct().take(3) }
    }
    val communityKey = listOf(communityArtists, refreshTick, feedSession())
    val community by produceState<List<com.music.innertube.models.PlaylistItem>>(communitySnapshot.peek(communityKey) ?: emptyList(), communityKey) {
        communitySnapshot.peek(communityKey)?.let { value = it; return@produceState }
        value = if (communityArtists.isEmpty()) emptyList() else loadCommunityPlaylists(communityArtists)
        if (communityArtists.isNotEmpty() && refreshTick == feedGeneration) communitySnapshot.store(communityKey, value)
    }
    val hero = remember(heroOn, phase, feedSongs, quickResult, history) {
        chooseHero(heroOn, phase, feedSongs, quickResult != null, quickPicks?.first, history)
    }
    val heroSongs = (hero as? HeroPick.Ready)?.songs.orEmpty()
    entranceSeen.enter(feedSession())
    androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.components.LocalEntranceSeen provides entranceSeen) {
    Scaffold(modifier = modifier) { outerPadding ->
        Box(Modifier.fillMaxSize()
                .artworkTintBackdrop(heroSongs.firstOrNull()?.thumbnail ?: history.firstOrNull()?.thumbnail)
                .padding(PaddingValues(start = outerPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), end = outerPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), bottom = outerPadding.calculateBottomPadding()))) {
            val auroraTint = com.orismusic.client.ui.components.rememberArtworkColor(history.firstOrNull()?.thumbnail)
            if (heroSongs.isEmpty() && hero !is HeroPick.Pending) Aurora(Modifier.align(Alignment.TopCenter), scroll, auroraTint)
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { refreshing = true; feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(HomeSettings.density.gap.dp),
                ) {
                    item(key = "top") {
                        val deck = HomeSettings.heroStyle == com.orismusic.client.settings.HeroStyle.Deck
                        val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                        Box(Modifier.animateContentSize(OrisMotion.standard()).then(if (heroSongs.isNotEmpty() && !deck) Modifier else Modifier.statusBarsPadding())) {
                        when {
                            heroSongs.isNotEmpty() -> Box {
                                if (deck) HomeDeck(heroSongs, playerConnection, scroll)
                                else {
                                    val cards = remember(heroSongs, history, taste) { buildHeroCards(heroSongs, history, taste.mostPlayed, taste.artists) }
                                    val pool = remember(heroSongs, history, liked) {
                                        (heroSongs + (history + liked).matchedForPlayback().map { it.asSongItem() }).distinctBy { it.id }
                                    }
                                    HomeHero(cards.ifEmpty { heroSongs.map { HeroCard("Picked for you", it, "Picked for you", heroSongs) } }, pool, playerConnection, scroll)
                                }
                            }
                            hero is HeroPick.Pending && !deck -> Box {
                                Box(Modifier.fillMaxWidth().height(430.dp + topInset).shimmer())
                            }
                            else -> Spacer(Modifier.height(12.dp))
                        }
                        }
                    }
                    listeningShelves(history, taste, shelves, playerConnection, onOpen, scope)
                    when (val state = feed) {
                        HomeFeedState.Loading -> item(key = "loading") {
                            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                                repeat(2) {
                                    Column {
                                        Box(
                                            Modifier.padding(horizontal = 20.dp, vertical = 10.dp).width(150.dp).height(18.dp)
                                                .clip(RoundedCornerShape(8.dp)).shimmer(),
                                        )
                                        Row(
                                            Modifier.padding(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) { repeat(3) { SkeletonCard() } }
                                    }
                                }
                            }
                        }
                        is HomeFeedState.Failed -> {
                            item(key = "failed") {
                                com.orismusic.client.ui.components.AsyncError(
                                    title = "Could not load your home feed",
                                    body = "You're offline, or the service can't be reached right now.",
                                    details = state.message,
                                    onRetry = { feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration },
                                )
                            }
                            item(key = "saved-offline") { SavedOfflineShelf(playerConnection) }
                        }
                        is HomeFeedState.Ready -> if (HomeSettings.youtube) {
                            quickPicks?.let { (picks, _) ->
                                item(key = "quick-picks") {
                                    Column(Modifier.entrance(2)) {
                                        QuickPicksSection(
                                            picks, playerConnection, scope,
                                            onHide = { s -> filterStore.hide(FilteredSong(s.id, s.title, s.artists.joinToString { it.name })) },
                                            onDislike = { s -> filterStore.dislike(FilteredSong(s.id, s.title, s.artists.joinToString { it.name })) },
                                            onBlockArtist = { name -> filterStore.blockArtist(name) },
                                        )
                                    }
                                }
                            }
                            if (community.isNotEmpty()) item(key = "community-playlists") { CommunityPlaylistsSection(community, onOpen) }
                            feedItems(state.page, newAlbums, playerConnection, onOpen, scope, quickPicks?.second)
                        }
                    }
                }
            }
            val density = androidx.compose.ui.platform.LocalDensity.current
            val barAlpha by androidx.compose.runtime.remember {
                androidx.compose.runtime.derivedStateOf {
                    if (listState.firstVisibleItemIndex > 0) 1f
                    else (listState.firstVisibleItemScrollOffset / with(density) { 56.dp.toPx() }).coerceIn(0f, 1f)
                }
            }
            val overHero = heroSongs.isNotEmpty() && HomeSettings.heroStyle == com.orismusic.client.settings.HeroStyle.Banner && barAlpha < 0.5f
            androidx.compose.runtime.DisposableEffect(overHero) {
                HeroBars.over = overHero
                onDispose { HeroBars.over = false }
            }
            if (HomeSettings.logo && heroSongs.isNotEmpty() && HomeSettings.heroStyle == com.orismusic.client.settings.HeroStyle.Banner && barAlpha < 1f) {
                OrisLogo(
                    Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 20.dp, top = 10.dp).size(30.dp)
                        .graphicsLayer { alpha = 1f - barAlpha },
                    tint = androidx.compose.ui.graphics.Color.White,
                )
            }
            if (barAlpha > 0f) {
                Box(
                    Modifier.align(Alignment.TopCenter).fillMaxWidth().graphicsLayer { alpha = barAlpha }
                        .background(androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.background.copy(alpha = 0.85f), androidx.compose.ui.graphics.Color.Transparent),
                        ))
                        .statusBarsPadding().height(36.dp),
                )
            }

        }
    }
    }
}

/** Slow drifting colour behind the header. It scrolls away at half speed. */
@Composable
private fun Aurora(modifier: Modifier, scroll: () -> Int, tint: androidx.compose.ui.graphics.Color? = null) {
    val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "aurora")
    val a by t.animateFloat(
        0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(OrisMotion.Drift, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ), label = "a",
    )
    val b by t.animateFloat(
        1f, 0f,
        androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(OrisMotion.SlowDrift, easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ), label = "b",
    )
    val warmTarget = if (tint != null)
        androidx.compose.ui.graphics.lerp(MaterialTheme.colorScheme.tertiary, tint, 0.45f)
    else MaterialTheme.colorScheme.tertiary
    val warm by androidx.compose.animation.animateColorAsState(
        warmTarget, OrisMotion.entrance(), label = "aurora warm",
    )
    val cool = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(
        modifier.fillMaxWidth().height(460.dp).graphicsLayer {
            translationY = -scroll() * 0.5f
            alpha = (1f - scroll() / 700f).coerceIn(0f, 1f)
        },
    ) {
        val w = size.width
        val h = size.height
        val c1 = androidx.compose.ui.geometry.Offset(w * (0.1f + 0.6f * a), h * (0.12f + 0.2f * b))
        val c2 = androidx.compose.ui.geometry.Offset(w * (0.9f - 0.6f * a), h * (0.3f + 0.2f * a))
        drawCircle(
            androidx.compose.ui.graphics.Brush.radialGradient(
                listOf(warm.copy(alpha = 0.30f), androidx.compose.ui.graphics.Color.Transparent), center = c1, radius = w * 0.75f,
            ), radius = w * 0.75f, center = c1,
        )
        drawCircle(
            androidx.compose.ui.graphics.Brush.radialGradient(
                listOf(cool.copy(alpha = 0.18f), androidx.compose.ui.graphics.Color.Transparent), center = c2, radius = w * 0.7f,
            ), radius = w * 0.7f, center = c2,
        )
    }
}

private val BannerEase = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Full-bleed featured song: cover drifts against the swipe, the Play pill starts a radio from it. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HomeHero(cards: List<HeroCard>, randomPool: List<SongItem>, connection: PlayerConnection?, scroll: () -> Int) {
    val songs = cards
    val bg = MaterialTheme.colorScheme.background
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { cards.size })
    val scope = rememberCoroutineScope()
    androidx.compose.runtime.LaunchedEffect(cards.size) {
        while (true) {
            kotlinx.coroutines.delay(7000)
            if (!pager.isScrollInProgress && songs.size > 1) {
                pager.animateScrollToPage((pager.currentPage + 1) % songs.size, animationSpec = androidx.compose.animation.core.tween(1300, easing = BannerEase))
            }
        }
    }
    val topInset = androidx.compose.foundation.layout.WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    Box(Modifier.fillMaxWidth().height(430.dp + topInset)) {
        androidx.compose.foundation.pager.HorizontalPager(
            state = pager, modifier = Modifier.fillMaxSize(),
            flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                state = pager, snapAnimationSpec = androidx.compose.animation.core.tween(900, easing = BannerEase),
            ),
        ) { page ->
            val card = songs[page]
            val song = card.song
            Box(Modifier.fillMaxSize().clip(androidx.compose.ui.graphics.RectangleShape)) {
                Artwork(
                    song.thumbnail,
                    Modifier.fillMaxSize().graphicsLayer {
                        val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        scaleX = 1.2f; scaleY = 1.2f
                        translationX = off * size.width * 0.22f
                        translationY = scroll() * 0.25f
                    },
                    androidx.compose.ui.graphics.RectangleShape, song.title, 1200,
                )
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.5f),
                            0.22f to androidx.compose.ui.graphics.Color.Transparent,
                            0.34f to androidx.compose.ui.graphics.Color.Transparent,
                            0.5f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.4f),
                            0.62f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.64f),
                            0.9f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.64f),
                            1f to bg,
                        ),
                    ),
                )
                Column(
                    Modifier.align(Alignment.BottomStart).padding(start = 22.dp, end = 22.dp, bottom = 64.dp).graphicsLayer {
                        val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        translationX = off * size.width * 0.55f
                        alpha = (1f - kotlin.math.abs(off) * 1.4f).coerceIn(0f, 1f)
                    },
                ) {
                    val heroShadow = androidx.compose.ui.graphics.Shadow(
                        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
                        androidx.compose.ui.geometry.Offset(0f, 2f), 10f,
                    )
                    Text(card.label, style = MaterialTheme.typography.labelLarge.copy(shadow = heroShadow),
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.86f))
                    Text(song.title, style = MaterialTheme.typography.headlineMedium.copy(shadow = heroShadow),
                        color = androidx.compose.ui.graphics.Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp))
                    Text(song.artists.joinToString { it.name }, style = MaterialTheme.typography.bodyLarge.copy(shadow = heroShadow),
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.88f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(
                        Modifier.padding(top = 16.dp).clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.tertiary)
                            .pressClickable({
                                scope.launch { connection?.playQueue(MusicRadioQueue(card.queueName, card.queue, song.id)) }
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            }, 0.94f)
                            .padding(start = 18.dp, end = 24.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Filled.PlayArrow, contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiary)
                        Spacer(Modifier.width(6.dp))
                        Text("Play", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onTertiary)
                    }
                    if (randomPool.size > 1) Row(
                        Modifier.padding(top = 10.dp).clip(RoundedCornerShape(50))
                            .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.18f))
                            .pressClickable({
                                val mixed = randomPool.shuffled()
                                scope.launch { connection?.playQueue(MusicRadioQueue("Random", mixed, mixed.first().id)) }
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            }, 0.94f)
                            .padding(start = 14.dp, end = 18.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(androidx.compose.material.icons.Icons.Filled.Shuffle, contentDescription = null,
                            tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Play something random", style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White)
                    }
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 22.dp, bottom = 76.dp)) {
            repeat(songs.size) { i ->
                val active = pager.currentPage == i
                val w by androidx.compose.animation.core.animateDpAsState(
                    if (active) 20.dp else 6.dp, OrisMotion.settle(), label = "dot",
                )
                Box(
                    Modifier.padding(horizontal = 2.dp).height(6.dp).width(w).clip(RoundedCornerShape(3.dp))
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = if (active) 0.95f else 0.35f)),
                )
            }
        }
    }
}

/** Small Oris mark: an orbit ring with a bright dot. */
@Composable
fun OrisLogo(modifier: Modifier = Modifier, tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    val ink = tint
    val warm = MaterialTheme.colorScheme.tertiary
    val hole = MaterialTheme.colorScheme.background
    androidx.compose.foundation.Canvas(modifier) {
        // Same drawing as the launcher icon: a record with its tone arm resting on it, all inside the ring.
        val k = size.minDimension / 64f
        fun p(x: Float, y: Float) = androidx.compose.ui.geometry.Offset((x - 22f) * k, (y - 22f) * k)
        val disc = p(54f, 54f)
        drawCircle(ink, radius = 25f * k, center = disc, style = androidx.compose.ui.graphics.drawscope.Stroke(3f * k))
        drawCircle(ink.copy(alpha = 0.45f), radius = 18f * k, center = disc, style = androidx.compose.ui.graphics.drawscope.Stroke(1.2f * k))
        drawCircle(warm, radius = 7f * k, center = disc)
        drawCircle(hole, radius = 1.8f * k, center = disc)
        val arm = androidx.compose.ui.graphics.Path().apply {
            moveTo(p(69f, 39f).x, p(69f, 39f).y); lineTo(p(62f, 44f).x, p(62f, 44f).y); lineTo(p(58.5f, 49f).x, p(58.5f, 49f).y)
        }
        drawPath(arm, ink, style = androidx.compose.ui.graphics.drawscope.Stroke(2.6f * k,
            cap = androidx.compose.ui.graphics.StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
        drawCircle(ink, radius = 3.5f * k, center = p(69f, 39f))
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.feedItems(
    page: HomePage,
    newAlbums: List<com.music.innertube.models.AlbumItem>,
    playerConnection: PlayerConnection?,
    onOpen: (DetailTarget) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    skipTitle: String? = null,
) {
    if (newAlbums.isNotEmpty() && !HomeSettings.minimal) item(key = "hero") { HeroPager(newAlbums, onOpen) }
    itemsIndexed(
        // The feed often has its own "New releases" row; the hero above already covers it.
        // The shelf Quick picks shows as a list is not repeated as cards.
        items = page.sections.filter { it.items.isNotEmpty() && it.title != skipTitle && !(!HomeSettings.minimal && newAlbums.isNotEmpty() && it.title.trim().equals("New releases", ignoreCase = true)) }.take(if (HomeSettings.minimal) 1 else Int.MAX_VALUE),
        key = { i, it -> "$i-${it.title}" },
    ) { sectionIndex, section ->
        val lively = HomeSettings.motion == com.orismusic.client.settings.HomeMotion.Lively
        Column(if (lively) Modifier.entrance(sectionIndex) else Modifier) {
            SectionHeader(title = section.title)
            val songs = MusicCandidates.select(section.items.filterIsInstance<SongItem>())
            com.orismusic.client.ui.components.OrbitRow(
                items = section.items.filter { it !is SongItem || it in songs },
                key = { "${section.title}-${it.id}" },
            ) { item, _, orbit ->
                when (item) {
                    is SongItem -> SongCard(
                        modifier = orbit,
                        song = item,
                        onClick = {
                            Timber.tag("OrisTap").w("SONG TAPPED ${item.title} conn=${playerConnection != null}")
                            playerConnection?.let { connection ->
                                scope.launch {
                                    connection.playQueue(MusicRadioQueue(section.title, songs, item.id))
                                }
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            }
                        },
                    )
                    else -> GenericCard(
                        modifier = orbit,
                        title = item.title,
                        thumbnail = item.thumbnail,
                        coverKey = item.toDetailTarget()?.let { coverKey(it) },
                        onClick = item.toDetailTarget()?.let { target -> { onOpen(target) } },
                    )
                }
            }
        }
    }
}

/** Big swipeable new-release cards: the cover drifts against the card, neighbours tilt and shrink. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun HeroPager(albums: List<com.music.innertube.models.AlbumItem>, onOpen: (DetailTarget) -> Unit) {
    val items = remember(albums) { albums.take(8) }
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { items.size })
    androidx.compose.runtime.LaunchedEffect(items.size) {
        while (true) {
            kotlinx.coroutines.delay(5000)
            if (!pager.isScrollInProgress && items.size > 1) {
                pager.animateScrollToPage((pager.currentPage + 1) % items.size)
            }
        }
    }
    Column {
        Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("New releases", style = MaterialTheme.typography.titleLarge)
        }
        androidx.compose.foundation.pager.HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(horizontal = 44.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.padding(top = 10.dp),
        ) { page ->
            val album = items[page]
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .graphicsLayer {
                        val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        val near = 1f - kotlin.math.abs(off).coerceIn(0f, 1f)
                        val sc = 0.86f + 0.14f * near
                        scaleX = sc; scaleY = sc
                        alpha = 0.55f + 0.45f * near
                        rotationY = off * -14f
                        cameraDistance = 14f * density
                    }
                    .clip(HomeSettings.corners.shape(24))
                    .pressClickable({ album.toDetailTarget()?.let(onOpen) }, 0.98f),
            ) {
                Artwork(
                    album.thumbnail,
                    Modifier.fillMaxSize().graphicsLayer {
                        val off = (pager.currentPage - page) + pager.currentPageOffsetFraction
                        scaleX = 1.25f; scaleY = 1.25f
                        translationX = off * size.width * 0.12f
                    },
                    RoundedCornerShape(0.dp), album.title, 900,
                )
                Box(
                    Modifier.fillMaxSize().background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            0.45f to androidx.compose.ui.graphics.Color.Transparent,
                            1f to androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.78f),
                        ),
                    ),
                )
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    Text("NEW", style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f))
                    Text(album.title, style = MaterialTheme.typography.headlineSmall,
                        color = androidx.compose.ui.graphics.Color.White, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val who = album.artists?.joinToString { it.name }.orEmpty()
                    if (who.isNotEmpty()) Text(who, style = MaterialTheme.typography.bodyMedium,
                        color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f), maxLines = 1,
                        overflow = TextOverflow.Ellipsis)
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(items.size) { i ->
                val active = pager.currentPage == i
                val w by androidx.compose.animation.core.animateDpAsState(
                    if (active) 22.dp else 6.dp,
                    OrisMotion.settle(), label = "dot",
                )
                Box(
                    Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(RoundedCornerShape(3.dp))
                        .background(if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHighest),
                )
            }
        }
    }
}

@Composable
private fun SongCard(
    song: SongItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier = modifier
            .width(150.dp)
            .pressClickable(onClick),
    ) {
        Artwork(song.thumbnail, Modifier.size(150.dp), HomeSettings.corners.shape(16), song.title)
        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
        Text(
            text = song.artists.joinToString { it.name },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GenericCard(
    modifier: Modifier = Modifier,
    title: String,
    thumbnail: String?,
    coverKey: String? = null,
    onClick: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.width(150.dp)
            .then(if (onClick != null) Modifier.pressClickable(onClick) else Modifier),
    ) {
        val artShown = androidx.compose.runtime.remember(thumbnail) { androidx.compose.runtime.mutableStateOf(com.orismusic.client.ui.components.LoadedCovers.has(thumbnail)) }
        Artwork(thumbnail, Modifier.sharedCover(if (artShown.value) coverKey else null).size(150.dp), HomeSettings.corners.shape(16), title, onLoaded = { artShown.value = true })
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp),
        )
    }
}

private class QuickResult(val picks: Pair<List<SongItem>, String>?)

/** Offline route: when the feed cannot load, the songs that are really on this phone are right here. */
@Composable
private fun SavedOfflineShelf(connection: PlayerConnection?) {
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    remember { com.orismusic.client.playback.OfflineAudio.load(appContext) }
    val saved by com.orismusic.client.playback.OfflineAudio.downloaded.collectAsState()
    val status by com.orismusic.client.playback.OfflineAudio.status.collectAsState()
    val ready = saved.filter { status[it.id] == com.orismusic.client.playback.OfflineStatus.READY }
    if (ready.isEmpty()) return
    Column {
        SectionHeader(title = "Saved for offline", subtitle = "These play without a connection")
        ready.take(5).forEachIndexed { index, song ->
            com.orismusic.client.ui.components.SongRow(
                title = song.title, subtitle = song.artist, thumbnail = song.thumbnail,
                onClick = {
                    connection?.playQueue(com.orismusic.client.playback.queues.ListQueue(
                        title = "Saved for offline", items = ready.map { it.toPlayableItem() }, startIndex = index))
                    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                },
            ) {
                Icon(Icons.Filled.Check, contentDescription = "Saved for offline", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
