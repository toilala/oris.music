package com.orismusic.client.ui.player.skin

import android.graphics.Bitmap
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.layout.WindowInsets
import com.orismusic.client.ui.utils.stableStatusBars
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.crossfade
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import com.orismusic.client.playback.SleepTimer
import com.orismusic.client.settings.FaceButtons
import com.orismusic.client.settings.FaceRadius
import com.orismusic.client.settings.FaceArtistAlign
import com.orismusic.client.settings.SeekDesign
import com.orismusic.client.settings.FaceTitleAlign
import com.orismusic.client.settings.FaceFont
import com.orismusic.client.settings.FaceIsland
import com.orismusic.client.settings.FaceLyricLines
import com.orismusic.client.settings.SeekThumb
import com.orismusic.client.settings.SeekWeight
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.components.upscaleCover
import com.orismusic.client.ui.player.PlayerInk
import com.orismusic.client.ui.player.HeartBurstIcon
import com.orismusic.client.ui.player.HorizontalVolumeSlider
import com.orismusic.client.ui.theme.faceTextFamily
import com.orismusic.client.ui.theme.faceTitleFamily
import kotlin.math.abs
import kotlinx.coroutines.delay

/**
 * The wash face: the cover's own colour is the whole page, the cover fills the top of the screen
 * edge to edge, and the controls read on that colour in ink picked from its brightness.
 *
 * Every number here is measured off the reference frame and carried as a fraction of the screen,
 * so the face keeps its proportions on any phone:
 *
 *   cover 0 to 55%          caption centre 43.8%    artist 47.7%
 *   title 59.9%             seek 62.8%              times 64.6%
 *   lyric 68.6%             transport centre 76.7%  capsule 84.3 to 90%
 *
 *   text inset 7.7% of width   capsule inset 11.9% of width
 *   circle 19.8% of width      pill 39% wide, same height, gaps 2%
 *   capsule 76.2% of width, height 12.7% of width
 */

// Where the cover starts dissolving into its own blurred backdrop, as a fraction of the cover's
// height. Low enough that the fade reads as depth and not as an edge.
private const val CoverFeatherFrom = 0.58f

private val InkDark = Color(0xFF11150C)
private val InkLight = Color(0xFFFBFAF4)
private val Cream = Color(0xFFF7F1E3)
private val Night = Color(0xFF06100C)

/**
 * Smootherstep, 6t^5 - 15t^4 + 10t^3, for a fade across t in 0..1. Copied from BitChord
 * (GPL-3.0), sharedUi .../ui/graphics/FadeCurve.kt.
 */
private fun washSmootherStep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * x * (x * (x * 6f - 15f) + 10f)
}

@Composable
fun WashFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val tone = rememberCoverTone(state.artUrl, state.previewArt)
    val cover = tone.dominant
    val coverTop = tone.top
    // One colour eases to the next when the song changes, so a track change is a settle, not a cut.
    val page by animateColorAsState(
        targetValue = WashColour.page(cover),
        animationSpec = tween<Color>(700),
        label = "wash page",
    )
    val accent by animateColorAsState(
        targetValue = WashColour.pill(WashColour.page(cover)),
        animationSpec = tween<Color>(700),
        label = "wash pill",
    )
    val ink = WashColour.inkFor(page)
    // The top of the cover is scrimmed here, so the status bar is always read against a dark band.
    SideEffect { PlayerInk.dark = false }

    var sleepMenu by remember { mutableStateOf(false) }
    val timerEnd by SleepTimer.endsAt.collectAsState()

    // The page's own pull, so an upward swipe opens the words and a downward one closes the
    // player on this face as well: it used to be the one face where that gesture did nothing.
    BoxWithConstraints(modifier.fillMaxSize().facePull(state)) {
        val h = maxHeight
        val w = maxWidth
        val textInset = w * 0.079f
        val circle = w * 0.198f
        val pillWidth = w * 0.390f
        val pillHeight = circle
        val pillGap = w * 0.020f
        val capsuleHeight = w * 0.127f
        // The blank band under the capsule, clear of the island above it and of the navigation bar
        // below, is where the volume bar belongs when he turns it on.
        fun volumeHome(lyric: Boolean): Float {
            val islandBottom = h * (if (lyric) 0.843f else 0.798f) + 8.dp + capsuleHeight
            val centre = minOf(islandBottom + 30.dp, h - 56.dp)
            return (centre / h).coerceIn(0.80f, 0.975f)
        }
        // Placing the bar happens on the way in, not on every open: a bar he dragged somewhere
        // himself stays where he put it until the next time he switches it on.
        var volumeWasOn by remember { mutableStateOf(PlayerSettings.faceVolumeBar) }
        LaunchedEffect(PlayerSettings.faceVolumeBar) {
            if (PlayerSettings.faceVolumeBar && !volumeWasOn) {
                PlayerSettings.faceVolumeY = volumeHome(PlayerSettings.deckLyrics && state.lyricLines.isNotEmpty())
                PlayerSettings.save()
            }
            volumeWasOn = PlayerSettings.faceVolumeBar
        }
        // The cover is a band of the screen's own height, not the picture's aspect, so square and
        // wide covers land the same way. To BitChord's now-playing screen, his reference.
        val coverHeight = h * 0.55f

        // The lift follows the ink, so the circles and the island stay visible on a pale page as
        // well as a dark one, and the lit things clear 3:1 whatever the cover gives us.
        val onPage = WashColour.lift(page, ink, PlayerSettings.faceLift.alpha)
        // The button set: glass is the page lifted with a hairline, solid is a heavier lift with
        // no edge, outline is no fill at all with a stronger edge.
        val circleFill = when (PlayerSettings.faceButtons) {
            FaceButtons.Glass -> onPage
            FaceButtons.Solid -> WashColour.lift(page, ink, PlayerSettings.faceLift.alpha * 2f)
            FaceButtons.Outline -> Color.Transparent
        }
        val circleEdge = when (PlayerSettings.faceButtons) {
            FaceButtons.Solid -> Color.Transparent
            FaceButtons.Outline -> ink.copy(alpha = 0.28f)
            FaceButtons.Glass -> ink.copy(alpha = 0.10f)
        }
        val lit = WashColour.pillOn(page, accent)
        val onLit = WashColour.onPill(lit)
        val capsuleFill = when (PlayerSettings.faceIsland) {
            FaceIsland.Off -> Color.Transparent
            FaceIsland.Faint -> WashColour.lift(page, ink, PlayerSettings.faceLift.alpha * 0.8f)
            FaceIsland.Accent -> lit.copy(alpha = 0.12f)
        }
        // The frame's own pairing is Bricolage for the title and Figtree for everything else;
        // the other two pairings are the same face in one family throughout.
        val titleFont = faceTitleFamily()
        val textFont = faceTextFamily()
        // The page is the cover's own glow by default; the blurred photograph behind it is a
        // choice in the face sheet, not the default.
        val backdropPicture = if (PlayerSettings.backgroundStyle == com.orismusic.client.settings.PlayerBackgroundStyle.Artwork) tone.picture else null
        WashBackdrop(page, backdropPicture, state.playing, Modifier.fillMaxSize())

        // The cover: edge to edge, top of the screen down to its hard edge, whatever does not fit
        // cropped away. No inset, no rounded corner, no shrink on pause.
        // The cover carries no swipe of its own: the player page's router owns vertical drags, so
        // an upward pull anywhere, the artwork included, opens the words and a downward one closes.
        Box(
            Modifier.align(Alignment.TopCenter).fillMaxWidth().height(coverHeight).clipToBounds(),
        ) {
            val settle by animateFloatAsState(
                targetValue = if (state.playing) PlayerMotion.CoverPlaying else PlayerMotion.CoverPaused,
                animationSpec = PlayerMotion.CoverSpec,
                label = "cover magnify",
            )
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = settle; scaleY = settle }
                    // The picture is erased into the backdrop it sits on, not faded to a flat
                    // colour: the same image, blurred, is already behind it, so the two meet in
                    // the middle instead of on a rule. The fade runs over the bottom of the cover
                    // rather than the last 44dp, which is what left the line he could see.
                    .drawWithContent {
                        drawContent()
                        // BitChord's foot fade: 17 stops along smootherstep, whose slope and
                        // curvature are zero at both ends, so the picture leaves no line where the
                        // fade starts and none where it finishes. Copied from BitChord (GPL-3.0),
                        // sharedUi .../ui/graphics/FadeCurve.kt, as the other ports keep credits.
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = Array(17) { i ->
                                    val t = i / 16f
                                    t to Color.Black.copy(alpha = 1f - washSmootherStep(t))
                                },
                                startY = size.height * CoverFeatherFrom,
                                endY = size.height,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            ) {
                // The picture is drawn a little taller than the window and anchored at the top, so
                // its own bottom band is cut off instead of showing as a strip above the page.
                val trim = 1.06f
                val preview = state.previewArt
                Box(Modifier.fillMaxWidth().height(coverHeight * trim)) {
                    if (preview != null) {
                        // Fitted, never cropped: the picture keeps its whole self, including any
                        // title the album printed inside it.
                        Image(preview, state.title, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    } else {
                        // Two layers: the small still lands first and fills the frame at once, and
                        // the full one fades in over it when it arrives. A cold start then shows a
                        // real picture immediately instead of an empty band, and a slow or failed
                        // large fetch can never leave the top of the player blank.
                        val context = LocalContext.current
                        val quick = remember(state.artUrl) {
                            ImageRequest.Builder(context)
                                .data(upscaleCover(state.artUrl, 320))
                                .size(320)
                                .precision(coil3.size.Precision.INEXACT)
                                .build()
                        }
                        val full = remember(state.artUrl) {
                            ImageRequest.Builder(context)
                                .data(upscaleCover(state.artUrl, 1800))
                                .size(1800)
                                .precision(coil3.size.Precision.INEXACT)
                                .crossfade(true)
                                .build()
                        }
                        AsyncImage(
                            model = quick,
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.Medium,
                            modifier = Modifier.fillMaxSize(),
                        )
                        AsyncImage(
                            model = full,
                            contentDescription = state.title,
                            contentScale = ContentScale.Fit,
                            filterQuality = FilterQuality.High,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
            // The strip under the clock is the cover's own top colour at the page's own value: the
            // picture reads as continuing up behind the clock instead of a black band sitting over
            // it, and the white icons still clear the contrast on a pale cover.
            val band = WashColour.page(coverTop)
            Box(
                Modifier.align(Alignment.TopCenter).fillMaxWidth()
                    .height(with(LocalDensity.current) { WindowInsets.stableStatusBars.getTop(this).toDp() } + 8.dp)
                    .background(
                        Brush.verticalGradient(0f to band, 0.74f to band, 1f to band.copy(alpha = 0f)),
                    ),
            )
        }

        // Everything below the cover arrives together when the player opens.
        val enter = remember { Animatable(0f) }
        LaunchedEffect(Unit) { enter.animateTo(1f, tween(260)) }
        val lift = with(LocalDensity.current) { 16.dp.toPx() }

        Box(
            Modifier.fillMaxSize().graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * lift
            },
        ) {
            // One centred caption line under the cover: the album, when the song has one.
            val caption = (if (FaceFixture.enabled) FaceFixture.album else null)
                ?: (state.album ?: state.player?.mediaMetadata?.albumTitle?.toString())
                    ?.takeIf { it.isNotBlank() }
            if (PlayerSettings.faceAlbum && caption != null) {
                Box(
                    Modifier.align(Alignment.TopCenter).offset(y = h * 0.438f - 11.dp)
                        .fillMaxWidth().padding(horizontal = textInset).height(22.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        caption.uppercase(),
                        color = ink.copy(alpha = 0.56f),
                        fontFamily = textFont,
                        fontSize = 11.5.sp,
                        lineHeight = 22.sp,
                        letterSpacing = 1.6.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Artist above the title, in the same column as it unless he moves it somewhere else.
            val artistCentred = when (PlayerSettings.faceArtistAlign) {
                FaceArtistAlign.Match -> PlayerSettings.faceTitleAlign == FaceTitleAlign.Centre
                FaceArtistAlign.Centre -> true
                FaceArtistAlign.Left -> false
            }
            if (PlayerSettings.faceArtist) Box(
                Modifier.align(Alignment.TopStart).offset(y = h * 0.477f - 11.dp)
                    .fillMaxWidth().padding(horizontal = textInset).height(22.dp),
                contentAlignment = if (artistCentred) Alignment.Center else Alignment.CenterStart,
            ) {
                Text(
                    state.artist,
                    color = ink.copy(alpha = 0.58f),
                    fontFamily = textFont,
                    fontSize = 13.sp,
                    lineHeight = 22.sp,
                    textAlign = if (artistCentred) TextAlign.Center else TextAlign.Start,
                    letterSpacing = 0.2.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth(if (artistCentred) 0.86f else 1f)
                        .then(Modifier.artistTap(state)),
                )
            }
            Box(
                Modifier.align(Alignment.TopStart).offset(y = h * 0.500f - 19.dp)
                    .fillMaxWidth().padding(start = textInset, end = textInset - 10.dp).height(38.dp),
            ) {
                Text(
                    state.title,
                    color = ink.copy(alpha = 0.95f),
                    fontFamily = titleFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    lineHeight = 32.sp,
                    textAlign = if (PlayerSettings.faceTitleAlign == FaceTitleAlign.Centre) TextAlign.Center else TextAlign.Start,
                    letterSpacing = (-0.7).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .align(
                            if (PlayerSettings.faceTitleAlign == FaceTitleAlign.Centre) Alignment.Center
                            else Alignment.CenterStart,
                        )
                        .fillMaxWidth(
                            if (PlayerSettings.faceTitleAlign == FaceTitleAlign.Centre) 0.86f else 0.92f,
                        ),
                )
                Box(
                    Modifier.align(Alignment.CenterEnd).size(36.dp).clip(CircleShape).clickable { state.onOpenTray() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.MoreVert, "Song menu", tint = ink.copy(alpha = 0.92f), modifier = Modifier.size(18.dp))
                }
            }

            WashSeek(
                state, ink, lit,
                Modifier.align(Alignment.TopStart).offset(y = h * 0.628f - 13.dp)
                    .fillMaxWidth().padding(horizontal = textInset).height(26.dp),
            )
            WashTimes(
                state, ink, textFont,
                Modifier.align(Alignment.TopStart).offset(y = h * 0.646f - 9.dp)
                    .fillMaxWidth().padding(horizontal = textInset).height(18.dp),
            )

            // The one line lyric strip: the line being sung, in the band between the times and
            // the transport, fading from one line to the next instead of cutting.
            val faceLines = if (FaceFixture.enabled) FaceFixture.lines else state.lyricLines
            // A track with no timed lyrics has no row to fill, so the transport and the island
            // rise to close the gap instead of leaving a hole in the middle of the face.
            val hasLyric = PlayerSettings.deckLyrics && faceLines.isNotEmpty()
            if (hasLyric) {
                WashLyricLine(
                    state, faceLines, ink, lit, textFont,
                    Modifier.align(Alignment.TopCenter).offset(y = h * 0.686f - 17.dp)
                        .fillMaxWidth().padding(horizontal = textInset + 6.dp)
                        .height(if (PlayerSettings.faceLyricLines == FaceLyricLines.Two) 54.dp else 34.dp),
                )
            }

            // The optional volume bar: off unless he turns it on, and its speaker is the grip
            // that drags it up or down the page. The fader keeps horizontal drags, so the two
            // gestures never fight over the same finger.
            if (PlayerSettings.faceVolumeBar) {
                val hPx = with(LocalDensity.current) { h.toPx() }
                Row(
                    Modifier.align(Alignment.TopCenter)
                        .offset(y = h * PlayerSettings.faceVolumeY - 22.dp)
                        .fillMaxWidth().padding(horizontal = textInset).height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(30.dp).pointerInput(hPx) {
                            detectVerticalDragGestures { _, dy ->
                                PlayerSettings.faceVolumeY =
                                    (PlayerSettings.faceVolumeY + dy / hPx).coerceIn(0.86f, 0.975f)
                            }
                        }.pointerInput(Unit) { detectTapGestures { PlayerSettings.save() } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.VolumeUp, "Move the volume bar",
                            tint = ink.copy(alpha = 0.50f), modifier = Modifier.size(14.dp),
                        )
                    }
                    HorizontalVolumeSlider(Modifier.weight(1f))
                }
            }

            // Previous, the play/pause pill, next: the pill is the one lit thing on the page.
            Row(
                Modifier.align(Alignment.TopCenter)
                    .offset(y = h * (if (hasLyric) 0.767f else 0.722f) + 8.dp - circle / 2)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WashRound(
                    icon = Icons.Filled.SkipPrevious, label = "Previous", ink = ink,
                    fill = circleFill, edge = circleEdge, size = circle, enabled = state.canPrevious,
                ) { state.onPrevious() }
                Spacer(Modifier.width(pillGap))
                Pressable(
                    Modifier.width(pillWidth).height(pillHeight).clip(CircleShape).background(lit),
                    pressedScale = 0.88f,
                    onClick = { state.onPlayPause() },
                ) {
                    val glyph = remember { Animatable(1f) }
                    LaunchedEffect(state.playing) {
                        glyph.snapTo(0.86f)
                        glyph.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 900f))
                    }
                    Icon(
                        if (state.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        if (state.playing) "Pause" else "Play",
                        tint = onLit,
                        modifier = Modifier.size(circle * 0.40f)
                            .graphicsLayer { scaleX = glyph.value; scaleY = glyph.value },
                    )
                }
                Spacer(Modifier.width(pillGap))
                WashRound(
                    icon = Icons.Filled.SkipNext, label = "Next", ink = ink,
                    fill = circleFill, edge = circleEdge, size = circle, enabled = state.canNext,
                ) { state.onNext() }
            }

            // The capsule: like, lyrics, queue and sleep timer, spread evenly across the frame's capsule.
            Row(
                Modifier.align(Alignment.TopCenter)
                    .offset(y = h * (if (hasLyric) 0.843f else 0.798f) + 8.dp)
                    .fillMaxWidth().padding(horizontal = w * 0.119f)
                    .height(capsuleHeight)
                    .clip(RoundedCornerShape(capsuleHeight * PlayerSettings.faceRadius.factor))
                    .background(capsuleFill)
                    .then(
                        if (PlayerSettings.faceIsland == FaceIsland.Off) Modifier
                        else Modifier.border(
                            1.dp, ink.copy(alpha = 0.10f),
                            RoundedCornerShape(capsuleHeight * PlayerSettings.faceRadius.factor),
                        ),
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Pressable(Modifier.weight(1f).fillMaxSize(), pressedScale = PlayerMotion.PressScale, onClick = { state.onToggleLike() }) {
                    // The heart has its own motion: it snaps small and pops back with a ring that
                    // widens and fades, so a like is felt on the page and not only in the list.
                    HeartBurstIcon(
                        state.liked,
                        ink.copy(alpha = if (state.liked) 1f else 0.95f),
                        Modifier.size(16.dp),
                    )
                }
                Pressable(Modifier.weight(1f).fillMaxSize(), pressedScale = PlayerMotion.PressScale, onClick = { state.onOpenLyrics() }) {
                    Icon(Icons.Rounded.FormatQuote, "Lyrics", tint = ink.copy(alpha = 0.95f), modifier = Modifier.size(16.dp))
                }
                Pressable(Modifier.weight(1f).fillMaxSize(), pressedScale = PlayerMotion.PressScale, onClick = { state.onOpenQueue() }) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = ink.copy(alpha = 0.95f), modifier = Modifier.size(16.dp))
                }
                Box(Modifier.weight(1f).fillMaxSize()) {
                    Pressable(Modifier.fillMaxSize(), pressedScale = PlayerMotion.PressScale, onClick = { sleepMenu = true }) {
                        Icon(
                            Icons.Rounded.Bedtime, "Sleep timer",
                            tint = ink.copy(alpha = if (timerEnd != null) 1f else 0.95f),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    DropdownMenu(sleepMenu, { sleepMenu = false }) {
                        if (timerEnd != null) {
                            DropdownMenuItem(
                                text = { Text("Turn off timer") },
                                onClick = { SleepTimer.cancel(); sleepMenu = false },
                            )
                        }
                        listOf(15, 30, 45, 60).forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text("Stop after $minutes min") },
                                onClick = {
                                    SleepTimer.start(minutes) { state.player?.pause() }
                                    sleepMenu = false
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

/** A press that answers: the control dips under the finger and comes back on a short spring. */
@Composable
private fun Pressable(
    modifier: Modifier,
    pressedScale: Float = PlayerMotion.PressScale,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // Down fast and hard, back with a touch of overshoot, so a tap is felt as well as seen.
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = PlayerMotion.Press,
        label = "press",
    )
    val haptics = LocalHapticFeedback.current
    Box(
        modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
            .clickable(interactionSource = interaction, indication = null) {
                if (PlayerSettings.haptics) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
        content = content,
    )
}

@Composable
private fun WashRound(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    ink: Color,
    fill: Color,
    edge: Color,
    size: androidx.compose.ui.unit.Dp,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Pressable(
        Modifier.size(size).clip(CircleShape).background(fill)
            .then(if (edge == Color.Transparent) Modifier else Modifier.border(1.dp, edge, CircleShape)),
        pressedScale = 0.86f,
        onClick = { if (enabled) onClick() },
    ) {
        Icon(
            icon, label,
            tint = ink.copy(alpha = if (enabled) 1f else 0.38f),
            modifier = Modifier.size(size * 0.38f),
        )
    }
}

/** A hairline track with a round thumb that grows under the finger: drag anywhere to seek. */
@Composable
private fun WashSeek(state: PlayerFaceState, ink: Color, accent: Color, modifier: Modifier) {
    val duration = state.duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    // The line at rest either carries its thumb or waits for a finger; the weight is its own setting.
    val resting = if (PlayerSettings.seekThumb == SeekThumb.Always) 9f else 0f
    val thumb by animateFloatAsState(
        targetValue = if (scrub != null) 11f else resting,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 1200f),
        label = "thumb",
    )
    Box(
        modifier
            .pointerInput(duration) {
                detectHorizontalDragGestures(
                    onDragStart = { at ->
                        scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        scrub?.let { state.onSeekTo((it * duration).toLong()) }
                        scrub = null
                    },
                    onDragCancel = { scrub = null },
                ) { change, _ ->
                    scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                }
            }
            .pointerInput(duration) {
                detectTapGestures { at ->
                    state.onSeekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * duration).toLong())
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            // Read in the draw phase, so a moving playhead redraws the line and never recomposes it.
            val fraction = scrub ?: (state.position().toFloat() / duration).coerceIn(0f, 1f)
            val middle = size.height / 2f
            if (PlayerSettings.seekDesign == SeekDesign.Wave) {
                drawWaveSeek(fraction, middle, accent, ink)
                return@Canvas
            }
            // One line, at the weight he picked. The played part is the song's own colour at full
            // strength, the unplayed track a whisper of ink, and the thumb sits in ink unless he
            // asked it to wait for a finger.
            val thickness = PlayerSettings.seekWeight.weightDp * density
            val radius = thickness / 2f
            drawRoundRect(
                ink.copy(alpha = 0.16f),
                topLeft = Offset(0f, middle - radius),
                size = Size(size.width, thickness),
                cornerRadius = CornerRadius(radius),
            )
            drawRoundRect(
                accent,
                topLeft = Offset(0f, middle - radius),
                size = Size(size.width * fraction, thickness),
                cornerRadius = CornerRadius(radius),
            )
            if (thumb > 0.5f) {
                val thumbDp = thumb.dp.toPx()
                drawRoundRect(
                    ink,
                    topLeft = Offset(
                        (size.width * fraction - thumbDp / 2f).coerceIn(0f, size.width - thumbDp),
                        middle - thumbDp / 2f,
                    ),
                    size = Size(thumbDp, thumbDp),
                    cornerRadius = CornerRadius(thumbDp / 2f),
                )
            }
        }
    }
}

/** The line being sung, one line, rising out as the next rises in over 340ms. */
@Composable
private fun WashLyricLine(
    state: PlayerFaceState,
    faceLines: List<com.orismusic.client.lyrics.LyricLine>,
    ink: Color,
    lit: Color,
    face: FontFamily,
    modifier: Modifier,
) {
    var position by remember { mutableLongStateOf(state.position()) }
    LaunchedEffect(state.duration) {
        while (true) {
            position = state.position()
            delay(200)
        }
    }
    val lines = faceLines
    val now = position + state.lyricOffsetMs
    val index = lines.indexOfLast { (it.timeMs ?: -1L) <= now }
    val current = lines.getOrNull(index)
    val next = lines.getOrNull(index + 1)
    val text = current?.text?.takeIf { it.isNotBlank() } ?: ""
    // The sung word moves across the line as the line is sung: the highlight is drawn from the
    // line's own span, so it travels even when the file carries no per word timings.
    val start = current?.timeMs ?: 0L
    val end = next?.timeMs ?: (start + 4000L)
    val span = (end - start).coerceAtLeast(600L)
    val sung = ((now - start).toFloat() / span).coerceIn(0f, 1f)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(
            targetState = text,
            transitionSpec = {
                (fadeIn(tween(340)) + slideInVertically(tween(340)) { it / 2 })
                    .togetherWith(fadeOut(tween(340)) + slideOutVertically(tween(340)) { -it / 2 })
            },
            label = "lyric line",
        ) { line ->
            // One line, and the whole of it: a line wider than the page slides through at a
            // readable pace instead of losing its end. The lit span rides along inside the text,
            // so the sung word keeps moving while the line scrolls.
            Text(
                sungLine(line, sung, ink).text,
                fontFamily = face,
                fontWeight = FontWeight.Medium,
                fontSize = 17.sp,
                lineHeight = 24.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Visible,
                modifier = Modifier.fillMaxWidth().basicMarquee(
                    iterations = Int.MAX_VALUE,
                    velocity = 34.dp,
                    initialDelayMillis = 1400,
                    repeatDelayMillis = 1600,
                    spacing = MarqueeSpacing(56.dp),
                ),
            )
        }
        if (PlayerSettings.faceLyricLines == FaceLyricLines.Two) {
            val after = next?.text?.takeIf { it.isNotBlank() }
            if (after != null) {
                Text(
                    after,
                    color = ink.copy(alpha = 0.34f),
                    fontFamily = face,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
            }
        }
    }
}

/** A line with its sung part lit, and the character range the light sits behind. */
private class SungLine(val text: AnnotatedString, val start: Int, val end: Int)

/** The line with its sung part lit: what is past at full ink, the word being sung at full ink, the rest quiet. */
private fun sungLine(line: String, fraction: Float, ink: Color): SungLine {
    val words = line.split(" ").filter { it.isNotEmpty() }
    if (words.isEmpty()) return SungLine(AnnotatedString(line), 0, 0)
    val total = words.sumOf { it.length + 1 }.coerceAtLeast(1)
    val target = fraction * total
    var acc = 0f
    var currentIndex = words.lastIndex
    for ((i, w) in words.withIndex()) {
        acc += w.length + 1
        if (acc >= target) {
            currentIndex = i
            break
        }
    }
    var start = 0
    var end = 0
    val built = buildAnnotatedString {
        words.forEachIndexed { i, w ->
            val from = length
            val style = when {
                i < currentIndex -> SpanStyle(color = ink.copy(alpha = 0.92f))
                i == currentIndex -> SpanStyle(color = ink, fontWeight = FontWeight.Bold)
                else -> SpanStyle(color = ink.copy(alpha = 0.34f))
            }
            withStyle(style) { append(w) }
            if (i == currentIndex) {
                start = from
                end = length
            }
            if (i != words.lastIndex) append(" ")
        }
    }
    return SungLine(built, start, end)
}

/** Elapsed on the left, what is left on the right, said as a negative: -44:50. */
@Composable
private fun WashTimes(state: PlayerFaceState, ink: Color, face: FontFamily, modifier: Modifier) {
    var position by remember { mutableLongStateOf(state.position()) }
    LaunchedEffect(state.duration) {
        while (true) {
            position = state.position()
            delay(250)
        }
    }
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(clock(position), color = ink.copy(alpha = 0.55f), fontFamily = face, fontSize = 12.sp)
        Text("-" + clock((state.duration - position).coerceAtLeast(0L)), color = ink.copy(alpha = 0.55f), fontFamily = face, fontSize = 12.sp)
    }
}

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    val minutes = total / 60
    val seconds = total % 60
    return if (seconds < 10) "$minutes:0$seconds" else "$minutes:$seconds"
}

/**
 * The cover's own colour: the hue family that covers the picture, weighted by area, so a blue
 * photograph gets a blue page even when a smaller warm cluster is more saturated.
 */
@Composable
private fun rememberCoverTone(url: String?, preview: ImageBitmap?): CoverTone {
    val context = LocalContext.current
    val sampled by produceState<CoverTone?>(null, url) {
        if (url == null) {
            value = null
            return@produceState
        }
        val request = ImageRequest.Builder(context).data(url).size(32, 32).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap: Bitmap? = (result as? SuccessResult)?.image?.toBitmap()
        value = bitmap?.let { toneOf(it) }
    }
    val fromPreview = remember(preview) { preview?.let { toneOf(it.asAndroidBitmap()) } }
    return sampled ?: fromPreview
        ?: CoverTone(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
}

/** The cover's hue family, the colour of the rows the clock sits over, and a tiny copy of the
 *  picture itself: the page is built from that copy, so it always belongs to the cover. */
private class CoverTone(val dominant: Color, val top: Color, val picture: ImageBitmap? = null)

private fun toneOf(bitmap: Bitmap): CoverTone {
    val w = bitmap.width
    val h = bitmap.height
    if (w <= 0 || h <= 0) return CoverTone(Color.Gray, Color.Gray)
    val pixels = IntArray(w * h)
    bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
    val dominant = WashColour.pickCover(pixels, w, h)
    // The picture's own top edge: the first eighth of the rows, averaged, so the band above the
    // artwork is the colour that is actually there rather than the whole picture's average.
    val rows = (h / 8).coerceIn(1, h)
    var r = 0f
    var g = 0f
    var b = 0f
    var n = 0
    for (y in 0 until rows) {
        for (x in 0 until w) {
            val c = pixels[y * w + x]
            r += android.graphics.Color.red(c)
            g += android.graphics.Color.green(c)
            b += android.graphics.Color.blue(c)
            n += 1
        }
    }
    val top = if (n == 0) dominant else Color(r / n / 255f, g / n / 255f, b / n / 255f)
    return CoverTone(dominant, top, bitmap.asImageBitmap())
}

/** The cover's hue at its strongest: chroma up, brightness set for the theme, never greyed out. */
private fun washPage(cover: Color, dark: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(cover.toArgbInt(), hsv)
    // One hue, one mid lightness, saturation kept: the page is the cover's own colour, never a
    // greyed or blackened version of it, so the cover's lower edge and the page are the same field.
    hsv[1] = hsv[1].coerceIn(0.28f, 0.90f)
    hsv[2] = if (dark) 0.47f else 0.53f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

private fun Color.toArgbInt(): Int = android.graphics.Color.rgb(
    (red * 255f).toInt().coerceIn(0, 255),
    (green * 255f).toInt().coerceIn(0, 255),
    (blue * 255f).toInt().coerceIn(0, 255),
)

private fun luminance(color: Color): Float =
    0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue

/** The pill's colour: the cover's hue, light and saturated against a deeper page. */
private fun bright(color: Color, dark: Boolean): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgbInt(), hsv)
    // Saturated and at full brightness: the one lit thing on the page, in the cover's own hue.
    // The same hue lifted to a pale tone with the saturation softened: mint against green,
    // coral against red, never neon.
    hsv[1] = (hsv[1] * 0.72f).coerceIn(0.22f, 0.55f)
    hsv[2] = 0.82f
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** The Material expressive seek: a sine wave clipped to the elapsed time, a rounded-rect playhead
 *  standing on it, and the rest of the song as a plain round-capped line. */
private fun DrawScope.drawWaveSeek(fraction: Float, middle: Float, accent: Color, ink: Color) {
    val line = PlayerSettings.seekWeight.weightDp.dp.toPx()
    val amp = size.height * 0.16f
    val steps = 96
    val last = (steps * fraction).toInt()
    val path = Path()
    for (i in 0..last) {
        val f = i / steps.toFloat()
        val x = size.width * f
        val y = middle + amp * kotlin.math.sin(f * 20f)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    if (last > 0) {
        drawPath(path, accent, style = Stroke(width = line, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawLine(
        ink.copy(alpha = 0.18f),
        Offset(size.width * fraction, middle), Offset(size.width, middle),
        strokeWidth = line, cap = StrokeCap.Round,
    )
    val pw = 4.dp.toPx()
    val ph = size.height * 0.62f
    drawRoundRect(
        ink,
        topLeft = Offset(size.width * fraction - pw / 2f, middle - ph / 2f),
        size = Size(pw, ph),
        cornerRadius = CornerRadius(pw / 2f),
    )
}


/**
 * The page behind the words: two or three tones of the cover's own hue and chroma, drifting
 * against each other on a twenty second cycle while the song plays, and settling to rest when it
 * stops. A fine grain sits on top so the field reads as material instead of a flat fill. Every
 * tone stays within the page's own value band, so the ink and the contrast guard are unchanged.
 */
@Composable
private fun WashBackdrop(page: Color, picture: ImageBitmap?, playing: Boolean, modifier: Modifier = Modifier) {
    val dark = luminance(page) < 0.5f
    val tones = remember(page) { backdropTones(page, dark) }
    val drift = rememberInfiniteTransition(label = "page drift")
    val cycle by drift.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(20_000, easing = LinearEasing), RepeatMode.Restart),
        label = "page drift phase",
    )
    // Paused, the page comes to rest instead of carrying on drifting under a still song.
    val moving by animateFloatAsState(if (playing) 1f else 0f, tween(900), label = "page settle")
    val phase = cycle * moving
    val grain = remember { grainShader() }
    Canvas(modifier) {
        drawRect(tones.base)
        // The cover itself, drawn from the tiny copy: scaled up it has no detail left, so the page
        // is the picture receding behind itself rather than a colour derived from it. The page's
        // own value goes over it, which keeps the ink and the contrast guard exactly as they were.
        if (picture != null) {
            val drift = 1.06f + 0.05f * phase
            val w0 = size.width * drift
            val h0 = size.height * drift
            drawImage(
                image = picture,
                dstOffset = androidx.compose.ui.unit.IntOffset(
                    ((size.width - w0) / 2f).toInt(),
                    ((size.height - h0) / 2f).toInt(),
                ),
                dstSize = androidx.compose.ui.unit.IntSize(w0.toInt(), h0.toInt()),
                filterQuality = androidx.compose.ui.graphics.FilterQuality.Low,
            )
            drawRect(page.copy(alpha = 0.74f))
        }
        val w = size.width
        val h = size.height
        val angle = phase * 2f * kotlin.math.PI.toFloat()
        val first = Offset(
            x = w * (0.34f + 0.20f * kotlin.math.cos(angle)),
            y = h * (0.26f + 0.10f * kotlin.math.sin(angle)),
        )
        val second = Offset(
            x = w * (0.68f + 0.18f * kotlin.math.cos(angle + 2.2f)),
            y = h * (0.58f + 0.12f * kotlin.math.sin(angle + 2.2f)),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tones.warm.copy(alpha = 0.55f), Color.Transparent),
                center = first,
                radius = w * 0.95f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(tones.cool.copy(alpha = 0.45f), Color.Transparent),
                center = second,
                radius = w * 0.85f,
            ),
        )
        grain?.let { drawRect(brush = it, alpha = 0.055f) }
    }
}

/** Three tones of one hue: the page, a warmer neighbour and a cooler one, all inside its band. */
private class BackdropTones(val base: Color, val warm: Color, val cool: Color)

private fun backdropTones(page: Color, dark: Boolean): BackdropTones {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(page.toArgbInt(), hsv)
    fun tone(hueShift: Float, valueShift: Float, satShift: Float): Color {
        val h = (hsv[0] + hueShift + 360f) % 360f
        val sat = (hsv[1] + satShift).coerceIn(0.18f, 0.95f)
        val value = (hsv[2] + valueShift).coerceIn(if (dark) 0.20f else 0.34f, 0.62f)
        return Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, value)))
    }
    return BackdropTones(page, tone(7f, 0.05f, 0.05f), tone(-9f, -0.05f, -0.02f))
}

/** A tiled noise field, one 96px cell, built once and repeated by the shader. */
private fun grainShader(): ShaderBrush? {
    val n = 96
    val pixels = IntArray(n * n)
    var seed = 0x5EED1234
    for (i in pixels.indices) {
        seed = seed * 1103515245 + 12345
        val v = (seed ushr 16) and 0xFF
        pixels[i] = android.graphics.Color.argb(255, v, v, v)
    }
    val bitmap = android.graphics.Bitmap.createBitmap(pixels, n, n, android.graphics.Bitmap.Config.ARGB_8888)
    return runCatching {
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }.getOrNull()
}
