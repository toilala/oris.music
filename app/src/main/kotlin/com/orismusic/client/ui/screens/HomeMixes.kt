package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.data.mixes.DailyMixes
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.settings.HomeSettings
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.entrance
import kotlin.math.abs

/**
 * The daily mixes as square cover cards: a 2x2 collage washed in the mix's own
 * colour, its name over that wash, and the artists below on plain background.
 * A tap plays the whole mix in order.
 */
@Composable
fun HomeMixShelf(
    mixes: List<DailyMixes.DailyMix>,
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
) {
    if (mixes.isEmpty()) return
    Column(modifier) {
        EchoTitle(title = "Made for you", subtitle = "Fresh every day")
        LazyRow {
            itemsIndexed(mixes, key = { _, m -> "mix-${m.id}" }) { index, mix ->
                MixBanner(mix = mix, modifier = Modifier.entrance(index), onPlay = {
                    if (mix.songs.isEmpty()) return@MixBanner
                    connection?.playQueue(ListQueue(
                        title = mix.title,
                        items = mix.songs.map { it.toMediaItem() },
                    ))
                    com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                })
            }
        }
    }
}

@Composable
private fun MixBanner(mix: DailyMixes.DailyMix, modifier: Modifier = Modifier, onPlay: () -> Unit) {
    Column(
        modifier
            .clip(HomeSettings.corners.shape(16))
            .clickable { onPlay() }
            .padding(12.dp)
            .width(EchoDims.Grid),
    ) {
        MixCover(mix, Modifier.fillMaxWidth().aspectRatio(1f))
        Spacer(Modifier.height(6.dp))
        Text(
            mix.songs.mapNotNull { it.artists.firstOrNull()?.name }.distinct().take(3).joinToString(", "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * A mix's picture: up to four of its covers in a square, washed in its own
 * colour, with its name over the wash and a light strip along the bottom edge.
 */
@Composable
private fun MixCover(mix: DailyMixes.DailyMix, modifier: Modifier = Modifier) {
    val covers = mix.songs.map { it.thumbnail }.filter { it.isNotBlank() }.distinct().take(4)
    val hues = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
    )
    val tint = hues[abs(mix.title.hashCode()) % hues.size]
    Box(modifier.clip(HomeSettings.corners.shape(12)).background(tint)) {
        if (covers.size >= 4) {
            Column(Modifier.fillMaxSize()) {
                for (row in 0 until 2) Row(Modifier.weight(1f)) {
                    for (col in 0 until 2) {
                        Artwork(covers[row * 2 + col], Modifier.weight(1f).fillMaxSize(), contentDescription = null, px = 226)
                    }
                }
            }
        } else if (covers.isNotEmpty()) {
            Artwork(covers[0], Modifier.fillMaxSize(), contentDescription = mix.title, px = 544, uncropped = true)
        }
        // The name sits on the mix's own colour, not on busy art.
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.25f to Color.Transparent, 1f to tint.copy(alpha = 0.95f))),
        )
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(4.dp)
                .background(Brush.horizontalGradient(listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary,
                ))),
        )
        Text(
            mix.title,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
        )
    }
}
