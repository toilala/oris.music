package com.orismusic.client.ui.player

/*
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.orismusic.client.ui.utils.stableStatusBars
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.border
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import com.orismusic.client.settings.SkipGlyph
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.OndemandVideo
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.orismusic.client.ui.glass.glassRoot
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.composed
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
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
import com.orismusic.client.extensions.metadata
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.PlayButtonStyle
import com.orismusic.client.settings.PlayerBackgroundStyle
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.SwipeSensitivity
import com.orismusic.client.playback.SleepMode
import com.orismusic.client.playback.SleepTimer
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.DiagnosticFailureBanner
import com.orismusic.client.utils.formatTime
import kotlin.math.abs
import kotlin.math.min

/**
 * Smootherstep, 6t^5 - 15t^4 + 10t^3: slope and curvature are both zero at either end, so a fade
 * drawn along it eases in from nothing and settles into nothing, with no line where it starts or
 * where it finishes. Copied from BitChord (GPL-3.0), sharedUi .../ui/graphics/FadeCurve.kt, the
 * way the other ports keep their credits.
 */
private fun smootherStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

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
    onCoverVisible: (Boolean) -> Unit = {},
    onSheetPull: (Float) -> Unit = {},
    onSheetRelease: (Float, Float) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val metadata by connection.currentMetadata.collectAsState()
    val isPlaying by connection.isPlaying.collectAsState()
    var canvasArtwork by remember { mutableStateOf<com.orismusic.client.canvas.CanvasArtwork?>(null) }
    LaunchedEffect(metadata, PlayerSettings.canvas) {
        canvasArtwork = null
        if (!PlayerSettings.canvas) return@LaunchedEffect
        val m = connection.player.currentMediaItem?.metadata ?: return@LaunchedEffect
        canvasArtwork = com.orismusic.client.canvas.VideoCanvasProvider.getCanvasForVideo(
            m.id, m.title, m.artists.joinToString { it.name }, m.duration.toLong(), m.musicVideoType,
        )
    }
    // Every transport key answers the finger. The like, the seek end, the volume bar and a lyric
    // tap already ticked; play, pause, next and previous were the silent ones, on every face.
    val transportView = androidx.compose.ui.platform.LocalView.current
    val transportTick: () -> Unit = {
        if (com.orismusic.client.settings.PlayerSettings.haptics) {
            transportView.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
        }
    }
    val playbackState by connection.playbackState.collectAsState()
    val repeatMode by connection.repeatMode.collectAsState()
    val shuffle by connection.shuffleModeEnabled.collectAsState()
    val canSkipPrevious by connection.canSkipPrevious.collectAsState()
    val canSkipNext by connection.canSkipNext.collectAsState()
    val index by connection.currentMediaItemIndex.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val smoothState = com.orismusic.client.ui.player.rememberSmoothPositionState(connection)
    val duration by connection.duration.collectAsState()
    val player = connection.player

    val mediaId = player.currentMediaItem?.mediaId.orEmpty()
    // A tag fixed in the library reaches the player too: the header shows the corrected title,
    // artist and cover, because a fix that stops at the library reads as the fix not working.
    val tagOverride = com.orismusic.client.library.TagOverrides.of(mediaId)
    val art = tagOverride?.cover ?: metadata?.artworkUri?.toString()
    val title = tagOverride?.title ?: metadata?.title?.toString().orEmpty()
    val artist = tagOverride?.artist ?: metadata?.artist?.toString().orEmpty()
    val artistId = metadata?.extras?.getString("artist_id")

    val transition = com.orismusic.client.ui.player.rememberPlayerPageTransition()
    val deckState = remember { com.orismusic.client.ui.player.PlayerDeckState() }
    // out of the deck; with a page open, up from below the seek bar opens the other page, down
    // pushes the page back into the card or goes back. The seek bar's top marks the strip.
    val swipeSeekTop = remember { floatArrayOf(Float.NaN) }
    var swipeRoot by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val cardMorph = remember { com.orismusic.client.ui.player.CardMorphState() }
    val lyricsOpen = transition.page == com.orismusic.client.ui.player.PlayerPage.LYRICS
    var trayOpen by remember { mutableStateOf(false) }
    var chooserOpen by remember { mutableStateOf(false) }
    // Opening the chooser shrinks the player away and grows the chooser in on the same progress,
    // so the two are one movement rather than a hard cut from one screen to the next.
    val chooserProgress by androidx.compose.animation.core.animateFloatAsState(
        if (chooserOpen) 1f else 0f,
        androidx.compose.animation.core.tween(260, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "chooser progress",
    )
    var lyricsOverlay by remember { mutableStateOf(false) }
    var queueOverlay by remember { mutableStateOf(false) }
    // Video mode: the song's own video over the player, the audio session untouched.
    // It re-arms per song; a failed resolve or stream just closes it and the music plays on.
    var videoMode by remember(mediaId) { mutableStateOf(false) }
    // The video button is only offered while the song can actually play its video: a song whose
    // stream will not resolve is marked here after the first try, so the button never sits there
    // doing nothing. The resolve happens before video mode opens, not after.
    var videoUnavailable by remember(mediaId) { mutableStateOf(false) }
    var videoArming by remember(mediaId) { mutableStateOf(false) }
    val isVideoTrack = remember(mediaId, videoUnavailable) {
        !videoUnavailable && player.currentMediaItem?.metadata?.musicVideoType == "MUSIC_VIDEO_TYPE_OMV"
    }
    LaunchedEffect(videoArming, mediaId) {
        if (!videoArming || mediaId.isBlank()) return@LaunchedEffect
        val stream = runCatching {
            com.orismusic.client.utils.YTPlayerUtils.getVideoPlaybackData(mediaId)
        }.getOrNull()
        videoArming = false
        if (stream != null) videoMode = true else videoUnavailable = true
    }
    var editingSkin by remember { mutableStateOf<com.orismusic.client.settings.PlayerSkin?>(null) }
    // Type is unlisted while he decides what to do with it, so anyone already wearing it falls
    // back to Oris rather than being stuck on a face the chooser no longer offers.
    val activeFace = com.orismusic.client.ui.player.skin.faceOrNull(
        com.orismusic.client.settings.PlayerSettings.skin.takeIf { it != com.orismusic.client.settings.PlayerSkin.Type }
            ?: com.orismusic.client.settings.PlayerSkin.Oris,
    )
    var menuOpen by remember { mutableStateOf(false) }
    var chevronRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var sleepDialog by remember { mutableStateOf(false) }
    val queueOpen = transition.page == com.orismusic.client.ui.player.PlayerPage.QUEUE
    // Pages stay composed while their progress is alive, so a close/spring can finish on screen.
    // Read through derivedStateOf: the progress values change every frame of an open or close,
    // and reading them straight in composition recomposed this whole screen on each of those
    // frames. The gate only flips when a page actually comes or goes.
    val pageOpen by remember(transition) {
        derivedStateOf {
            transition.page != com.orismusic.client.ui.player.PlayerPage.NONE ||
                transition.lyricsProgress > 0.001f || transition.queueProgress > 0.001f
        }
    }
    val likeBurst = remember { com.orismusic.client.ui.player.LikeBurstState() }
    likeBurst.slotProvider = { if (trayOpen) com.orismusic.client.ui.player.LikeSlot.TRAY else if (lyricsOpen) com.orismusic.client.ui.player.LikeSlot.LYRICS else if (queueOpen) com.orismusic.client.ui.player.LikeSlot.QUEUE else com.orismusic.client.ui.player.LikeSlot.PLAYER }
    // Immersive pages slide the controls away; a page grows its header out of the player's
    var lyricsImmersive by remember { mutableStateOf(false) }
    var queueImmersive by remember { mutableStateOf(false) }
    // Lyrics take the height the controls free when they slide away; immersive counts as fullscreen.
    val pageHeightShare by animateFloatAsState(if (lyricsOpen && lyricsImmersive) 1f else 0.55f, OrisMotion.standard(), label = "page height")
    // The cover breathes with playback: a touch bigger while playing, a little grey when stopped.
    // The mirror under it rides the same zoom so the two stay matched pixel for pixel.
    val coverZoom by animateFloatAsState(if (isPlaying) 1.05f else 1f, OrisMotion.standard(), label = "coverZoom")
    val coverSaturation by animateFloatAsState(if (isPlaying) 1f else 0.8f, OrisMotion.standard(), label = "coverSaturation")
    transition.closeNeedsPreparing = { (lyricsImmersive && transition.page == com.orismusic.client.ui.player.PlayerPage.LYRICS) || (queueImmersive && transition.page == com.orismusic.client.ui.player.PlayerPage.QUEUE) }
    LaunchedEffect(transition.page) {
        if (transition.page == com.orismusic.client.ui.player.PlayerPage.NONE) { lyricsImmersive = false; queueImmersive = false }
    }
    val controlsHidden = animateFloatAsState(
        if ((lyricsImmersive && lyricsOpen) || (queueImmersive && queueOpen)) 1f else 0f,
        androidx.compose.animation.core.tween(420, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)),
        label = "controlsHide",
    )
    val pageProgress = remember(transition) { PageProgress(transition) }
    var titleSourceRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var artworkSourceRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // Composition gates flip once per open and once per close; the animation itself is read
    // in graphicsLayer/draw blocks so the player doesn't recompose on every frame of it.
    val coverShown by remember { derivedStateOf { pageProgress.value < 0.999f } }
    val pageShown by remember { derivedStateOf { pageProgress.value > 0.001f } }
    val morphCoverShown by remember { derivedStateOf { pageProgress.value > 0.001f && pageProgress.value < 0.999f && artworkSourceRect?.let { it.width > 1f } == true } }
    val morphTitleShown by remember { derivedStateOf { pageProgress.value > 0f } }
    var offsetDialog by remember { mutableStateOf(false) }
    // "Finish current song": pause when the track changes or the queue ends.
    var stopAfterSongId by remember { mutableStateOf<String?>(null) }
    var sleepMode by remember { mutableStateOf(SleepMode.Pause) }
    val sleepTimerEnd by SleepTimer.endsAt.collectAsState()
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

    LaunchedEffect(pageOpen) { onCoverVisible(!pageOpen) }
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onCoverVisible(true) } }

    // The wash follows the app theme: charcoal (or black in AMOLED) in dark, warm paper in light.
    // Player ink is always white, so with no cover to wash there is nothing to darken the light
    // theme's paper: the base stays dark instead, and the controls stay readable either way.
    val playerBase = if (art == null) Color(0xFF0B0B0D) else MaterialTheme.colorScheme.background
    // The ink rule: read the backdrop the player actually draws, take its luminance after the
    // wash that darkens it, and wear dark ink above 0.55 or white below. Latched per song by the
    // key, so a busy cover cannot flip the text mid-track.
    val artTint = com.orismusic.client.ui.components.rememberArtworkColor(art)
    val themeBackground = MaterialTheme.colorScheme.background
    val luminanceInk = remember(artTint, themeBackground) {
        val backdrop = artTint ?: themeBackground
        val lum = 0.2126f * backdrop.red + 0.7152f * backdrop.green + 0.0722f * backdrop.blue
        val wash = (0.45f + (lum - 0.5f).coerceIn(0f, 0.4f)).coerceIn(0f, 0.85f)
        lum * (1f - wash) > 0.55f
    }
    // The default face paints the dark room above, so its words are always light, and that is a
    // fact about the page it draws rather than a guess from the cover. The other faces put words
    // on their own surfaces and keep the luminance rule.
    // The brutalist Look is a paper page whatever skin the look carries, so it takes the same
    // ink rule the other faces take rather than the dark room's fixed light words.
    val brutalistPage = com.orismusic.client.settings.AppearanceSettings.brutalist
    val darkInk = if (activeFace == null && !brutalistPage) false else luminanceInk
    androidx.compose.runtime.SideEffect { com.orismusic.client.ui.player.PlayerInk.dark = darkInk }
    val rootDensity = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier.fillMaxSize().background(playerBase)
            .graphicsLayer {
                // The player steps back rather than vanishing: it shrinks a little and lets the
                // chooser come forward over it.
                if (chooserProgress > 0.001f) {
                    val k = 1f - 0.06f * chooserProgress
                    scaleX = k; scaleY = k
                    alpha = 1f - chooserProgress
                }
            }
            .sheetClosePull(
                enabled = { transition.page == PlayerPage.NONE && !lyricsOverlay && !queueOverlay },
                // A touch that starts on the seek row is the scrubber's, even if the finger drifts
                // down before it moves sideways. Measured in root coordinates because this layer
                // sits on the player's root, while the row's top is recorded in the chrome's.
                inSeekRow = { y ->
                    val chrome = swipeRoot
                    val top = swipeSeekTop[0]
                    if (chrome == null || top.isNaN()) false
                    else {
                        val bandTop = chrome.localToRoot(androidx.compose.ui.geometry.Offset(0f, top)).y
                        y >= bandTop && y <= bandTop + with(rootDensity) { SeekRowBand.toPx() }
                    }
                },
                onPull = onSheetPull,
                onRelease = onSheetRelease,
            )) {
        // The brutalist Look is its own page whatever skin the look was saved with. The look
        // stores the Oris player style, and asking the skin alone put the Oris face underneath,
        // so the brutalist rules were drawn straight across the Oris sleeve. The language decides
        // first, then the skin.
        if (brutalistPage) {
            val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
            val likedSongs by library.liked.collectAsState()
            val savedSong = remember(metadata, index) { connection.currentSavedSong() }
            com.orismusic.client.ui.player.BrutalistPlayer(
                title = title, artist = artist, art = art, artAlpha = artworkAlpha,
                position = position, duration = duration,
                playing = isPlaying, onSeekTo = { ms -> connection.seekTo(ms) },
                onPlayPause = { transportTick(); connection.togglePlayPause() },
                onNext = { transportTick(); connection.seekToNext() }, onPrevious = { transportTick(); connection.seekToPrevious() },
                onCollapse = onCollapse,
                liked = savedSong != null && likedSongs.any { it.id == savedSong.id },
                onToggleLike = { savedSong?.let { song -> library.toggleLike(song) } },
                onOpenLyrics = { lyricsOverlay = true },
                onOpenQueue = { queueOverlay = true },
                onOpenMenu = { trayOpen = true },
            )
        } else if (activeFace == null) {
        // The room is dark whatever the app theme is. This face is a page lit by the record, and
        // in light mode it used to inherit the theme's pale background, which killed the bloom,
        // left the sleeve floating on grey and put white words on it. A face that paints its own
        // page cannot be broken by the theme it is opened in.
        Box(Modifier.fillMaxSize().background(Color(0xFF0B0B0D)))
        val ambient = rememberAmbientColors()
        FollowPicture(ambient, art)
        // The room. The player is no longer a photograph of the cover: it is a dark page with one
        // soft bloom of the cover's own loudest colour behind the sleeve. The room never changes,
        // only the light in it, which is why a pale sleeve, a dark one and a busy one all land on
        // the same readable page. Pausing lets the light down so a paused player reads as a room
        // that went quiet.
        // The light changes with the song, so it eases from one colour to the next instead of
        // cutting, and it keeps the last real colour while the next sleeve is still being sampled.
        // A hard switch on the room colour read as a flash between tracks.
        val tintFrom = remember { mutableStateOf(Color(0xFF26242B)) }
        val tintTo = remember { mutableStateOf(Color(0xFF26242B)) }
        val tintFade = remember { androidx.compose.animation.core.Animatable(1f) }
        LaunchedEffect(artTint) {
            val next = artTint ?: return@LaunchedEffect
            tintFrom.value = tintTo.value
            tintTo.value = next
            tintFade.snapTo(0f)
            tintFade.animateTo(1f, tween(900))
        }
        val roomTint = androidx.compose.ui.graphics.lerp(tintFrom.value, tintTo.value, tintFade.value)
        val roomLight by animateFloatAsState(if (isPlaying) 1f else 0.58f, tween(560), label = "room light")
        // The light in the room breathes. Its reach opens and closes by a few per cent and its
        // centre drifts a hair, on two slow periods that never line up, so the bloom is never
        // quite the same shape twice and the page reads as lit rather than painted. The clock is
        // read in the draw phase only, so a moving light costs no recomposition. Paused, the room
        // holds still where the breath stopped, and the dim above takes it down.
        val breath = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
        LaunchedEffect(isPlaying) {
            if (!isPlaying) return@LaunchedEffect
            var last = 0L
            while (true) {
                androidx.compose.runtime.withFrameNanos { now ->
                    if (last != 0L) breath.floatValue += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                    last = now
                }
            }
        }
        if (PlayerSettings.backgroundStyle == PlayerBackgroundStyle.Solid) {
            Box(Modifier.fillMaxSize().background(Color.Black))
        } else {
            Box(
                Modifier.fillMaxSize().drawBehind {
                    val t = breath.floatValue
                    val centre = androidx.compose.ui.geometry.Offset(
                        size.width * (0.5f + 0.012f * kotlin.math.sin(t * 0.21f)),
                        size.height * (0.33f + 0.009f * kotlin.math.cos(t * 0.17f)),
                    )
                    // Two periods, so the swell never lands on the same beat twice.
                    val swell = 1f + 0.040f * kotlin.math.sin(t * 0.23f) + 0.018f * kotlin.math.sin(t * 0.11f + 1.7f)
                    val reach = size.width * 1.02f * swell
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                roomTint.copy(alpha = 0.52f * roomLight),
                                roomTint.copy(alpha = 0.15f * roomLight),
                                Color.Transparent,
                            ),
                            center = centre,
                            radius = reach,
                        ),
                        radius = reach,
                        center = centre,
                    )
                },
            )
        }

        val density = androidx.compose.ui.platform.LocalDensity.current
        var badge by remember(mediaId) { mutableStateOf<androidx.media3.common.Format?>(null) }
        androidx.compose.runtime.DisposableEffect(player, mediaId) {
            fun read() {
                val group = player.currentTracks.groups.firstOrNull { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected && it.length > 0 }
                badge = group?.getTrackFormat(0)
            }
            read()
            val listener = object : Player.Listener {
                override fun onTracksChanged(tracks: androidx.media3.common.Tracks) = read()
            }
            player.addListener(listener)
            onDispose { player.removeListener(listener) }
        }
        // The shown-height status bar inset: the bar can be hidden while the player is up, and
        // pages laid out against the live inset would slide up into the camera strip.
        val topInset = WindowInsets.stableStatusBars.asPaddingValues().calculateTopPadding()

        BoxWithConstraints(Modifier.fillMaxSize()) {
            val h = maxHeight
            val w = maxWidth
            val sideGap = 32.dp
            // The sleeve, the line being sung, the words and the transport are one block, read
            // from the top down. The sleeve takes what the width allows and never more than the
            // room above the words, and the air left over sits under the transport, so the eye
            // never crosses a dead band in the middle of the room.
            // The cover is the page, to his reference: full bleed to both screen edges, no inset,
            // no corner radius, no border, nothing framing it. Its foot dissolves into the cover's
            // own colour, and the title and artist sit on that dissolve instead of under a card.
            // The cover is a band of the screen's own height, not the picture's aspect: square and
            // wide covers then land the same way, and the picture is fitted inside it. To BitChord's
            // now-playing screen, which he named as the reference.
            val coverSide = h * 0.58f
            val blockTop = topInset

            val glassState = remember { com.orismusic.client.ui.glass.GlassState() }
            if (coverShown) {
              Box(Modifier.fillMaxSize().graphicsLayer { alpha = 1f - pageProgress.value }) {
              Box(Modifier.fillMaxSize().glassRoot(glassState)) {
                // coverMorphFade): no hard junction, frost blur or not.
                // The sleeve. One object filling the room, not a picture hung on a wall: the inset
                // is a hair either side, so it reads as the page's subject. A real shadow and a
                // hairline of light along the top edge are what make it sit off the wall.
                Box(
                    Modifier.align(Alignment.TopCenter)
                        .padding(top = blockTop)
                        .fillMaxWidth()
                        .height(coverSide)
                        // The page's own cover steps aside while the flying cover is in the air, and
                        // comes back on the frame the fly lands: two copies a few pixels apart is the
                        // classic tell.
                        .graphicsLayer { alpha = artworkAlpha() }
                        // The foot dissolves into the page on BitChord's curve rather than a
                        // straight ramp: smootherstep has no slope at either end, so the fade has
                        // no line where it starts and none where it finishes.
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colorStops = Array(17) { i ->
                                        val t = i / 16f
                                        t to Color.Black.copy(alpha = 1f - smootherStep(t))
                                    },
                                    startY = size.height * 0.58f,
                                    endY = size.height,
                                ),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        }
                ) {
                // Nothing frames the cover: no shape, no border, no shadow, no hairline. Its foot
                // dissolves into the page, so there is no edge to read there either.
                Box(
                    Modifier.fillMaxSize(),
                ) {

                    ArtworkCarousel(connection, 0.dp, { r -> artworkSourceRect = r; onArtworkBounds(r) }, artworkAlpha, reveal, onArtworkResolved, full = true, sleeve = false,
                        zoom = { coverZoom }, saturation = { coverSaturation },
                        // Holding the player is the way into the style chooser: the same gesture
                        // that means "what is this" everywhere else in the app.
                        onLongPressArt = { chooserOpen = true },
                        onDoubleTapArt = { local ->
                            val song = connection.currentSavedSong()
                            val lib = com.orismusic.client.library.LibraryStore.get(context)
                            val liked = song != null && lib.liked.value.any { it.id == song.id }
                            val root = artworkSourceRect?.let { androidx.compose.ui.geometry.Offset(it.left + local.x, it.top + local.y) } ?: local
                            likeBurst.likeFromDoubleTap(root, liked) { song?.let { lib.toggleLike(it) } }
                        })
                    if (PlayerSettings.canvas && canvasArtwork != null) {
                        com.orismusic.client.canvas.CanvasArtworkPlayer(
                            primaryUrl = canvasArtwork?.animated,
                            fallbackUrl = canvasArtwork?.videoUrl,
                            isPlaying = isPlaying,
                            connection = connection,
                            clipStartMs = canvasArtwork?.clipStartMs,
                            clipEndMs = canvasArtwork?.clipEndMs,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.32f), 0.2f to Color.Transparent),
                        ),
                    )
                    // One sweep of light across the sleeve when the song changes: a record turning
                    // over. Once, briefly, and nothing else moves.
                    val sweep = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(mediaId) {
                        sweep.snapTo(0f)
                        kotlinx.coroutines.delay(240)
                        sweep.animateTo(1f, tween(780, easing = androidx.compose.animation.core.LinearEasing))
                    }
                    if (sweep.value > 0.001f && sweep.value < 0.999f) {
                        Box(
                            Modifier.fillMaxSize().drawBehind {
                                val x = size.width * (sweep.value * 1.7f - 0.35f)
                                val band = size.width * 0.40f
                                drawRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.075f), Color.Transparent),
                                        start = androidx.compose.ui.geometry.Offset(x - band, 0f),
                                        end = androidx.compose.ui.geometry.Offset(x + band, size.height),
                                    ),
                                )
                            },
                        )
                    }
                    if (isVideoTrack && !videoMode) {
                        Row(
                            Modifier
                                .align(Alignment.TopEnd)
                                .statusBarsPadding()
                                .padding(top = 56.dp, end = 16.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .semantics(mergeDescendants = true) {
                                    contentDescription = "Play the video"
                                    role = androidx.compose.ui.semantics.Role.Button
                                }
                                .pressClickable({ videoArming = true }, 0.92f)
                                .heightIn(min = 48.dp)
                                .padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.OndemandVideo, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.size(5.dp))
                            Text("Video", style = MaterialTheme.typography.labelMedium, color = Color.White)
                        }
                    }
                }
                }
              }
              com.orismusic.client.ui.glass.ControlsShade(
                  progressProvider = reveal,
                  maxHeight = h,
                  glareProvider = ambient::glare,
              )
              // The way out, in the corner every other face puts it. This face had no visible
              // control at all: the sheet swipe was the only way back, which is not a thing to
              // make anyone guess at. The disc keeps it legible on a pale sleeve.
              Box(
                  Modifier.align(Alignment.TopStart).statusBarsPadding().padding(start = 8.dp, top = 4.dp)
                      .size(44.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.26f))
                      .pressClickable(onCollapse, 0.9f),
                  contentAlignment = Alignment.Center,
              ) {
                  Icon(
                      Icons.Rounded.KeyboardArrowDown, "Collapse",
                      tint = Color.White.copy(alpha = 0.92f), modifier = Modifier.size(22.dp),
                  )
              }
                Box(Modifier.align(Alignment.TopStart).offset(y = topInset + 24.dp)) {
                    DiagnosticFailureBanner(
                        currentMediaId = mediaId,
                        onRetry = {
                            connection.player.prepare()
                            connection.player.playWhenReady = true
                        },
                    )
                }
              }
            }
            // The sleeve's reflection, under it: the print lies on the room and the room gives it
            // back, mirrored across the sleeve's own bottom edge and dimming as it falls away. It
            // is the cover treatment rather than decoration: the sleeve is the one object on the
            // page, so it is the one thing that casts anything.
            if (coverShown) SleeveReflection(
                art = art,
                title = title,
                top = blockTop + coverSide,
                sleeve = coverSide,
                height = coverSide * 0.34f,
                strength = { 1f - pageProgress.value },
            )
            // The cover's veil fades out with the cover; keep the same wash under the pages so the
            // lyrics and queue sit on the colour the player has.
            if (PlayerSettings.backgroundStyle != PlayerBackgroundStyle.Solid) CoverVeil(art, { pageProgress.value }, Modifier.fillMaxSize(), from = 0.5f)
            com.orismusic.client.ui.player.ExpandingCardSurface(transition, cardMorph, Modifier.align(Alignment.TopStart))
            if (pageShown) {
                Column(Modifier.align(Alignment.TopStart).fillMaxWidth().height(h * pageHeightShare).stableStatusBarsPadding()
                    .pagePullClose(onDown = { transition.back() }, onUp = {
                        transition.open(if (transition.page == com.orismusic.client.ui.player.PlayerPage.LYRICS) com.orismusic.client.ui.player.PlayerPage.QUEUE else com.orismusic.client.ui.player.PlayerPage.LYRICS)
                    })
                    .graphicsLayer { val pp = pageProgress.value; alpha = pp; translationY = (1f - pp) * 36.dp.toPx() }) {
                    Row(
                        Modifier.fillMaxWidth().padding(start = 36.dp, end = 24.dp, top = 28.dp, bottom = 10.dp).stage(reveal, 0.05f, 0.4f),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(60.dp).clip(RoundedCornerShape(10.dp)).clickable { transition.close() }) {
                            Artwork(art, Modifier.fillMaxSize(), RoundedCornerShape(10.dp), title, px = 200)
                        }
                        Spacer(Modifier.width(18.dp))
                        // The header's title and artist are the morphing copy flown up from the
                        Spacer(Modifier.weight(1f))
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        androidx.activity.compose.BackHandler { transition.back() }
                        if (transition.page == com.orismusic.client.ui.player.PlayerPage.QUEUE || transition.queueProgress > 0.001f) {
                            com.orismusic.client.ui.screens.QueueScreen(
                                connection = connection,
                                modifier = Modifier.fillMaxSize().pageTransitionLayer(com.orismusic.client.ui.player.PlayerPage.QUEUE, transition, cardMorph) { transition.queueProgress },
                                onBack = { transition.close() },
                                onOpenPlayer = { transition.close() },
                                inSheet = true,
                                onImmersiveChange = { queueImmersive = it },
                                pageProgress = { transition.queueProgress }, morph = cardMorph,
                            )
                        }
                        if (transition.page == com.orismusic.client.ui.player.PlayerPage.LYRICS || transition.lyricsProgress > 0.001f) {
                            LyricsPane(connection, onClose = { transition.close() }, embedded = true, onImmersiveChange = { lyricsImmersive = it },
                                pageProgress = { transition.lyricsProgress }, morph = cardMorph,
                                modifier = Modifier.pageTransitionLayer(com.orismusic.client.ui.player.PlayerPage.LYRICS, transition, cardMorph, modulateAlpha = true) { transition.lyricsProgress }
                                    // A named state for the gesture check: the page is open only when
                                    // this node is in the tree, whatever the lyrics themselves say.
                                    .semantics { contentDescription = "Lyrics page" })
                        }
                    }
                }
            }

            // Seek bar: slim, thick or wave, chosen in Player settings.
            // Title, seek and transport share one column so a larger font pushes them apart
            // instead of overlapping; the weights keep the proportions of the reference.
            // The block starts under the sleeve instead of hugging the bottom edge. Pinned low,
            // it opened a dead band in the middle of the room that the eye rested on, and the sung
            // line was left sitting on the bottom edge. The column now runs to the bottom of the
            // room and the air it has left over falls between the transport and the chips.
            // The page's own buttons sit at the top right of the room, over the page itself: the
            // words block now starts under the sleeve, and these belong to the page, not to it.
                if (pageShown) {
                    val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
                    val likedSongs by library.liked.collectAsState()
                    val savedSong = remember(metadata, index) { connection.currentSavedSong() }
                    val isLiked = savedSong != null && likedSongs.any { it.id == savedSong.id }
                    Row(Modifier.fillMaxWidth().height(64.dp).padding(start = sideGap, end = 16.dp).padding(top = topInset + 8.dp).graphicsLayer {
                        // Source coupling: the page's buttons live in the controls group, so the
                        // immersive scroll hides them with the seek bar and transport.
                        val hidden = controlsHidden.value
                        alpha = pageProgress.value * (1f - hidden)
                        translationY = hidden * size.height * 0.55f
                        letTouchesThroughWhenHidden()
                    }, horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                        PressScaleActionButton(
                            icon = if (isLiked) com.orismusic.client.R.drawable.flagship_heart else com.orismusic.client.R.drawable.flagship_heart_outline,
                            label = if (isLiked) "Unlike" else "Like",
                            tint = if (isLiked) Color.White else Color.White.copy(alpha = 0.85f),
                            containerColor = Color.White.copy(alpha = if (isLiked) 0.30f else 0.15f),
                            onClick = { savedSong?.let { song -> likeBurst.likeFromButton(if (lyricsOpen) com.orismusic.client.ui.player.LikeSlot.LYRICS else com.orismusic.client.ui.player.LikeSlot.QUEUE, isLiked) { library.toggleLike(song) } } },
                            modifier = Modifier.likeButtonTarget(likeBurst, if (lyricsOpen) com.orismusic.client.ui.player.LikeSlot.LYRICS else com.orismusic.client.ui.player.LikeSlot.QUEUE),
                        )
                        if (lyricsOpen) {
                            TonalRoundButton(com.orismusic.client.ui.theme.OrisIcons.MoreVert, "Lyrics options", false, size = 34.dp) { offsetDialog = true }
                        }
                    }
                }
            // The controls sit where they sat in the build he was happy with: the sleeve ends
            // just above them, the title opens the block, and the seek, the transport and the
            // chips follow it in one column. Nothing is set on the artwork and nothing is
            // squeezed into the fade, so the words stay legible on a pale cover and a dark one.
            Column(Modifier.align(Alignment.TopStart).offset(y = h * 0.55f).fillMaxWidth().height(h * 0.385f)
                .pageSwipeRouter(transition, deckState, cardMorph, { controlsHidden.value }, swipeSeekTop)
                .onGloballyPositioned { swipeRoot = it }) {
                if (coverShown) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = sideGap).stage(reveal, 0.25f, 0.6f).graphicsLayer { alpha = 1f - pageProgress.value },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Crossfade(targetState = title, label = "title fade", modifier = Modifier.weight(1f, fill = false).onGloballyPositioned { if (!pageOpen) titleSourceRect = it.boundsInRoot() }) { t ->
                                    Text(
                                        t,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = PlayerTextButtonColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.basicMarquee(iterations = 1, initialDelayMillis = 3000, velocity = 30.dp),
                                    )
                                }
                                if (PlayerSettings.showFormatBadge) badge?.let { streamBadge(it, PlayerSettings.showFormatSampleRate) }?.let { StreamBadge(it, Modifier.padding(start = 10.dp)) }
                            }
                            Spacer(Modifier.height(2.dp))
                            Crossfade(targetState = artist, label = "artist fade") { a ->
                                Text(
                                    a,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = PlayerTextButtonColor.copy(alpha = 0.7f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = if (artistId != null) Modifier.clickable { onOpenArtist(artistId, artist) } else Modifier,
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        // The two things a thumb reaches for on the title row, where the build he
                        // liked put them: the heart and the way into the rest of the menu.
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically) {
                            val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
                            val likedSongs by library.liked.collectAsState()
                            val savedSong = remember(metadata, index) { connection.currentSavedSong() }
                            val isLiked = savedSong != null && likedSongs.any { it.id == savedSong.id }
                            PressScaleActionButton(
                                icon = if (isLiked) com.orismusic.client.R.drawable.flagship_heart else com.orismusic.client.R.drawable.flagship_heart_outline,
                                label = if (isLiked) "Unlike" else "Like",
                                tint = if (isLiked) Color.White else Color.White.copy(alpha = 0.85f),
                                containerColor = Color.White.copy(alpha = if (isLiked) 0.30f else 0.15f),
                                onClick = { savedSong?.let { song -> likeBurst.likeFromButton(com.orismusic.client.ui.player.LikeSlot.PLAYER, isLiked) { library.toggleLike(song) } } },
                                modifier = Modifier.likeButtonTarget(likeBurst, com.orismusic.client.ui.player.LikeSlot.PLAYER),
                            )
                            PressScaleActionButton(
                                icon = com.orismusic.client.R.drawable.flagship_expand_less,
                                label = "Player menu",
                                tint = Color.White.copy(alpha = 0.90f),
                                containerColor = Color.White.copy(alpha = 0.15f),
                                onClick = { menuOpen = true },
                                modifier = Modifier.onGloballyPositioned { chevronRect = it.boundsInRoot() },
                            )
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().weight(1f).onGloballyPositioned { coords -> swipeRoot?.let { r -> swipeSeekTop[0] = r.localPositionOf(coords, androidx.compose.ui.geometry.Offset.Zero).y } }.graphicsLayer {
                    val hidden = controlsHidden.value
                    alpha = 1f - hidden
                    translationY = hidden * size.height * 0.55f
                    letTouchesThroughWhenHidden()
                }) {
                    Spacer(Modifier.weight(1f))
                    OrisSeekSection(connection, player, smoothState, duration, isPlaying, sideGap, reveal)
                    Spacer(Modifier.weight(3.4f))
                    Box(if (lyricsOpen && PlayerSettings.skin == com.orismusic.client.settings.PlayerSkin.Label) Modifier.fillMaxWidth(0.62f).align(Alignment.End) else Modifier.fillMaxWidth()) {
                        FlagshipTransportRow(
                            player = player,
                            isPlaying = isPlaying,
                            ended = playbackState == Player.STATE_ENDED,
                            canPrevious = canSkipPrevious,
                            canNext = canSkipNext,
                            onPrevious = { transportTick(); connection.seekToPrevious() },
                            onPlayPause = {
                                if (playbackState == Player.STATE_ENDED) {
                                    connection.player.seekTo(0, 0)
                                    connection.player.playWhenReady = true
                                } else { transportTick(); connection.togglePlayPause() }
                            },
                            onNext = { transportTick(); connection.seekToNext() },
                            layout = com.orismusic.client.settings.PlayerSettings.transportButtons,
                            queueOpen = queueOpen,
                            onQueue = { transition.open(com.orismusic.client.ui.player.PlayerPage.QUEUE) },
                            repeatMode = repeatMode,
                            onRepeat = { connection.toggleRepeatMode() },
                            modifier = Modifier.height(88.dp).stage(reveal, 0.42f, 0.8f),
                        )
                    }
                    Spacer(Modifier.weight(0.5f))
                    run {
                        val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
                        val likedSongs by library.liked.collectAsState()
                        val savedSong = remember(metadata, index) { connection.currentSavedSong() }
                        val isLiked = savedSong != null && likedSongs.any { it.id == savedSong.id }
                        Row(
                            Modifier.fillMaxWidth().stage(reveal, 0.5f, 0.85f).graphicsLayer { alpha = 1f - pageProgress.value },
                            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ClusterButton({ savedSong?.let { song -> likeBurst.likeFromButton(com.orismusic.client.ui.player.LikeSlot.PLAYER, isLiked) { library.toggleLike(song) } } },
                                if (isLiked) com.orismusic.client.ui.theme.OrisIcons.Favorite else com.orismusic.client.ui.theme.OrisIcons.FavoriteBorder,
                                "Like", PlayerChipShape, active = isLiked, ghost = true,
                                modifier = Modifier.likeButtonTarget(likeBurst, com.orismusic.client.ui.player.LikeSlot.PLAYER))
                            ClusterButton({ transition.open(com.orismusic.client.ui.player.PlayerPage.LYRICS) },
                                androidx.compose.material.icons.Icons.Rounded.Subject, "Lyrics", PlayerChipShape, ghost = true)
                            ClusterButton({ transition.open(com.orismusic.client.ui.player.PlayerPage.QUEUE) },
                                com.orismusic.client.ui.theme.OrisIcons.QueueMusic, "Up next", PlayerChipShape, ghost = true)
                            ClusterButton({ trayOpen = true },
                                androidx.compose.material.icons.Icons.Rounded.MoreVert, "More", PlayerChipShape, ghost = true)
                        }
                    }
                    Spacer(Modifier.weight(1.4f))
                }
            }

            val nextItem = remember(index, mediaId) {
                player.nextMediaItemIndex.takeIf { it != androidx.media3.common.C.INDEX_UNSET }
                    ?.let { player.getMediaItemAt(it).mediaMetadata }
            }
            var lyricDoc by remember(mediaId) { mutableStateOf<com.orismusic.client.lyrics.LyricsDocument?>(null) }
            LaunchedEffect(mediaId, title, duration > 0) {
                if (mediaId.isBlank() || title.isBlank() || duration <= 0) return@LaunchedEffect
                lyricDoc = runCatching {
                    com.orismusic.client.lyrics.LyricsRepository.load(
                        mediaId, title, artist, metadata?.albumTitle?.toString().orEmpty(),
                        (duration.coerceAtLeast(0) / 1000).toInt(), "automatic",
                        com.orismusic.client.settings.LyricsPreferences(context).read(),
                    )
                }.getOrNull()
            }
            val lyricPositionState = androidx.compose.runtime.rememberUpdatedState(position + com.orismusic.client.settings.LyricTiming.offset(mediaId))
            val lyricPositionProvider = remember { { lyricPositionState.value } }
            val lyricPlayingState = androidx.compose.runtime.rememberUpdatedState(isPlaying)
            val lyricPlayingProvider = remember { { lyricPlayingState.value } }
            FlagshipDeck(
                lyricLines = lyricDoc?.lines ?: emptyList(),
                lyricPositionProvider = lyricPositionProvider,
                lyricPlayingProvider = lyricPlayingProvider,
                nextTitle = nextItem?.title?.toString(),
                nextArtist = nextItem?.artist?.toString(),
                nextArtwork = nextItem?.artworkUri?.toString(),
                onOpenLyrics = { transition.open(com.orismusic.client.ui.player.PlayerPage.LYRICS) },
                onOpenQueue = { transition.open(com.orismusic.client.ui.player.PlayerPage.QUEUE) },
                onLongPress = { trayOpen = true },
                morph = cardMorph,
                transition = transition,
                deck = deckState,
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 26.dp)
                    .stage(reveal, 0.52f, 0.9f)
                    .graphicsLayer {
                        val hidden = controlsHidden.value
                        alpha = 1f - hidden
                        translationY = hidden * size.height * 0.75f
                        letTouchesThroughWhenHidden()
                    },
            )

            // Header morph: the player's title flies into the page header and the artwork shrinks
            if (morphTitleShown) {
                MorphingSongInfo(
                    title = title,
                    artist = artist,
                    lyricsProgressProvider = { pageProgress.value },
                    sourceRectProvider = { titleSourceRect },
                    targetY = topInset + 38.dp,
                    screenWidth = w,
                )
            }
            LikedLabel(
                likeCount = likeBurst.likeCount,
                sourceRectProvider = { titleSourceRect },
                headerTitleX = 114.dp,
                headerTitleY = topInset + 38.dp,
                lyricsProgressProvider = { pageProgress.value },
                sheetProgressProvider = { 1f },
            )
            val morphFrom = artworkSourceRect
            if (morphCoverShown && morphFrom != null) {
                val targetLeft = with(density) { 36.dp.toPx() }
                val targetTop = with(density) { (topInset + 28.dp).toPx() }
                val targetSize = with(density) { 60.dp.toPx() }
                Box(
                    Modifier
                        .offset { androidx.compose.ui.unit.IntOffset(morphFrom.left.toInt(), morphFrom.top.toInt()) }
                        .size(with(density) { morphFrom.width.toDp() })
                        .graphicsLayer {
                            val pp = pageProgress.value
                            val sc = androidx.compose.ui.util.lerp(1f, targetSize / morphFrom.width, pp)
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = sc; scaleY = sc
                            translationX = (targetLeft - morphFrom.left) * pp
                            translationY = (targetTop - morphFrom.top) * pp
                            shape = RoundedCornerShape(androidx.compose.ui.unit.lerp(0.dp, 10.dp, pp))
                            clip = true
                        },
                ) {
                    Artwork(art, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), title, px = 1200, uncropped = true)
                }
            }
            ChevronMenuOverlay(
                visible = { menuOpen },
                onDismiss = { menuOpen = false },
                slots = OrisMenuAction.entries,
                isActive = { action ->
                    when (action) {
                        OrisMenuAction.SHUFFLE -> shuffle
                        OrisMenuAction.REPEAT -> repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
                        OrisMenuAction.SLEEP_TIMER -> sleepTimerEnd != null || stopAfterSongId != null
                        OrisMenuAction.OTHER_MENU -> false
                    }
                },
                onAction = { action ->
                    when (action) {
                        OrisMenuAction.OTHER_MENU -> trayOpen = true
                        OrisMenuAction.SLEEP_TIMER -> sleepDialog = true
                        OrisMenuAction.SHUFFLE -> connection.toggleShuffle()
                        OrisMenuAction.REPEAT -> connection.toggleRepeatMode()
                    }
                },
                repeatMode = repeatMode,
                getChevronRect = { chevronRect },
                screenWidth = w,
                screenHeight = h,
            )
        }
        } else {
            // A skin owns the whole face; pages stay shared through plain full-screen overlays.
            val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
            val likedSongs by library.liked.collectAsState()
            val savedSong = remember(metadata, index) { connection.currentSavedSong() }
            val nextMeta = remember(index, mediaId) {
                player.nextMediaItemIndex.takeIf { it != androidx.media3.common.C.INDEX_UNSET }
                    ?.let { player.getMediaItemAt(it).mediaMetadata }
            }
            var faceBadge by remember(mediaId) { mutableStateOf<androidx.media3.common.Format?>(null) }
            androidx.compose.runtime.DisposableEffect(player, mediaId) {
                fun read() {
                    val group = player.currentTracks.groups.firstOrNull { it.type == androidx.media3.common.C.TRACK_TYPE_AUDIO && it.isSelected && it.length > 0 }
                    faceBadge = group?.getTrackFormat(0)
                }
                read()
                val listener = object : Player.Listener {
                    override fun onTracksChanged(tracks: androidx.media3.common.Tracks) = read()
                }
                player.addListener(listener)
                onDispose { player.removeListener(listener) }
            }
            var faceLyrics by remember(mediaId) { mutableStateOf<List<com.orismusic.client.lyrics.LyricLine>>(emptyList()) }
            LaunchedEffect(mediaId, title, duration > 0) {
                if (mediaId.isBlank() || title.isBlank() || duration <= 0) return@LaunchedEffect
                faceLyrics = runCatching {
                    com.orismusic.client.lyrics.LyricsRepository.load(
                        mediaId, title, artist, metadata?.albumTitle?.toString().orEmpty(),
                        (duration.coerceAtLeast(0) / 1000).toInt(), "automatic",
                        com.orismusic.client.settings.LyricsPreferences(context).read(),
                    )
                }.getOrNull()?.lines ?: emptyList()
            }
            val faceState = com.orismusic.client.ui.player.skin.PlayerFaceState(
                title = title, artist = artist, artUrl = art,
                // The face's artist line opens the artist too, not only the default player's.
                artistId = artistId, onOpenArtist = onOpenArtist,
                badgeText = if (PlayerSettings.showFormatBadge) faceBadge?.let { streamBadge(it, PlayerSettings.showFormatSampleRate) } else null,
                duration = duration.coerceAtLeast(0L), playing = isPlaying,
                liked = savedSong != null && likedSongs.any { it.id == savedSong.id },
                nextTitle = nextMeta?.title?.toString(), nextArtUrl = nextMeta?.artworkUri?.toString(),
                position = { position },
                onPlayPause = { transportTick(); connection.togglePlayPause() },
                onNext = { transportTick(); connection.seekToNext() }, onPrevious = { transportTick(); connection.seekToPrevious() },
                onSeekTo = { ms -> connection.seekTo(ms) },
                onToggleLike = { savedSong?.let { song -> likeBurst.likeFromButton(com.orismusic.client.ui.player.LikeSlot.PLAYER, savedSong != null && likedSongs.any { it.id == song.id }) { library.toggleLike(song) } } },
                likeTargetModifier = Modifier.likeButtonTarget(likeBurst, com.orismusic.client.ui.player.LikeSlot.PLAYER),
                onCollapse = onCollapse,
                onOpenQueue = { queueOverlay = true },
                onOpenLyrics = { lyricsOverlay = true },
                onOpenTray = { trayOpen = true },
                onOpenChooser = { chooserOpen = true },
                player = player,
                canPrevious = canSkipPrevious, canNext = canSkipNext,
                repeatMode = repeatMode, onRepeat = { connection.toggleRepeatMode() },
                queueOpen = queueOpen, ended = playbackState == Player.STATE_ENDED,
                lyricLines = faceLyrics, lyricOffsetMs = com.orismusic.client.settings.LyricTiming.offset(mediaId).toLong(),
                artworkAlpha = artworkAlpha,
            )
            // A track that is still resolving says so, on every face. Nothing on the page moved
            // before this, so a slow load read as a frozen app rather than a loading one.
            Box(Modifier.fillMaxSize()) {
                activeFace?.invoke(faceState, Modifier.fillMaxSize())
                FaceLoading(
                    loading = playbackState == Player.STATE_BUFFERING,
                    modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter),
                )
                // One volume bar, drawn above whichever face is up, so the switch means the same
                // thing on all of them and no face has to grow its own copy.
                if (com.orismusic.client.settings.PlayerSettings.faceVolumeBar) {
                    com.orismusic.client.ui.player.skin.FaceVolumeBar(
                        screenHeight = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp.dp,
                        modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter),
                    )
                }
            }
        }
    }

    if (videoMode && mediaId.isNotBlank()) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            VideoModeSurface(
                videoId = mediaId,
                isPlaying = isPlaying,
                audioPosition = { player.currentPosition },
                connection = connection,
                onFailed = { videoMode = false; videoUnavailable = true },
                // Below the status bar, so the picture and its close button never sit under it.
                modifier = Modifier.fillMaxSize().stableStatusBarsPadding(),
            )
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 8.dp, end = 14.dp)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f))
                    .pressClickable({ videoMode = false }, 0.9f),
                Alignment.Center,
            ) {
                Icon(Icons.Rounded.Close, "Close video", tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }

    com.orismusic.client.ui.player.LikeBurstOverlay(likeBurst)

    if (trayOpen) {
        // The tray's like is the player's like: same store, same celebration, anchored on its own tile.
        val trayLibrary = remember { com.orismusic.client.library.LibraryStore.get(context) }
        val trayLiked by trayLibrary.liked.collectAsState()
        val traySong = remember(metadata, index) { connection.currentSavedSong() }
        PlayerTray(connection,
            onLike = { traySong?.let { song -> likeBurst.likeFromButton(com.orismusic.client.ui.player.LikeSlot.TRAY, trayLiked.any { it.id == song.id }) { trayLibrary.toggleLike(song) } } },
            likeModifier = Modifier.likeButtonTarget(likeBurst, com.orismusic.client.ui.player.LikeSlot.TRAY),
            likeBurst = likeBurst,
            onLyrics = { trayOpen = false; if (activeFace != null) lyricsOverlay = true else transition.open(com.orismusic.client.ui.player.PlayerPage.LYRICS) },
            onStyle = { trayOpen = false; chooserOpen = true },
            onVideo = { videoMode = true },
            stopAfterSongActive = stopAfterSongId != null,
            onStopAfterSong = { SleepTimer.cancel(); stopAfterSongId = mediaId },
            onCancelStopAfterSong = { stopAfterSongId = null }, onQueue = { trayOpen = false; if (activeFace != null) queueOverlay = true else transition.open(com.orismusic.client.ui.player.PlayerPage.QUEUE) }, onDismiss = { trayOpen = false })
    }
    if (lyricsOverlay && com.orismusic.client.settings.AppearanceSettings.brutalist) {
        // In the second language the words are their own page of type, so the overlay is that
        // page and nothing of the default player's chrome is drawn over it.
        com.orismusic.client.ui.player.BrutalistLyrics(connection, onClose = { lyricsOverlay = false })
    } else if (lyricsOverlay) {
        // The back gesture holds this page and shrinks it, so the player shows through behind.
        val lyricsBack = com.orismusic.client.ui.components.rememberBackProgress(true) { lyricsOverlay = false }
        // The page is the player continued, so it wears the player's own field, and the ink that
        // belongs on that field rather than the theme's.
        val field = com.orismusic.client.ui.player.skin.rememberPlayerField(art, null)
        val fieldInkDark = com.orismusic.client.ui.player.skin.WashColour.luminance(field.page) >= 0.46f
        // The words are the words on either path, so the overlay carries the same page marker the
        // transition page does: a check or a reader that looks for the words finds them here too.
        Box(Modifier.fillMaxSize()
            .semantics { contentDescription = "Lyrics page" }
            .pagePullClose(onDown = { lyricsOverlay = false }, onUp = { queueOverlay = true })
            .graphicsLayer {
                val p = lyricsBack.value
                val k = 1f - 0.08f * p
                scaleX = k
                scaleY = k
                alpha = 1f - 0.2f * p
                translationX = 18.dp.toPx() * p
            }) {
            com.orismusic.client.ui.player.skin.PlayerFieldSurface(field, Modifier.fillMaxSize())
            androidx.compose.runtime.CompositionLocalProvider(
                com.orismusic.client.ui.player.LocalPlayerInkDark provides fieldInkDark,
            ) {
            // The page is the player continued, so it keeps the song's own header: the cover, the
            // title, the artist and the way back. The words start below it and end above the seek.
            Row(
                Modifier.align(Alignment.TopStart).fillMaxWidth().stableStatusBarsPadding()
                    .padding(start = 16.dp, end = 8.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                com.orismusic.client.ui.components.Artwork(
                    art, Modifier.size(40.dp),
                    androidx.compose.foundation.shape.RoundedCornerShape(10.dp), title,
                )
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    Text(artist, style = MaterialTheme.typography.labelSmall,
                        color = com.orismusic.client.ui.player.PlayerTextButtonColor.copy(alpha = 0.72f), maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                androidx.compose.material3.IconButton(onClick = { lyricsOverlay = false }) {
                    androidx.compose.material3.Icon(
                        androidx.compose.material.icons.Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = com.orismusic.client.ui.player.PlayerTextButtonColor.copy(alpha = 0.85f),
                    )
                }
            }
            com.orismusic.client.ui.player.LyricsPane(
                connection, onClose = { lyricsOverlay = false }, embedded = true,
                modifier = Modifier.stableStatusBarsPadding().padding(top = 64.dp, bottom = 132.dp),
            )
            // The seek sits directly under the words, with both times, above the transport row.
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 96.dp),
            ) {
                val span = duration.coerceAtLeast(1L)
                androidx.compose.material3.Slider(
                    value = (position.toFloat() / span).coerceIn(0f, 1f),
                    onValueChange = { fraction -> connection.seekTo((fraction * span).toLong()) },
                    modifier = Modifier.fillMaxWidth().height(28.dp),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(com.orismusic.client.utils.formatTime(position),
                        style = MaterialTheme.typography.labelSmall, color = com.orismusic.client.ui.player.PlayerTextButtonColor.copy(alpha = 0.7f))
                    Text(com.orismusic.client.utils.formatTime(duration),
                        style = MaterialTheme.typography.labelSmall, color = com.orismusic.client.ui.player.PlayerTextButtonColor.copy(alpha = 0.7f))
                }
            }
            if (activeFace != null) {
                val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
                val likedSongs by library.liked.collectAsState()
                val savedSong = remember(metadata, index) { connection.currentSavedSong() }
                val liked = savedSong != null && likedSongs.any { it.id == savedSong.id }
                Row(
                    Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 26.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ClusterButton({ savedSong?.let { library.toggleLike(it) } },
                        if (liked) com.orismusic.client.ui.theme.OrisIcons.Favorite else com.orismusic.client.ui.theme.OrisIcons.FavoriteBorder,
                        "Like", PlayerChipShape, active = liked)
                    ClusterButton({ transportTick(); connection.seekToPrevious() }, com.orismusic.client.settings.PlayerSettings.skipGlyph.previous(), "Previous", PlayerChipShape, enabled = canSkipPrevious)
                    ClusterButton({ transportTick(); connection.togglePlayPause() },
                        if (isPlaying) com.orismusic.client.settings.PlayerSettings.playGlyph.pause() else com.orismusic.client.settings.PlayerSettings.playGlyph.play(),
                        if (isPlaying) "Pause" else "Play", PlayerChipShape)
                    ClusterButton({ transportTick(); connection.seekToNext() }, com.orismusic.client.settings.PlayerSettings.skipGlyph.next(), "Next", PlayerChipShape, enabled = canSkipNext)
                }
            }
            }
        }
    }
    if (queueOverlay) {
        // The same held-back preview as the lyrics page.
        val queueBack = com.orismusic.client.ui.components.rememberBackProgress(true) { queueOverlay = false }
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).graphicsLayer {
            val p = queueBack.value
            val k = 1f - 0.08f * p
            scaleX = k
            scaleY = k
            alpha = 1f - 0.2f * p
            translationX = 18.dp.toPx() * p
        }) {
            // Same backdrop as the face, so the queue keeps its colours.
            CoverBlurBackdrop(art, Modifier.fillMaxSize())
            CoverVeil(art, { 1f }, Modifier.fillMaxSize(), from = 0.5f)
            com.orismusic.client.ui.screens.QueueScreen(
                connection = connection,
                onBack = { queueOverlay = false },
                onOpenPlayer = { queueOverlay = false },
                inSheet = true,
                modifier = Modifier.fillMaxSize().stableStatusBarsPadding().pagePullClose(onDown = { queueOverlay = false }),
            )
        }
    }
    if (chooserOpen || chooserProgress > 0.001f) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = chooserProgress
                val k = 0.94f + 0.06f * chooserProgress
                scaleX = k; scaleY = k
            },
        ) {
            com.orismusic.client.ui.player.skin.SkinChooser(
                onDismiss = { chooserOpen = false },
                onEdit = { editingSkin = it },
                // The chooser previews the song he is playing, so the face is judged on real art.
                connection = connection,
            )
        }
    }
    editingSkin?.let { skin ->
        com.orismusic.client.ui.player.skin.SkinOptionsSheet(skin = skin, onDismiss = { editingSkin = null })
    }
    if (sleepDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { sleepDialog = false },
            confirmButton = {},
            title = { androidx.compose.material3.Text("Sleep timer") },
            text = {
                Column {
                    if (sleepTimerEnd != null || stopAfterSongId != null) {
                        androidx.compose.material3.TextButton(onClick = { SleepTimer.cancel(); stopAfterSongId = null; sleepDialog = false }) {
                            androidx.compose.material3.Text("Turn off timer")
                        }
                    }
                    androidx.compose.material3.TextButton(onClick = { SleepTimer.cancel(); stopAfterSongId = mediaId; sleepDialog = false }) {
                        androidx.compose.material3.Text("Stop when this song ends")
                    }
                    // How the timer should end: at the time, at the end of the song playing when
                    // it runs out, or as a fade. Nothing here pauses mid-line unless he asks for it.
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        listOf(
                            "Pause" to SleepMode.Pause,
                            "End of track" to SleepMode.EndOfTrack,
                            "Fade out" to SleepMode.Fade,
                        ).forEach { (label, mode) ->
                            androidx.compose.material3.TextButton(onClick = { sleepMode = mode }) {
                                androidx.compose.material3.Text(
                                    (if (sleepMode == mode) "\u2713 " else "") + label,
                                    color = if (sleepMode == mode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    listOf(15, 30, 45, 60).forEach { minutes ->
                        androidx.compose.material3.TextButton(onClick = {
                            stopAfterSongId = null
                            val mode = sleepMode
                            SleepTimer.start(minutes) {
                                when (mode) {
                                    SleepMode.Pause -> connection.pause()
                                    SleepMode.Fade -> connection.sleepFadeAndPause()
                                    SleepMode.EndOfTrack -> stopAfterSongId =
                                        runCatching { connection.player.currentMediaItem?.mediaId }.getOrNull()
                                }
                            }
                            sleepDialog = false
                        }) {
                            androidx.compose.material3.Text("Stop after $minutes min")
                        }
                    }
                }
            },
        )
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
    sleeve: Boolean = false,
    zoom: () -> Float = { 1f },
    saturation: () -> Float = { 1f },
    onDoubleTapArt: ((androidx.compose.ui.geometry.Offset) -> Unit)? = null,
    onLongPressArt: (() -> Unit)? = null,
) {
    val player = connection.player
    val index by connection.currentMediaItemIndex.collectAsState()
    // The still cover drifts the way Mochy's does: a slow pan on two different periods so it
    // never repeats a visible loop, on a clock that only runs while the song is playing.
    val driftPlaying by connection.isPlaying.collectAsState()
    val driftClock = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(driftPlaying) {
        if (!driftPlaying) return@LaunchedEffect
        var last = 0L
        while (true) {
            androidx.compose.runtime.withFrameNanos { now ->
                if (last != 0L) driftClock.floatValue += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
            }
        }
    }
    val pagerState = rememberPagerState(initialPage = 1) { 3 }

    // An automix blend hands the next song over mid-flow; its cover fades in from a soft
    // blur over ~2.4s instead of snapping, keyed off the moment the blend handed over.
    val blendReveal = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(index) {
        val swapAt = com.orismusic.client.playback.BlendSignals.swapAtMs.value
        if (swapAt > 0L && android.os.SystemClock.elapsedRealtime() - swapAt < 900L) {
            blendReveal.snapTo(0f)
            blendReveal.animateTo(1f, tween(2400, easing = { p ->
                val sm = p * p * (3f - 2f * p)
                sm + (p - sm) * 0.25f
            }))
        } else {
            blendReveal.snapTo(1f)
        }
    }
    // The letterbox crop a still needs (4/3 on a 16:9-in-4:3 frame) lets the parallax
    // overscan give the same margin back, so a video cover is not zoomed past its bars.
    val artZoomByPage = remember { androidx.compose.runtime.mutableStateMapOf<Int, Float>() }
    val blendBlurDp by remember {
        derivedStateOf {
            val left = (1f - (blendReveal.value / 0.85f).coerceIn(0f, 1f)) * 22f
            (left / 2f).roundToInt() * 2f
        }
    }

    LaunchedEffect(pagerState.settledPage) {
        when (pagerState.settledPage) {
            0 -> if (index > 0 || player.hasPreviousMediaItem()) connection.seekToPrevious()
            2 -> connection.seekToNext()
        }
    }
    LaunchedEffect(index) {
        // Back to the current song in the carousel, but not while the sheet is still opening: an
        // instant page swap under the growing window changes the cover mid-flight, which reads as
        // the pager jumping against the sheet instead of arriving with it.
        while (reveal() < 0.999f) kotlinx.coroutines.delay(16)
        if (pagerState.currentPage != 1) pagerState.scrollToPage(1)
    }

    // Warm the full-size art for the next couple of songs, so the next open lands on pixels.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(index) {
        val loader = coil3.SingletonImageLoader.get(appContext)
        for (ahead in 1..2) {
            val art = runCatching {
                if (index + ahead in 0 until player.mediaItemCount) player.getMediaItemAt(index + ahead).mediaMetadata.artworkUri?.toString() else null
            }.getOrNull() ?: continue
            loader.enqueue(coil3.request.ImageRequest.Builder(appContext).data(com.orismusic.client.ui.components.upscaleCover(art, 1200)).build())
        }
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
                    val s = if (full) zoom() else lerp(0.85f, 1f, t)
                    scaleX = s; scaleY = s
                    alpha = if (full) t else lerp(0.3f, 1f, t)
                    if (full && page == pagerState.currentPage) alpha *= 0.15f + 0.85f * blendReveal.value
                    // A colour filter forces this layer offscreen every frame; only keep one while
                    // the cover is (or is turning) grey, the playing matrix is the identity anyway.
                    val sat = saturation()
                    colorFilter = if (full && sat < 0.999f) {
                        androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                            androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(sat) }
                        )
                    } else null
                }
                .pointerInput(onDoubleTapArt != null, onLongPressArt != null) {
                    detectTapGestures(
                        onLongPress = { onLongPressArt?.invoke() },
                        onDoubleTap = { offset ->
                            if (onDoubleTapArt != null) {
                                onDoubleTapArt(offset)
                            } else {
                                val pos = connection.player.currentPosition
                                when {
                                    offset.x < size.width / 3f -> connection.seekTo((pos - 10_000).coerceAtLeast(0))
                                    offset.x > size.width * 2f / 3f -> connection.seekTo(pos + 10_000)
                                    else -> connection.togglePlayPause()
                                }
                            }
                        },
                    )
                },
        ) {
            val coverUrl = item?.mediaMetadata?.artworkUri?.toString()
            CoverCrossfade(coverUrl) { url, isIncoming ->
            if (full) androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                // The cover block, to his reference: the artwork square and full width, flush to
                // the top with no inset and no rounding, and its foot dissolving into the
                // background over the last sixth of its height, where the background is the
                // artwork's own colours carried down the rest of the screen. Everything under it
                // is our own layout, untouched.
                if (!sleeve) com.orismusic.client.ui.player.CoverBlurBackdrop(url, Modifier.fillMaxSize())
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxWidth().fillMaxHeight()
                        .graphicsLayer {
                            alpha = alphaOf()
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                        }
                        // A sleeve has a real edge, so its foot is not dissolved into anything: the
                        // rounded clip and the shadow outside are what end it. The full bleed block
                        // still dissolves, because there it is the page.
                        .then(
                            if (sleeve) Modifier else Modifier.drawWithContent {
                                drawContent()
                                // Punching the layer's own alpha out at the foot is what dissolves the
                                // picture into what is behind it, instead of painting a colour over it.
                                drawRect(
                                    brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                        colors = listOf(
                                            androidx.compose.ui.graphics.Color.Transparent,
                                            androidx.compose.ui.graphics.Color.Black,
                                        ),
                                        startY = size.height * 0.83f,
                                        endY = size.height,
                                    ),
                                    blendMode = androidx.compose.ui.graphics.BlendMode.DstOut,
                                )
                            },
                        )
                        .then(if (page == pagerState.currentPage && blendBlurDp > 0) Modifier.blur(blendBlurDp.dp) else Modifier),
                ) {
                    Artwork(
                        url,
                        Modifier.fillMaxSize(),
                        androidx.compose.ui.graphics.RectangleShape,
                        item?.mediaMetadata?.title?.toString(),
                        px = 1200,
                        fade = false,
                        uncropped = true,
                        onResolved = if (isIncoming && page == pagerState.currentPage) onResolved else null,
                    )
                }
            } else StyledArtwork(url,
                item?.mediaMetadata?.title?.toString(), Modifier.fillMaxSize(), onResolved = if (isIncoming && page == pagerState.currentPage) onResolved else null,
                pictureAlpha = alphaOf, plateAlpha = { ((reveal() - 0.1f) / 0.5f).coerceIn(0f, 1f) })
            }
        }
    }
}

/**
 * The sleeve reflected under itself. The mirrored copy is drawn above its own box and flipped
 * about the sleeve's bottom edge, so the only part that can show inside the clip is the band
 * directly under the sleeve, at the sleeve's own scale. A vertical wash takes it to nothing at
 * its foot, so it reads as a reflection on the room and never as a second picture.
 */
@androidx.compose.runtime.Composable
private fun SleeveReflection(
    art: String?,
    title: String,
    top: androidx.compose.ui.unit.Dp,
    sleeve: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    strength: () -> Float,
) {
    if (art.isNullOrBlank()) return
    Box(
        Modifier.fillMaxWidth().offset(y = top).height(height)
            .graphicsLayer {
                clip = true
                shape = androidx.compose.ui.graphics.RectangleShape
                alpha = 0.26f * strength().coerceIn(0f, 1f)
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        colorStops = arrayOf(0f to Color.White, 0.55f to Color.White.copy(alpha = 0.45f), 1f to Color.Transparent),
                        startY = 0f,
                        endY = size.height,
                    ),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                )
            },
    ) {
        Box(
            Modifier.fillMaxWidth().height(sleeve).offset(y = -sleeve)
                .graphicsLayer { scaleY = -1f; transformOrigin = TransformOrigin(0.5f, 1f) },
        ) {
            Artwork(art, Modifier.fillMaxSize(), androidx.compose.ui.graphics.RectangleShape, title, px = 1200, uncropped = true, fade = false)
        }
    }
}

/**
 * The cover with the outgoing one still drawn under the incoming one until it has faded: on a
 * track change the slot is never empty and never shows a placeholder, because the old cover is
 * covered rather than faded to the background.
 */
@androidx.compose.runtime.Composable
private fun CoverCrossfade(
    url: String?,
    content: @androidx.compose.runtime.Composable (url: String?, isIncoming: Boolean) -> Unit,
) {
    var incoming by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(url) }
    var outgoing by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    val fade = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(1f) }
    androidx.compose.runtime.LaunchedEffect(url) {
        if (url != incoming) {
            outgoing = incoming
            incoming = url
            fade.snapTo(0f)
            fade.animateTo(1f, OrisMotion.standard())
            outgoing = null
        }
    }
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
        outgoing?.let { old ->
            androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) { content(old, false) }
        }
        androidx.compose.foundation.layout.Box(
            androidx.compose.ui.Modifier.fillMaxSize().graphicsLayer { alpha = fade.value }
        ) { content(incoming, true) }
    }
}

private val PageSwipeCommit = 40.dp
private val PageSwipeFling = 600.dp

// controls column; claims a drag only once it goes more vertical than horizontal, so taps, the
// seek slider and the cover pager keep theirs. 1 pulls a page up out of the deck, 2 pushes the
// open page back down into it, 3 opens the other page, 4 goes back.
/** How tall the seek row's own touch band is: the bar, the gap and the two times under it. */
private val SeekRowBand = 46.dp

private fun Modifier.pageSwipeRouter(
    transition: PlayerPageTransition,
    deck: PlayerDeckState,
    morph: CardMorphState,
    controlsHidden: () -> Float,
    seekTop: FloatArray,
): Modifier = this.pointerInput(transition) {
    val commitPx = PageSwipeCommit.toPx()
    val flingPx = PageSwipeFling.toPx()
    fun distance() = (morph.cardRect?.top ?: (size.height * 0.85f)).coerceAtLeast(1f)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val start = down.position
        var sum = androidx.compose.ui.geometry.Offset.Zero
        var mode = 0
        var travelled = 0f
        var released = false
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!change.pressed) { released = true; break }
            val d = change.positionChange()
            if (mode == 0) {
                sum += d
                if (abs(sum.y) <= abs(sum.x)) continue
                val up = sum.y < 0f
                mode = when {
                    transition.page == PlayerPage.NONE ->
                        // An upward drag anywhere on the player opens the words, the cover included.
                        // The page owns this swipe, so there is no patch of screen where a pull up
                        // does nothing and no second detector competing with the cover for it.
                        if (up && controlsHidden() < 0.5f && transition.beginDrag(PlayerPage.LYRICS)) 1 else -1
                    controlsHidden() < 0.5f && !seekTop[0].isNaN() && start.y >= seekTop[0] ->
                        // On the seek row the scrubber owns the gesture: a finger that drifts up or
                        // down before it moves sideways is aiming at the bar, not at a page or the
                        // way out. Below the row the router keeps its up and down swipes.
                        if (start.y <= seekTop[0] + SeekRowBand.toPx()) -1 else when {
                            up -> 3
                            transition.beginCloseDrag() -> 2
                            else -> 4
                        }
                    else -> -1
                }
                if (mode < 0) break
                // What was summed before this move; the move itself is applied below.
                travelled = sum.y - d.y
            }
            change.consume()
            if (mode == 1 || mode == 2) transition.dragBy(-d.y / distance()) else travelled += d.y
        }
        if (mode <= 0) return@awaitEachGesture
        val velocityY = if (released) tracker.calculateVelocity().y else 0f
        when (mode) {
            1, 2 -> transition.release(-velocityY / distance())
            3 -> if (released && (travelled < -commitPx || velocityY < -flingPx)) {
                transition.open(if (transition.page == PlayerPage.LYRICS) PlayerPage.QUEUE else PlayerPage.LYRICS)
            }
            4 -> if (released && (travelled > commitPx || velocityY > flingPx)) transition.back()
        }
    }
}

// anywhere-close). Read on the initial pass so it can claim ahead of the cover pager and the
// seek row, but only once the drag is clearly down: sideways swipes stay the pager's, up pulls
// stay the page router's, taps and presses never reach the slop. Pages handle their own close
// gestures, so it only runs while no page is open.
private fun Modifier.sheetClosePull(
    enabled: () -> Boolean,
    inSeekRow: (Float) -> Boolean,
    onPull: (Float) -> Unit,
    onRelease: (Float, Float) -> Unit,
): Modifier = this.pointerInput(enabled()) {
    if (!enabled()) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val fromSeekRow = inSeekRow(down.position.y)
        val slop = viewConfiguration.touchSlop
        var sumX = 0f
        var sumY = 0f
        var pulled = 0f
        var claimed = false
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) break
            val d = change.positionChange()
            tracker.addPosition(change.uptimeMillis, change.position)
            if (!claimed) {
                sumX += d.x
                sumY += d.y
                if (sumY > slop && sumY > kotlin.math.abs(sumX)) {
                    // Started on the seek row: the scrubber keeps it, the player stays open.
                    if (fromSeekRow) break
                    claimed = true
                    pulled = sumY
                    change.consume()
                    onPull(sumY)
                } else if (kotlin.math.abs(sumX) > slop) break
            } else {
                change.consume()
                pulled += d.y
                onPull(d.y)
            }
        }
        if (claimed) onRelease(tracker.calculateVelocity().y, pulled)
    }
}

// A page folds back into the player with one swipe, however short or quick. The whole drag is
// watched from the first touch: movement the page's content took doesn't count, and neither does
// a list's own scroll or fling. What is left over (a page with nothing to scroll, or a list pulled
// past its end) closes the page once it travels past a short distance, or sooner when it is flicked.
// Up does the same for the page that follows, where there is one.
private fun Modifier.pagePullClose(onDown: () -> Unit, onUp: (() -> Unit)? = null): Modifier = this.composed {
    val shown = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val spare = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val connection = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(consumed: androidx.compose.ui.geometry.Offset, available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) return androidx.compose.ui.geometry.Offset.Zero
                if ((available.y > 0f && spare.floatValue >= 0f) || (available.y < 0f && spare.floatValue <= 0f)) {
                    spare.floatValue += available.y
                    shown.floatValue = maxOf(shown.floatValue, spare.floatValue)
                    return available.copy(x = 0f)
                }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    this.nestedScroll(connection)
        .graphicsLayer { translationY = shown.floatValue.coerceAtLeast(0f) * 0.4f }
        .pointerInput(onDown, onUp) {
            val commitPx = 40.dp.toPx()
            val flingPx = 600.dp.toPx()
            val minPx = 8.dp.toPx()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                tracker.addPointerInputChange(down)
                spare.floatValue = 0f
                shown.floatValue = 0f
                var sumX = 0f
                var sumY = 0f
                var loose = 0f
                while (true) {
                    val first = awaitPointerEvent(PointerEventPass.Initial)
                    val seen = first.changes.firstOrNull { it.id == down.id } ?: break
                    tracker.addPointerInputChange(seen)
                    if (!seen.pressed) break
                    sumX += seen.positionChange().x
                    sumY += seen.positionChange().y
                    val last = awaitPointerEvent(PointerEventPass.Final)
                    val mine = last.changes.firstOrNull { it.id == down.id } ?: break
                    if (!mine.isConsumed) {
                        loose += mine.positionChange().y
                        shown.floatValue = maxOf(shown.floatValue, if (abs(sumY) > abs(sumX)) loose else 0f)
                    }
                }
                val velocity = tracker.calculateVelocity().y
                val pulled = if (abs(loose) >= abs(spare.floatValue)) loose else spare.floatValue
                shown.floatValue = 0f
                spare.floatValue = 0f
                if (abs(sumY) <= abs(sumX)) return@awaitEachGesture
                val quick = abs(velocity) > flingPx && abs(pulled) > minPx && (pulled > 0f) == (velocity > 0f)
                if (pulled > 0f && (pulled > commitPx || quick)) onDown()
                else if (pulled < 0f && onUp != null && (pulled < -commitPx || quick)) onUp()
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
private fun TonalRoundButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
) {
    val view = androidx.compose.ui.platform.LocalView.current
    androidx.compose.material3.Surface(
        onClick = {
            if (PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
            onClick()
        },
        shape = CircleShape,
        color = if (active) PlayerTextButtonColor else PlayerTextButtonColor.copy(alpha = 0.2f),
        modifier = Modifier.size(size),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(icon, label, Modifier.size(size * 0.55f), tint = if (active) PlayerIconButtonColor else PlayerTextButtonColor)
        }
    }
}

@Composable
private fun StreamBadge(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = PlayerTextButtonColor.copy(alpha = 0.75f),
        maxLines = 1,
        modifier = modifier
            .border(1.dp, PlayerTextButtonColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    )
}

/** Codec and sample rate (or bitrate) as the player reports them; null when the stream says nothing. */
private fun streamBadge(f: androidx.media3.common.Format, withRate: Boolean): String? {
    val codec = when (f.sampleMimeType) {
        "audio/opus" -> "OPUS"
        "audio/mp4a-latm" -> "AAC"
        "audio/flac" -> "FLAC"
        "audio/mpeg" -> "MP3"
        "audio/vorbis" -> "VORBIS"
        else -> null
    } ?: return null
    val rate = f.sampleRate.takeIf { it > 0 }?.let { (it / 1000.0).toString().removeSuffix(".0") + " kHz" }
    val kbps = (f.averageBitrate.takeIf { it > 0 } ?: f.bitrate.takeIf { it > 0 })?.let { "${it / 1000} kbps" }
    return listOfNotNull(codec, if (withRate) rate ?: kbps else null).joinToString(" · ")
}

// Fades the sharp cover's bottom edge into its blurred mirror under it, so the junction never
// reads as a line. The mask is one gradient drawn scaled into place; the layer is offscreen only
// while some fade shows.
private fun androidx.compose.ui.Modifier.coverBottomFade(
    bottom: () -> Float,
    bottomShare: Float,
): androidx.compose.ui.Modifier = this
    .graphicsLayer {
        compositingStrategy = if (bottom() > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }
    .drawWithContent {
        drawContent()
        val b = bottom()
        if (b <= 0f) return@drawWithContent
        drawIntoCanvas { canvas ->
            // turned so the gradient runs up from the bottom edge
            CoverFadeMask.erase(canvas.nativeCanvas, b) { translate(0f, size.height); rotate(-90f); scale(size.height * bottomShare, size.width) }
        }
    }

// A unit square whose gradient erases all of what's under it at x = 0 (the edge) and none at
// Dissolves the cover's edges into whatever backdrop shows through, so the artwork never
// reads as a hard-edged square over the background. Sides: 1 left, 2 right, 4 top, 8 bottom.
private fun androidx.compose.ui.Modifier.coverEdgeFade(
    sides: Int,
    share: Float = 0.14f,
): androidx.compose.ui.Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val fw = size.width * share
        val fh = size.height * share
        drawIntoCanvas { canvas ->
            if (sides and 1 != 0) EdgeFadeMask.erase(canvas.nativeCanvas, EdgeFadeMask.paintH, 1f) { scale(fw, size.height) }
            if (sides and 2 != 0) EdgeFadeMask.erase(canvas.nativeCanvas, EdgeFadeMask.paintH, 1f) { translate(size.width, 0f); scale(-fw, size.height) }
            if (sides and 4 != 0) EdgeFadeMask.erase(canvas.nativeCanvas, EdgeFadeMask.paintV, 1f) { scale(size.width, fh) }
            if (sides and 8 != 0) EdgeFadeMask.erase(canvas.nativeCanvas, EdgeFadeMask.paintV, 1f) { translate(0f, size.height); scale(size.width, -fh) }
        }
    }

private object EdgeFadeMask {
    private fun fadePaint(horizontal: Boolean) = android.graphics.Paint().apply {
        val steps = 16
        val colors = IntArray(steps + 1) { i ->
            val t = i / steps.toFloat()
            val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
            android.graphics.Color.argb(((1f - eased) * 255f).roundToInt(), 0, 0, 0)
        }
        val positions = FloatArray(steps + 1) { it / steps.toFloat() }
        shader = if (horizontal) {
            android.graphics.LinearGradient(0f, 0f, 1f, 0f, colors, positions, android.graphics.Shader.TileMode.CLAMP)
        } else {
            android.graphics.LinearGradient(0f, 0f, 0f, 1f, colors, positions, android.graphics.Shader.TileMode.CLAMP)
        }
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
    }

    val paintH = fadePaint(true)
    val paintV = fadePaint(false)

    fun erase(canvas: android.graphics.Canvas, paint: android.graphics.Paint, strength: Float, place: android.graphics.Canvas.() -> Unit) {
        val alpha = (strength * 255f).roundToInt().coerceIn(0, 255)
        if (alpha == 0) return
        paint.alpha = alpha
        val saved = canvas.save()
        canvas.place()
        canvas.drawRect(0f, 0f, 1f, 1f, paint)
        canvas.restoreToCount(saved)
    }
}

// x = 1 (inward), eased so the fade has no visible start or end.
private object CoverFadeMask {
    val paint = android.graphics.Paint().apply {
        val steps = 16
        val colors = IntArray(steps + 1) { i ->
            val t = i / steps.toFloat()
            val eased = t * t * t * (t * (t * 6f - 15f) + 10f)
            android.graphics.Color.argb(((1f - eased) * 255f).roundToInt(), 0, 0, 0)
        }
        val positions = FloatArray(steps + 1) { it / steps.toFloat() }
        shader = android.graphics.LinearGradient(
            0f, 0f, 1f, 0f, colors, positions, android.graphics.Shader.TileMode.CLAMP,
        )
        xfermode = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)
    }

    fun erase(canvas: android.graphics.Canvas, strength: Float, place: android.graphics.Canvas.() -> Unit) {
        val alpha = (strength * 255f).roundToInt().coerceIn(0, 255)
        if (alpha == 0) return
        paint.alpha = alpha
        val saved = canvas.save()
        canvas.place()
        canvas.drawRect(0f, 0f, 1f, 1f, paint)
        canvas.restoreToCount(saved)
    }
}

/**
 * The seek bar and its two times. The moving position is read in here only, so a frame of progress
 * redraws this small section and not the whole player.
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun OrisSeekSection(
    connection: PlayerConnection,
    player: Player,
    smoothState: androidx.compose.runtime.State<Long>,
    duration: Long,
    isPlaying: Boolean,
    sideGap: androidx.compose.ui.unit.Dp,
    reveal: () -> Float,
) {
    var sliderPosition by remember { mutableStateOf<Float?>(null) }
    val safeDuration = duration.coerceAtLeast(0L)
    val shownPosition = sliderPosition?.let { (it * safeDuration).toLong() } ?: smoothState.value.coerceAtLeast(0L)
    val fraction = if (safeDuration > 0) (shownPosition.toFloat() / safeDuration).coerceIn(0f, 1f) else 0f
    Column(Modifier.fillMaxWidth().stage(reveal, 0.35f, 0.7f)) {
        val view = androidx.compose.ui.platform.LocalView.current
        var lastTick by remember { mutableStateOf(-1) }
        // One line at the weight he picked in settings; there is no other seek design.
        val thickness = PlayerSettings.seekWeight.weightDp.dp
        // The bar is drawn here rather than handed to the toolkit: the line is the player's own
        // design, and it is read in the draw phase so a moving playhead never recomposes it.
        // The ink is read here, in the composable scope, because the colour is a theme read and a
        // draw lambda cannot make one.
        val barInk = PlayerTextButtonColor
        Box(
            Modifier.fillMaxWidth().padding(horizontal = sideGap).height(20.dp)
                .pointerInput(safeDuration) {
                    detectHorizontalDragGestures(
                        onDragStart = { at -> sliderPosition = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
                        onDragEnd = {
                            sliderPosition?.let { connection.seekTo((it * safeDuration).toLong()) }
                            sliderPosition = null
                            lastTick = -1
                        },
                        onDragCancel = { sliderPosition = null; lastTick = -1 },
                    ) { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        sliderPosition = f
                        val tick = (f * 20).toInt()
                        if (tick != lastTick) {
                            lastTick = tick
                            if (PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
                .pointerInput(safeDuration) {
                    detectTapGestures { at ->
                        if (safeDuration > 0) {
                            connection.seekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * safeDuration).toLong())
                        }
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val middle = size.height / 2f
                val px = thickness.toPx()
                val radius = px / 2f
                drawRoundRect(
                    barInk.copy(alpha = 0.4f),
                    topLeft = Offset(0f, middle - radius),
                    size = Size(size.width, px),
                    cornerRadius = CornerRadius(radius),
                )
                if (fraction > 0f) {
                    drawRoundRect(
                        barInk,
                        topLeft = Offset(0f, middle - radius),
                        size = Size(size.width * fraction, px),
                        cornerRadius = CornerRadius(radius),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 36.dp)) {
            Text(formatTime(shownPosition), style = MaterialTheme.typography.labelMedium, color = PlayerTextButtonColor.copy(alpha = 0.85f))
            Spacer(Modifier.weight(1f))
            Text(
                if (safeDuration <= 0) ""
                else if (PlayerSettings.remaining) "-" + formatTime((safeDuration - shownPosition).coerceAtLeast(0))
                else formatTime(safeDuration),
                style = MaterialTheme.typography.labelMedium,
                color = PlayerTextButtonColor.copy(alpha = 0.85f),
            )
        }
    }
}

/** Reads the page transition's header progress without recomposing the caller as it moves. */
private class PageProgress(private val transition: PlayerPageTransition) {
    val value: Float get() = transition.headerProgress
}

/**
 * A track that is still resolving says so, on whichever face is up.
 *
 * The moment a song is tapped is the one moment the page has nothing to show: the old artwork has
 * gone, the new one has not arrived, and without a mark the player reads as frozen. It is small,
 * it sits over the artwork, and it waits a fifth of a second before appearing, so a fast load
 * never flashes it.
 */
@Composable
private fun FaceLoading(loading: Boolean, modifier: Modifier = Modifier) {
    androidx.compose.animation.AnimatedVisibility(
        visible = loading,
        modifier = modifier,
        enter = androidx.compose.animation.fadeIn(
            androidx.compose.animation.core.tween(durationMillis = 180, delayMillis = 200),
        ),
        exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(durationMillis = 120)),
    ) {
        androidx.compose.material3.CircularProgressIndicator(
            modifier = Modifier.padding(top = 96.dp).size(26.dp),
            color = androidx.compose.ui.graphics.Color.White,
            strokeWidth = 2.dp,
            trackColor = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f),
        )
    }
}
