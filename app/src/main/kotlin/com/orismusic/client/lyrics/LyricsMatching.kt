package com.orismusic.client.lyrics

import com.orismusic.client.settings.PlayerSettings
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

data class LyricsCandidate(val title: String, val artist: String, val album: String,
    val duration: Double, val synced: String, val plain: String, val lyricsfile: String = "", val wordSync: Boolean = false)

private fun words(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

/**
 * Ignore labels that do not change the song: remaster years, feature credits, "official audio" and
 * soundtrack tags. Live, remix, cover and acoustic versions stay different songs.
 */
private fun trackWords(text: String) = words(text
    .replace(Regex("\\s*[(\\[][^)\\]]*(?:remaster|feat\\.?|ft\\.?|featuring|with |official|lyric|audio|video|from |hd|hq)[^)\\]]*[)\\]]", RegexOption.IGNORE_CASE), "")
    .replace(Regex("\\s*[-–]\\s*(?:\\d{4}\\s*)?remaster(?:ed)?(?:\\s*\\d{4})?\\s*$", RegexOption.IGNORE_CASE), "")
    .replace(Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+.*$", RegexOption.IGNORE_CASE), ""))

/** The lead artist of a credit line such as "A, B & C" or "A feat. B". */
private fun leadArtist(text: String) = words(text.split(Regex("\\s*(?:,|&|;|/|\\bx\\b|\\bfeat\\.?|\\bft\\.?|\\bfeaturing\\b|\\bwith\\b|\\band\\b)\\s*", RegexOption.IGNORE_CASE)).first())
    .removeSuffix(" topic").trim()

private fun sameArtist(wanted: String, found: String): Boolean {
    val a = words(wanted); val b = words(found)
    if (a == b) return true
    val la = leadArtist(wanted); val lb = leadArtist(found)
    return la.isNotBlank() && la == lb
}

fun chooseLyricsCandidate(entries: List<LyricsCandidate>, title: String, artist: String, album: String, duration: Int): LyricsCandidate? {
    val wantedTitle = trackWords(title)
    if (wantedTitle.isBlank()) return null
    val artistKnown = words(artist).isNotBlank()
    val knownArtist = true
    // Uploads often carry the channel name ("SomeArtistVEVO", "Label Records") instead of the artist, so a
    // title that matches with a near-identical running time is accepted when the artist name does not.
    fun pick(tolerance: Int, anyArtist: Boolean = false) = entries.filter {
        trackWords(it.title) == wantedTitle && (anyArtist || (knownArtist && sameArtist(artist, it.artist))) &&
            (it.synced.isNotBlank() || it.plain.isNotBlank()) &&
            (duration <= 0 || abs(it.duration - duration) <= tolerance)
    }.sortedWith(compareByDescending<LyricsCandidate> { it.synced.isNotBlank() }
        .thenByDescending { it.wordSync }
        .thenByDescending { album.isNotBlank() && words(it.album) == words(album) }
        .thenBy { if (duration > 0) abs(it.duration-duration) else 0.0 }).firstOrNull()
    if (PlayerSettings.lyricsStrictMatch) return pick(2)
    // No artist at all: a title match with a near-identical running time is still safe to take.
    if (!artistKnown) return pick(10, anyArtist = true)
    // A music-video upload can run a little longer than the album track, so widen once before giving up.
    pick(10)?.let { return it }
    pick(25)?.let { return it }
    // Uploads credited to the channel instead of the artist: the running time is what
    // keeps the match honest, first tight, then loose enough for intro and outro drift.
    if (duration > 0 && channelLike(artist)) {
        pick(3, anyArtist = true)?.let { return it }
        return pick(30, anyArtist = true)
    }
    return null
}

private fun channelLike(artist: String) = Regex("vevo|topic|records|official|music|\\btv\\b|channel", RegexOption.IGNORE_CASE).containsMatchIn(artist)
