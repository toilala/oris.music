package com.orismusic.client.ui

import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.orismusic.client.library.SavedSong
import com.orismusic.client.ui.screens.Taste
import com.orismusic.client.ui.screens.buildHeroCards
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroCardsTest {
    private fun saved(id: String, title: String, artist: String, art: String? = "https://img/$id") = SavedSong(id, title, artist, art)
    private fun feed(id: String, artist: String) = SongItem(id = id, title = "feed $id", artists = listOf(Artist(artist, null)), thumbnail = "https://img/$id")

    private val history = listOf(
        saved("lib-1", "All I Want for Christmas Is You", "Mariah Carey"),
        saved("lib-2", "Last Christmas", "Wham!"),
        saved("lib-3", "Snowman", "Sia", null),
        saved("lib-4", "Christmas (Baby Please Come Home)", "Mariah Carey"),
        saved("lib-5", "Rockin Around The Christmas Tree", "Brenda Lee", null),
    )
    private val counts = mapOf("lib-1" to 3, "lib-2" to 1)

    private fun labels(history: List<SavedSong>, feedPicks: List<SongItem>): List<String> {
        val taste = Taste.from(history, emptyList(), counts)
        return buildHeroCards(feedPicks, history, taste.mostPlayed, taste.artists).map { it.label }
    }

    @Test fun artistBannerAppearsWhenAnotherSongByTheTopArtistIsInTheFeed() {
        val l = labels(history, listOf(feed("f1", "Wham!"), feed("f2", "Mariah Carey"), feed("f3", "Sia")))
        assertEquals(listOf("On repeat", "Continue listening", "Because you listen to Mariah Carey"), l.take(3))
        assertEquals(5, l.size)
    }

    @Test fun artistBannerAppearsFromHistoryAloneWhenTheFeedHasNoSuchSong() {
        val l = labels(history, listOf(feed("f1", "Wham!"), feed("f3", "Sia")))
        assertTrue(l.contains("Because you listen to Mariah Carey"))
    }

    @Test fun noArtistBannerWithoutASecondSongByTheArtist() {
        val l = labels(history.filterNot { it.id == "lib-4" }, listOf(feed("f1", "Wham!")))
        assertTrue(l.none { it.startsWith("Because") })
    }
}
