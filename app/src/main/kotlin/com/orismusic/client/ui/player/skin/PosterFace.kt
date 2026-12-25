package com.orismusic.client.ui.player.skin

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.player.CoverBlurBackdrop
import com.orismusic.client.ui.player.PlayerTextButtonColor
import com.orismusic.client.ui.theme.OrisIcons
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

/**
 * Poster: the artwork is the whole face, the sung line sits big over it, and the chrome is one
 * quiet strip at the bottom - title, a slim seek, the transport. Tap the words or swipe up for
 * the full lyrics, swipe down to close. Nothing on the face that the tray doesn't also hold.
 */
/** One tile of paper tooth: mostly transparent, a few fibres catching the light. */
private fun paperTooth(): androidx.compose.ui.graphics.ImageBitmap {
    val n = 128
    val bmp = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888)
    val rnd = java.util.Random(11)
    for (y in 0 until n) for (x in 0 until n) {
        val v = rnd.nextInt(255)
        val a = when {
            v > 238 -> 26
            v > 220 -> 12
            else -> 0
        }
        if (a > 0) bmp.setPixel(x, y, android.graphics.Color.argb(a, 255, 255, 255))
    }
    return bmp.asImageBitmap()
}

@Composable
fun PosterFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    // The poster puts its words on the artwork behind two dark veils, so the ink stays light
    // even over a bright cover. Pinning it here keeps a pale sleeve from turning the words dark
    // on the veiled strip they actually sit on.
    androidx.compose.runtime.CompositionLocalProvider(
        com.orismusic.client.ui.player.LocalPlayerInkDark provides false,
    ) {
        PosterFaceBody(state, modifier)
    }
}

@Composable
private fun PosterFaceBody(state: PlayerFaceState, modifier: Modifier = Modifier) {
    // The player reports the position about once a second; this glides between reports so the
    // seek track moves with the music instead of stepping.
    val glidePos = remember { mutableFloatStateOf(state.position().toFloat()) }
    LaunchedEffect(Unit) {
        var last = -1L
        while (true) {
            withFrameNanos { now ->
                val real = state.position().toFloat()
                val dt = if (last > 0L) (now - last) / 1_000_000f else 0f
                val drift = if (state.playing) glidePos.floatValue + dt else real
                glidePos.floatValue =
                    if (abs(real - drift) > 1400f) real else drift.coerceAtMost(state.duration.coerceAtLeast(1L).toFloat())
                last = now
            }
        }
    }
    val glideState = remember(state) {
        PlayerFaceState(
            title = state.title, artist = state.artist, artUrl = state.artUrl, duration = state.duration,
            artistId = state.artistId, onOpenArtist = state.onOpenArtist,
            playing = state.playing, liked = state.liked, nextTitle = state.nextTitle, nextArtUrl = state.nextArtUrl,
            badgeText = state.badgeText, position = { glidePos.floatValue.toLong() },
            onPlayPause = state.onPlayPause, onNext = state.onNext, onPrevious = state.onPrevious,
            onSeekTo = state.onSeekTo, onToggleLike = state.onToggleLike, onCollapse = state.onCollapse,
            onOpenQueue = state.onOpenQueue, onOpenLyrics = state.onOpenLyrics, onOpenTray = state.onOpenTray,
            onOpenChooser = state.onOpenChooser, player = state.player, canPrevious = state.canPrevious,
            canNext = state.canNext, repeatMode = state.repeatMode, onRepeat = state.onRepeat,
            queueOpen = state.queueOpen, ended = state.ended, previewArt = state.previewArt,
            previewArtNext = state.previewArtNext, lyricLines = state.lyricLines, lyricOffsetMs = state.lyricOffsetMs,
        )
    }

    // A vertical pull on the face: down closes the player, up opens the lyrics.
    val pull = remember { mutableFloatStateOf(0f) }
    // Where the chrome strip starts, measured from the top of the face. The pull starts above it
    // only: the strip holds the seek, and a thumb dragging sideways on a bar also drifts a few
    // pixels down, which the pull used to read as a pull and swallow. That is why the seek felt
    // dead here while the same bar works on the other faces.
    val chromeTop = remember { mutableFloatStateOf(Float.MAX_VALUE) }
    val faceTop = remember { mutableFloatStateOf(0f) }

    // The same drift the Oris face has, with Mochy's numbers: a 12dp pan on a 14 second cycle and
    // 10dp on an 18 second one, on a clock that only runs while the song plays. The 1.12 scale is
    // the margin that keeps the picture inside its own edges at the pan's furthest point.
    val driftClock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(state.playing) {
        if (!state.playing) return@LaunchedEffect
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) driftClock.floatValue += ((now - last) / 1_000_000_000f).coerceIn(0f, 0.1f)
                last = now
            }
        }
    }

    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black).graphicsLayer {
        translationY = pull.floatValue.coerceAtLeast(0f) * 0.35f
    }) {
        CoverBlurBackdrop(state.artUrl, Modifier.fillMaxSize())
        // The poster is paper, not a screen: a tooth over the whole sheet, one draw call through
        // a repeated shader, and a shade that settles when the music stops so a paused poster
        // reads as a room that went quiet.
        val tooth = remember { paperTooth() }
        val toothShader = remember(tooth) {
            androidx.compose.ui.graphics.ShaderBrush(
                androidx.compose.ui.graphics.ImageShader(
                    tooth,
                    androidx.compose.ui.graphics.TileMode.Repeated,
                    androidx.compose.ui.graphics.TileMode.Repeated,
                ),
            )
        }
        val settle = androidx.compose.animation.core.animateFloatAsState(
            if (state.playing) 0f else 1f,
            androidx.compose.animation.core.tween(420),
            label = "poster settle",
        )
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(toothShader, alpha = 0.5f)
                if (settle.value > 0.001f) drawRect(Color.Black.copy(alpha = 0.10f * settle.value))
            },
        )
        FaceArtwork(state, RectangleShape, Modifier.fillMaxSize().graphicsLayer {
            scaleX = 1.12f; scaleY = 1.12f
            translationX = kotlin.math.sin(driftClock.floatValue * 6.2831855f / 14f) * 12.dp.toPx()
            translationY = kotlin.math.cos(driftClock.floatValue * 6.2831855f / 18f) * 10.dp.toPx()
        }, px = 1200, crop = true)
        // Legibility veils: a touch up top for the chevron, a longer one for the words and chrome.
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.42f),
                    0.22f to Color.Transparent,
                    0.5f to Color.Black.copy(alpha = 0.16f),
                    0.78f to Color.Black.copy(alpha = 0.52f),
                    1f to Color.Black.copy(alpha = 0.84f),
                ),
            ),
        )
        Box(
            Modifier.fillMaxSize().onGloballyPositioned { faceTop.floatValue = it.boundsInRoot().top }.pointerInput(state.duration) {
                val commitPx = 40.dp.toPx()
                val flingPx = 600.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (faceTop.floatValue + down.position.y > chromeTop.floatValue) return@awaitEachGesture
                    var vertical = false
                    var horizontal = false
                    val slop = awaitTouchSlopOrCancellation(down.id) { change, _ ->
                        val dy = change.position.y - change.previousPosition.y
                        val dx = change.position.x - change.previousPosition.x
                        // A pull has to be clearly vertical before it claims the gesture, so a
                        // sideways seek with a wobble in it stays a seek.
                        if (abs(dy) > abs(dx) * 1.4f) {
                            vertical = true
                            change.consume()
                        } else {
                            horizontal = true
                        }
                    }
                    if (slop == null || !vertical || horizontal) return@awaitEachGesture
                    val tracker = androidx.compose.ui.input.pointer.util.VelocityTracker()
                    tracker.addPointerInputChange(slop)
                    drag(slop.id) { change ->
                        change.consume()
                        tracker.addPointerInputChange(change)
                        pull.floatValue += change.position.y - change.previousPosition.y
                    }
                    val settled = pull.floatValue
                    val velocity = tracker.calculateVelocity().y
                    pull.floatValue = 0f
                    val quick = abs(velocity) > flingPx && abs(settled) > 8.dp.toPx() && (settled > 0f) == (velocity > 0f)
                    if (settled > commitPx || (settled > 0f && quick)) state.onCollapse()
                    else if (settled < -commitPx || (settled < 0f && quick)) state.onOpenLyrics()
                }
            },
        )

        // Top bar: just the way out.
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopCenter).stableStatusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown, "Collapse",
                    tint = PlayerTextButtonColor.copy(alpha = 0.75f), modifier = Modifier.size(24.dp),
                )
            }
        }

        // The sung line, big over the artwork; a tap opens the full lyrics. Hidden without timed lyrics.
        PosterLyrics(
            state,
            Modifier.align(Alignment.BottomStart)
                .padding(start = 28.dp, end = 28.dp, bottom = maxHeight * 0.38f)
                .fillMaxWidth()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val slop = awaitTouchSlopOrCancellation(down.id) { _, _ -> }
                        if (slop == null) state.onOpenLyrics()
                    }
                },
        )

        // A veil under the chrome, so the words and the controls are read on the picture and
        // never through it: the sung line ends above this band and the band itself is darker
        // than the photograph behind it.
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(230.dp).background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.45f to Color.Black.copy(alpha = 0.42f),
                    1f to Color.Black.copy(alpha = 0.78f),
                ),
            ),
        )

        // The chrome strip: title and buttons, the slim seek, the transport.
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp)
                .onGloballyPositioned { chromeTop.floatValue = it.boundsInRoot().top },
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Printed, not rendered: a copy of the words a hair off and a fifth of
                        // the opacity sits behind them, the way ink spreads on paper.
                        Box(Modifier.weight(1f, fill = false)) {
                            Text(
                                state.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = PlayerTextButtonColor.copy(alpha = 0.18f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.graphicsLayer {
                                    translationX = 0.6.dp.toPx()
                                    translationY = 0.5.dp.toPx()
                                },
                            )
                            Text(
                                state.title,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = PlayerTextButtonColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (!state.badgeText.isNullOrBlank()) {
                            Text(
                                state.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = PlayerTextButtonColor.copy(alpha = 0.75f),
                                maxLines = 1,
                                modifier = Modifier
                                    .padding(start = 8.dp)
                                    .border(1.dp, PlayerTextButtonColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        state.artist,
                        style = MaterialTheme.typography.titleMedium,
                        color = PlayerTextButtonColor.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.artistTap(state),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(state.likeTargetModifier.then(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f)), Alignment.Center) {
                        Icon(
                            if (state.liked) OrisIcons.Favorite else OrisIcons.FavoriteBorder,
                            if (state.liked) "Unlike" else "Like",
                            tint = if (state.liked) PlayerTextButtonColor else PlayerTextButtonColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(Modifier.size(44.dp).pressClickable(state.onOpenLyrics, 0.88f), Alignment.Center) {
                        Icon(
                            OrisIcons.Lyrics, "Lyrics",
                            tint = PlayerTextButtonColor.copy(alpha = 0.85f), modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                        Icon(
                            OrisIcons.QueueMusic, "Up next",
                            tint = PlayerTextButtonColor.copy(alpha = 0.85f), modifier = Modifier.size(24.dp),
                        )
                    }
                    Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.88f), Alignment.Center) {
                        Icon(
                            Icons.Rounded.MoreVert, "More",
                            tint = PlayerTextButtonColor.copy(alpha = 0.85f), modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SkinSeekRow(glideState)
            Spacer(Modifier.height(4.dp))
            SkinTransportRow(glideState, Modifier.fillMaxWidth())
        }
    }
}

/** The current line big and bright with a line either side, softer. Nothing at all without timed lyrics. */
@Composable
private fun PosterLyrics(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val lines = state.lyricLines
    // The lyrics page and the player show the same words, so they use the same font: the one
    // picked in the lyrics font setting, falling back to the app's own family.
    val lyricFamily = com.orismusic.client.ui.theme.AppFonts
        .familyFor(com.orismusic.client.settings.PlayerSettings.lyricsFont)
        ?: com.orismusic.client.ui.theme.InterFontFamily
    // A lyrics document with no timings still has words, so the strip shows its first line as
    // plain text instead of staying blank. Only a document with nothing in it draws nothing.
    if (lines.none { it.timeMs != null }) {
        val plain = lines.firstOrNull { it.text.isNotBlank() }?.text?.trim().orEmpty()
        if (plain.isEmpty()) return
        Box(modifier, contentAlignment = Alignment.BottomStart) {
            Text(
                plain,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 40.sp, fontFamily = lyricFamily),
                color = PlayerTextButtonColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        return
    }
    val index by remember(lines) {
        snapshotFlow {
            com.orismusic.client.lyrics.activeLyric(lines, state.position() + state.lyricOffsetMs)
        }.distinctUntilChanged()
    }.collectAsState(initial = com.orismusic.client.lyrics.activeLyric(lines, state.position() + state.lyricOffsetMs))
    Box(modifier, contentAlignment = Alignment.BottomStart) {
        Crossfade(targetState = index, animationSpec = tween(320), label = "poster lyrics") { at ->
            fun textAt(i: Int) = lines.getOrNull(i)?.text?.trim().orEmpty()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val before = textAt(at - 1)
                val now = if (at >= 0) textAt(at) else ""
                val after = textAt(at + 1)
                if (before.isNotEmpty()) Text(
                    before, style = MaterialTheme.typography.titleMedium.copy(fontFamily = lyricFamily),
                    color = PlayerTextButtonColor.copy(alpha = 0.38f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (now.isNotEmpty()) Text(
                    now,
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 40.sp, fontFamily = lyricFamily),
                    color = PlayerTextButtonColor, maxLines = 3, overflow = TextOverflow.Ellipsis,
                )
                if (after.isNotEmpty()) Text(
                    after, style = MaterialTheme.typography.titleMedium.copy(fontFamily = lyricFamily),
                    color = PlayerTextButtonColor.copy(alpha = 0.38f), maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
