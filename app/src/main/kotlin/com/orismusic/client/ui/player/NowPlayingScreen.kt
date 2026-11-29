package com.orismusic.client.ui.player

/*
 * Full player screen. The layout, controls and motion follow the Echo Music app's player
 * (GPL-3.0, https://github.com/EchoMusicApp/Echo-Music): gradient artwork background, square
 * artwork carousel, slim seek bar, wavy play blob, cluster buttons and the bottom action bar.
 * Playback, queue, lyrics and timers run on Oris's own PlayerConnection. All code is Oris's own.
 */

import com.orismusic.client.ui.theme.OrisMotion
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.media3.common.C
import androidx.media3.common.Player
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.currentSavedSong
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.PlayButtonStyle
import com.orismusic.client.settings.PlayerBackgroundStyle
import com.orismusic.client.settings.PlayerSeekBar
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.SwipeSensitivity
import com.orismusic.client.playback.SleepTimer
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.DiagnosticFailureBanner
import com.orismusic.client.ui.components.DiagnosticHistoryDialog
import com.orismusic.client.utils.formatTime
import kotlin.math.abs
import kotlin.math.min

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    connection: PlayerConnection,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
    onQueue: () -> Unit = {},
    onOpenArtist: (String, String) -> Unit = { _, _ -> },
    onArtworkBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
    artworkAlpha: () -> Float = { 1f },
    onArtworkResolved: (String?) -> Unit = {},
    reveal: () -> Float = { 1f },
) {
    val context = LocalContext.current
    val metadata by connection.currentMetadata.collectAsState()
    val isPlaying by connection.isPlaying.collectAsState()
    val playbackState by connection.playbackState.collectAsState()
    val repeatMode by connection.repeatMode.collectAsState()
    val shuffle by connection.shuffleModeEnabled.collectAsState()
    val canSkipPrevious by connection.canSkipPrevious.collectAsState()
    val canSkipNext by connection.canSkipNext.collectAsState()
    val index by connection.currentMediaItemIndex.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val duration by connection.duration.collectAsState()
    val player = connection.player

    val art = metadata?.artworkUri?.toString()
    val title = metadata?.title?.toString().orEmpty()
    val artist = metadata?.artist?.toString().orEmpty()
    val artistId = metadata?.extras?.getString("artist_id")
    val mediaId = player.currentMediaItem?.mediaId.orEmpty()

    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    var trayOpen by remember { mutableStateOf(false) }
    var queueOpen by remember { mutableStateOf(false) }
    var offsetDialog by remember { mutableStateOf(false) }
    // "Finish current song": pause when the track changes or the queue ends.
    var stopAfterSongId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(stopAfterSongId, mediaId, playbackState) {
        val target = stopAfterSongId ?: return@LaunchedEffect
        val moved = mediaId.isNotBlank() && mediaId != target
        if (moved || playbackState == Player.STATE_ENDED) {
            stopAfterSongId = null
            connection.pause()
        }
    }

    // Fetch lyrics as soon as a song starts so the Lyrics view opens already filled.
    LaunchedEffect(mediaId, metadata?.title, duration > 0) {
        if (mediaId.isBlank() || title.isBlank() || duration <= 0) return@LaunchedEffect
        runCatching {
            com.orismusic.client.lyrics.LyricsRepository.load(
                mediaId, title, artist, metadata?.albumTitle?.toString().orEmpty(),
                (duration.coerceAtLeast(0) / 1000).toInt(), "automatic",
                com.orismusic.client.settings.LyricsPreferences(context).read(),
            )
        }
    }
    // If playback died while the app was away, the service restarts with an empty queue and
    // this screen would sit blank. Give metadata a moment, then fold back to the miniplayer.
    val restoredOpen = remember { com.orismusic.client.ui.navigation.PlayerLaunch.consumeRecreatedFlag() }
    LaunchedEffect(metadata == null, connection) {
        if (metadata != null || !restoredOpen) return@LaunchedEffect
        kotlinx.coroutines.delay(1500)
        if (connection.currentMetadata.value == null && connection.player.mediaItemCount == 0) onCollapse()
    }

    val gradientColors = rememberPlayerGradientColors(art)
    val backgroundStyle = PlayerSettings.backgroundStyle

    // The wash follows the app theme: charcoal (or black in AMOLED) in dark, warm paper in light.
    val playerBase = MaterialTheme.colorScheme.background
    Box(modifier.fillMaxSize().background(playerBase)) {
        when (backgroundStyle) {
            PlayerBackgroundStyle.Gradient -> {
                // Gradient background: three stops from the artwork, crossfading on song change.
                Crossfade(targetState = gradientColors, animationSpec = OrisMotion.entrance(), label = "player gradient") { colors ->
                    if (colors != null) {
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(listOf(colors[0], colors[1], colors[2]))
                            )
                        )
                    }
                }
            }
            PlayerBackgroundStyle.Blur -> {
                Crossfade(targetState = art, animationSpec = OrisMotion.entrance(), label = "player blur") { url ->
                    Artwork(
                        url,
                        Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }.blur(70.dp),
                        androidx.compose.ui.graphics.RectangleShape,
                        null,
                        px = 300,
                    )
                }
            }
            PlayerBackgroundStyle.Solid -> {}
        }
        Box(Modifier.fillMaxSize().background(playerBase.copy(alpha = if (backgroundStyle == PlayerBackgroundStyle.Blur) 0.6f else 0.2f)))

        var coverBottom by remember { mutableStateOf(0f) }
        val fullCover = PlayerSettings.fullCover && !lyricsOpen
        val density = androidx.compose.ui.platform.LocalDensity.current
        if (fullCover) {
            val coverHeight = if (coverBottom > 0f) with(density) { coverBottom.toDp() }
                else (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.6f).dp
            Box(
                Modifier.align(Alignment.TopStart).fillMaxWidth().height(coverHeight)
                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(0f to Color.Black, 0.62f to Color.Black, 1f to Color.Transparent),
                            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                        )
                    },
            ) {
                ArtworkCarousel(connection, 0.dp, onArtworkBounds, artworkAlpha, reveal, onArtworkResolved, full = true)
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.42f), 0.22f to Color.Transparent),
                    ),
                )
            }
        }

        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Spacer(Modifier.height(6.dp))
            // Header: collapse control, or a mini artwork + title while lyrics are open.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp).height(56.dp).stage(reveal, 0.05f, 0.4f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (lyricsOpen) {
                    Artwork(art, Modifier.size(56.dp), com.orismusic.client.ui.theme.OrisShapes.Thumb, title, px = 200)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                            color = PlayerTextButtonColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(),
                        )
                        Text(
                            artist,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PlayerTextButtonColor.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    ClusterButton(
                        onClick = { offsetDialog = true },
                        icon = Icons.Rounded.MoreVert,
                        contentDescription = "Lyrics options",
                        shape = CircleShape,
                    )
                    Spacer(Modifier.width(8.dp))
                } else {
                    Spacer(Modifier.weight(1f))
                }
                ClusterButton(
                    onClick = onCollapse,
                    icon = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Collapse player",
                    shape = CircleShape,
                )
            }
            Spacer(Modifier.height(4.dp))

            var failureDialog by remember { mutableStateOf(false) }
            DiagnosticFailureBanner(
                currentMediaId = mediaId,
                onClick = { failureDialog = true },
                onRetry = {
                    connection.player.prepare()
                    connection.player.playWhenReady = true
                },
            )
            if (failureDialog) DiagnosticHistoryDialog { failureDialog = false }

            // Top area: artwork carousel, or the lyrics list in its place.
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned {
                coverBottom = it.boundsInRoot().bottom + with(density) { 40.dp.toPx() }
            }) {
                if (fullCover) return@BoxWithConstraints
                Crossfade(targetState = lyricsOpen, animationSpec = OrisMotion.standard(), label = "player mode") { open ->
                    if (open) {
                        LyricsPane(connection, onClose = { lyricsOpen = false }, embedded = true)
                    } else {
                        val side = min(maxWidth.value - 40f, maxHeight.value).coerceAtLeast(120f).dp
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ArtworkCarousel(connection, side, onArtworkBounds, artworkAlpha, reveal, onArtworkResolved)
                        }
                    }
                }
            }

            // Title / artist + action cluster.
            if (!lyricsOpen) Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp).stage(reveal, 0.25f, 0.6f),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Crossfade(targetState = title, label = "title fade") { t ->
                        Text(
                            t,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = PlayerTextButtonColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Crossfade(targetState = artist, label = "artist fade") { a ->
                        Text(
                            a,
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                            color = PlayerTextButtonColor.copy(alpha = 0.7f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp)
                                .then(
                                    if (artistId != null) Modifier.clickable { onOpenArtist(artistId, artist) } else Modifier
                                ),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (lyricsOpen) {
                        ClusterButton(
                            onClick = { lyricsOpen = false },
                            icon = Icons.Rounded.Lyrics,
                            contentDescription = "Close lyrics",
                            shape = PlayerChipShape,
                        )
                        ClusterButton(
                            onClick = { offsetDialog = true },
                            icon = Icons.Rounded.MoreVert,
                            contentDescription = "Lyrics options",
                            shape = PlayerChipShape,
                        )
                    } else {
                        val library = remember { LibraryStore.get(context) }
                        val liked by library.liked.collectAsState()
                        val saved = remember(metadata, index) { connection.currentSavedSong() }
                        val isLiked = saved != null && liked.any { it.id == saved.id }
                        ClusterButton(
                            onClick = { saved?.let { library.toggleLike(it) } },
                            icon = Icons.Rounded.PlaylistAdd, // placeholder replaced by HeartBurstIcon content below
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            shape = PlayerChipShape,
                            active = isLiked,
                            content = {
                                HeartBurstIcon(isLiked, if (isLiked) PlayerIconButtonColor else PlayerTextButtonColor, Modifier.size(22.dp))
                            },
                        )
                    }
                }
            }

            Spacer(Modifier.height(24.dp))

            // Seek bar: the slim line, or the wave bar when chosen in Player settings.
            var sliderPosition by remember { mutableStateOf<Float?>(null) }
            val safeDuration = duration.coerceAtLeast(0L)
            val shownPosition = sliderPosition?.let { (it * safeDuration).toLong() } ?: position.coerceAtLeast(0L)
            val fraction = if (safeDuration > 0) (shownPosition.toFloat() / safeDuration).coerceIn(0f, 1f) else 0f
            if (PlayerSettings.seekBar == PlayerSeekBar.Wave) {
                Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp).stage(reveal, 0.35f, 0.7f)) {
                    WaveSeekBar(
                        player = player,
                        durationMs = safeDuration,
                        isPlaying = isPlaying,
                        onSeek = { connection.seekTo(it) },
                        accent = PlayerTextButtonColor,
                    )
                }
            } else {
                val view = androidx.compose.ui.platform.LocalView.current
                var lastTick by remember { mutableStateOf(-1) }
                Slider(
                    value = fraction,
                    onValueChange = { v ->
                        sliderPosition = v
                        val tick = (v * 20).toInt()
                        if (tick != lastTick) {
                            lastTick = tick
                            if (PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        }
                    },
                    onValueChangeFinished = {
                        sliderPosition?.let { connection.seekTo((it * safeDuration).toLong()) }
                        sliderPosition = null
                        lastTick = -1
                    },
                    thumb = { InvisibleSliderThumb() },
                    track = { SlimSliderTrack(fraction, Modifier.fillMaxWidth().height(10.dp)) },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp).height(20.dp).stage(reveal, 0.35f, 0.7f),
                )
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp).stage(reveal, 0.35f, 0.7f)) {
                    Text(formatTime(shownPosition), style = MaterialTheme.typography.labelMedium, color = PlayerTextButtonColor.copy(alpha = 0.7f))
                    Spacer(Modifier.weight(1f))
                    Text(
                        if (safeDuration <= 0) ""
                        else if (PlayerSettings.remaining) "-" + formatTime((safeDuration - shownPosition).coerceAtLeast(0))
                        else formatTime(safeDuration),
                        style = MaterialTheme.typography.labelMedium,
                        color = PlayerTextButtonColor.copy(alpha = 0.7f),
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            // Transport.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 32.dp).stage(reveal, 0.42f, 0.8f),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GhostSkipButton(
                    onClick = { connection.seekToPrevious() },
                    enabled = canSkipPrevious,
                    icon = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    direction = -1,
                )
                Spacer(Modifier.width(16.dp))
                val ended = playbackState == Player.STATE_ENDED
                OrbitPlayButton(
                    style = PlayerSettings.playButton,
                    orbit = PlayerSettings.playButton == PlayButtonStyle.Orbit,
                    playing = isPlaying,
                    onClick = {
                        if (ended) {
                            connection.player.seekTo(0, 0)
                            connection.player.playWhenReady = true
                        } else connection.togglePlayPause()
                    },
                    icon = if (ended) Icons.Rounded.Replay else if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (ended) "Replay" else if (isPlaying) "Pause" else "Play",
                )
                Spacer(Modifier.width(16.dp))
                GhostSkipButton(
                    onClick = { connection.seekToNext() },
                    enabled = canSkipNext,
                    icon = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    direction = 1,
                )
            }

            Spacer(Modifier.height(20.dp))

            // Essentials only. Secondary actions live in More.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp).navigationBarsPadding().stage(reveal, 0.52f, 0.9f),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ActionPill(Icons.Rounded.QueueMusic, "Up next", queueOpen, Modifier.weight(1f)) { queueOpen = true }
                ActionPill(Icons.Rounded.Lyrics, "Lyrics", lyricsOpen, Modifier.weight(1f)) { lyricsOpen = !lyricsOpen }
                ActionPill(Icons.Rounded.MoreVert, "More", false, Modifier.weight(1f)) { trayOpen = true }
            }
        }
    }

    if (trayOpen) {
        PlayerTray(connection, stopAfterSongActive = stopAfterSongId != null,
            onStopAfterSong = { SleepTimer.cancel(); stopAfterSongId = mediaId },
            onCancelStopAfterSong = { stopAfterSongId = null }, onQueue = { trayOpen = false; queueOpen = true }, onDismiss = { trayOpen = false })
    }
    if (queueOpen) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { queueOpen = false },
            sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            com.orismusic.client.ui.screens.QueueScreen(
                connection = connection,
                modifier = Modifier.fillMaxWidth().fillMaxHeight(0.72f).navigationBarsPadding(),
                onBack = { queueOpen = false },
                onOpenPlayer = { queueOpen = false },
                inSheet = true,
            )
        }
    }
    if (offsetDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { offsetDialog = false },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { offsetDialog = false }) { Text("Done") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { com.orismusic.client.settings.LyricTiming.set(mediaId, 0) }) { Text("Reset") } },
            title = { Text("Lyrics timing") },
            text = {
                val lyricOffset = com.orismusic.client.settings.LyricTiming.offset(mediaId)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.TextButton(onClick = { com.orismusic.client.settings.LyricTiming.set(mediaId, lyricOffset - 100) }) { Text("-100ms") }
                    Text((if (lyricOffset >= 0) "+" else "") + lyricOffset + "ms")
                    androidx.compose.material3.TextButton(onClick = { com.orismusic.client.settings.LyricTiming.set(mediaId, lyricOffset + 100) }) { Text("+100ms") }
                }
            },
        )
    }
}

/**
 * Square artwork with a three-page carousel: swipe left/right to skip, pages off centre
 * shrink and fade, double tap edges to jump ten seconds, centre to play or pause.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ArtworkCarousel(
    connection: PlayerConnection,
    side: androidx.compose.ui.unit.Dp,
    onBounds: (androidx.compose.ui.geometry.Rect) -> Unit,
    alphaOf: () -> Float,
    reveal: () -> Float,
    onResolved: (String?) -> Unit,
    full: Boolean = false,
) {
    val player = connection.player
    val index by connection.currentMediaItemIndex.collectAsState()
    val pagerState = rememberPagerState(initialPage = 1) { 3 }

    LaunchedEffect(pagerState.settledPage) {
        when (pagerState.settledPage) {
            0 -> if (index > 0 || player.hasPreviousMediaItem()) connection.seekToPrevious()
            2 -> connection.seekToNext()
        }
    }
    LaunchedEffect(index) {
        if (pagerState.currentPage != 1) pagerState.scrollToPage(1)
    }

    fun itemAt(page: Int): androidx.media3.common.MediaItem? {
        val target = index + (page - 1)
        return runCatching { if (target in 0 until player.mediaItemCount) player.getMediaItemAt(target) else null }.getOrNull()
    }

    HorizontalPager(
        state = pagerState,
        modifier = (if (full) Modifier.fillMaxSize() else Modifier.size(side))
            .androidx_pos(onBounds),
        pageSpacing = if (full) 0.dp else 16.dp,
        flingBehavior = PagerDefaults.flingBehavior(
            state = pagerState,
            snapPositionalThreshold = when (PlayerSettings.swipeSensitivity) {
                SwipeSensitivity.Low -> 0.5f
                SwipeSensitivity.Regular -> 0.35f
                SwipeSensitivity.High -> 0.2f
            },
        ),
    ) { page ->
        val item = itemAt(page)
        val pageOffset = abs((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val t = 1f - pageOffset
                    val s = if (full) 1f else lerp(0.85f, 1f, t)
                    scaleX = s; scaleY = s
                    alpha = if (full) t else lerp(0.3f, 1f, t)
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { offset ->
                            val pos = connection.player.currentPosition
                            when {
                                offset.x < size.width / 3f -> connection.seekTo((pos - 10_000).coerceAtLeast(0))
                                offset.x > size.width * 2f / 3f -> connection.seekTo(pos + 10_000)
                                else -> connection.togglePlayPause()
                            }
                        },
                    )
                },
        ) {
            if (full) Artwork(
                item?.mediaMetadata?.artworkUri?.toString(), Modifier.fillMaxSize().graphicsLayer { alpha = alphaOf() },
                androidx.compose.ui.graphics.RectangleShape, item?.mediaMetadata?.title?.toString(), px = 1200, onResolved = onResolved,
            ) else StyledArtwork(item?.mediaMetadata?.artworkUri?.toString(),
                item?.mediaMetadata?.title?.toString(), Modifier.fillMaxSize(), onResolved = onResolved,
                pictureAlpha = alphaOf, plateAlpha = { ((reveal() - 0.1f) / 0.5f).coerceIn(0f, 1f) })
        }
    }
}

private fun Modifier.androidx_pos(onBounds: (androidx.compose.ui.geometry.Rect) -> Unit): Modifier =
    this.onGloballyPositioned { onBounds(it.boundsInRoot()) }

/** Body rows arrive in order as the sheet opens: fade in and settle up from a short offset. */
private fun Modifier.stage(reveal: () -> Float, from: Float, to: Float, rise: Float = 18f): Modifier =
    graphicsLayer {
        val p = ((reveal() - from) / (to - from)).coerceIn(0f, 1f)
        alpha = p
        translationY = (1f - p) * rise * density
    }

@Composable
private fun ActionPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val container by androidx.compose.animation.animateColorAsState(
        if (active) PlayerTextButtonColor else PlayerTextButtonColor.copy(alpha = 0.12f), OrisMotion.quick(), label = "pill bg",
    )
    val content = if (active) PlayerIconButtonColor else PlayerTextButtonColor
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = modifier.height(48.dp).semantics { contentDescription = if (label == "Up next") "Queue" else label },
    ) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(icon, null, Modifier.size(20.dp), tint = content)
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = content, maxLines = 1)
        }
    }
}
