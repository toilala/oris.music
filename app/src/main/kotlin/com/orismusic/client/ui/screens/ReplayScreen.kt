package com.orismusic.client.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.library.ArtistPlays
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.SongPlays
import com.orismusic.client.library.listeningStats
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.playback.OfflineAudio
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.EmptyState
import com.orismusic.client.ui.components.ScreenHeader
import com.orismusic.client.ui.theme.OrisIcons
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale


/** The last 30 days of the play log, rolled into one recap. Same recorded-since counting
 *  rules as the rest of Replay: the log keeps the newest 1000 starts. */
private data class Rewind(
    val plays: Int,
    val minutes: Int,
    val topSong: SavedSong?,
    val topSongPlays: Int,
    val topArtist: String?,
    val topArtistPlays: Int,
    val busiestDay: String?,
)

private fun rewind(log: List<SavedSong>): Rewind? {
    val cutoff = System.currentTimeMillis() - 30L * 86_400_000L
    val recent = log.filter { it.addedAt >= cutoff }
    if (recent.size < 5) return null
    val songCounts = recent.groupingBy { it.id }.eachCount()
    val topSongEntry = songCounts.maxByOrNull { it.value }
    val topSong = topSongEntry?.let { (id, _) -> recent.firstOrNull { it.id == id } }
    val artistCounts = linkedMapOf<String, Int>()
    recent.forEach { song ->
        song.artist.split(", ").map { it.trim() }.filter { it.isNotBlank() }
            .forEach { name -> artistCounts[name] = (artistCounts[name] ?: 0) + 1 }
    }
    val topArtistEntry = artistCounts.maxByOrNull { it.value }
    val dayFmt = SimpleDateFormat("EEEE", Locale.getDefault())
    val busiest = recent.groupingBy { dayFmt.format(it.addedAt) }.eachCount().maxByOrNull { it.value }?.key
    return Rewind(
        plays = recent.size,
        minutes = recent.sumOf { it.durationSec.coerceAtLeast(0) } / 60,
        topSong = topSong,
        topSongPlays = topSongEntry?.value ?: 0,
        topArtist = topArtistEntry?.key,
        topArtistPlays = topArtistEntry?.value ?: 0,
        busiestDay = busiest,
    )
}

/** Starts on each of the last 7 days, oldest first, from the history log's recorded times. */
private fun weekBuckets(log: List<SavedSong>): List<Pair<String, Int>> {
    val day = 86_400_000L
    val fmt = SimpleDateFormat("EEE", Locale.getDefault())
    return (6 downTo 0).map { back ->
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -back)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        fmt.format(cal.time) to log.count { it.addedAt >= start && it.addedAt < start + day }
    }
}

/** The Replay tab: the listening this phone has recorded, as numbers, a week chart and
 *  ranked top songs and artists. Counts are song starts kept by the library; clearing
 *  history resets them, so these are "recorded since then" figures, not all-time. */
@Composable
fun ReplayScreen(
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val store = LibraryStore.get(context)
    remember { OfflineAudio.load(context) }
    val liked by store.liked.collectAsState()
    val history by store.history.collectAsState()
    val saved by OfflineAudio.downloaded.collectAsState()
    val playCounts by store.playCounts.collectAsState()
    val log by store.playLog.collectAsState()
    val playlists by PlaylistStore.get(context).playlists.collectAsState()
    val stats = listeningStats(playCounts, history + liked + saved + playlists.flatMap { it.songs }, top = 50)
    val week = remember(log) { weekBuckets(log) }
    val recap = remember(log) { rewind(log) }

    fun play(list: List<SavedSong>, start: Int) {
        val c = connection ?: return
        c.playQueue(ListQueue(title = "Replay", items = list.map { it.toPlayableItem() }, startIndex = start))
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }

    Column(modifier.fillMaxSize().stableStatusBarsPadding()) {
        ScreenHeader("Replay")
        if (stats.totalStarts == 0) {
            EmptyState(OrisIcons.Replay, "Nothing counted yet", "Play a few songs and Replay keeps score here.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 20.dp, end = 20.dp,
                    bottom = com.orismusic.client.ui.bottomInsetPadding().calculateBottomPadding() + 96.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ReplayStat("Plays", stats.totalStarts.toString(), Modifier.weight(1f))
                        ReplayStat("Songs", stats.countedSongs.toString(), Modifier.weight(1f))
                        ReplayStat("Artists", stats.topArtists.size.toString(), Modifier.weight(1f))
                    }
                }
                recap?.let { r ->
                    item {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                        ) {
                            Text("Rewind", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(2.dp))
                            Text("Your last 30 days", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ReplayStat("Plays", r.plays.toString(), Modifier.weight(1f))
                                ReplayStat("Minutes", r.minutes.toString(), Modifier.weight(1f))
                            }
                            if (r.topSong != null) {
                                Spacer(Modifier.height(12.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Artwork(r.topSong.thumbnail, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), px = 120)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text("Most played", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(r.topSong.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(r.topSong.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text("${r.topSongPlays}x", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (r.topArtist != null) {
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    "Top artist: ${r.topArtist} (${r.topArtistPlays} ${if (r.topArtistPlays == 1) "play" else "plays"})",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (r.busiestDay != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "You listen most on ${r.busiestDay}s.",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                val best = week.maxOf { it.second }.coerceAtLeast(1)
                if (week.any { it.second > 0 }) {
                    item {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
                        ) {
                            Text("This week", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(12.dp))
                            Row(Modifier.fillMaxWidth().height(96.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                week.forEach { (label, n) ->
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                        if (n > 0) Text(n.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Box(
                                            Modifier.fillMaxWidth().height((72f * n / best).dp.coerceAtLeast(4.dp))
                                                .clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)),
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                if (stats.topSongs.isNotEmpty()) {
                    item { Text("Top songs", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                    val top = stats.topSongs.take(10)
                    itemsIndexed(top, key = { _, sp -> sp.song.id }) { i, sp ->
                        ReplaySongRow(i + 1, sp, Modifier.clickable { play(top.map { it.song }, i) })
                    }
                }
                if (stats.topArtists.isNotEmpty()) {
                    item { Text("Top artists", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp)) }
                    itemsIndexed(stats.topArtists.take(6), key = { _, ap -> ap.artist }) { i, ap ->
                        ReplayArtistRow(i + 1, ap)
                    }
                }
                item {
                    Text(
                        "Counted on this phone since counting began. Clearing history resets it.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ReplayStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReplaySongRow(rank: Int, sp: SongPlays, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
        Artwork(sp.song.thumbnail, Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)), px = 120)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(sp.song.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sp.song.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${sp.starts} ${if (sp.starts == 1) "play" else "plays"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ReplayArtistRow(rank: Int, ap: ArtistPlays) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                ap.artist.trim().firstOrNull()?.uppercase() ?: "",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(ap.artist, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("${ap.starts} ${if (ap.starts == 1) "play" else "plays"}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
