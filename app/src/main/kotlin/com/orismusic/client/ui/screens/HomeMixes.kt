package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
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
import com.orismusic.client.ui.theme.OrisIcons

/**
 * The daily mixes as wide banner cards: a 2x2 collage of covers under a scrim,
 * the mix's name, and a play button. A tap plays the whole mix in order.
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
    val shape = HomeSettings.corners.shape(20)
    Box(
        modifier
            .padding(end = 14.dp)
            .width(300.dp)
            .height(160.dp)
            .clip(shape)
            .clickable { onPlay() },
    ) {
        MixCollage(mix)
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f)),
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                mix.title,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                mix.songs.mapNotNull { it.artists.firstOrNull()?.name }.distinct().take(3).joinToString(", "),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                OrisIcons.PlayArrow,
                contentDescription = "Play ${mix.title}",
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/** Four covers in a grid; the first one fills the card when fewer are known. */
@Composable
private fun MixCollage(mix: DailyMixes.DailyMix) {
    val covers = mix.songs.map { it.thumbnail }.filter { it.isNotBlank() }.distinct().take(4)
    if (covers.isEmpty()) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant))
        return
    }
    if (covers.size == 1) {
        Artwork(covers[0], Modifier.fillMaxSize(), contentDescription = mix.title, px = 600)
        return
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Artwork(covers[0], Modifier.weight(1f).fillMaxSize(), contentDescription = null, px = 300)
            Artwork(covers.getOrElse(1) { covers[0] }, Modifier.weight(1f).fillMaxSize(), contentDescription = null, px = 300)
        }
        Row(Modifier.weight(1f).fillMaxWidth()) {
            Artwork(covers.getOrElse(2) { covers[0] }, Modifier.weight(1f).fillMaxSize(), contentDescription = null, px = 300)
            Artwork(covers.getOrElse(3) { covers[1] }, Modifier.weight(1f).fillMaxSize(), contentDescription = null, px = 300)
        }
    }
}
