package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.lyrics.LyricLine
import com.orismusic.client.lyrics.LyricsDocument
import com.orismusic.client.lyrics.LyricsRepository
import com.orismusic.client.lyrics.activeLyric
import com.orismusic.client.settings.LyricsPreferences
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.rememberReducedMotion
import com.orismusic.client.utils.formatTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private val VerseInk = Color(0xFFF3EFE6)
private val VerseAmber = Color(0xFFE8B04B)
private val VerseNight = Color(0xFF0C0B09)

/**
 * Verse: the lyrics are the player. The cover sinks to a blurred wash, the sung line stands
 * huge in the middle and fills word by word where the source carries word timings, the lines
 * around it wait their turn smaller, and tapping any timed line jumps the song to it. Where a
 * song has no timed words the face falls back to its title, set just as large.
 */
@Composable
fun VerseFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val options = remember { LyricsPreferences(context).read() }
    val durationSeconds = (state.duration.coerceAtLeast(0L) / 1000L).toInt()
    // The face knows no media id; the title, artist and length carry the lookup, which the
    // word-carrying sources all accept.
    var document by remember(state.title, state.artist) {
        mutableStateOf(LyricsRepository.cached("", state.title, state.artist, "", durationSeconds, "automatic", options))
    }
    var loading by remember(state.title, state.artist) { mutableStateOf(false) }
    LaunchedEffect(state.title, state.artist) {
        if (document != null || state.title.isBlank()) return@LaunchedEffect
        loading = true
        try {
            document = LyricsRepository.load("", state.title, state.artist, "", durationSeconds, "automatic", options)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } finally {
            loading = false
        }
    }

    // The word fill and the active line track the music at a tenth of a second.
    val verseTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { delay(100); verseTick.longValue++ }
    }

    val lines = document?.lines.orEmpty()
    val timed = document?.timed == true
    verseTick.longValue
    val active = if (timed) activeLyric(lines, state.position()) else -1

    Box(modifier.fillMaxSize().background(VerseNight)) {
        // The wash loads tiny and zooms past the cover's label area, so no cover detail
        // reads through on any API level; the blur only deepens it where blur exists.
        FaceArtwork(
            state, RoundedCornerShape(0.dp),
            Modifier
                .fillMaxSize()
                .graphicsLayer { scaleX = 1.6f; scaleY = 1.6f }
                .then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(70.dp) else Modifier),
            px = 48,
        )
        Box(Modifier.fillMaxSize().background(VerseNight.copy(alpha = 0.88f)))

        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {

            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse", tint = VerseInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = VerseInk.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Column(
                Modifier.fillMaxWidth().weight(1f),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when {
                    document == null && loading -> Text("Finding the words…",
                        style = MaterialTheme.typography.bodyMedium, color = VerseInk.copy(alpha = 0.5f))
                    document == null || lines.isEmpty() -> {
                        Text(state.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                            color = VerseInk, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        Text(state.artist, style = MaterialTheme.typography.bodyLarge,
                            color = VerseInk.copy(alpha = 0.6f), textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    else -> {
                        // The window: one line behind, the sung line, two ahead.
                        val from = if (active >= 0) (active - 1).coerceAtLeast(0) else 0
                        val window = lines.drop(from).take(4)
                        window.forEachIndexed { i, line ->
                            val index = from + i
                            val isActive = index == active
                            VerseLine(
                                line = line,
                                isActive = isActive,
                                tick = verseTick.longValue,
                                position = { state.position() },
                                onSeek = if (line.timeMs != null) ({ state.onSeekTo(line.timeMs!!) }) else null,
                            )
                            Spacer(Modifier.height(if (isActive) 14.dp else 10.dp))
                        }
                    }
                }
            }

            verseTick.longValue
            val railDrag = remember { mutableStateOf(-1f) }
            val durationMs = state.duration.coerceAtLeast(1L)
            // The rail carries a tick for every sung line, so the song's shape reads at a glance.
            val lineTicks = if (timed) lines.mapNotNull { it.timeMs?.let { t -> (t.toFloat() / durationMs).coerceIn(0f, 1f) } } else emptyList()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(formatTime(if (railDrag.value >= 0f) (railDrag.value * durationMs).toLong() else state.position()),
                    style = MaterialTheme.typography.labelMedium, color = VerseInk.copy(alpha = 0.45f))
                Spacer(Modifier.size(12.dp))
                VerseRail(
                    fraction = {
                        if (railDrag.value >= 0f) railDrag.value
                        else (state.position().toFloat() / durationMs).coerceIn(0f, 1f)
                    },
                    ticks = lineTicks,
                    onDragTo = { frac, done ->
                        railDrag.value = frac
                        if (done) {
                            state.onSeekTo((frac * durationMs).toLong())
                            railDrag.value = -1f
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(12.dp))
                Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium, color = VerseInk.copy(alpha = 0.45f))
            }

            Spacer(Modifier.height(12.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Text("prev", style = MaterialTheme.typography.labelLarge, color = VerseInk.copy(alpha = 0.6f), letterSpacing = 4.sp,
                    modifier = Modifier.pressClickable(state.onPrevious, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
                Spacer(Modifier.size(22.dp))
                Text(if (state.playing) "pause" else "play", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                    color = VerseAmber, letterSpacing = 5.sp,
                    modifier = Modifier.pressClickable(state.onPlayPause, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
                Spacer(Modifier.size(22.dp))
                Text("next", style = MaterialTheme.typography.labelLarge, color = VerseInk.copy(alpha = 0.6f), letterSpacing = 4.sp,
                    modifier = Modifier.pressClickable(state.onNext, 0.9f).padding(horizontal = 16.dp, vertical = 10.dp))
            }

            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                Box(Modifier.size(44.dp).pressClickable(state.onToggleLike, 0.88f), Alignment.Center) {
                    Icon(if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                        tint = if (state.liked) VerseAmber else VerseInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.size(28.dp))
                Text("Lyrics", style = MaterialTheme.typography.labelLarge, color = VerseInk.copy(alpha = 0.5f),
                    modifier = Modifier.pressClickable(state.onOpenLyrics, 0.92f).padding(10.dp))
                Spacer(Modifier.size(28.dp))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenQueue, 0.88f), Alignment.Center) {
                    Icon(Icons.Rounded.QueueMusic, "Queue", tint = VerseInk.copy(alpha = 0.5f), modifier = Modifier.size(20.dp))
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }
}

@Composable
private fun VerseLine(
    line: LyricLine,
    isActive: Boolean,
    tick: Long,
    position: () -> Long,
    onSeek: (() -> Unit)?,
) {
    // A newly sung line rises into place as it takes the light.
    val rise = remember { Animatable(0f) }
    LaunchedEffect(isActive) {
        if (isActive) { rise.snapTo(10f); rise.animateTo(0f, tween(240)) }
    }
    val tap = (if (onSeek != null) Modifier.pressClickable(onSeek, 0.96f) else Modifier)
        .graphicsLayer { translationY = rise.value.dp.toPx() }
    if (isActive) {
        // Word timings fill the line as they are sung; without them the whole line stands lit.
        val words = line.words
        val text = if (words.isNullOrEmpty()) {
            null
        } else {
            tick
            buildAnnotatedString {
                words.forEachIndexed { i, word ->
                    val sung = position() >= word.startMs
                    withStyle(SpanStyle(color = VerseInk.copy(alpha = if (sung) 1f else 0.35f))) {
                        append(word.text)
                    }
                    if (i < words.lastIndex) append(' ')
                }
            }
        }
        Text(
            text ?: buildAnnotatedString { withStyle(SpanStyle(color = VerseInk)) { append(line.text) } },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = tap,
        )
    } else {
        Text(
            line.text,
            style = MaterialTheme.typography.bodyMedium,
            color = VerseInk.copy(alpha = 0.45f),
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = tap,
        )
    }
}


@Composable
private fun VerseRail(fraction: () -> Float, ticks: List<Float>, onDragTo: (Float, Boolean) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(26.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    onDragTo((down.position.x / size.width).coerceIn(0f, 1f), false)
                    drag(down.id) { change ->
                        change.consume()
                        onDragTo((change.position.x / size.width).coerceIn(0f, 1f), false)
                    }
                    onDragTo(fraction(), true)
                }
            }
            .drawBehind {
                val cy = size.height / 2f
                drawLine(VerseInk.copy(alpha = 0.18f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 1.dp.toPx())
                ticks.forEach { t ->
                    val x = t.coerceIn(0f, 1f) * size.width
                    drawLine(VerseInk.copy(alpha = 0.30f), Offset(x, cy - 3.dp.toPx()), Offset(x, cy + 3.dp.toPx()), strokeWidth = 1.dp.toPx())
                }
                val fx = fraction().coerceIn(0f, 1f) * size.width
                drawLine(VerseAmber.copy(alpha = 0.8f), Offset(0f, cy), Offset(fx, cy), strokeWidth = 1.5.dp.toPx())
                drawCircle(VerseAmber, radius = 2.5.dp.toPx(), center = Offset(fx, cy))
            },
    )
}
