// a new line rolls up as the last one leaves, a line too long for the card slides left as it is
// sung, and an instrumental gap reads as the three dots. A word-synced line carries the same
// karaoke sweep as the lyrics page: each word rises and brightens as it is sung.

package com.orismusic.client.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.withFrameMillis
import com.orismusic.client.lyrics.LyricLine
import com.orismusic.client.lyrics.activeLyric

private val TickerFontSize = 17.sp
private val TickerLineHeight = 22.sp

/** Soft edges where the line runs past the card. */
private val TickerEdgeFade = 18.dp

/** How far into the card the sweep is kept while a long line slides. */
private const val SweepKeepFraction = 0.62f

/** Critically damped follow time of the sideways slide: it trails the sweep, never jumps. */
private const val SlideFollowSec = 0.32f

private val LineChangeSpring = spring(
    dampingRatio = 0.86f,
    stiffness = Spring.StiffnessLow,
    visibilityThreshold = IntOffset.VisibilityThreshold,
)
private val LineFadeSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)

private const val TickerInterludeGapMs = 4_000L

/** What the card is showing. Equal slots are the same content, so nothing re-animates. */
internal data class TickerSlot(val kind: Int, val index: Int) {
    companion object {
        const val EMPTY = 0
        const val LINE = 1
        const val GAP = 2

        /** Lyrics with words but no timings: one line, held still, nothing to sweep. */
        const val PLAIN = 3
    }
}

internal fun tickerLineEndMs(lines: List<LyricLine>, index: Int): Long {
    val entry = lines.getOrNull(index) ?: return 0L
    entry.words?.lastOrNull()?.let { return it.startMs }
    return lines.getOrNull(index + 1)?.timeMs ?: entry.timeMs ?: 0L
}

internal fun tickerSlot(lines: List<LyricLine>, positionMs: Long): TickerSlot {
    if (lines.isEmpty()) return TickerSlot(TickerSlot.EMPTY, -1)
    // A document with words but no timings used to leave the card blank, which read as broken
    // lyrics rather than as unsynced ones. There is no clock to follow, so the first line simply
    // stays there.
    if (lines.none { it.timeMs != null }) {
        val first = lines.indexOfFirst { it.text.isNotBlank() }
        return if (first >= 0) TickerSlot(TickerSlot.PLAIN, first) else TickerSlot(TickerSlot.EMPTY, -1)
    }
    val firstTime = lines.firstNotNullOfOrNull { it.timeMs } ?: 0L
    if (firstTime >= TickerInterludeGapMs && positionMs < firstTime) return TickerSlot(TickerSlot.GAP, -1)
    val index = activeLyric(lines, positionMs)
    if (index < 0) return TickerSlot(TickerSlot.EMPTY, -1)
    val next = lines.getOrNull(index + 1)
    val nextTime = next?.timeMs
    if (nextTime != null) {
        val end = tickerLineEndMs(lines, index)
        if (nextTime - end >= TickerInterludeGapMs && positionMs > end) return TickerSlot(TickerSlot.GAP, index)
    }
    return TickerSlot(TickerSlot.LINE, index)
}

/** How full the three gap dots are, 0 to 1 over the gap's span. */
internal fun tickerGapProgress(lines: List<LyricLine>, slot: TickerSlot, positionMs: Long): Float {
    if (slot.kind != TickerSlot.GAP) return 0f
    val start = if (slot.index < 0) 0L else tickerLineEndMs(lines, slot.index)
    val end = (if (slot.index < 0) lines.firstNotNullOfOrNull { it.timeMs } else lines.getOrNull(slot.index + 1)?.timeMs) ?: start
    if (end <= start) return 0f
    return ((positionMs - start).toFloat() / (end - start)).coerceIn(0f, 1f)
}

@Composable
internal fun MiniLyricsTicker(
    slot: TickerSlot,
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    playingProvider: () -> Boolean,
    morph: CardMorphState?,
    modifier: Modifier = Modifier,
) {
    // The OS "remove animations" switch stills the line: a new line simply replaces the old one
    // instead of sliding and fading. Every other piece of motion in the app reads that switch.
    val still = com.orismusic.client.ui.components.rememberReducedMotion()
    AnimatedContent(
        targetState = slot,
        transitionSpec = {
            if (still) androidx.compose.animation.EnterTransition.None.togetherWith(androidx.compose.animation.ExitTransition.None)
            else (slideInVertically(LineChangeSpring) { it } + fadeIn(LineFadeSpring))
                .togetherWith(slideOutVertically(LineChangeSpring) { -it } + fadeOut(LineFadeSpring))
                .using(SizeTransform(clip = false))
        },
        contentAlignment = Alignment.Center,
        label = "miniLyricsLine",
        modifier = modifier,
    ) { current ->
        when (current.kind) {
            TickerSlot.LINE -> lines.getOrNull(current.index)?.let { entry ->
                TickerLine(
                    line = entry,
                    spanStartMs = entry.timeMs ?: 0L,
                    spanEndMs = tickerLineEndMs(lines, current.index),
                    positionProvider = positionProvider,
                    playingProvider = playingProvider,
                    morph = morph,
                )
            }
            TickerSlot.PLAIN -> lines.getOrNull(current.index)?.let { entry ->
                Text(
                    entry.text.trim(),
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = TickerFontSize,
                    lineHeight = TickerLineHeight,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            else -> TickerDots(tickerGapProgress(lines, current, positionProvider()))
        }
    }
}

@Composable
private fun TickerDots(progress: Float) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            Box(Modifier.size(7.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i.toFloat() / 3f <= progress) 0.95f else 0.35f)))
        }
    }
}

@Composable
private fun TickerLine(
    line: LyricLine,
    spanStartMs: Long,
    spanEndMs: Long,
    positionProvider: () -> Long,
    playingProvider: () -> Boolean,
    morph: CardMorphState?,
) {
    val words = line.words
    val textWidth = remember { mutableFloatStateOf(0f) }
    val viewport = remember { mutableFloatStateOf(0f) }
    val scroll = remember(line.text) { mutableFloatStateOf(0f) }
    // The sung-word clock ticks at the display's rate while playing, like the lyrics page.
    val clockPos = remember { mutableLongStateOf(0L) }
    LaunchedEffect(line.text, playingProvider) {
        clockPos.longValue = positionProvider()
        while (true) {
            withFrameMillis { clockPos.longValue = positionProvider() }
            if (!playingProvider()) kotlinx.coroutines.delay(180L)
        }
    }

    // The sideways slide follows the clock. A critically damped follow, so a jump (a seek) still glides.
    LaunchedEffect(line.text) {
        var value = 0f
        var velocity = 0f
        var lastMs = -1L
        while (true) {
            var settled = false
            var hasOverflow = false
            withFrameMillis { frameMs ->
                val dt = if (lastMs < 0L) 0.016f else ((frameMs - lastMs) / 1000f).coerceIn(0f, 0.064f)
                lastMs = frameMs
                val overflow = (textWidth.floatValue - viewport.floatValue).coerceAtLeast(0f)
                hasOverflow = overflow > 0f
                val target = if (overflow <= 0f) {
                    0f
                } else {
                    val span = (spanEndMs - spanStartMs).coerceAtLeast(1L).toFloat()
                    val through = (positionProvider() - spanStartMs) / span
                    val swept = (overflow + viewport.floatValue * SweepKeepFraction) * smoothstepF((through - 0.1f) / 0.75f)
                    swept.coerceIn(0f, overflow)
                }
                val omega = 1f / SlideFollowSec
                val y = value - target
                val e = kotlin.math.exp(-omega * dt)
                val tmp = (velocity + omega * y) * dt
                value = target + (y + tmp) * e
                velocity = (velocity - omega * tmp) * e
                if (kotlin.math.abs(value - target) < 0.05f && kotlin.math.abs(velocity) < 1f) {
                    value = target
                    velocity = 0f
                    settled = true
                }
                if (value != scroll.floatValue) scroll.floatValue = value
                morph?.cardLyricScroll = value
            }
            // rest when a short line doesn't overflow or playback is paused and settled
            if (settled && (!hasOverflow || !playingProvider())) {
                lastMs = -1L
                kotlinx.coroutines.delay(180L)
            }
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewport.floatValue = it.width.toFloat() }
            .clipToBounds()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                // Fade only the edge the line actually runs past, and only as far as it does.
                val overflow = (textWidth.floatValue - size.width).coerceAtLeast(0f)
                if (overflow <= 0f) return@drawWithContent
                val fade = TickerEdgeFade.toPx()
                val left = (scroll.floatValue / fade).coerceIn(0f, 1f)
                val right = ((overflow - scroll.floatValue) / fade).coerceIn(0f, 1f)
                val edge = (fade / size.width).coerceIn(0f, 0.5f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 1f - left),
                        edge to Color.Black,
                        1f - edge to Color.Black,
                        1f to Color.Black.copy(alpha = 1f - right),
                    ),
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        Box(
            modifier = Modifier
                // a line that fits sits centred; a line that runs long still starts at the
                // left edge so the sweep and the edge fade keep their reference point
                .wrapContentWidth(
                    align = if (textWidth.floatValue <= viewport.floatValue) Alignment.CenterHorizontally else Alignment.Start,
                    unbounded = true,
                )
                .onSizeChanged { textWidth.floatValue = it.width.toFloat() }
                .graphicsLayer { translationX = -scroll.floatValue },
        ) {
            if (words.isNullOrEmpty()) {
                Text(
                    text = line.text,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = TickerFontSize, lineHeight = TickerLineHeight, fontFamily = com.orismusic.client.ui.theme.AppFonts.familyFor(com.orismusic.client.settings.PlayerSettings.lyricsFont) ?: com.orismusic.client.ui.theme.InterFontFamily),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                )
            } else {
                // The karaoke sweep: sung words rise and brighten one by one.
                Row {
                    val stillWords = com.orismusic.client.ui.components.rememberReducedMotion()
                    words.forEachIndexed { wi, w ->
                        val sung = clockPos.longValue >= w.startMs
                        // Word by word still lights as it is sung; with the OS switch on it does
                        // not rise into place, it is simply lit.
                        val rise by animateFloatAsState(
                            if (sung) 0f else 1f,
                            if (stillWords) androidx.compose.animation.core.snap<Float>() else spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessVeryLow),
                            label = "ticker word rise",
                        )
                        val ink by animateFloatAsState(if (sung) 1f else 0.45f, if (stillWords) androidx.compose.animation.core.snap<Float>() else tween(220), label = "ticker word ink")
                        Text(
                            text = w.text,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = TickerFontSize, lineHeight = TickerLineHeight, fontFamily = com.orismusic.client.ui.theme.AppFonts.familyFor(com.orismusic.client.settings.PlayerSettings.lyricsFont) ?: com.orismusic.client.ui.theme.InterFontFamily),
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = ink),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip,
                            modifier = Modifier.graphicsLayer { translationY = rise * 5.dp.toPx() },
                        )
                        if (wi < words.lastIndex) {
                            Text(" ", style = MaterialTheme.typography.bodyMedium.copy(fontSize = TickerFontSize, lineHeight = TickerLineHeight, fontFamily = com.orismusic.client.ui.theme.AppFonts.familyFor(com.orismusic.client.settings.PlayerSettings.lyricsFont) ?: com.orismusic.client.ui.theme.InterFontFamily), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
