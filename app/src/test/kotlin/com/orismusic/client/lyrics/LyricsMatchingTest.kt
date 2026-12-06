package com.orismusic.client.lyrics

import org.junit.Assert.*
import org.junit.Test

class LyricsMatchingTest {
    private fun candidate(title: String = "Yesterday", artist: String = "The Beatles", album: String = "Help!", duration: Double = 125.0, synced: String = "[00:01]Hello") =
        LyricsCandidate(title, artist, album, duration, synced, "Hello")
    @Test fun prefersSyncedWithinMatchingRecording() {
        val plain = candidate(synced="")
        val synced = candidate(duration=126.0)
        assertEquals(synced, chooseLyricsCandidate(listOf(plain, synced), "Yesterday", "The Beatles", "Help!", 125))
    }
    @Test fun rejectsOtherArtistWithSameTitle() {
        assertNull(chooseLyricsCandidate(listOf(candidate(artist="Matt Monro")), "Yesterday", "The Beatles", "", 125))
    }
    @Test fun doesNotConfuseLiveAndStudio() {
        assertNull(chooseLyricsCandidate(listOf(candidate(title="Yesterday (Live)")), "Yesterday", "The Beatles", "", 125))
    }
    @Test fun acceptsRemasteredTitleButNotWrongDuration() {
        val good = candidate(title="Yesterday (Remastered 2009)")
        assertEquals(good, chooseLyricsCandidate(listOf(candidate(duration=160.0),good), "Yesterday", "The Beatles", "", 125))
    }
    @Test fun albumBreaksTiesBeforeDuration() {
        val album = candidate(duration=126.0)
        assertEquals(album, chooseLyricsCandidate(listOf(candidate(album="1"),album), "Yesterday", "The Beatles", "Help!", 125))
    }
    @Test fun blankArtistAcceptsTitleWithNearDuration() {
        // No artist on the playing item: the same title at almost the same running time is the match.
        assertEquals(candidate(), chooseLyricsCandidate(listOf(candidate()), "Yesterday", "", "", 125))
    }
    @Test fun blankArtistStillRejectsWrongDuration() {
        assertNull(chooseLyricsCandidate(listOf(candidate(duration=160.0)), "Yesterday", "", "", 125))
    }
    @Test fun channelCreditedUploadFallsBackToRunningTime() {
        // Video uploads credit the channel, not the artist; a loose running-time match still finds it.
        val upload = candidate(duration=138.0)
        assertEquals(upload, chooseLyricsCandidate(listOf(upload), "Yesterday", "TheBeatlesVEVO", "", 125))
    }
    @Test fun channelCreditedUploadStillRejectsFarDuration() {
        assertNull(chooseLyricsCandidate(listOf(candidate(duration=200.0)), "Yesterday", "TheBeatlesVEVO", "", 125))
    }
}
