package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
private val LOUD = Color(0xFFE8452B)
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
    LazyColumn(modifier.fillMaxSize().background(PAPER), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 120.dp)) {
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
                        "SETTINGS", color = INK, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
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
                    color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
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
                SongLine(song = song, index = quickPicks.songs.indexOf(song) + 1, loud = true) {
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
                val under = (item as? SongItem)?.artists?.joinToString { it.name } ?: ""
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
                    Text(
                        title, color = INK, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                        letterSpacing = (-0.5).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (under.isNotBlank()) Text(
                        under.uppercase(), color = INK_SOFT, fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp, letterSpacing = 1.5.sp, maxLines = 1,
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
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 26.dp, bottom = 10.dp), verticalAlignment = Alignment.Bottom) {
            Text(number, color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp)
            Spacer(Modifier.weight(1f))
            Text(title, color = INK, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Rule()
    }
}

@Composable
private fun SongLine(song: SongItem, index: Int, loud: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            String.format("%02d", index), color = if (loud) LOUD else INK_SOFT,
            fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.padding(end = 16.dp, top = 4.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                song.title, color = INK, fontWeight = FontWeight.Bold, fontSize = 22.sp,
                letterSpacing = (-0.5).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                song.artists.joinToString { it.name }.uppercase(), color = INK_SOFT,
                fontFamily = FontFamily.Monospace, fontSize = 10.sp, letterSpacing = 1.5.sp,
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
