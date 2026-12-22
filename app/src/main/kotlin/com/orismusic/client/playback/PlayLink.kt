package com.orismusic.client.playback

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The song inside a link someone shares with the app.
 *
 * One reader for every shape a link arrives in: a YouTube or YT Music address, a youtu.be short
 * link, a Shorts or embed address, or a bare video id. The intent filters and the share sheet both
 * come through here, so the app cannot disagree with itself about what counts as a song.
 */
object PlayLink {
    /** A YouTube video id: eleven characters of the URL-safe alphabet. */
    private val ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val ADDRESS = Regex("""https?://[^\s"'<>]+""")
    private val HOSTS = setOf("youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be")

    /** The video id in [text], or null when there is no song in it. */
    fun videoId(text: String?): String? {
        val raw = text?.trim().orEmpty()
        if (raw.isEmpty()) return null
        if (ID.matches(raw)) return raw
        // A share carries the words around the link too; the address is the part that matters.
        val address = ADDRESS.find(raw)?.value ?: return null
        val rest = address.substringAfter("://", address)
        val host = rest.substringBefore('/').substringBefore('?').lowercase().removePrefix("www.")
        if (host !in HOSTS) return null
        // A watch address keeps the song in the query: ?v=<id>.
        rest.substringAfter('?', "")
            .split('&')
            .firstOrNull { it.startsWith("v=") }
            ?.removePrefix("v=")
            ?.takeIf { ID.matches(it) }
            ?.let { return it }
        val segments = rest.substringAfter('/', "").substringBefore('?').split('/').filter { it.isNotEmpty() }
        if (host == "youtu.be") {
            segments.firstOrNull()?.takeIf { ID.matches(it) }?.let { return it }
        }
        // A Shorts, embed or /v address keeps the song in the path.
        val marker = segments.indexOfFirst { it == "shorts" || it == "embed" || it == "v" }
        if (marker >= 0) segments.getOrNull(marker + 1)?.takeIf { ID.matches(it) }?.let { return it }
        return null
    }
}

/** A song waiting to be played because someone opened or shared a link with the app. */
object LinkIntake {
    val pending = MutableStateFlow<String?>(null)

    /** Takes the song out of [text] and leaves it for the player to pick up. */
    fun offer(text: String?): Boolean {
        val id = PlayLink.videoId(text) ?: return false
        pending.value = id
        return true
    }

    fun take(): String? = pending.value.also { pending.value = null }
}
