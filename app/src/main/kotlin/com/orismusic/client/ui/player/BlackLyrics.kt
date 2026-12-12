package com.orismusic.client.ui.player

import android.text.format.DateFormat
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.orismusic.client.lyrics.LyricLine
import com.orismusic.client.lyrics.activeLyric
import com.orismusic.client.settings.BlackoutBackground
import com.orismusic.client.settings.PlayerSettings
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin


/** Lights-out is hidden from the app for now; the check activity still opens it
 * directly. Flip to true to bring the button and its settings rows back. */
internal const val LIGHTS_OUT_AVAILABLE: Boolean = false

/**
 * The lights-out lyrics view for an OLED screen in the dark: the same scrolling lyrics
 * list and line animations as the normal page, on a pure black (or very dark cover tint)
 * backdrop, system bars hidden so no static icons stay lit, brightness capped to dim
 * greys, and the whole list and clock wandering slowly across much of the screen so no
 * pixels stay lit in place. A sleep timer lets the display turn off on its own. A tap or
 * back exits.
 */
@Composable
fun BlackLyrics(
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    sleepMinutes: Int,
    coverGlow: Color? = null,
    timed: Boolean = true,
    durationMs: Long = 0L,
    onSeek: (Long) -> Unit = {},
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        var asleep by remember { mutableStateOf(false) }
        // Dim the window and hide the status and nav bars while the mode is on; hand the
        // brightness and the bars back when it ends.
        DisposableEffect(Unit) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val previous = window?.attributes?.screenBrightness
            val insets = window?.let { WindowCompat.getInsetsController(it, view) }
            window?.let {
                val params = it.attributes
                params.screenBrightness = 0.08f
                it.attributes = params
                it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            insets?.let {
                it.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                window?.let {
                    val params = it.attributes
                    params.screenBrightness = previous ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    it.attributes = params
                    it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                insets?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        // The sleep timer: after the chosen minutes, stop keeping the screen on so
        // the phone can doze as it normally would.
        LaunchedEffect(sleepMinutes) {
            if (sleepMinutes <= 0) return@LaunchedEffect
            delay(sleepMinutes * 60_000L)
            asleep = true
            (view.parent as? DialogWindowProvider)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        com.orismusic.client.ui.components.rememberBackProgress(true) { onClose() }
        // A slow smooth wander across a wide area: two out-of-phase waves, so the lit
        // text keeps gliding and never sits on the same pixels for long. The motion is a
        // few pixels a second - visible over a minute, not distracting line to line.
        val driftOn = PlayerSettings.blackoutShift
        var tick by remember { mutableFloatStateOf(0f) }
        LaunchedEffect(driftOn) {
            if (!driftOn) return@LaunchedEffect
            val start = System.nanoTime()
            while (true) {
                // Elapsed seconds since the mode opened; a wall-clock millis / 1000f
                // would lose all sub-minute precision in a Float and freeze the waves.
                tick = (System.nanoTime() - start) / 1_000_000_000f
                delay(50L)
            }
        }
        val t = tick
        // Poll the playback clock a few times a second; enough to keep the sung line current.
        var now by remember { mutableLongStateOf(0L) }
        LaunchedEffect(Unit) {
            while (true) {
                now = positionProvider()
                delay(200L)
            }
        }
        val backdrop = if (PlayerSettings.blackoutBackground == BlackoutBackground.CoverTint && coverGlow != null) {
            // A very dark wash of the cover's colour; it lights more pixels than pure black,
            // which the setting text says.
            Color(androidx.core.graphics.ColorUtils.blendARGB(coverGlow.toArgb(), android.graphics.Color.BLACK, 0.92f))
        } else Color.Black
        val active = activeLyric(lines, now)
        // An untimed sheet has no sung line, so it follows the same played-fraction estimate the
        // player page uses. Nothing else in the document says where a line belongs.
        val plainActive = if (timed) -1 else plainAnchorRow(lines, now, durationMs)
        val followIndex = if (timed) active else plainActive
        val listState = rememberLazyListState()
        var viewportPx by remember { mutableIntStateOf(0) }
        // Follow the song: the sung line glides to just above centre, like the normal page.
        // The landing is then corrected against the row's measured position, so the
        // anchor holds whatever the list's offset semantics; the drift clamp below
        // keeps it on screen between line changes.
        LaunchedEffect(followIndex, lines.size, viewportPx > 0, listState.isScrollInProgress) {
            if (followIndex !in lines.indices || viewportPx <= 0) return@LaunchedEffect
            // A finger on the list owns it; following resumes on the next line once it lifts.
            if (listState.isScrollInProgress) return@LaunchedEffect
            val resting = (viewportPx * 0.4f).toInt()
            if (kotlin.math.abs(followIndex - listState.firstVisibleItemIndex) > 8) {
                listState.scrollToItem((followIndex - 3).coerceAtLeast(0), 0)
            }
            listState.animateScrollToItem(followIndex, scrollOffset = -resting)
            listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == followIndex }?.let { info ->
                val error = info.offset - resting
                if (kotlin.math.abs(error) > 24) listState.scroll { scrollBy(error.toFloat()) }
            }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(backdrop)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClose() },
        ) {
            val maxW = constraints.maxWidth.toFloat()
            val maxH = constraints.maxHeight.toFloat()
            val dx = if (driftOn) maxW * 0.13f * sin(t / 30f) else 0f
            val rawDy = if (driftOn) maxH * 0.22f * cos(t / 43f) else 0f
            // The sung line must never leave the screen: bound the vertical wander to
            // the active row's measured position - wide, but always inside with margin.
            val activeInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == active }
            val dy = when {
                activeInfo != null -> {
                    val margin = maxH * 0.03f
                    val lo = margin - activeInfo.offset.toFloat()
                    val hi = maxH - margin - activeInfo.offset.toFloat() - activeInfo.size.toFloat()
                    rawDy.coerceIn(minOf(lo, hi), maxOf(lo, hi))
                }
                // The sung line exists but is not laid out yet (opening, or a far jump):
                // pause the vertical wander until it is measured, never guess a shift.
                active in lines.indices -> 0f
                else -> rawDy
            }
            val clockDx = if (driftOn) -maxW * 0.20f * cos(t / 37f) else 0f
            val clockDy = if (driftOn) maxH * 0.05f * sin(t / 29f) else 0f
            if (PlayerSettings.blackoutClock) {
                Text(
                    DateFormat.format("HH:mm", System.currentTimeMillis()).toString(),
                    Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 64.dp)
                        .offset { IntOffset(clockDx.toInt(), clockDy.toInt()) },
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.22f),
                )
            }
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .offset { IntOffset(dx.toInt(), dy.toInt()) }
                    .onSizeChanged { viewportPx = it.height },
                contentPadding = PaddingValues(top = 300.dp, bottom = 500.dp),
            ) {
                itemsIndexed(lines, key = { index, _ -> index }) { index, line ->
                    LyricRow(
                        line = line,
                        accent = Color.White,
                        timed = timed,
                        lineState = when {
                            !timed -> when {
                                index == plainActive -> LineActive
                                index < plainActive -> LinePast
                                index == plainActive + 1 -> LineUpcoming
                                else -> LineDefault
                            }
                            index == active -> LineActive
                            index < active -> LinePast
                            index == active + 1 -> LineUpcoming
                            else -> LineDefault
                        },
                        blurStage = when (
                            if (!timed) {
                                if (plainActive >= 0) kotlin.math.abs(index - plainActive) else 0
                            } else {
                                kotlin.math.abs(index - active)
                            }
                        ) { 0 -> 0; 1 -> 1; else -> 2 },
                        positionProvider = positionProvider,
                        embedded = true,
                        alignment = LineAlignCenter,
                        lightsOut = true,
                        onSeek = onSeek,
                    )
                }
            }
        }
    }
}
