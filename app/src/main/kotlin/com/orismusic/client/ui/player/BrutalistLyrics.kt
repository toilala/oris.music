package com.orismusic.client.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.lyrics.LyricLine
import com.orismusic.client.lyrics.LyricsRepository
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.LyricsPreferences
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.player.skin.drawFaceLine
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.ui.utils.stableNavigationBarsPadding

/**
 * The words page in the second language, as a page of type rather than a list of lines.
 *
 * The line being sung is the page's headline: about twice the size of its neighbours, tight
 * leading, in ink, with a red rule in the gutter that grows in as the line becomes the line. The
 * neighbours recede in both size and tone so the page has one line to read and a chorus of small
 * ones around it, but they stay at a size a person can read ahead in, because that is what people
 * actually do with lyrics.
 *
 * The headline steps down as a line gets longer, so a long line wraps to two rows at most and the
 * page never turns into a paragraph. The foot is the page's own seek: a hairline with the played
 * part in the loud colour and the two times in mono at the ends, so it reads as a printed sheet
 * with a progress rule rather than a player control pasted onto a document.
 */
private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFC6321B)

/** The headline's size for a line: long lines step down so they never wrap past two rows. */
private fun headlineSp(text: String): Int = when {
    text.length <= 20 -> 34
    text.length <= 34 -> 29
    text.length <= 44 -> 25
    else -> 22
}

private fun clock(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
fun BrutalistLyrics(connection: PlayerConnection, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val metadata by connection.currentMetadata.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val duration by connection.duration.collectAsState()
    val context = LocalContext.current
    val preferences = remember(context) { LyricsPreferences(context) }
    val options = remember { preferences.read() }
    val id = connection.player.currentMediaItem?.mediaId.orEmpty()
    val title = metadata?.title?.toString().orEmpty()
    val artist = metadata?.artist?.toString().orEmpty()
    val album = metadata?.albumTitle?.toString().orEmpty()
    val art = metadata?.artworkUri?.toString()
    val durationSeconds = (duration.coerceAtLeast(0) / 1000).toInt()
    var document by remember(id) {
        mutableStateOf(LyricsRepository.cached(id, title, artist, album, durationSeconds, "automatic", options))
    }
    LaunchedEffect(id) {
        if (document == null && id.isNotBlank()) {
            document = LyricsRepository.load(id, title, artist, album, durationSeconds, "automatic", options)
        }
    }
    val lines = document?.lines.orEmpty()
    val current = remember(lines, position) {
        var found = -1
        lines.forEachIndexed { index, line ->
            val at = line.timeMs ?: return@forEachIndexed
            if (at <= position) found = index
        }
        found
    }
    val listState = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) listState.animateScrollToItem((current - 2).coerceAtLeast(0))
    }
    // The page arrives rather than appears: the type lifts a little and settles as the sheet
    // finishes opening, so the words read as a page being laid down, not a screenshot.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val arrival by animateFloatAsState(if (entered) 1f else 0f, OrisMotion.standard(), label = "words arrival")

    Column(modifier.fillMaxSize().background(PAPER).stableNavigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "CLOSE",
                color = INK, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp,
                modifier = Modifier.clickable { onClose() },
            )
            Spacer(Modifier.weight(1f))
            Text(
                "WORDS",
                color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 11.sp, letterSpacing = 2.sp,
            )
        }
        Rule()
        if (lines.isEmpty()) {
            NoWords(title, artist, art, Modifier.weight(1f))
        } else {
            Box(Modifier.weight(1f)) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        alpha = arrival
                        translationY = (1f - arrival) * 26.dp.toPx()
                    },
                    // The words run down to the seek band instead of stopping short of it, so the
                    // page never shows dead paper under the last line it can see.
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                ) {
                    itemsIndexed(lines) { index, line ->
                        WordRow(line, sung = index == current, past = index < current, position = position)
                    }
                }
                // The end of the song, said in the page's own voice and sitting on the foot of the
                // sheet rather than in the flow, so a finished song does not leave a hand's width
                // of dead paper between its last line and the seek band.
                val atEnd by remember { androidx.compose.runtime.derivedStateOf { !listState.canScrollForward } }
                if (atEnd) {
                    Text(
                        "END OF WORDS",
                        color = INK_SOFT,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 2.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 6.dp),
                    )
                }
            }
        }
        FootSeek(position = position, duration = duration, onSeek = { connection.seekTo(it) })
    }
}

/** One line of the page: a gap, a headline, or a neighbour. */
@Composable
private fun WordRow(line: LyricLine, sung: Boolean, past: Boolean, position: Long) {
    if (line.text.isBlank()) {
        // An instrumental gap is a red dot, not a line of nothing.
        Row(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(6.dp).clip(CircleShape).background(if (sung) LOUD else INK_SOFT.copy(alpha = 0.4f)))
        }
        return
    }
    // The marker is the line's own red rule: it grows in as the line becomes the line and shrinks
    // away on the one it left, so a change of line is answered by the page instead of blinking.
    val marker by animateFloatAsState(
        if (sung) 1f else 0f,
        // A marker on a printed page steps to its place; a spring there reads as a wobble.
        com.orismusic.client.ui.player.skin.PlayerMotion.PaperPage,
        label = "line marker",
    )
    val headline = headlineSp(line.text)
    Row(
        Modifier.fillMaxWidth().padding(vertical = if (sung) 9.dp else 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            Modifier.width(4.dp)
                .height((headline * 1.05f * marker).dp)
                .background(LOUD),
        )
        Spacer(Modifier.width(if (sung) 14.dp else 14.dp))
        if (sung) {
            Headline(line, position, headline, Modifier.weight(1f))
        } else {
            Text(
                line.text,
                color = if (past) INK_SOFT.copy(alpha = 0.45f) else INK_SOFT,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * The headline itself. With word timings the sung word alone swells, one word at a time, which is
 * the karaoke the page can carry without a wash behind the type; without them the whole line is
 * the unit and it arrives on the page's spring.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Headline(line: LyricLine, position: Long, size: Int, modifier: Modifier = Modifier) {
    val words = line.words
    if (words.isNullOrEmpty()) {
        Text(
            line.text,
            color = INK,
            fontWeight = FontWeight.Bold,
            fontSize = size.sp,
            lineHeight = (size * 1.08f).sp,
            letterSpacing = (-0.6).sp,
            modifier = modifier,
        )
        return
    }
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy((size * 0.22f).dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        for (word in words) {
            val sung = position >= word.startMs
            // The swell is the only thing that moves a word: the weight and the size of the line
            // stay put, so the headline never reads as half bold. The sung words are ink and the
            // ones still to come are held back in tone, which is the karaoke this page can carry.
            val swell by animateFloatAsState(
                if (sung) 1.06f else 1f,
                com.orismusic.client.ui.player.skin.PlayerMotion.PaperStep,
                label = "word swell",
            )
            Text(
                word.text,
                color = if (sung) INK else INK_SOFT.copy(alpha = 0.55f),
                fontWeight = FontWeight.Bold,
                fontSize = (size * swell).sp,
                lineHeight = (size * 1.08f).sp,
                letterSpacing = (-0.6).sp,
            )
        }
    }
}

/**
 * The page's own seek, drawn by the one band: a hairline with the played part in the loud colour
 * and the two times in mono at the ends. It keeps the hairline rather than the face design because
 * this page is type and rules, but the weight and the thumb come from the same settings.
 */
@Composable
private fun FootSeek(position: Long, duration: Long, onSeek: (Long) -> Unit) {
    com.orismusic.client.ui.player.skin.SeekBand(
        position = { position },
        duration = duration,
        onSeekTo = onSeek,
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
        bandHeight = 34.dp,
        draw = { fraction, thumb, _ ->
            drawFaceLine(fraction, INK, LOUD, thumb, square = true)
        },
        times = { at, total ->
            Row(Modifier.fillMaxWidth()) {
                Text(clock(at), color = INK, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Spacer(Modifier.weight(1f))
                Text(clock(total), color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.5.sp)
            }
        },
    )
}

/** No words for this one: the page still says whose song it is, and the foot still shows where it is. */
@Composable
private fun NoWords(title: String, artist: String, art: String?, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(20.dp)) {
        Text("00", color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 34.sp)
        Spacer(Modifier.height(12.dp))
        Text(
            "NO WORDS FOR THIS ONE",
            color = INK, fontWeight = FontWeight.Bold, fontSize = 22.sp, letterSpacing = (-0.4).sp,
        )
        Spacer(Modifier.height(18.dp))
        Artwork(art, Modifier.size(180.dp).border(1.dp, INK), RectangleShape, title, px = 400)
        Spacer(Modifier.height(14.dp))
        Text(
            title, color = INK, fontWeight = FontWeight.Bold, fontSize = 24.sp,
            letterSpacing = (-0.4).sp, maxLines = 2,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            artist.uppercase(), color = INK_SOFT, fontFamily = FontFamily.Monospace,
            fontSize = 11.sp, letterSpacing = 1.5.sp, maxLines = 1,
        )
    }
}

@Composable
private fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(INK))
}
