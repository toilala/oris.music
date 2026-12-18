package com.orismusic.client.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orismusic.client.data.mixes.DailyMixes
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.ui.components.entrance
import kotlinx.coroutines.launch

/**
 * The daily mixes as plain cards: one cover per mix, its name under the cover in the same
 * heading style every other shelf uses, and one short line of facts below that. A tap plays
 * the whole mix in order. No collage, so no card background shows between covers, and the
 * row scrolls at the app's own cover size so the next card peeks in.
 */
@Composable
fun HomeMixShelf(
    mixes: List<DailyMixes.DailyMix>,
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
) {
    // A mix with nothing in it cannot play, so it gets no card: a card that looks playable and
    // does nothing is worse than a shelf that is shorter.
    val playable = mixes.filter { it.songs.isNotEmpty() }
    if (playable.isEmpty() || connection == null) return
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(modifier) {
        EchoTitle(title = "Made for you", subtitle = "Fresh every day")
        LazyRow {
            itemsIndexed(playable, key = { _, m -> "mix-${m.id}" }) { index, mix ->
                EchoGridItem(
                    title = mix.title,
                    subtitle = if (mix.songs.isEmpty()) null else "${mix.songs.size} songs",
                    thumbnail = mixCover(mix),
                    modifier = Modifier.entrance(index),
                    onClick = {
                        connection.playQueue(ListQueue(
                            title = mix.title,
                            items = mix.songs.map { it.toMediaItem() },
                        ))
                        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
                        // A tap that starts nothing must say so instead of looking dead: if the
                        // mix has not begun within a couple of seconds, the queue could not be
                        // resolved and he hears about it rather than wondering.
                        scope.launch {
                            kotlinx.coroutines.delay(2500)
                            val p = connection.player
                            val started = p.isPlaying ||
                                p.playbackState == androidx.media3.common.Player.STATE_BUFFERING ||
                                p.playbackState == androidx.media3.common.Player.STATE_READY
                            if (!started) {
                                android.widget.Toast.makeText(
                                    context, "Could not start this mix", android.widget.Toast.LENGTH_SHORT,
                                ).show()
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * The cover that speaks for a mix: the artist it leans on most, since a daily mix's identity
 * is the artist it keeps returning to, not whatever track happens to sit first. Ties go to the
 * artist whose songs come earliest in the mix, and a song without artwork never wins.
 */
private fun mixCover(mix: DailyMixes.DailyMix): String? {
    val withArt = mix.songs.filter { it.thumbnail.isNotBlank() }
    if (withArt.isEmpty()) return null
    val leanedOn = withArt
        .groupBy { it.artists.firstOrNull()?.name?.trim().orEmpty() }
        .filterKeys { it.isNotEmpty() }
        .maxByOrNull { it.value.size }
        ?.value
        ?.firstOrNull()
    return (leanedOn ?: withArt.first()).thumbnail
}
