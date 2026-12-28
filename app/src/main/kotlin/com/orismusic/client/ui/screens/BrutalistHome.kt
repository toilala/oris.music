package com.orismusic.client.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.paperPressClickable
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.theme.OrisMotion
import com.music.innertube.models.SongItem
import com.orismusic.client.extensions.toMediaItem
import com.music.innertube.pages.HomePage

/**
 * The brutalist Home: a page, not a feed of cards.
 *
 * Type does the work. Section numbers are the navigation, everything that is not type is a
 * hairline rule, and nothing is rounded, tinted, blurred or stacked into a card. The song rows
 * carry no artwork on purpose: the words and the numbers are the whole page.
 *
 * It is one language, chosen in Looks, and the default look is untouched by it.
 */
private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFC6321B)
private val HAIRLINE = Color(0xFF101010)

@Composable
fun BrutalistHome(
    page: HomePage?,
    quickPicks: com.orismusic.client.ui.screens.QuickPicks?,
    connection: com.orismusic.client.playback.PlayerConnection?,
    onOpen: (DetailTarget) -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sections = page?.sections.orEmpty().filter { it.items.isNotEmpty() }
    // In this language the list ends above the two bands instead of passing under them: a flat
    // sheet with hairlines has no elevation, so a row cut by a band reads as broken rather than as
    // something floating over it. The room below is the mini player, the gap, the numbers and the
    // nav strip; with no song loaded the mini player is gone and only the dock is left.
    // A strip of paper is left between the end of the list and the band's hairline, so the cut
    // edge of the list reads as the end of the scroll rather than as a band slicing a row.
    val bottomRoom = if (connection == null) 130.dp else 248.dp
    LazyColumn(
        modifier.fillMaxSize().background(PAPER).padding(bottom = bottomRoom),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 8.dp),
    ) {
        item(key = "masthead") {
            Column {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 56.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "ORIS", color = INK, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                        fontSize = 13.sp, letterSpacing = 4.sp,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "SETTINGS", color = INK, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                        letterSpacing = 2.sp, modifier = Modifier.clickable { onSettings() },
                    )
                }
                Spacer(Modifier.height(18.dp))
                Rule()
                Text(
                    "HOME", color = INK, fontWeight = FontWeight.Black, fontSize = 64.sp,
                    letterSpacing = (-2).sp, modifier = Modifier.padding(start = 16.dp, top = 10.dp),
                )
                Text(
                    "PLAY WHAT YOU KEEP COMING BACK TO",
                    color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    letterSpacing = 2.sp, modifier = Modifier.padding(start = 20.dp, bottom = 18.dp),
                )
                Rule()
            }
        }
        if (quickPicks != null && quickPicks.songs.isNotEmpty()) {
            item(key = "picks-head") {
                SectionHead(number = "01", title = "QUICK PICKS")
            }
            items(quickPicks.songs.take(8), key = { "pick-${it.id}" }) { song ->
                SongLine(song = song) {
                    connection?.playQueue(
                        com.orismusic.client.playback.queues.ListQueue(
                            "Quick picks", quickPicks.songs.map { it.toMediaItem() }, quickPicks.songs.indexOf(song),
                        ),
                    )
                    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                }
            }
        }
        sections.forEachIndexed { index, section ->
            val number = String.format("%02d", index + 2)
            item(key = "sec-head-$index") { SectionHead(number = number, title = section.title.uppercase()) }
            items(section.items.take(6), key = { "sec-$index-${it.id}" }) { item ->
                val title = item.title
                val under = (item as? SongItem)?.let { underLine(it) } ?: ""
                Row(
                    Modifier.fillMaxWidth().clickable {
                        when (item) {
                            is SongItem -> {
                                connection?.playQueue(
                                    com.orismusic.client.playback.queues.MusicRadioQueue(section.title, listOf(item), item.id),
                                )
                                com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                            }
                            else -> item.toDetailTarget()?.let(onOpen)
                        }
                    }.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    // A print page can carry a plate: the song's own picture, framed like an
                    // illustration, so a person can recognise it by sight and not only by the
                    // two lines of type the language used to give them.
                    com.orismusic.client.ui.components.Artwork(
                        item.thumbnail,
                        Modifier.padding(end = 14.dp).size(54.dp).border(1.dp, INK),
                        RectangleShape, title, px = 200,
                    )
                    Text(
                        title, color = INK, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                        letterSpacing = (-0.5).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (under.isNotBlank()) Text(
                        under.uppercase(), color = INK_SOFT, fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp, letterSpacing = 1.5.sp, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 14.dp, top = 6.dp),
                    )
                }
                Rule()
            }
        }
    }
}

@Composable
private fun SectionHead(number: String, title: String) {
    Column {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                number, color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 44.sp, letterSpacing = (-1).sp,
            )
            Column(Modifier.weight(1f).padding(start = 16.dp, top = 8.dp)) {
                Text(
                    title, color = INK, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    letterSpacing = 2.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Rule()
    }
}

/** A name the page can actually show: trimmed, and dropped when it carries no letter or digit.
 *  The catalogue sometimes credits a song to a name of nothing but invisible characters, which
 *  draws an empty second line instead of falling through to the album. */
private fun readableName(raw: String?): String =
    raw.orEmpty().trim().takeIf { name -> name.any { it.isLetterOrDigit() } }.orEmpty()

/** The line under a title: the credited artist, the album when the feed credits no one, and the
 *  plain word when it knows neither, so a row never loses its second line. */
private fun underLine(song: SongItem): String {
    val credited = song.artists.map { readableName(it.name) }.filter { it.isNotEmpty() }.joinToString(", ")
    return credited.ifBlank { readableName(song.album?.name) }.ifBlank { "Song" }.uppercase()
}

@Composable
private fun SongLine(song: SongItem, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        com.orismusic.client.ui.components.Artwork(
            song.thumbnail,
            Modifier.padding(end = 14.dp).size(54.dp).border(1.dp, INK),
            RectangleShape, song.title, px = 200,
        )
        Column(Modifier.weight(1f)) {
            Text(
                song.title, color = INK, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                letterSpacing = (-0.5).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            // The second line is part of the row, not a bonus: a song the feed credits to nobody
            // still gets its album or the plain word, so every row reads the same way.
            Text(
                underLine(song), color = INK_SOFT,
                fontFamily = FontFamily.Monospace, fontSize = 12.sp, letterSpacing = 1.5.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
    Rule()
}

@Composable
private fun Rule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(HAIRLINE))
}


/**
 * The nav in the brutalist language: numbers, a hairline, and the current tab marked by the loud
 * colour rather than by a pill. Same tabs, same order, same taps.
 */
@Composable
fun BrutalistDock(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    // The number is the tab; the word under it says which tab. A page of numbers with nothing
    // under them is a puzzle, and a normal person should not have to learn a puzzle to change
    // screen, so the word is drawn in the same mono at the size the language allows.
    label: ((Int) -> String)? = null,
) {
    // Opaque, and painted before anything else in the band: the feed scrolls under this, and a
    // see-through dock would put song titles behind the numbers.
    Column(modifier.fillMaxWidth().background(PAPER)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(HAIRLINE))
        Row(
            Modifier.fillMaxWidth().background(PAPER).padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (i in 0 until count) {
                val on = i == selected
                // The selected number is the one thing in this language that moves on its own: it
                // grows into place and its rule draws out under it, so a tap is answered by the
                // page rather than by a highlight appearing.
                val lit by animateFloatAsState(if (on) 1f else 0f, OrisMotion.quick(), label = "dock number " + i)
                val tint by animateColorAsState(if (on) LOUD else INK, OrisMotion.quick(), label = "dock ink " + i)
                Box(
                    Modifier.weight(1f).paperPressClickable({ onSelect(i) }),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            String.format("%02d", i + 1),
                            color = tint,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                            fontSize = (15f + 5f * lit).sp,
                            letterSpacing = 1.sp,
                        )
                        Box(
                            Modifier.width((22f * lit).dp).height(2.dp)
                                .background(if (lit > 0.01f) LOUD else Color.Transparent),
                        )
                        label?.let { name ->
                            Text(
                                name(i).uppercase(),
                                color = if (on) INK else INK_SOFT,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                letterSpacing = 1.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * The mini player in the brutalist language: a band of paper with a hairline above it, the label
 * in mono, the song in the bold face, the artist in small caps and the play mark in the loud
 * colour. Nothing floats and nothing is rounded.
 */
@Composable
fun BrutalistMiniPlayer(
    title: String,
    artist: String,
    playing: Boolean,
    onToggle: () -> Unit,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier,
    // How far into the song the band's foot rule has filled red. The band carries no cover and
    // no marks - in this language every control is a word - but the progress is a rule.
    progress: () -> Float = { 0f },
) {
    // The band arrives instead of blinking into place: it lifts a few pixels as it fades in, the
    // way a piece of paper would be set down on the page.
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { landed = true }
    val arrival by animateFloatAsState(if (landed) 1f else 0f, OrisMotion.standard(), label = "band arrival")
    Column(modifier.fillMaxWidth().background(PAPER).clickable { onExpand() }
        .graphicsLayer {
            alpha = arrival
            translationY = (1f - arrival) * 14.dp.toPx()
        }) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(HAIRLINE))
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "NOW", color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                    fontSize = 12.sp, letterSpacing = 2.sp,
                )
                Text(
                    title, color = INK, fontWeight = FontWeight.Bold, fontSize = 17.sp,
                    letterSpacing = (-0.3).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    artist.uppercase(), color = INK_SOFT, fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp, letterSpacing = 1.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.clickable { onToggle() }.padding(horizontal = 14.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.animation.Crossfade(targetState = playing, label = "band play word") { on ->
                    Text(
                        if (on) "PAUSE" else "PLAY", color = LOUD, fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp,
                    )
                }
            }
        }
        // The foot rule is the progress: a hairline that fills red from the left as the song runs.
        // It is the same information the other look carries in its hairline, said in a rule.
        Box(
            Modifier.fillMaxWidth().height(1.dp).drawBehind {
                drawRect(HAIRLINE)
                val played = progress().coerceIn(0f, 1f)
                if (played > 0f) {
                    drawRect(LOUD, size = androidx.compose.ui.geometry.Size(size.width * played, size.height))
                }
            },
        )
    }
}
