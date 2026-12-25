package com.orismusic.client.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.lyrics.LyricsRepository
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.LyricsPreferences
import com.orismusic.client.ui.theme.OrisMotion

/**
 * The words page in the second language: a page of type on paper, the line being sung in ink and
 * everything else held back in soft ink, a gap between verses marked by a red dot. No card, no
 * frosted backdrop, no per-word karaoke wash; the type does the work.
 */
private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFE8452B)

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
    Column(modifier.fillMaxSize().background(PAPER)) {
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
            Column(Modifier.padding(24.dp)) {
                Text(
                    "00",
                    color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 34.sp,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "NO WORDS FOR THIS ONE",
                    color = INK, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = (-0.2).sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    title.uppercase() + if (artist.isNotBlank()) " / " + artist.uppercase() else "",
                    color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 1.5.sp,
                )
            }
            return@Column
        }
        // The page arrives rather than appears: the type lifts a little and settles as the sheet
        // finishes opening, so the words read as a page being laid down, not a screenshot.
        var entered by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { entered = true }
        val arrival by animateFloatAsState(if (entered) 1f else 0f, OrisMotion.standard(), label = "words arrival")
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                alpha = arrival
                translationY = (1f - arrival) * 26.dp.toPx()
            },
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp, top = 18.dp, bottom = 40.dp,
            ),
        ) {
            itemsIndexed(lines) { index, line ->
                val sung = index == current
                val past = index < current
                if (line.text.isBlank()) {
                    // An instrumental gap is a red dot, not a line of nothing.
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(6.dp).clip(CircleShape).background(if (sung) LOUD else INK_SOFT.copy(alpha = 0.4f)))
                    }
                } else {
                    // The line being sung is marked by a red rule that grows in as it becomes the
                    // line, so the page moves with the song instead of jumping between lines.
                    val mark by animateFloatAsState(if (sung) 1f else 0f, OrisMotion.micro(), label = "sung mark")
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.width((3.dp * mark)).height(if (sung) 26.dp else 0.dp)
                                .background(LOUD),
                        )
                        Text(
                        line.text,
                        color = when {
                            sung -> INK
                            past -> INK_SOFT.copy(alpha = 0.55f)
                            else -> INK_SOFT
                        },
                        fontWeight = if (sung) FontWeight.Bold else FontWeight.Normal,
                        fontSize = if (sung) 24.sp else 20.sp,
                        lineHeight = if (sung) 30.sp else 26.sp,
                        letterSpacing = (-0.3).sp,
                        modifier = Modifier.padding(start = if (sung) 10.dp else 6.dp, top = if (sung) 8.dp else 6.dp, bottom = if (sung) 8.dp else 6.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(INK))
}
