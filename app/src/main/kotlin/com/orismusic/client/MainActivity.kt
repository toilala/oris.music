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
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.clip
import com.orismusic.client.ui.components.backdropSource
import com.orismusic.client.ui.components.DockScrim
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        com.orismusic.client.ui.navigation.PlayerLaunch.activityRecreated = savedInstanceState != null
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = androidx.activity.SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        com.orismusic.client.settings.AppearanceSettings.init(this)

        // Like Echo and Mochy: ask for notification access on every start until granted, so the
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
                val connection = connectionState.value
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
                    if (hideBar) bars.hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                    else bars.show(androidx.core.view.WindowInsetsCompat.Type.statusBars())
                }
                val openScope = androidx.compose.runtime.rememberCoroutineScope()
                var navigation by rememberSaveable { mutableStateOf(NavigationState()) }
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
                BackHandler(enabled = navigation.canGoBack) {
                    navigation = navigation.back()
                }
                BackHandler(enabled = detail != null && !navigation.playerOpen && !settingsOpen) {
                    detail = detailBack
                    detailBack = null
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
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
                        val backdrop = com.orismusic.client.ui.components.rememberBackdrop()
                        androidx.compose.runtime.CompositionLocalProvider(com.orismusic.client.ui.components.LocalBackdrop provides backdrop) {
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
                                    val systemBottom = androidx.compose.foundation.layout.WindowInsets.navigationBars
                                        .asPaddingValues().calculateBottomPadding()
                                    val keepInset by androidx.compose.animation.core.animateDpAsState(
                                        if (navHidden) systemBottom else 0.dp, OrisMotion.soft(), label = "dock inset",
                                    )
                                    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = keepInset.coerceAtLeast(0.dp))) {
                                            Box(
                                                Modifier
                                                    .onGloballyPositioned { if (morph.value < 0.01f) miniRect = it.boundsInRoot() }
                                                    .graphicsLayer { alpha = (1f - morph.value * 3.2f).coerceIn(0f, 1f) },
                                            ) {
                                                MiniPlayer(
                                                    connection = conn,
                                                    onExpand = { navigation = navigation.openPlayer() },
                                                    onCoverBounds = { if (morph.value < 0.01f) miniCover = it },
                                                    wide = true,
                                                )
                                            }
                                            androidx.compose.animation.AnimatedVisibility(
                                                visible = !navHidden,
                                                enter = androidx.compose.animation.expandVertically(androidx.compose.animation.core.tween(560, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f))) + androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(480, delayMillis = 80)),
                                                exit = androidx.compose.animation.shrinkVertically(androidx.compose.animation.core.tween(620, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f))) + androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(420)),
                                            ) {
                                                Box(Modifier.graphicsLayer {
                                                    translationY = morph.value * 90.dp.toPx()
                                                    alpha = (1f - morph.value * 1.25f).coerceIn(0f, 1f)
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
                                        Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                                            conn?.let {
                                                Box(
                                                    Modifier
                                                        .onGloballyPositioned { if (morph.value < 0.01f) miniRect = it.boundsInRoot() }
                                                        .graphicsLayer { alpha = (1f - morph.value * 3.2f).coerceIn(0f, 1f) },
                                                ) {
                                                    MiniPlayer(
                                                        connection = it,
                                                        onExpand = { navigation = navigation.openPlayer() },
                                                        onCoverBounds = { if (morph.value < 0.01f) miniCover = it },
                                                        wide = true,
                                                    )
                                                }
                                            }
                                            Box(Modifier.graphicsLayer {
                                                translationY = morph.value * 90.dp.toPx()
                                                alpha = (1f - morph.value * 1.25f).coerceIn(0f, 1f)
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
                                    com.orismusic.client.ui.screens.DetailScreen(
                                        target = d,
                                        connection = connection,
                                        onBack = { detail = detailBack; detailBack = null },
                                        onOpen = { next -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(next, connection) { detailBack = d; detail = it } } },
                                        modifier = Modifier.fillMaxSize().statusBarsPadding(),
                                    )
                                },
                            ) {
                            androidx.compose.animation.AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    (fadeIn(OrisMotion.quick(delayMillis = 60)) +
                                        androidx.compose.animation.scaleIn(OrisMotion.quick(delayMillis = 60), initialScale = 0.97f))
                                        .togetherWith(fadeOut(OrisMotion.micro()))
                                },
                                label = "tabs",
                            ) { tabIndex ->
                            tabState.SaveableStateProvider(tabIndex) {
                            when (MainTab.entries[tabIndex]) {
                                MainTab.Home -> HomeScreen(
                                    onOpen = { t -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(t, connection) { detail = it; detailBack = null } } },
                                    onSettings = { settingsOpen = true },
                                    onSearch = { navigation = navigation.select(MainTab.Search.ordinal) },
                                    modifier = Modifier.fillMaxSize(),
                                    bottomInset = innerPadding.calculateBottomPadding(),
                                    playerConnection = connection,
                                )
                                MainTab.Queue -> QueueScreen(
                                    onBack = { navigation = navigation.back() },
                                    onOpenPlayer = { navigation = navigation.openPlayer() },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding(),
                                    connection = connection,
                                )
                                MainTab.Search -> SearchScreen(
                                    connection = connection,
                                    onOpen = { t -> openScope.launch { com.orismusic.client.ui.screens.openOrPlay(t, connection) { detail = it; detailBack = null } } },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding(),
                                )
                                MainTab.Library -> com.orismusic.client.ui.screens.LibraryScreen(
                                    connection = connection,
                                    onQueue = { navigation = navigation.select(MainTab.Queue.ordinal) },
                                    onSettings = { settingsOpen = true },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding(),
                                )
                            }
                            }
                            }
                            }
                            }
                            DockScrim(innerPadding.calculateBottomPadding() + 32.dp)
                            }
                        }
                        }

                        if (settingsOpen) {
                            com.orismusic.client.ui.screens.SettingsScreen(
                                onBack = { settingsOpen = false },
                                connection = connection,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        if ((showPlayer || morph.value > 0.005f) && connection != null) {
                            connection?.let { conn ->
                                androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { flyOrigin = it.positionInRoot() }) {
                                    val fullH = constraints.maxHeight.toFloat()
                                    val t = morph.value
                                    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { playerArtReady = null } }
                                    // The player grows out of the mini player's own rectangle: a window
                                    // that opens from that pill to the full screen, rounded corners
                                    // relaxing as it goes. The window follows the same progress value
                                    // as the drag, so a grab mid-close lands on the visible surface.
                                    // The landing holds the flying cover until the selected page reports its own art, and only
                                    // for the song the sheet opened on: a later track change ends the flight at once.
                                    val openArt = remember { conn.currentMetadata.value?.artworkUri?.toString() }
                                    var flightSettled by remember { mutableStateOf(false) }
                                    androidx.compose.runtime.LaunchedEffect(t >= 0.985f) {
                                        if (t >= 0.985f) { kotlinx.coroutines.delay(2000); flightSettled = true } else flightSettled = false
                                    }
                                    val flyArt = conn.currentMetadata.collectAsState().value?.artworkUri?.toString()
                                    val flyPainter = com.orismusic.client.ui.components.SharedCover.get(flyArt)
                                    val flyFrom = miniCover
                                    val flyTo = playerCover
                                    val flying = flyFrom != null && flyTo != null && flyPainter != null &&
                                        flyFrom.width > 1f && t > 0.004f && (t < 0.985f || (!flightSettled && flyArt == openArt && playerCoverShown && playerArtReady != flyArt))
                                    val hideArt = flyPainter != null && flyFrom != null && flyFrom.width > 1f && t > 0.004f && (t < 0.985f || (!flightSettled && flyArt == openArt && playerCoverShown && playerArtReady != flyArt))
                                    val from = miniRect
                                    val tracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
                                    fun settleSheet(vDown: Float) {
                                        dragScope.launch {
                                            val interruptedClose = grabbedMidClose
                                            grabbedMidClose = false
                                            val reopen = vDown < -900f || (vDown < 700f && morph.value >= (if (interruptedClose) 0.35f else 0.85f))
                                            android.util.Log.i("NAV_DRAG", "release morph=" + morph.value + " v=" + vDown + " reopen=" + reopen)
                                            if (reopen) {
                                                morph.animateTo(1f, OrisMotion.playerOpen(), initialVelocity = (-vDown / fullH).coerceIn(-8f, 8f))
                                            } else {
                                                morphVelocity = (-vDown / fullH).coerceIn(-5f, 0f)
                                                navigation = navigation.closePlayer()
                                            }
                                        }
                                    }
                                    androidx.compose.foundation.layout.Box(
                                        Modifier
                                            .fillMaxSize()
                                            .clip(com.orismusic.client.ui.player.RevealShape(t, from))
                                            .pointerInput(Unit) {
                                                detectVerticalDragGestures(
                                                    onDragStart = {
                                                        // Grabbing the sheet mid-close reasserts open
                                                        // intent, so gesture and navigation never fork.
                                                        tracker.resetTracking()
                                                        grabbedMidClose = !navigation.playerOpen
                                                        if (grabbedMidClose) navigation = navigation.openPlayer()
                                                    },
                                                    onDragEnd = { settleSheet(tracker.calculateVelocity().y) },
                                                    onDragCancel = { settleSheet(tracker.calculateVelocity().y) },
                                                    onVerticalDrag = { change, amount ->
                                                        change.consume()
                                                        tracker.addPosition(change.uptimeMillis, change.position)
                                                        // Floor at 0.01 so the overlay cannot dispose itself out from under
                                                        // an active gesture; the release path owns the final close.
                                                        dragScope.launch { morph.snapTo((morph.value - amount / fullH).coerceIn(0.01f, 1f)) }
                                                    },
                                                )
                                            },
                                    ) {
                                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = ((t - 0.01f) / 0.2f).coerceIn(0f, 1f) }.background(MaterialTheme.colorScheme.surfaceContainerHigh))
                                        val startTop = from?.top ?: (fullH - 160f)
                                        Box(
                                            Modifier.fillMaxSize().graphicsLayer {
                                                alpha = ((t - 0.12f) / 0.2f).coerceIn(0f, 1f)
                                                translationY = startTop * (1f - t)
                                            },
                                        ) {
                                        NowPlayingScreen(
                                            connection = conn,
                                            onCollapse = { navigation = navigation.closePlayer() },
                                            onArtworkBounds = { playerCover = it.translate(0f, -startTop * (1f - morph.value)) },
                                            artworkAlpha = { if (hideArt) 0f else 1f },
                                            onArtworkResolved = { url -> playerArtReady = url },
                                            reveal = { morph.value },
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
                                        }
                                    }
                                    if (flying && flyFrom != null && flyTo != null) {
                                        val density = androidx.compose.ui.platform.LocalDensity.current
                                        val style = com.orismusic.client.settings.ArtworkStyle.Classic
                                        val fullCover = true
                                        val inset = if (fullCover) 0f else with(density) { com.orismusic.client.ui.player.ArtworkLanding.insetDp(style).dp.toPx() }
                                        val endRect = androidx.compose.ui.geometry.Rect(
                                            flyTo.left + inset, flyTo.top + inset, flyTo.right - inset, flyTo.bottom - inset,
                                        )
                                        val side0 = minOf(flyFrom.width, flyFrom.height)
                                        val side1 = minOf(endRect.width, endRect.height)
                                        val w = side0 + ((if (fullCover) endRect.width else side1) - side0) * t
                                        val h = side0 + ((if (fullCover) endRect.height else side1) - side0) * t
                                        val cx = flyFrom.center.x + (endRect.center.x - flyFrom.center.x) * t
                                        val cy = flyFrom.center.y + (endRect.center.y - flyFrom.center.y) * t
                                        val l = cx - w / 2f - flyOrigin.x
                                        val tp = cy - h / 2f - flyOrigin.y
                                        val share = com.orismusic.client.ui.player.ArtworkLanding.corners(style)
                                        val endShort = side1
                                        fun corner(i: Int): androidx.compose.ui.unit.Dp {
                                            val end = if (fullCover) 0f else if (share == null) with(density) { 6.dp.toPx() } else share[i] * endShort
                                            return with(density) { (side0 / 2f + (end - side0 / 2f) * t).toDp() }
                                        }
                                        Box(
                                            Modifier
                                                .offset { IntOffset(l.toInt(), tp.toInt()) }
                                                .size(with(density) { w.toDp() }, with(density) { h.toDp() })
                                                .graphicsLayer { rotationZ = if (fullCover) 0f else com.orismusic.client.ui.player.ArtworkLanding.tilt(style) * t; alpha = (t / 0.05f).coerceIn(0f, 1f) },
                                        ) {
                                            androidx.compose.foundation.Image(
                                                painter = flyPainter!!,
                                                contentDescription = null,
                                                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(androidx.compose.foundation.shape.RoundedCornerShape(corner(0), corner(1), corner(2), corner(3))),
                                            )
                                        }
                                    }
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


/**
 * The floating bar. At rest it is one pill with labels. When the page scrolls
 * down it splits: the current tab pops out as a circle and the other tabs
 * gather in a small pill beside it.
 */
@androidx.compose.runtime.Composable
private fun FloatingNav(selected: Int, collapsed: Boolean, tint: androidx.compose.ui.graphics.Color?, onSelect: (MainTab) -> Unit, embedded: Boolean = false, wide: Boolean = false) {
    val tabs = MainTab.entries.filter { it != MainTab.Queue }
    fun icon(tab: MainTab) = when (tab) {
        MainTab.Home -> com.orismusic.client.ui.theme.OrisIcons.Home
        MainTab.Search -> com.orismusic.client.ui.theme.OrisIcons.Search
        MainTab.Library -> Icons.Rounded.LibraryMusic
        MainTab.Queue -> com.orismusic.client.ui.theme.OrisIcons.QueueMusic
    }
    if (embedded) {
        com.orismusic.client.ui.components.OrisDock(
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
    androidx.compose.foundation.layout.Box(
        Modifier.fillMaxWidth().navigationBarsPadding()
            .padding(top = if (wide) 10.dp else 4.dp, bottom = com.orismusic.client.settings.NavSettings.lift.bottom.dp)
            .graphicsLayer { translationY = slide * (size.height + 80.dp.toPx()) },
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        com.orismusic.client.ui.components.OrisDock(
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
    val fill by androidx.compose.animation.animateColorAsState(
        if (selected) MaterialTheme.colorScheme.tertiary else androidx.compose.ui.graphics.Color.Transparent,
        OrisMotion.quick(), label = "nav fill",
    )
    val tint = if (selected) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant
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
