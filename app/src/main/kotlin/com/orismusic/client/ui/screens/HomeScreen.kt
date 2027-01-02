/*
 * Oris Music home screen.
 *
 * Genuine Oris implementation: loads the real YouTube Music home feed through
 * the app's innertube engine and queues tapped songs through the app's own
 * playback layer.
 */
package com.orismusic.client.ui.screens

import com.orismusic.client.ui.glass.glassRoot
import com.orismusic.client.ui.launch.launchRise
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.layer.drawLayer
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
private val quickSnapshot = Snapshot<List<Any?>, QuickPicks?>()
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
    onLibrary: () -> Unit = {},
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp,
) {
    com.orismusic.client.ui.launch.ReportLaunchHomeComposed()
    var showDiagnostic by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (showDiagnostic) DiagnosticHistoryDialog { showDiagnostic = false }
    var refreshTick by remember { androidx.compose.runtime.mutableIntStateOf(feedGeneration) }
    var refreshing by remember { androidx.compose.runtime.mutableStateOf(false) }
    // Reload the feed when the phone comes back online, like a pull to refresh.
    val netContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val cm = netContext.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        var wasOffline = cm.activeNetwork == null
        val callback = object : android.net.ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) {
                if (wasOffline) {
                    wasOffline = false
                    feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration
                }
            }
            override fun onLost(network: android.net.Network) {
                if (cm.activeNetwork == null) wasOffline = true
            }
        }
        cm.registerDefaultNetworkCallback(callback)
        try { kotlinx.coroutines.awaitCancellation() } finally { cm.unregisterNetworkCallback(callback) }
    }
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
        // Signed in, this is the account's own release feed - albums from the artists he
        // follows, which is the only reason the "From your artists" row can be trusted.
        // Signed out there is no subscription feed, so the anonymous explore list stands in.
        val fresh = if (com.orismusic.client.settings.AccountSettings.signedIn) {
            YouTube.newReleaseAlbums().getOrNull().orEmpty()
                .ifEmpty { YouTube.explore().getOrNull()?.newReleaseAlbums.orEmpty() }
        } else {
            YouTube.explore().getOrNull()?.newReleaseAlbums.orEmpty()
        }
        if (fresh.isNotEmpty() && refreshTick == feedGeneration) { cachedAlbums = fresh; albumsGenerationLoaded = refreshTick; albumsSessionLoaded = session }
        value = fresh.ifEmpty { cachedAlbums }
    }
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = LibraryStore.get(context)
    val subscribedArtists by store.accountArtists.collectAsState()
    val history = store.history.collectAsState().value
    val liked = store.liked.collectAsState().value
    val counts = store.playCounts.collectAsState().value
    val taste = remember(history, liked, counts) { Taste.from(history, liked, counts) }
    val filterStore = DiscoveryFilterStore.get(context)
    val filters = filterStore.filters.collectAsState().value
    val dailyMixes by com.orismusic.client.data.mixes.DailyMixes.mixes.collectAsState()
    androidx.compose.runtime.LaunchedEffect(refreshTick) {
        com.orismusic.client.data.mixes.DailyMixes.get(context.applicationContext)
    }
    // A new song starting re-checks the mixes, so a day rollover rebuilds them;
    // a slow timer catches a rollover while nothing plays.
    val nowPlayingIndex = playerConnection?.currentMediaItemIndex?.collectAsState()?.value
    androidx.compose.runtime.LaunchedEffect(nowPlayingIndex) {
        if (nowPlayingIndex != null && nowPlayingIndex >= 0) {
            com.orismusic.client.data.mixes.DailyMixes.get(context.applicationContext)
        }
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(30 * 60_000L)
            com.orismusic.client.data.mixes.DailyMixes.get(context.applicationContext)
        }
    }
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
    val quickKey = listOf((feed as? HomeFeedState.Ready)?.page, refreshTick, filters, taste.artists, taste.mostPlayed.map { it.first.id }, feedSession())
    val quickResult by produceState<QuickResult?>(quickSnapshot.peek(quickKey)?.let { QuickResult(it) }, quickKey) {
        quickSnapshot.peek(quickKey)?.let { value = QuickResult(it); return@produceState }
        val page = (feed as? HomeFeedState.Ready)?.page
        if (page == null) { value = null; return@produceState }
        val picks = loadQuickPicks(page, filters, taste)
        value = QuickResult(picks)
        if (picks != null && refreshTick == feedGeneration) quickSnapshot.store(quickKey, picks)
    }
    val quickPicks = quickResult?.picks
    // The brutalist language is a page, not this feed. It gets its own screen and leaves every
    // other look exactly as it was.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        BrutalistHome(
            page = (feed as? HomeFeedState.Ready)?.page,
            quickPicks = quickPicks,
            connection = playerConnection,
            onOpen = onOpen,
            onSettings = onSettings,
            modifier = modifier,
        )
        return
    }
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
        chooseHero(heroOn, phase, feedSongs, quickResult != null, quickPicks?.songs, history)
    }
    val heroSongs = (hero as? HeroPick.Ready)?.songs.orEmpty()
    entranceSeen.enter(feedSession())
    var selectedChip by remember { androidx.compose.runtime.mutableStateOf<HomePage.Chip?>(null) }
    val chipPage by produceState<HomePage?>(null, selectedChip, refreshTick) {
        value = null
        val chip = selectedChip ?: return@produceState
        // The chip's own page, not the home feed with its params: the id is the page.
        value = YouTube.home(
            params = chip.endpoint?.params,
            browseId = chip.endpoint?.browseId ?: "FEmusic_home",
        ).getOrNull()
    }
    androidx.activity.compose.BackHandler(selectedChip != null) { selectedChip = null }
    // Moods and genres come from the service's own list, behind a picker rather than a shuffled
    // row: he chooses the shelf, Home shows that shelf. No list, no chip.
    var moodPicker by remember { androidx.compose.runtime.mutableStateOf(false) }
    var selectedMood by remember { androidx.compose.runtime.mutableStateOf<com.music.innertube.pages.MoodAndGenres.Item?>(null) }
    val moods by produceState<List<com.music.innertube.pages.MoodAndGenres.Item>>(emptyList(), refreshTick) {
        if (value.isEmpty()) value = YouTube.explore().getOrNull()?.moodAndGenres.orEmpty()
    }
    val moodPage by produceState<HomePage?>(null, selectedMood, refreshTick) {
        value = null
        val mood = selectedMood ?: return@produceState
        // The chip's own page: its browse id with its own params. Sending those params to the
        // home feed is what made every shelf return the same songs.
        value = YouTube.moodShelf(mood.endpoint.browseId, mood.endpoint.params).getOrNull()
    }
    androidx.activity.compose.BackHandler(moodPicker) { moodPicker = false }
    androidx.activity.compose.BackHandler(selectedMood != null) { selectedMood = null }
    val surprise: () -> Unit = {
        val pool = (feedSongs + (history + liked).matchedForPlayback().map { it.asSongItem() }).distinctBy { it.id }
        val pick = pool.randomOrNull()
        val c = playerConnection
        if (pick != null && c != null) {
            scope.launch { c.playQueue(MusicRadioQueue("Surprise me", pool, pick.id)) }
            com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.components.LocalEntranceSeen provides entranceSeen) {
    // Home wears the cover it is given, in this order: what is playing now, then the last song
    // played, which is the cover the pill and the player are already wearing, then the first real
    // cover in the feed. The choice is held for the session: the feed arrives in stages, and a page
    // that repainted on every stage would walk through three colours while it loaded. It changes
    // only when the song changes.
    val playingArt = playerConnection?.currentMetadata?.collectAsState()?.value?.artworkUri?.toString()
    val lastPlayedArt = history.firstOrNull()?.thumbnail
    val feedArt = feedSongs.firstOrNull()?.thumbnail
    val chosenArt = playingArt ?: lastPlayedArt ?: feedArt
    var heldArt by remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    androidx.compose.runtime.LaunchedEffect(chosenArt, playingArt) {
        if (heldArt == null) heldArt = chosenArt
        else if (playingArt != null && playingArt != heldArt) heldArt = playingArt
    }
    val homeArt = heldArt ?: chosenArt
    val homeGlass = androidx.compose.runtime.remember { com.orismusic.client.ui.glass.GlassState() }
    // The Liquid Glass look needs a backdrop even at the top of Home, where the bar has not faded
    // in yet and recording used to be off: without this the pill had no body and no glass.
    val glassAlways = com.orismusic.client.ui.theme.LocalGlassLook.current
    // The pill and the dock are drawn outside this screen, so the glass they paint samples the
    // feed through this handle rather than through a second recording of its own.
    com.orismusic.client.ui.glass.PageGlass.current = homeGlass
    // Home wears what is playing: the same lifted page colour the player builds from the cover, so
    // the page and the player are one surface rather than two themes.
    val pageColor = com.orismusic.client.ui.player.skin.rememberContentPage(homeArt)
    // The two covers the top of the page is about to play, sampled for the corner wash.
    val glowCovers = quickPicks?.songs?.take(2)?.map { it.thumbnail }.orEmpty()
    val glowToneA = com.orismusic.client.ui.player.skin.rememberCoverTone(glowCovers.getOrNull(0), null)
    val glowToneB = com.orismusic.client.ui.player.skin.rememberCoverTone(glowCovers.getOrNull(1), null)
    val glowLeft = if (glowCovers.isNotEmpty()) glowToneA.dominant else pageColor
    // What the page is, said once at the top: the picks it actually has, not a slogan.
    val mastheadLine = quickPicks?.let { p ->
        val n = p.songs.size
        if (n > 0) (if (p.thin) "$n picks to start with" else "$n picks from your listening") else null
    } ?: "Your feed"
    val glowRight = if (glowCovers.size > 1) glowToneB.dominant else glowLeft
    // One ink for every card on the page, taken from the page the way the player takes it.
    val homeInk = com.orismusic.client.ui.player.skin.WashColour.inkFor(pageColor)
    Scaffold(
        modifier = modifier,
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
    ) { outerPadding ->
        // The recorded layer is the feed alone: the page colour, the song's tint and the bar stay outside it, so the frosted bar reads the list as it scrolls and never its own drawing.
        val barFade by androidx.compose.runtime.remember {
            androidx.compose.runtime.derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val titleShown by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { barFade > 0.5f } }
        // The page colour is already the cover's own, built the way the player builds it, so there
        // is no tint over the top: a second tint fading back to the theme's background was painting
        // the page black again from 420dp down.
        Box(Modifier.fillMaxSize()
                .background(pageColor)
                .padding(PaddingValues(start = outerPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), end = outerPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr), bottom = outerPadding.calculateBottomPadding()))) {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = { refreshing = true; feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration },
                modifier = Modifier.fillMaxSize(),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize()
                        // recording stops with the bar, so a long feed holds no stale snapshot
                        .glassRoot(homeGlass, isActive = { barFade > 0.01f || glassAlways }),
                    // The list has to clear the whole stack at the foot: the pill, the gap and the
                    // dock, plus the system bar. Without this the last row sits under the dock.
                    contentPadding = PaddingValues(
                        // The dock is not part of the scaffold's inset, so its height is added here:
                        // without it the last shelf sat under the dock and was cut in half.
                        // The dock plus a comfortable margin, so the last row can scroll clear of
                        // the bar instead of resting under its icons.
                        bottom = 24.dp + 104.dp + maxOf(bottomInset, com.orismusic.client.ui.LocalBottomInset.current),
                    ),
                    verticalArrangement = Arrangement.spacedBy((com.orismusic.client.settings.HomeSettings.density.gap / 2).dp),
                ) {
                    item(key = "bar") {
                        androidx.compose.foundation.layout.Column(Modifier.stableStatusBarsPadding()) {
                            Spacer(Modifier.height(EchoDims.AppBar))
                            HomeMasthead(mastheadLine)
                        }
                    }
                    // The moods are the tiles below, so there is no second row of them up here: one
                    // row, one way in. What stays is the way back out of a picked shelf, because a
                    // shelf replaces the feed and the back gesture was the only way home, and the
                    // surprise button, which is not a mood at all.
                    // Only a picked shelf needs this row, because it is the way back out. With nothing
                    // picked it was an empty band under the header with one mark floating in it, which
                    // read as a page that failed to load.
                    if (selectedMood != null) item(key = "chips") {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            EchoMoodButton("All", active = false) { selectedMood = null }
                            EchoSurpriseButton(surprise)
                        }
                    }
                    if (selectedMood == null && moods.isNotEmpty()) {
                        // Large tinted tiles, one per mood, so the moods read as places to go
                        // rather than as chips tucked beside the search bar.
                        item(key = "mood-tiles") {
                            Column(Modifier.animateItem()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.weight(1f)) { EchoTitle(title = "Moods & genres") }
                                    EchoSurpriseButton(surprise)
                                    Spacer(Modifier.width(12.dp))
                                }
                                // The row scrolls, so its edge fades instead of slicing a tile in half,
                                // and the trailing space lets the last tile come fully into view.
                                // Three whole tiles fill the width: the row never ends on a half tile,
                                // which is what a fade kept failing to hide.
                                // Three tiles and their two 12dp gutters fill the row exactly: the
                                // third tile ends on the 12dp trailing inset, the same as the
                                // leading one, and the fourth tile starts on the screen edge, so
                                // no sliver of it shows and nothing is left half cut.
                                // A row of small chips, the mood's own word and nothing else. The
                                // large tiles carried the service's artwork with its own type baked
                                // in, which is the thing he rejected twice: it is someone else's
                                // design sitting on his page.
                                androidx.compose.foundation.lazy.LazyRow(
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(moods.take(14).size) { index ->
                                        val mood = moods[index]
                                        EchoMoodChip(label = mood.title) { selectedMood = mood }
                                    }
                                }
                            }
                        }
                    }
                    if (selectedMood != null) {
                        val page = moodPage
                        when {
                            page == null -> item(key = "mood-loading") { HomeSkeleton() }
                            // A shelf that comes back with nothing used to leave a blank page under
                            // the chips, which reads as the app being broken rather than the shelf
                            // being empty. Say which it is and offer the retry.
                            page.sections.none { it.items.isNotEmpty() } -> item(key = "mood-empty") {
                                com.orismusic.client.ui.components.AsyncError(
                                    title = "This shelf came back empty",
                                    body = "Nothing arrived for it. Try again, or go back to the whole feed with the All chip.",
                                    onRetry = { feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration },
                                )
                            }
                            else -> feedItems(page, emptyList(), playerConnection, onOpen, scope, null, subscribedArtists.map { it.name }, ink = homeInk)
                        }
                        return@LazyColumn
                    }
                    if (selectedChip != null) {
                        val page = chipPage
                        when {
                            page == null -> item(key = "chip-loading") { HomeSkeleton() }
                            page.sections.none { it.items.isNotEmpty() } -> item(key = "chip-empty") {
                                com.orismusic.client.ui.components.AsyncError(
                                    title = "Nothing came back for this chip",
                                    body = "The chip opened but its page came back empty. Try again, or tap the chip once more to close it.",
                                    onRetry = { feedGeneration++; entranceSeen.clear(); refreshTick = feedGeneration },
                                )
                            }
                            else -> feedItems(page, emptyList(), playerConnection, onOpen, scope, null, subscribedArtists.map { it.name }, ink = homeInk)
                        }
                        return@LazyColumn
                    }
                    if (heroSongs.isNotEmpty()) item(key = "hero") {
                        // The card's menu was an empty lambda: a long press on the hero did nothing.
                        var heroPick by androidx.compose.runtime.remember {
                            androidx.compose.runtime.mutableStateOf<SongItem?>(null)
                        }
                        EchoHeroCarousel(
                            heroSongs, Modifier.animateItem(),
                            onPlay = { song ->
                                // Same rule as the mixes: a slow stream says it is starting, and
                                // only a real player error is called a failure.
                                val c = playerConnection
                                if (c == null) {
                                    android.widget.Toast.makeText(
                                        context, "The player is still starting", android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    scope.launch {
                                        c.playQueue(MusicRadioQueue("Picked for you", heroSongs, song.id))
                                        val p = c.player
                                        val began = System.nanoTime()
                                        var toldStarting = false
                                        while (System.nanoTime() - began < 20_000_000_000L) {
                                            val error = p.playerError
                                            val playing = p.isPlaying ||
                                                p.playbackState == androidx.media3.common.Player.STATE_BUFFERING ||
                                                p.playbackState == androidx.media3.common.Player.STATE_READY
                                            if (error != null && !playing) {
                                                android.widget.Toast.makeText(
                                                    context, "Could not start this song", android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                                break
                                            }
                                            if (playing) break
                                            if (!toldStarting) {
                                                android.widget.Toast.makeText(
                                                    context, "Starting", android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                                toldStarting = true
                                            }
                                            kotlinx.coroutines.delay(250)
                                        }
                                    }
                                }
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            },
                            onMenu = { heroPick = it },
                        )
                        heroPick?.let { song ->
                            com.orismusic.client.ui.components.SongActionsSheet(
                                title = song.title,
                                subtitle = song.artists.joinToString { it.name },
                                thumbnail = song.thumbnail,
                                actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                                    playerConnection?.let { c ->
                                        add(com.orismusic.client.ui.components.SongAction("Play next") {
                                            c.playNext(song.toMediaItem()); heroPick = null
                                        })
                                        add(com.orismusic.client.ui.components.SongAction("Add to queue") {
                                            c.addToQueue(song.toMediaItem()); heroPick = null
                                        })
                                    }
                                    add(com.orismusic.client.ui.components.SongAction("Start radio") {
                                        playerConnection?.let { c ->
                                            scope.launch { c.playQueue(MusicRadioQueue("Picked for you", heroSongs, song.id)) }
                                        }
                                        heroPick = null
                                    })
                                    add(com.orismusic.client.ui.components.SongAction("Hide song") {
                                        filterStore.hide(FilteredSong(song.id, song.title, song.artists.joinToString { it.name }))
                                        heroPick = null
                                    })
                                },
                                onDismiss = { heroPick = null },
                            )
                        }
                    }
                    when (val state = feed) {
                        HomeFeedState.Loading -> item(key = "loading") { HomeSkeleton() }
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
                            if (dailyMixes.isNotEmpty()) item(key = "daily-mixes") {
                                HomeMixShelf(dailyMixes, playerConnection, Modifier.animateItem())
                            }
                            quickPicks?.let { picks ->
                                item(key = "quick-picks") {
                                    QuickPicksSection(
                                        picks.songs, playerConnection, scope,
                                        onHide = { s -> filterStore.hide(FilteredSong(s.id, s.title, s.artists.joinToString { it.name })) },
                                        onDislike = { s -> filterStore.dislike(FilteredSong(s.id, s.title, s.artists.joinToString { it.name })) },
                                        onBlockArtist = { name -> filterStore.blockArtist(name) },
                                        modifier = Modifier.animateItem(),
                                        thin = picks.thin,
                                        pageColor = pageColor,
                                    )
                                }
                            }
                        }
                    }
                    // Whatever Quick picks is showing above must not come back below it.
                    listeningShelves(
                        history, taste, shelves, playerConnection, onOpen, scope,
                        alreadyShown = quickPicks?.songs?.map { it.id }?.toSet() ?: emptySet(),
                        // The shelves' card words take the page's ink, the same one the player
                        // takes from its page: on this warm page the theme's ink read as grey.
                        ink = homeInk,
                    )
                    (feed as? HomeFeedState.Ready)?.takeIf { HomeSettings.youtube }?.let { state ->
                        feedItems(state.page, newAlbums, playerConnection, onOpen, scope, quickPicks?.consumedShelf, subscribedArtists.map { it.name }, ink = homeInk)
                    }
                    // Community playlists used to close the page, under every other section, where
                    // nothing ever reached them. A shelf that only exists to be scrolled past makes
                    // the page longer for nothing.
                }
            }
            if (moodPicker && moods.isNotEmpty()) {
                MoodPickerSheet(
                    moods = moods,
                    onPick = { mood -> moodPicker = false; selectedChip = null; selectedMood = mood },
                    onDismiss = { moodPicker = false },
                )
            }
            // The logo stays pinned. The feed frosts under it as it scrolls, the way the stronger blur grows from the bar's lower edge.
            val barMask = androidx.compose.runtime.remember {
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    0f to androidx.compose.ui.graphics.Color.Black,
                    0.66f to androidx.compose.ui.graphics.Color.Black,
                    1f to androidx.compose.ui.graphics.Color.Transparent,
                )
            }
            // The top of the page wears the colour of what it is about to play: the first two
            // quick picks tint the two top corners, and the wash fades out as the feed scrolls
            // under the bar. Ported from Mochy's HomeTopGlow (see HomeGlow.kt).
            HomeTopGlow(
                left = glowLeft,
                right = glowRight,
                depth = 150.dp,
                visibility = { 1f - barFade.coerceIn(0f, 1f) },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(190.dp),
            )
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                if (barFade > 0.01f) {
                    Box(Modifier.matchParentSize().graphicsLayer { alpha = barFade }) {
                        com.orismusic.client.ui.glass.GlassPillBackground(
                            state = homeGlass,
                            blurRadius = { 50f * barFade },
                            // In the glass look the bar must not sit on an opaque page colour: the
                            // foundation is what the blur is drawn over, and a solid one there turns
                            // glass back into a painted bar. A thin tint keeps the words readable
                            // while the covers still frost as they pass underneath.
                            foundationColor = if (glassAlways) pageColor.copy(alpha = 0.20f) else pageColor,
                            mask = barMask,
                            progressive = if (android.os.Build.VERSION.SDK_INT >= 33) com.orismusic.client.ui.glass.BlurDirection.BottomToTop else null,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    // The bar's own backing: opaque at the top, still opaque most of the way down,
                    // then a short tail into the feed. At 0.55 a scrolled shelf read straight
                    // through the header, so "Home" sat on top of the shelf title behind it.
                    Box(Modifier.matchParentSize().drawBehind {
                        drawRect(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                0f to pageColor,
                                0.84f to pageColor,
                                1f to androidx.compose.ui.graphics.Color.Transparent,
                            ),
                            // The same backing thins out under the glass look, so the bar is a
                            // surface with something behind it instead of a lid on the page.
                            alpha = barFade * (if (glassAlways) 0.30f else 1f),
                        )
                    })
                }
                EchoTopBar(
                    onSettings = onSettings,
                    onLogoLongPress = { showDiagnostic = true },
                    titleShown = titleShown,
                    onProfile = { ProfileLaunch.pending = true; onSettings() },
                    // The page names itself: a mood or a chip replaces the feed, so the bar carries
                    // that name instead of calling every one of them Home.
                    title = selectedMood?.title ?: selectedChip?.title ?: "Home",
                    modifier = Modifier.launchRise(0),
                )
            }
        }
    }
    }
}

@Composable
private fun HomeSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) {
            Column {
                Box(Modifier.padding(horizontal = 12.dp, vertical = 12.dp).width(150.dp).height(22.dp).clip(RoundedCornerShape(8.dp)).shimmer())
                Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(24.dp)) { repeat(3) { SkeletonCard(EchoDims.Grid) } }
            }
        }
    }
}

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

/** Set by Home's shortcut row, read once by the library when it opens: the key is one of the
 *  library's own shortcut ids ("@liked", "@downloads", "@local", "@replay"). */
object HomeShortcuts {
    var pending: String? = null
}

/** One mood, as a chip: an outline, the word, the page's ink. No artwork, no borrowed type. */
@Composable
private fun EchoMoodChip(label: String, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    androidx.compose.foundation.layout.Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .border(1.dp, ink.copy(alpha = 0.22f), RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = ink,
            maxLines = 1,
        )
    }
}

/**
 * The mood and genre controls in the chips row. Echo draws these as its own control, not as a
 * chip: a rounded rectangle with 6dp corners on the container colour, which is a step quieter than
 * the chips' containerHigh (Echo, ui/screens/MoodAndGenresScreen.kt, MoodAndGenresButton). Echo's
 * own measure is 48dp tall, but it draws them as a grid of equal tiles with 6dp gutters, where the
 * height is the whole cell; in our single row beside 32dp pills the same 48dp reads as a fat box.
 * So the shape and the quieter fill keep the distinction and the height does not: 36dp, 10dp of
 * side padding and the label one step down, which sits beside a chip instead of towering over it.
 */
@Composable
private fun EchoMoodButton(label: String, active: Boolean, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.CenterStart,
        modifier = Modifier
            .height(36.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
            .background(if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.surfaceContainer)
            .pressClickable(onClick, 0.97f)
            .padding(horizontal = 10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

/**
 * The artwork each mood already has, fetched once per mood and kept for the session.
 *
 * A mood tile used to be a tinted rectangle with the word in it, which is a generated card, not a
 * place: the service's own shelves carry a picture for every mood, so the tile shows that picture.
 * One browse per mood, cached by id, and the mood's own stripe colour stands in until it arrives
 * or if it never does.
 */
private val moodArt = mutableMapOf<String, String?>()

/** One mood as a picture of itself, with its name at the foot: a place on the page, not a chip. */
@androidx.compose.runtime.Composable
internal fun EchoMoodTile(
    label: String,
    stripe: Long,
    browseId: String,
    params: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.width(152.dp).height(104.dp),
) {
    // Keyed by the shelf and not by the id alone: every mood shares one browse id and differs by
    // its params, so an id-only cache gave every tile the same picture.
    val key = browseId + '|' + params.orEmpty()
    var art by remember(key) { androidx.compose.runtime.mutableStateOf(moodArt[key]) }
    androidx.compose.runtime.LaunchedEffect(key) {
        if (moodArt.containsKey(key)) return@LaunchedEffect
        val page = YouTube.moodShelf(browseId, params).getOrNull()
        // The shelf's sections carry no picture of their own, so the tile takes the first cover
        // that is actually in the shelf: a real sleeve from the mood, not a made-up card.
        val picture = page?.sections?.firstNotNullOfOrNull { section ->
            section.items.firstNotNullOfOrNull { item -> item.thumbnail?.takeIf { it.isNotBlank() } }
        } ?: page?.sections?.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail
        moodArt[key] = picture
        art = picture
    }
    val fill = androidx.compose.ui.graphics.Color(stripe.toInt())
    Box(
        modifier
            .background(fill)
            .pressClickable(onClick, 0.96f),
    ) {
        val picture = art
        if (!picture.isNullOrBlank()) {
            AsyncImage(
                model = picture,
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        // The name sits in the picture's own foot, on its own shade, so a bright cover and a dark
        // one both carry the words without a panel behind them.
        Box(
            // A deeper shade at the foot: a pale cover swallowed the name at 0.62.
            Modifier.fillMaxWidth().align(Alignment.BottomCenter).height(58.dp).background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(
                        androidx.compose.ui.graphics.Color.Transparent,
                        androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.86f),
                    ),
                ),
            ),
        )
        Text(
            label,
            color = androidx.compose.ui.graphics.Color.White,
            fontSize = 15.sp,
            lineHeight = 18.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            letterSpacing = (-0.2).sp,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        )
    }
}

/** The full list the service gives us, in one sheet. Nothing invented: no list, no sheet. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun MoodPickerSheet(
    moods: List<com.music.innertube.pages.MoodAndGenres.Item>,
    onPick: (com.music.innertube.pages.MoodAndGenres.Item) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = com.orismusic.client.ui.theme.OrisShapes.Sheet,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Text("Moods & genres", style = MaterialTheme.typography.titleMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            Text(
                "Pick a shelf and Home shows it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            androidx.compose.foundation.layout.FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                moods.forEach { mood ->
                    androidx.compose.material3.Surface(
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
                        color = androidx.compose.ui.graphics.Color(mood.stripeColor or 0xFF000000L).copy(alpha = 0.24f),
                        modifier = Modifier.clickable { onPick(mood) },
                    ) {
                        Text(
                            mood.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.feedItems(
    page: HomePage,
    newAlbums: List<com.music.innertube.models.AlbumItem>,
    playerConnection: PlayerConnection?,
    onOpen: (DetailTarget) -> Unit,
    scope: kotlinx.coroutines.CoroutineScope,
    skipTitle: String? = null,
    subscribedArtists: List<String> = emptyList(),
    // The page's ink: Home's page is the cover's own colour, and the theme's ink on it reads as
    // grey next to the cards above. Every card this list emits takes it.
    ink: androidx.compose.ui.graphics.Color? = null,
) {
    // Albums from the artists he follows, taken from the release feed already in hand: no extra
    // fetch, and no row at all when none of them are in it. Year is all the feed knows, so the row
    // shows no date of any kind.
    val fromMine = if (subscribedArtists.isEmpty()) emptyList() else newAlbums.filter { album ->
        album.artists?.any { a -> subscribedArtists.any { it.equals(a.name, ignoreCase = true) } } == true
    }
    if (fromMine.isNotEmpty() && !HomeSettings.minimal) item(key = "from-artists") {
        Column(Modifier.animateItem()) {
            EchoTitle(title = "From your artists")
            LazyRow {
                items(fromMine, key = { "fa-${it.browseId}" }) { album ->
                    EchoGridItem(
                        title = album.title,
                        subtitle = album.artists?.joinToString { it.name }.orEmpty(),
                        thumbnail = album.thumbnail,
                        thumbModifier = Modifier.sharedCover(album.toDetailTarget()?.let { coverKey(it) }),
                        onClick = { album.toDetailTarget()?.let(onOpen) },
                        ink = ink,
                    )
                }
            }
        }
    }
    if (newAlbums.isNotEmpty() && !HomeSettings.minimal) item(key = "new-releases") {
        Column(Modifier.animateItem()) {
            EchoTitle(title = "New releases")
            LazyRow {
                items(newAlbums, key = { "nr-${it.browseId}" }) { album ->
                    EchoGridItem(
                        title = album.title,
                        subtitle = album.artists?.joinToString { it.name }.orEmpty(),
                        thumbnail = album.thumbnail,
                        thumbModifier = Modifier.sharedCover(album.toDetailTarget()?.let { coverKey(it) }),
                        onClick = { album.toDetailTarget()?.let(onOpen) },
                        ink = ink,
                    )
                }
            }
        }
    }
    itemsIndexed(
        items = page.sections.filter { it.items.isNotEmpty() && it.title != skipTitle && !(!HomeSettings.minimal && newAlbums.isNotEmpty() && it.title.trim().equals("New releases", ignoreCase = true)) }.take(if (HomeSettings.minimal) 1 else Int.MAX_VALUE),
        key = { i, it -> "$i-${it.title}" },
    ) { sectionIndex, section ->
        Column(Modifier.animateItem().entrance(sectionIndex)) {
            val songs = MusicCandidates.select(section.items.filterIsInstance<SongItem>())
            val play: (SongItem) -> Unit = { item ->
                playerConnection?.let { connection ->
                    scope.launch { connection.playQueue(MusicRadioQueue(section.title, songs, item.id)) }
                    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                }
            }
            EchoTitle(
                title = section.title,
                subtitle = section.label,
                onPlayAll = songs.firstOrNull()?.let { first -> { play(first) } },
            )
            LazyRow {
                // The first shelf is the page's lead: big cards with room for a two line title.
                // Everything below it stays a grid, so the lead reads as a different kind of row.
                val lead = sectionIndex == 0
                items(section.items.filter { it !is SongItem || it in songs }, key = { "${section.title}-${it.id}" }) { item ->
                    when (item) {
                        is SongItem -> if (lead) EchoBigCard(
                            title = item.title, subtitle = item.artists.joinToString { it.name },
                            thumbnail = item.thumbnail, onClick = { play(item) }, ink = ink,
                        ) else EchoGridItem(
                            title = item.title, subtitle = item.artists.joinToString { it.name },
                            thumbnail = item.thumbnail, onClick = { play(item) }, ink = ink,
                        )
                        else -> if (lead) EchoBigCard(
                            title = item.title, subtitle = null, thumbnail = item.thumbnail,
                            circle = item is com.music.innertube.models.ArtistItem,
                            thumbModifier = Modifier.sharedCover(item.toDetailTarget()?.let { coverKey(it) }),
                            onClick = { item.toDetailTarget()?.let(onOpen) }, ink = ink,
                        ) else EchoGridItem(
                            title = item.title, subtitle = null, thumbnail = item.thumbnail,
                            circle = item is com.music.innertube.models.ArtistItem,
                            thumbModifier = Modifier.sharedCover(item.toDetailTarget()?.let { coverKey(it) }),
                            onClick = { item.toDetailTarget()?.let(onOpen) }, ink = ink,
                        )
                    }
                }
            }
        }
    }
}

private class QuickResult(val picks: QuickPicks?)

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
                Icon(com.orismusic.client.ui.theme.OrisIcons.Check, contentDescription = "Saved for offline", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
