package com.orismusic.client.ui.screens

import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.matchedForPlayback
import com.orismusic.client.music.MusicCandidates

sealed interface HeroPick {
    data object Pending : HeroPick
    data object Empty : HeroPick
    data class Ready(val songs: List<SongItem>) : HeroPick
}

enum class FeedPhase { Loading, Failed, Ready }

const val HERO_SIZE = 5

/**
 * Picks what the banner shows from real data only: songs in the feed, then quick picks, then listening history.
 * Pending means the chosen source can still arrive; Empty means nothing will.
 */
fun chooseHero(
    enabled: Boolean,
    phase: FeedPhase,
    feedSongs: List<SongItem>,
    quickPicksResolved: Boolean,
    quickPicks: List<SongItem>?,
    history: List<SavedSong>,
): HeroPick {
    if (!enabled) return HeroPick.Empty
    if (phase == FeedPhase.Loading) return HeroPick.Pending
    val fromFeed = MusicCandidates.select(feedSongs).withArtwork().take(HERO_SIZE)
    if (fromFeed.isNotEmpty()) return HeroPick.Ready(fromFeed)
    if (phase == FeedPhase.Ready) {
        if (!quickPicksResolved) return HeroPick.Pending
        val fromPicks = quickPicks.orEmpty().withArtwork().take(HERO_SIZE)
        if (fromPicks.isNotEmpty()) return HeroPick.Ready(fromPicks)
    }
    val fromHistory = history.matchedForPlayback().map { it.asSongItem() }.withArtwork().distinctBy { it.id }.take(HERO_SIZE)
    return if (fromHistory.isEmpty()) HeroPick.Empty else HeroPick.Ready(fromHistory)
}

private fun List<SongItem>.withArtwork() = filter { it.thumbnail.isNotBlank() }.distinctBy { it.id }

internal fun SavedSong.asSongItem() =
    SongItem(id = id, title = title, artists = listOf(Artist(artist, null)), thumbnail = thumbnail.orEmpty())

/** One banner page: a label that says why the song is here, the song, and the queue its Play button starts. */
class HeroCard(val label: String, val song: SongItem, val queueName: String, val queue: List<SongItem>)

/**
 * Banner pages built from listening history first. A page only appears when the history backs its label,
 * so a fresh library falls back to the feed picks under their own honest label.
 */
fun buildHeroCards(
    feedPicks: List<SongItem>,
    history: List<SavedSong>,
    mostPlayed: List<Pair<SavedSong, Int>>,
    artists: List<String>,
): List<HeroCard> {
    val played = history.matchedForPlayback().map { it.asSongItem() }.filter { it.thumbnail.isNotBlank() }.distinctBy { it.id }
    val cards = ArrayList<HeroCard>()
    fun used(id: String) = cards.any { it.song.id == id }
    val repeat = mostPlayed.filter { it.second >= 2 }.map { it.first }.matchedForPlayback().map { it.asSongItem() }
        .filter { it.thumbnail.isNotBlank() }.distinctBy { it.id }
    repeat.firstOrNull()?.let { cards += HeroCard("On repeat", it, "On repeat", repeat) }
    played.firstOrNull { !used(it.id) }?.let { cards += HeroCard("Continue listening", it, "Continue listening", played) }
    artists.firstOrNull()?.let { name ->
        val pool = (feedPicks + played).distinctBy { it.id }
        val match = pool.firstOrNull { s -> !used(s.id) && s.artists.any { it.name.equals(name, true) } }
        if (match != null) {
            val same = pool.filter { s -> s.artists.any { it.name.equals(name, true) } }
            cards += HeroCard("Because you listen to $name", match, "More from $name", same)
        }
    }
    feedPicks.filter { !used(it.id) }.forEach { if (cards.size < HERO_SIZE) cards += HeroCard("Picked for you", it, "Picked for you", feedPicks) }
    return cards.take(HERO_SIZE)
}
