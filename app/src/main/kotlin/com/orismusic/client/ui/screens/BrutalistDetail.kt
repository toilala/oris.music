package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.orismusic.client.playback.PlayerConnection

/**
 * An album, a playlist or an artist in the second language: the title is the page, the artist line
 * is the one red thing, and the tracks are a numbered column of rules. No cover banner, no gradient,
 * no rounded card; the number on the left is what you aim at.
 */
private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFC6321B)

@Composable
internal fun BrutalistDetail(
    target: DetailTarget,
    ready: DetailContent?,
    connection: PlayerConnection?,
    onBack: () -> Unit,
    onOpen: (DetailTarget) -> Unit,
    play: (DetailContent, Int, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isArtist = target.kind == "artist"
    val title = ready?.title ?: target.title
    val artist = ready?.subtitle.orEmpty()
    val songs = ready?.songs.orEmpty()
    Column(modifier.fillMaxSize().background(PAPER)) {
        com.orismusic.client.ui.components.ScreenHeader(
            if (isArtist) "Artist" else "Release",
            leading = {
                Text(
                    "CLOSE",
                    color = INK, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                    letterSpacing = 2.sp,
                    modifier = Modifier.clickable { onBack() }.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            },
        )
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp),
        ) {
            item(key = "head") {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp)) {
                    Text(
                        title,
                        color = INK,
                        fontWeight = FontWeight.Bold,
                        fontSize = 40.sp,
                        lineHeight = 40.sp,
                        letterSpacing = (-1).sp,
                    )
                    if (artist.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            artist.uppercase(),
                            color = LOUD,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            letterSpacing = 2.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            songs.isEmpty() -> "NOTHING HERE"
                            songs.size == 1 -> "1 TRACK"
                            else -> songs.size.toString().padStart(2, '0') + " TRACKS"
                        },
                        color = INK_SOFT,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        letterSpacing = 2.sp,
                    )
                }
                Rule()
            }
            itemsIndexed(songs) { index, song ->
                val on = false
                Row(
                    Modifier.fillMaxWidth()
                        .clickable { ready?.let { play(it, index, false) } }
                        .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        (index + 1).toString().padStart(2, '0'),
                        color = if (on) LOUD else INK_SOFT,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            color = INK,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            letterSpacing = (-0.2).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val sub = song.artists.joinToString { it.name }
                        if (sub.isNotBlank() && isArtist) {
                            Text(
                                sub.uppercase(),
                                color = INK_SOFT,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                letterSpacing = 1.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    val seconds = (song.duration ?: 0) / 1000
                    if (seconds > 0) {
                        val mm = (seconds / 60).toString()
                        val ss = (seconds % 60).toString().padStart(2, '0')
                        Text(
                            mm + ":" + ss,
                            color = INK_SOFT,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(start = 12.dp),
                        )
                    }
                }
                Rule()
            }
        }
    }
}

@Composable
private fun Rule() {
    Spacer(Modifier.fillMaxWidth().height(1.dp).background(INK))
}
