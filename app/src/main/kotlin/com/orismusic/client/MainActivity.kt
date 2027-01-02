package com.orismusic.client

import com.orismusic.client.ui.theme.OrisMotion
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import com.orismusic.client.ui.screens.SearchScreen
import androidx.compose.runtime.saveable.rememberSaveable
import com.orismusic.client.ui.navigation.NavigationState
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import com.orismusic.client.ui.theme.CoverVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.orismusic.client.ui.utils.stableNavigationBars
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.orismusic.client.ui.utils.handOffToLaunchIntro
import com.orismusic.client.ui.utils.stableNavigationBarsPadding
import com.orismusic.client.ui.utils.stableStatusBars
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import com.orismusic.client.ui.components.DockScrim
import com.orismusic.client.ui.components.backdropSource
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.orismusic.client.ui.screens.applyTo
import com.orismusic.client.playback.OrisMediaService
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.ui.player.MiniPlayer
import com.orismusic.client.ui.player.NowPlayingScreen
import kotlinx.coroutines.flow.collectLatest
import com.orismusic.client.ui.screens.HomeScreen
import com.orismusic.client.ui.screens.QueueScreen
import com.orismusic.client.ui.theme.OrisTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

private enum class MainTab(val label: String) {
    Home("Home"),
    Search("Search"),
    Library("Library"),
    Replay("Replay"),
    Queue("Queue"),
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var database: com.orismusic.client.di.MusicDatabase

    // Compose state so screens see the connection as soon as the service binds.
    private val connectionState = mutableStateOf<PlayerConnection?>(null)
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is OrisMediaService.MusicBinder) {
                try {
                    connectTo(service)
                    Timber.d("PlayerConnection created successfully")
                } catch (e: Exception) {
                    Timber.e(e, "Failed to create PlayerConnection")
                    lifecycleScope.launch {
                        delay(500)
                        try {
                            connectTo(service)
                        } catch (e2: Exception) {
                            Timber.e(e2, "Failed to create PlayerConnection on retry")
                        }
                    }
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            connectionState.value?.dispose()
            connectionState.value = null
        }
    }

    private fun connectTo(binder: OrisMediaService.MusicBinder) {
        val previous = connectionState.value
        connectionState.value = PlayerConnection(this, binder, database, lifecycleScope).also { connection ->
            lifecycleScope.launch {
                connection.isPlayerInitialized.collect { /* player ready; playback starts from user taps */ }
            }
        }
        previous?.dispose()
    }

    private val notificationPermission =
        registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }

    private fun runningOnEmulator(): Boolean =
        Build.FINGERPRINT.startsWith("generic") || Build.FINGERPRINT.contains("emulator") ||
            Build.HARDWARE.contains("goldfish") || Build.HARDWARE.contains("ranchu") || Build.MODEL.contains("sdk_gphone")

    private fun shouldWelcome(): Boolean {
        val prefs = getSharedPreferences("oris_first_run", MODE_PRIVATE)
        if (prefs.getBoolean("welcomed", false)) return false
        // Automated emulator checks would be blocked by the dialog; a debug extra can still show it.
        return intent?.getBooleanExtra("oris_show_welcome", false) == true || !runningOnEmulator()
    }

    /** A fresh launch from the launcher plays the launch intro (ui/launch/LaunchIntro.kt). */
    private var introPlays = false

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        com.orismusic.client.playback.LinkIntake.offer(linkText(intent))
    }

    /** The text a link arrives as: the address itself, or the shared text around it. */
    private fun linkText(intent: android.content.Intent?): String? = when (intent?.action) {
        android.content.Intent.ACTION_VIEW -> intent.dataString
        android.content.Intent.ACTION_SEND -> intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
        else -> null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().handOffToLaunchIntro { introPlays }
        super.onCreate(savedInstanceState)
        // A link that opened the app: the song is taken out here and played once the player is up.
        com.orismusic.client.playback.LinkIntake.offer(linkText(intent))
        introPlays = savedInstanceState == null && intent?.action == android.content.Intent.ACTION_MAIN
        if (introPlays) com.orismusic.client.ui.launch.LaunchGate.begin() else com.orismusic.client.ui.launch.LaunchGate.skip()
        com.orismusic.client.ui.navigation.PlayerLaunch.activityRecreated = savedInstanceState != null
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        com.orismusic.client.settings.AppearanceSettings.init(this)
        // The customization's numbers, before the first screen asks for them.
        com.orismusic.client.settings.CustomSettings.load(this)
        com.orismusic.client.settings.CustomPresets.load(this)
        com.orismusic.client.settings.AppIcons.migrate(this)

        // player notification (and background survival) never depends on a dialog shown once.
        // Android itself limits how often the system dialog can appear. The first-run welcome
        // explains it and asks instead, so skip while that shows.
        if (!shouldWelcome() && Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)

        setContent {
            OrisTheme {
                var showWelcome by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(shouldWelcome()) }
                if (showWelcome) {
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { },
                        title = { androidx.compose.material3.Text("Welcome to Oris") },
                        text = {
                            androidx.compose.material3.Text(
                                "Search any song and tap it to play. Open the player and tap Lyrics for synced words. " +
                                    "Make it yours in Settings: app icon, colours, lyrics sources. " +
                                    "Everything you like or play stays on this phone.\n\nNext, Android will ask to show the playback controls in your notifications.",
                            )
                        },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = {
                                getSharedPreferences("oris_first_run", MODE_PRIVATE).edit().putBoolean("welcomed", true).apply()
                                showWelcome = false
                                if (Build.VERSION.SDK_INT >= 33 &&
                                    checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
                                ) notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            }) { androidx.compose.material3.Text("Got it") }
                        },
                    )
                }
                var navigation by rememberSaveable { mutableStateOf(NavigationState()) }
                // Debug source set only: the release build compiles a stub that always answers
                // false, so no launch-by-extra path exists in the APK he installs.
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    if (debugWantsPlayerOpen(intent)) navigation = navigation.openPlayer()
                }
                val connection = connectionState.value
                // A shared or opened link plays as soon as there is a player to play it on.
                val linkPending by com.orismusic.client.playback.LinkIntake.pending.collectAsState()
                androidx.compose.runtime.LaunchedEffect(connection, linkPending) {
                    val id = linkPending ?: return@LaunchedEffect
                    val ready = connection ?: return@LaunchedEffect
                    com.orismusic.client.playback.LinkIntake.take()
                    val info = com.music.innertube.YouTube.getMediaInfo(id).getOrNull()
                    val song = com.music.innertube.models.SongItem(
                        id = id,
                        title = info?.title?.takeIf { it.isNotBlank() } ?: "YouTube song",
                        artists = listOf(
                            com.music.innertube.models.Artist(info?.author.orEmpty(), info?.authorId),
                        ),
                        thumbnail = "https://i.ytimg.com/vi/$id/hqdefault.jpg",
                    )
                    ready.playQueue(
                        com.orismusic.client.playback.queues.MusicRadioQueue(song.title, listOf(song), song.id),
                    )
                    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                }
                val artUrl = connection?.currentMetadata?.collectAsState()?.value?.artworkUri?.toString()
                androidx.compose.runtime.LaunchedEffect(artUrl) {
                    if (artUrl != null) com.orismusic.client.settings.ArtAccent.url = artUrl
                }
                val hideBar = com.orismusic.client.settings.AppearanceSettings.hideStatusBar
                // Clock and nav icons follow the app theme: dark glyphs on the paper theme.
                val appDark = when (com.orismusic.client.settings.AppearanceSettings.themeMode) {
                    com.orismusic.client.settings.ThemeMode.Light -> false
                    com.orismusic.client.settings.ThemeMode.Dark -> true
                    com.orismusic.client.settings.ThemeMode.System ->
                        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                            android.content.res.Configuration.UI_MODE_NIGHT_YES
                }
                val heroUnderBars = com.orismusic.client.ui.screens.HeroBars.over
                androidx.compose.runtime.SideEffect {
                    val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                    bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    bars.isAppearanceLightStatusBars = !appDark && !heroUnderBars
                    bars.isAppearanceLightNavigationBars = !appDark
                    val playerUp = navigation.playerOpen
                    val hideStatus = hideBar || (playerUp && !com.orismusic.client.settings.PlayerSettings.playerStatusBar)
                    if (hideStatus) bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    else bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    if (playerUp && !com.orismusic.client.settings.PlayerSettings.playerNavBar) bars.hide(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
                    else bars.show(androidx.core.view.WindowInsetsCompat.Type.navigationBars())
                }
                val openScope = androidx.compose.runtime.rememberCoroutineScope()
                com.orismusic.client.ui.navigation.PlayerLaunch.request = { navigation = navigation.openPlayer() }
                var settingsOpen by rememberSaveable { mutableStateOf(false) }
                var detail by rememberSaveable { mutableStateOf<com.orismusic.client.ui.screens.DetailTarget?>(null) }
                var detailBack by rememberSaveable { mutableStateOf<com.orismusic.client.ui.screens.DetailTarget?>(null) }
                val tabState = rememberSaveableStateHolder()
                val selectedTab = navigation.currentTab
                val showPlayer = navigation.playerOpen
                androidx.compose.runtime.LaunchedEffect(connection) {
                    com.orismusic.client.settings.PlaybackPreferences(this@MainActivity).applyTo(connection)
                }
                // Back from a tab closes with the system's own held-back preview, the way every
                // current app does: hold the edge and the page shrinks and rounds under your
                // finger. The player keeps the plain handler, because it closes with its own
                // sheet, which is a gesture it already owns.
                val tabBackPredictive = navigation.tabs.size > 1 && !navigation.playerOpen
                BackHandler(enabled = navigation.canGoBack && !tabBackPredictive) {
                    navigation = navigation.back()
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    com.orismusic.client.ui.components.PredictiveBackLayer(
                        enabled = tabBackPredictive,
                        onBack = { navigation = navigation.back() },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        var navCollapsed by remember { mutableStateOf(false) }
                        val navScroll = remember {
                            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                private var travel = 0f
                                override fun onPreScroll(
                                    available: androidx.compose.ui.geometry.Offset,
                                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                                ): androidx.compose.ui.geometry.Offset {
                                    if (available.y * travel < 0f) travel = 0f
                                    travel += available.y
                                    if (travel < -140f) navCollapsed = true
                                    else if (travel > 60f) navCollapsed = false
                                    return androidx.compose.ui.geometry.Offset.Zero
                                }
                            }
                        }
                        var morphVelocity by remember { androidx.compose.runtime.mutableStateOf(0f) }
                        // Set when a gesture grabs the sheet while a close is animating:
                        // the grab itself is the changed mind, so releasing it reopens
                        // unless the finger clearly throws the sheet back down.
                        var grabbedMidClose by remember { mutableStateOf(false) }
                        val morph = remember { androidx.compose.animation.core.Animatable(0f) }
                        val sheetWindow = remember { SheetWindow() }
                        var miniRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                        var miniCover by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                        var flyOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
                        var playerArtReady by remember { mutableStateOf<String?>(null) }
                        var playerCoverShown by remember { mutableStateOf(true) }
                        var playerCover by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
                        val dragScope = androidx.compose.runtime.rememberCoroutineScope()
                        // One progress value owns the sheet: open, reverse, drag and settle all
                        // move the same fullscreen slide, so no handoff can jump. Navigation
                        // state owns the intent; this effect is the animator of record.
                        androidx.compose.runtime.LaunchedEffect(showPlayer) {
                            if (showPlayer) {
                                morph.animateTo(1f, OrisMotion.playerOpen())
                            } else if (morph.value > 0.005f) {
                                val iv = morphVelocity
                                morphVelocity = 0f
                                morph.animateTo(0f, OrisMotion.playerClose(), initialVelocity = iv)
                            }
                        }
                        // A pull that is let go or cancelled just above the mini player can leave the sheet
                        // parked a hair open, which shows as an empty pill over Home. If it sits there
                        // with the player closed, settle it shut.
                        androidx.compose.runtime.LaunchedEffect(Unit) {
                            androidx.compose.runtime.snapshotFlow { morph.value to navigation.playerOpen }
                                .collectLatest { (value, open) ->
                                    if (!open && value > 0.005f && value < 0.05f) {
                                        kotlinx.coroutines.delay(350)
                                        if (!morph.isRunning) dragScope.launch { morph.animateTo(0f, OrisMotion.playerClose()) }
                                    }
                                }
                        }
                        val backdrop = com.orismusic.client.ui.components.rememberBackdrop()
                        val launchIntro = com.orismusic.client.ui.launch.rememberLaunchIntroState(introPlays)
                        androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.launch.LocalLaunchIntro provides launchIntro) {
                        androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.components.LocalBackdrop provides backdrop) {
                        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                        Scaffold(
                            modifier = Modifier.fillMaxSize().nestedScroll(navScroll),
                            contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
                            bottomBar = {
                                // One dock cluster while a track is loaded: the mini player and
                                // the nav share a single tinted body with aligned edges, so the
                                // bottom of the screen reads as one element, not two stray pills.
                                // Scrolling tucks the nav row away; the mini player stays put.
                                val dockMeta = connection?.currentMetadata?.collectAsState()?.value
                                val dockTint = com.orismusic.client.ui.components.rememberArtworkColor(dockMeta?.artworkUri?.toString())
                                val dockPlaying = connection?.isPlaying?.collectAsState()?.value == true
                                val dockScheme = MaterialTheme.colorScheme
                                val clusterBody by androidx.compose.animation.animateColorAsState(
                                    dockTint?.let { androidx.compose.ui.graphics.lerp(dockScheme.surfaceContainerHigh, it, if (dockPlaying) 0.40f else 0.26f) }
                                        ?: dockScheme.surfaceContainerHigh,
                                    OrisMotion.slow(), label = "cluster body",
                                )
                                val navSelect: (MainTab) -> Unit = { tab ->
                                    detail = null; detailBack = null; navCollapsed = false
                                    navigation = navigation.select(tab.ordinal)
                                }
                                val conn = connection
                                if (conn != null && dockMeta != null) {
                                    val navHidden = navCollapsed && com.orismusic.client.settings.NavSettings.hideOnScroll
                                    // The nav row carries the system bar inset; once it tucks away the mini player must keep it.
                                    val systemBottom = androidx.compose.foundation.layout.WindowInsets.stableNavigationBars
                                        .asPaddingValues().calculateBottomPadding()
                                    val keepInset by androidx.compose.animation.core.animateDpAsState(
                                        if (navHidden) systemBottom else 0.dp, OrisMotion.soft(), label = "dock inset",
                                    )
                                    Box(
                                        Modifier.fillMaxWidth().then(
                                            // In the second language the two bands are one sheet of
                                            // paper: painted on the full-width box, behind both, so
                                            // nothing from the list shows at the edges either. The
                                            // bands inside the column keep their own 12dp inset.
                                            if (com.orismusic.client.settings.AppearanceSettings.brutalist)
                                                Modifier.background(androidx.compose.ui.graphics.Color(0xFFF7F4EE))
                                            else Modifier,
                                        ),
                                        contentAlignment = androidx.compose.ui.Alignment.Center,
                                    ) {
                                        Column(
                                            Modifier.widthIn(max = 480.dp).fillMaxWidth()
                                                // 12dp from the screen edges: the pill and the dock share one
                                                // inset. The cap is 480dp so it never eats that inset on a phone.
                                                .padding(horizontal = 12.dp)
                                                .padding(bottom = keepInset.coerceAtLeast(0.dp)),
                                        ) {
                                            Box(
                                                Modifier
                                                    .padding(bottom = 10.dp)
                                                    .onGloballyPositioned { if (morph.value < 0.01f) miniRect = it.boundsInRoot() }
                                                    // Out of the way early: the flying cover takes over from the
                                                    // sleeve on the first frames, and a bar still at half strength
                                                    // would sit on top of it.
                                                    .graphicsLayer { alpha = ((0.16f - morph.value) / 0.16f).coerceIn(0f, 1f) },
                                            ) {
                                                MiniPlayer(
                                                    connection = conn,
                                                    onExpand = { navigation = navigation.openPlayer() },
                                                    onCoverBounds = { if (morph.value < 0.01f) miniCover = it },
                                                    wide = true,
                                                    docked = !navHidden,
                                                    onSignIn = {
                                                        com.orismusic.client.ui.screens.ProfileLaunch.pending = true
                                                        settingsOpen = true
                                                    },
                                                )
                                            }
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = !navHidden,
                                                enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(560, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(480, delayMillis = 80)),
                                                exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(620, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f))) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(420)),
                                            ) {
                                                Box(Modifier.graphicsLayer {
                                                    translationY = morph.value * 70.dp.toPx()
                                                    alpha = (1f - morph.value * 2.2f).coerceIn(0f, 1f)
                                                }) {
                                                    FloatingNav(
                                                        selected = selectedTab,
                                                        collapsed = false,
                                                        tint = dockTint,
                                                        onSelect = navSelect,
                                                        wide = true,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                        // 12dp from the screen edges: the pill and the dock share one inset.
                                        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 12.dp)) {
                                            conn?.let {
                                                Box(
                                                    Modifier
                                                        .padding(bottom = 10.dp)
                                                        .onGloballyPositioned { if (morph.value < 0.01f) miniRect = it.boundsInRoot() }
                                                        // Out of the way early: the flying cover takes over from the
                                                    // sleeve on the first frames, and a bar still at half strength
                                                    // would sit on top of it.
                                                    .graphicsLayer { alpha = ((0.16f - morph.value) / 0.16f).coerceIn(0f, 1f) },
                                                ) {
                                                    MiniPlayer(
                                                        connection = it,
                                                        onExpand = { navigation = navigation.openPlayer() },
                                                        onCoverBounds = { if (morph.value < 0.01f) miniCover = it },
                                                        wide = true,
                                                        // This second call site draws the pill too, and it lives outside
                                                        // the branch that owns navHidden, so the flag is worked out here.
                                                        docked = !(navCollapsed && com.orismusic.client.settings.NavSettings.hideOnScroll),
                                                        onSignIn = {
                                                            com.orismusic.client.ui.screens.ProfileLaunch.pending = true
                                                            settingsOpen = true
                                                        },
                                                    )
                                                }
                                            }
                                            Box(Modifier.graphicsLayer {
                                                translationY = morph.value * 70.dp.toPx()
                                                alpha = (1f - morph.value * 2.2f).coerceIn(0f, 1f)
                                            }) {
                                                FloatingNav(
                                                    selected = selectedTab,
                                                    collapsed = navCollapsed,
                                                    tint = dockTint,
                                                    onSelect = navSelect,
                                                    wide = true,
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                        ) { innerPadding ->
                            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().backdropSource(backdrop)) {
                            androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.LocalBottomInset provides innerPadding.calculateBottomPadding()) {
                            com.orismusic.client.ui.theme.DetailStage(
                                detail = detail,
                                detailPage = { d ->
                                    com.orismusic.client.ui.components.PredictiveBackLayer(
                                        enabled = detail != null && !navigation.playerOpen && !settingsOpen,
                                        onBack = { detail = detailBack; detailBack = null },
                                    ) {
                                    com.orismusic.client.ui.screens.DetailScreen(
                                        target = d,
                                        connection = connection,
                                        onBack = { detail = detailBack; detailBack = null },
                                        onOpen = { next -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(next, connection) { detailBack = d; detail = it } } },
                                        modifier = Modifier.fillMaxSize().stableStatusBarsPadding(),
                                    )
                                    }
                                },
                            ) {
                            androidx.compose.animation.AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    // Tabs own a direction: deeper into the bar slides in from the right, back out from the left.
                                    val dir = if (targetState > initialState) 1 else -1
                                    (androidx.compose.animation.slideInHorizontally(OrisMotion.smooth()) { dir * it / 3 } +
                                        fadeIn(OrisMotion.quick(delayMillis = 60)) +
                                        androidx.compose.animation.scaleIn(OrisMotion.quick(delayMillis = 60), initialScale = 0.97f))
                                        .togetherWith(androidx.compose.animation.slideOutHorizontally(OrisMotion.smooth()) { -dir * it / 3 } + fadeOut(OrisMotion.micro()))
                                },
                                label = "tabs",
                            ) { tabIndex ->
                            tabState.SaveableStateProvider(tabIndex) {
                            when (MainTab.entries[tabIndex]) {
                                MainTab.Home -> HomeScreen(
                                    onOpen = { t -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(t, connection) { detail = it; detailBack = null } } },
                                    onSettings = { settingsOpen = true },
                                    onSearch = { navigation = navigation.select(MainTab.Search.ordinal) },
                                    // Home's shortcut band hands the key to the library and asks for
                                    // the tab; the library opens the section the key names.
                                    onLibrary = { navigation = navigation.select(MainTab.Library.ordinal) },
                                    modifier = Modifier.fillMaxSize(),
                                    bottomInset = innerPadding.calculateBottomPadding(),
                                    playerConnection = connection,
                                )
                                MainTab.Queue -> QueueScreen(
                                    onBack = { navigation = navigation.back() },
                                    onOpenPlayer = { navigation = navigation.openPlayer() },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .stableStatusBarsPadding(),
                                    connection = connection,
                                )
                                MainTab.Search -> SearchScreen(
                                    connection = connection,
                                    onOpen = { t -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(t, connection) { detail = it; detailBack = null } } },
                                    // No status bar padding here: it pushed the whole page down and left
                                    // the window's black showing above it. The page paints its own
                                    // colour to the top edge, the way Home and the library do.
                                    modifier = Modifier.fillMaxSize(),
                                )
                                MainTab.Library -> com.orismusic.client.ui.screens.LibraryScreen(
                                    connection = connection,
                                    onQueue = { navigation = navigation.select(MainTab.Queue.ordinal) },
                                    onSettings = { settingsOpen = true },
                                    onReplay = { navigation = navigation.select(MainTab.Replay.ordinal) },
                                    onOpen = { t -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(t, connection) { detail = it; detailBack = null } } },
                                    modifier = Modifier.fillMaxSize(),
                                )
                                MainTab.Replay -> com.orismusic.client.ui.screens.ReplayScreen(
                                    connection = connection,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            }
                            }
                            }
                            }
                            DockScrim(innerPadding.calculateBottomPadding() + 32.dp, solid = innerPadding.calculateBottomPadding())
                            }
                        }
                        }

                        if (settingsOpen) {
                            com.orismusic.client.ui.components.PredictiveBackLayer(
                                enabled = true,
                                onBack = { settingsOpen = false },
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                com.orismusic.client.ui.screens.SettingsScreen(
                                    onBack = { settingsOpen = false },
                                    connection = connection,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }

                        // Composed while opening, open or closing. The threshold is a derived
                        // boolean, so the sheet's own animation never recomposes this subtree:
                        // reading the progress value here was a per-frame recomposition of the
                        // whole player, which is what made the motion change cadence under load.
                        val playerComposed = showPlayer || androidx.compose.runtime.remember(morph) {
                            androidx.compose.runtime.derivedStateOf { morph.value > 0.005f }
                        }.value
                        if (playerComposed && connection != null) {
                            connection?.let { conn ->
                                // Hold the display's fast rate until the spring has actually stopped,
                                // not until it is nearly there: dropping back at 0.995 changed the frame
                                // cadence in the last few frames, which is felt as a stutter on landing.
                                com.orismusic.client.ui.utils.HighRefreshWhile({ morph.isRunning || (morph.value > 0.001f && morph.value < 0.999f) })
                                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { flyOrigin = it.positionInRoot() }) {
                                    val fullH = constraints.maxHeight.toFloat()
                                    // Read only inside graphicsLayer and draw blocks below, the way
                                    // Mochy's sheet reads its own position: never in composition.
                                    val progress: () -> Float = { morph.value }
                                    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { playerArtReady = null } }
                                    // The player grows out of the mini player's own rectangle: a window
                                    // that opens from that pill to the full screen, rounded corners
                                    // relaxing as it goes. The window follows the same progress value
                                    // as the drag, so a grab mid-close lands on the visible surface.
                                    // The landing holds the flying cover until the selected page reports its own art, and only
                                    // for the song the sheet opened on: a later track change ends the flight at once.
                                    val openArt = remember { conn.currentMetadata.value?.artworkUri?.toString() }
                                    var flightSettled by remember { mutableStateOf(false) }
                                    val nearOpen = androidx.compose.runtime.remember(morph) {
                                        androidx.compose.runtime.derivedStateOf { morph.value >= 0.985f }
                                    }.value
                                    androidx.compose.runtime.LaunchedEffect(nearOpen) {
                                        if (nearOpen) { kotlinx.coroutines.delay(2000); flightSettled = true } else flightSettled = false
                                    }
                                    val flyArt = conn.currentMetadata.collectAsState().value?.artworkUri?.toString()
                                    val flyPainter = com.orismusic.client.ui.components.SharedCover.get(flyArt)
                                    val flyFrom = miniCover
                                    // The target rect is arithmetic on the screen and the look, so it is
                                    // there on the first frame: no layout callback, no race with the page.
                                    val coverTarget = com.orismusic.client.ui.player.PlayerCoverGeometry.rect(
                                        screenWidth = constraints.maxWidth.toFloat(),
                                        screenHeight = fullH,
                                        look = com.orismusic.client.ui.player.PlayerCoverGeometry.lookOf(
                                            brutalist = com.orismusic.client.settings.AppearanceSettings.brutalist,
                                            skin = com.orismusic.client.settings.PlayerSettings.skin,
                                        ),
                                        topInset = with(androidx.compose.ui.platform.LocalDensity.current) {
                                            androidx.compose.foundation.layout.WindowInsets.stableStatusBars
                                                .asPaddingValues().calculateTopPadding().toPx()
                                        },
                                        density = androidx.compose.ui.platform.LocalDensity.current.density,
                                    )
                                    val flyTo = coverTarget
                                    // A boolean that only flips where the flight actually starts or
                                    // stops, so the animation invalidates this once at each end
                                    // instead of on every frame.
                                    val flyingState = androidx.compose.runtime.derivedStateOf {
                                        flyFrom != null && flyPainter != null &&
                                            flyFrom.width > 1f && morph.value > 0.004f &&
                                            (morph.value < 0.985f || (!flightSettled && flyArt == openArt && playerCoverShown && playerArtReady != flyArt))
                                    }
                                    val flying = flyingState.value
                                    // The cover is drawn whenever it can be, and its rect is a pure function
                                    // of the sheet's own progress, so dragging backwards pulls the art back
                                    // down into the sleeve in real time: one object, not two animations.
                                    val coverInHand = flyFrom != null && flyPainter != null && flyFrom.width > 1f
                                    // With no sleeve rect or no painter there is nothing to fly, so the
                                    // open falls back to a plain cross-fade of the page: no window, no
                                    // empty bar, nothing to see through.
                                    val canFly = flyFrom != null && flyPainter != null && flyFrom.width > 1f
                                    // The page's own cover waits for the fly to land, then swaps in on the
                                    // same frame: two copies of the same art a few pixels apart is the tell.
                                    val hideArt = coverInHand && morph.value > 0.004f
                                    val from = miniRect
                                    val tracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
                                    val releaseSpeedPx = with(androidx.compose.ui.platform.LocalDensity.current) { 300.dp.toPx() }
                                    val closeTravelPx = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }
                                    fun settleSheet(vDown: Float, travelled: Float) {
                                        dragScope.launch {
                                            val interruptedClose = grabbedMidClose
                                            grabbedMidClose = false
                                            // the release rule: fast enough either way wins; a slow let-go
                                            // closes once the sheet travelled 36dp with the finger
                                            val reopen = when {
                                                vDown < -releaseSpeedPx -> true
                                                vDown > releaseSpeedPx -> false
                                                else -> travelled <= closeTravelPx
                                            }
                                            android.util.Log.i("NAV_DRAG", "release morph=" + morph.value + " v=" + vDown + " reopen=" + reopen)
                                            if (reopen) {
                                                com.orismusic.client.ui.utils.smoothFrames { morph.animateTo(1f, OrisMotion.playerOpen(), initialVelocity = (-vDown / fullH).coerceIn(-8f, 8f)) }
                                            } else {
                                                morphVelocity = (-vDown / fullH).coerceIn(-5f, 0f)
                                                navigation = navigation.closePlayer()
                                            }
                                        }
                                    }
                                    // A list inside the player (lyrics, queue) pulled past its top hands
                                    // the rest of the pull to the sheet, which springs closed.
                                    val sheetOverscroll = remember {
                                        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                                            var topReached = false
                                            var pulled = 0f
                                            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                                                if (available.y < 0) { topReached = false; pulled = 0f }
                                                return androidx.compose.ui.geometry.Offset.Zero
                                            }
                                            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                                                if (!topReached) topReached = consumed.y == 0f && available.y > 0f
                                                if (topReached && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput && available.y > 0f) pulled += available.y
                                                return if (topReached && source == androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput &&
                                                    (available.y > 3f || (available.y > 0f && pulled > 24f))) {
                                                    navigation = navigation.closePlayer()
                                                    available
                                                } else androidx.compose.ui.geometry.Offset.Zero
                                            }
                                            override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity =
                                                if (topReached && available.y > 100f) {
                                                    navigation = navigation.closePlayer()
                                                    available
                                                } else androidx.compose.ui.unit.Velocity.Zero
                                            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                                                topReached = false; pulled = 0f
                                                return androidx.compose.ui.unit.Velocity.Zero
                                            }
                                        }
                                    }
                                    androidx.compose.foundation.layout.Box(
                                        Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                // The sheet is a window that grows from the mini player's own
                                                // rectangle to the whole screen: its top rises, its sides and
                                                // bottom open out and the corners relax, all on one progress.
                                                val rect = from
                                                val startTop = rect?.top ?: (fullH - 160f)
                                                val pt = progress()
                                                translationY = startTop * (1f - pt)
                                                val rest = 1f - pt
                                                sheetWindow.left = (rect?.left ?: 0f) * rest
                                                sheetWindow.right = (rect?.let { size.width - it.right } ?: 0f).coerceAtLeast(0f) * rest
                                                sheetWindow.bottom = (rect?.height ?: 160f) * rest + fullH * pt
                                                // The shape relaxes from the pill's own radius to a
                                                // square edge across the same progress, so the window
                                                // starts as the bar and ends as the page.
                                                // Mochy's PillCornerRadius, relaxing to square on the same
                                                // progress: 20dp, not the pill's own 50dp.
                                                val pillRadius = minOf(20.dp.toPx(), (rect?.height ?: 160f) / 2f)
                                                sheetWindow.radius = pillRadius * rest
                                                shape = sheetWindow
                                                clip = true
                                            }
                                            .nestedScroll(sheetOverscroll)
                                            .pointerInput(Unit) {
                                                // the whole drag so far: a fast screen splits a steady swipe into
                                                // moves too small to pass a per-move bar, so the bar is summed
                                                val commitPx = 8.dp.toPx()
                                                val flickPx = 900.dp.toPx()
                                                val flickTravelPx = 12.dp.toPx()
                                                var dragSumY = 0f
                                                var dragSumX = 0f
                                                var acted = false
                                                var holding = false
                                                var startedOpen = false
                                                detectSheetDrag(
                                                    slopScale = { if (morph.value > 0.5f) 2f else 1f },
                                                    onDragStart = {
                                                        // Grabbing the sheet mid-close reasserts open
                                                        // intent, so gesture and navigation never fork.
                                                        tracker.resetTracking()
                                                        grabbedMidClose = !navigation.playerOpen
                                                        if (grabbedMidClose) navigation = navigation.openPlayer()
                                                        dragSumY = 0f; dragSumX = 0f
                                                        acted = false; holding = false
                                                        startedOpen = morph.value > 0.5f
                                                    },
                                                    onDrag = { change, amount ->
                                                        tracker.addPosition(change.uptimeMillis, change.position)
                                                        dragSumY += amount.y; dragSumX += amount.x
                                                        if (!holding && !acted &&
                                                            kotlin.math.abs(dragSumY) > kotlin.math.abs(dragSumX) &&
                                                            kotlin.math.abs(dragSumY) > commitPx) {
                                                            acted = true; holding = true
                                                        }
                                                        if (holding) {
                                                            // Floor at 0.01 so the overlay cannot dispose itself out from under
                                                            // an active gesture; the release path owns the final close.
                                                            dragScope.launch { morph.snapTo((morph.value - amount.y / fullH).coerceIn(0.01f, 1f)) }
                                                        }
                                                    },
                                                    onDragEnd = {
                                                        val v = tracker.calculateVelocity().y
                                                        if (holding) {
                                                            holding = false
                                                            settleSheet(v, dragSumY)
                                                        } else if (!acted && startedOpen &&
                                                            kotlin.math.abs(dragSumY) > kotlin.math.abs(dragSumX) &&
                                                            dragSumY > flickTravelPx && v > flickPx) {
                                                            // a quick flick down that ended before the sheet was taken still closes it
                                                            acted = true
                                                            settleSheet(v, dragSumY)
                                                        }
                                                    },
                                                    onDragCancel = {
                                                        if (holding) {
                                                            holding = false
                                                            settleSheet(tracker.calculateVelocity().y, dragSumY)
                                                        }
                                                    },
                                                )
                                            },
                                    ) {
                                        // No frame of the flight is a bare container. The card's own tint
                                        // fades out as the window opens and a dim behind it peaks mid
                                        // flight, while the player's content stays mounted and clipped
                                        // inside the window at full strength the whole way. That is
                                        // Mochy's ExpandingCardSurface (upstream: github.com/realidkroo/
                                        // Mochy-Music, PlayerPageTransition.kt, GPL-3.0, ported
                                        // 2026-12-11) adapted to our one-progress sheet.
                                        val windowFill = MaterialTheme.colorScheme.surfaceContainerHigh
                                        // The window is a surface, not a sheet of glass: opaque from the first
                                        // frame in both looks, and it is the surface that grows. Only the
                                        // page's content on top of it fades, so the page underneath can
                                        // never read through the player at any point in the open or the close.
                                        Box(Modifier.fillMaxSize().drawBehind { drawRect(windowFill) })
                                        val startTop = from?.top ?: (fullH - 160f)
                                        Box(
                                            Modifier.fillMaxSize().graphicsLayer {
                                                // Mochy's sheet carries its content at full strength the whole
                                                // way: only the surface grows, nothing on it fades or scales.
                                                alpha = 1f
                                            },
                                        ) {
                                        NowPlayingScreen(
                                            connection = conn,
                                            onCollapse = { navigation = navigation.closePlayer() },
                                            onArtworkBounds = { playerCover = it.translate(0f, -startTop * (1f - morph.value)) },
                                            artworkAlpha = { if (hideArt) 0f else 1f },
                                            onArtworkResolved = { url -> playerArtReady = url },
                                            reveal = { morph.value },
                                            onSheetPull = { dy -> dragScope.launch { morph.snapTo((morph.value - dy / fullH).coerceIn(0.01f, 1f)) } },
                                            onSheetRelease = { v, travelled -> settleSheet(v, travelled) },
                                            onCoverVisible = { playerCoverShown = it },
                                            onQueue = { navigation = navigation.select(MainTab.Queue.ordinal).closePlayer() },
                                            onOpenArtist = { id, name ->
                                                openScope.launch {
                                                    com.orismusic.client.ui.screens.openOrPlay(
                                                        com.orismusic.client.ui.screens.DetailTarget("artist", id, name, null), connection,
                                                    ) { navigation = navigation.closePlayer(); detail = it; detailBack = null }
                                                }
                                            },
                                        )
                                        // The cover leads the open: from the first frame it is the sleeve's
                                        // own art, sitting on the sleeve's rect inside the pill-sized window,
                                        // and it flies to the player's cover rect while the window grows. The
                                        // page's own cover stays hidden until the fly lands, so the two never
                                        // show a few pixels apart.
                                        android.util.Log.i("NAV_FLY", "morph=" + morph.value + " flying=" + flying +
                                            " from=" + flyFrom + " to=" + flyTo + " painter=" + (flyPainter != null))
                                        if (coverInHand && morph.value > 0.004f) {
                                            val coverPainter = flyPainter
                                            val coverFrom = flyFrom
                                            val coverTo = flyTo
                                            if (coverPainter != null && coverFrom != null && coverTo != null) {
                                                androidx.compose.foundation.Image(
                                                    painter = coverPainter,
                                                    contentDescription = null,
                                                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                    modifier = Modifier
                                                        .size(with(androidx.compose.ui.platform.LocalDensity.current) {
                                                            coverFrom.width.coerceAtLeast(1f).toDp()
                                                        })
                                                        .graphicsLayer {
                                                            val q = morph.value.coerceIn(0f, 1f)
                                                            val a = coverFrom.translate(0f, -startTop * (1f - q))
                                                            val w0 = a.width.coerceAtLeast(1f)
                                                            val w1 = coverTo.width.coerceAtLeast(1f)
                                                            val scale = (w0 + (w1 - w0) * q) / w0
                                                            translationX = a.left + (coverTo.left - a.left) * q
                                                            translationY = a.top + (coverTo.top - a.top) * q
                                                            scaleX = scale
                                                            scaleY = scale
                                                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                                                        },
                                                )
                                            }
                                        }
                                        }
                                    }
                                }
                            }
                        }
                        com.orismusic.client.ui.launch.LaunchIntroOverlay(state = launchIntro, essentialsReady = connection != null)
                        }
                        }
                    }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        startService(Intent(this, OrisMediaService::class.java))
        bindService(
            Intent(this, OrisMediaService::class.java),
            serviceConnection,
            Context.BIND_AUTO_CREATE
        )
        isBound = true
    }

    override fun onStop() {
        super.onStop()
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        connectionState.value?.dispose()
        connectionState.value = null
    }

}

@Composable
private fun ComingSoonTab(title: String, modifier: Modifier = Modifier) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Text(
            text = "$title arrives in a later stage",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(24.dp),
        )
    }
}

/** The real dock, for the Appearance page's preview: the same tabs, the same marks, the same ink.
 *  A preview of the theme has to be something the theme actually draws. */
@Composable
internal fun OrisDockSample(modifier: Modifier = Modifier) {
    val tabs = MainTab.entries.filter { it != MainTab.Queue && it != MainTab.Replay }
    com.orismusic.client.ui.components.GlassNavBar(
        count = tabs.size,
        selected = 0,
        label = { tabs[it].label },
        icon = {
            when (tabs[it]) {
                MainTab.Home -> com.orismusic.client.ui.theme.OrisIcons.Home
                MainTab.Search -> com.orismusic.client.ui.theme.OrisIcons.Search
                MainTab.Library -> Icons.Rounded.LibraryMusic
                MainTab.Replay -> com.orismusic.client.ui.theme.OrisIcons.Replay
                MainTab.Queue -> com.orismusic.client.ui.theme.OrisIcons.QueueMusic
            }
        },
        onSelect = {},
        modifier = modifier,
    )
}

/**
 * The floating bar. At rest it is one pill with labels. When the page scrolls
 * down it splits: the current tab pops out as a circle and the other tabs
 * gather in a small pill beside it.
 */
@androidx.compose.runtime.Composable
private fun FloatingNav(selected: Int, collapsed: Boolean, tint: androidx.compose.ui.graphics.Color?, onSelect: (MainTab) -> Unit, embedded: Boolean = false, wide: Boolean = false) {
    val tabs = MainTab.entries.filter { it != MainTab.Queue && it != MainTab.Replay }
    fun icon(tab: MainTab) = when (tab) {
        MainTab.Home -> com.orismusic.client.ui.theme.OrisIcons.Home
        MainTab.Search -> com.orismusic.client.ui.theme.OrisIcons.Search
        MainTab.Library -> Icons.Rounded.LibraryMusic
        MainTab.Replay -> com.orismusic.client.ui.theme.OrisIcons.Replay
        MainTab.Queue -> com.orismusic.client.ui.theme.OrisIcons.QueueMusic
    }
    if (embedded) {
        // The embedded cluster is where Home puts the bar, so the second language has to be
        // handled here too, or the numbers never appear on the screen that matters.
        if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
            com.orismusic.client.ui.screens.BrutalistDock(
                count = tabs.size,
                selected = tabs.indexOfFirst { it.ordinal == selected },
                onSelect = { onSelect(tabs[it]) },
                label = { tabs[it].label },
            )
            return
        }
        com.orismusic.client.ui.components.GlassNavBar(
            count = tabs.size,
            selected = tabs.indexOfFirst { it.ordinal == selected },
            label = { tabs[it].label },
            icon = { icon(tabs[it]) },
            onSelect = { onSelect(tabs[it]) },
            tint = tint,
            embedded = true,
        )
        return
    }
    val hidden = collapsed && com.orismusic.client.settings.NavSettings.hideOnScroll
    // Quick low-overshoot spring: the bar tucks away under the finger instead of bouncing out.
    val slide by androidx.compose.animation.core.animateFloatAsState(
        if (hidden) 1f else 0f, spring(1f, 260f), label = "dock hide",
    )
    val pageColour = MaterialTheme.colorScheme.background
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().stableNavigationBarsPadding()
            .padding(top = if (wide) 10.dp else 4.dp, bottom = com.orismusic.client.settings.NavSettings.lift.bottom.dp)
            // The page fades into the bar. Without this, a row scrolling past ran straight under
            // the icons and read as text behind a bar rather than as a page ending.
            .drawBehind {
                val fade = 44.dp.toPx()
                drawRect(
                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to androidx.compose.ui.graphics.Color.Transparent,
                        1f to pageColour,
                        startY = -fade,
                        endY = 0f,
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, -fade),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height + fade),
                )
            }
            .graphicsLayer { translationY = slide * (size.height + 80.dp.toPx()) },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
            // The second language navigates by number, not by icon, and draws no glass.
            com.orismusic.client.ui.screens.BrutalistDock(
                count = tabs.size,
                selected = tabs.indexOfFirst { it.ordinal == selected },
                onSelect = { onSelect(tabs[it]) },
                modifier = Modifier.stableNavigationBarsPadding(),
                label = { tabs[it].label },
            )
        } else com.orismusic.client.ui.components.GlassNavBar(
            count = tabs.size,
            selected = tabs.indexOfFirst { it.ordinal == selected },
            label = { tabs[it].label },
            icon = { icon(tabs[it]) },
            onSelect = { onSelect(tabs[it]) },
            tint = tint,
            wide = wide,
        )
    }
}

@androidx.compose.runtime.Composable
private fun NavItem(
    tab: MainTab, icon: androidx.compose.ui.graphics.vector.ImageVector, selected: Boolean,
    showLabel: Boolean, onSelect: (MainTab) -> Unit, modifier: Modifier,
) {
    // The selected pill wears the app's accent, so the colour picked in Theme & colors shows up
    // on the bar rather than staying behind the play key.
    val fill by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
        OrisMotion.quick(), label = "nav fill",
    )
    val tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    val expanded = selected && showLabel
    androidx.compose.foundation.layout.Row(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(28.dp))
            .background(fill)
            .clickable { onSelect(tab) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = if (expanded) null else tab.label, tint = tint)
        androidx.compose.animation.AnimatedVisibility(
            visible = expanded,
            enter = androidx.compose.animation.expandHorizontally(OrisMotion.soft()) + fadeIn(),
            exit = androidx.compose.animation.shrinkHorizontally(OrisMotion.soft()) + fadeOut(),
        ) {
            Text(tab.label, style = MaterialTheme.typography.labelLarge, color = tint, maxLines = 1,
                modifier = Modifier.padding(start = 8.dp))
        }
    }
}

// like detectDragGestures, but it gives way: a drag a list or slider inside already took stays theirs, and it waits longer so a slanted scroll starts the list
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectSheetDrag(
    slopScale: () -> Float,
    onDragStart: (androidx.compose.ui.geometry.Offset) -> Unit,
    onDrag: (androidx.compose.ui.input.pointer.PointerInputChange, androidx.compose.ui.geometry.Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val slop = viewConfiguration.touchSlop * slopScale()
    var total = androidx.compose.ui.geometry.Offset.Zero
    var started: androidx.compose.ui.input.pointer.PointerInputChange? = null
    while (started == null) {
        val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
        if (!change.pressed || change.isConsumed) return@awaitEachGesture
        total += change.positionChange()
        if (total.getDistance() >= slop) {
            change.consume()
            started = change
        } else {
            // something inside may still claim this same move after us; then it's theirs
            awaitPointerEvent(PointerEventPass.Final)
            if (change.isConsumed) return@awaitEachGesture
        }
    }
    val startedDrag = started ?: return@awaitEachGesture
    val distance = total.getDistance()
    onDragStart(startedDrag.position)
    onDrag(startedDrag, if (distance > 0f) total * ((distance - slop) / distance) else androidx.compose.ui.geometry.Offset.Zero)
    val finished = drag(startedDrag.id) {
        onDrag(it, it.positionChange())
        it.consume()
    }
    if (finished) onDragEnd() else onDragCancel()
}

/** The open sheet's clip: a rounded window whose sides and bottom move with the sheet's progress. */
/**
 * The player window: a rounded rect that grows from the mini player's own rectangle to the whole
 * screen. One instance is kept and moved each frame, the way Mochy's InsetRoundRectShape does
 * (upstream: github.com/realidkroo/Mochy-Music, PlayerPageTransition.kt, GPL-3.0, taken
 * 2026-12-11): allocating a new shape every frame also redid its semantics every frame.
 */
private class SheetWindow : androidx.compose.ui.graphics.Shape {
    var left = 0f
    var right = 0f
    var bottom = 0f
    var radius = 0f
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density,
    ): androidx.compose.ui.graphics.Outline = androidx.compose.ui.graphics.Outline.Rounded(
        androidx.compose.ui.geometry.RoundRect(
            left, 0f, size.width - right, bottom.coerceAtMost(size.height),
            androidx.compose.ui.geometry.CornerRadius(radius, radius),
        ),
    )
}
