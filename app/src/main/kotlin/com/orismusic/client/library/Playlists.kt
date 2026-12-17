package com.orismusic.client.library

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** A playlist the user made on this phone. */
data class UserPlaylist(
    val id: String,
    val name: String,
    val songs: List<SavedSong>,
    /** The folder this playlist sits in; null keeps it at the top level. */
    val folder: String? = null,
    /** Free labels for the playlist, shown beside its folder. */
    val tags: List<String> = emptyList(),
)

fun List<UserPlaylist>.withNew(id: String, name: String): List<UserPlaylist> {
    val clean = name.trim()
    if (clean.isEmpty()) return this
    return this + UserPlaylist(id, clean, emptyList())
}

/** Adds to the end of the playlist, once. */
fun List<UserPlaylist>.withSong(playlistId: String, song: SavedSong): List<UserPlaylist> =
    map { p -> if (p.id == playlistId && p.songs.none { it.id == song.id }) p.copy(songs = p.songs + song) else p }

fun List<UserPlaylist>.withoutSong(playlistId: String, songId: String): List<UserPlaylist> =
    map { p -> if (p.id == playlistId) p.copy(songs = p.songs.filterNot { it.id == songId }) else p }

fun List<UserPlaylist>.without(playlistId: String): List<UserPlaylist> = filterNot { it.id == playlistId }

/** Files the playlist under [folder]; a blank name puts it back at the top level. */
fun List<UserPlaylist>.withFolder(playlistId: String, folder: String?): List<UserPlaylist> {
    val clean = folder?.trim()?.takeIf { it.isNotEmpty() }
    return map { p -> if (p.id == playlistId) p.copy(folder = clean) else p }
}

/** Replaces the playlist's tags: trimmed, blanks dropped, duplicates gone. */
fun List<UserPlaylist>.withTags(playlistId: String, tags: List<String>): List<UserPlaylist> {
    val clean = tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return map { p -> if (p.id == playlistId) p.copy(tags = clean) else p }
}

/** Every folder that actually holds a playlist, in name order. */
fun List<UserPlaylist>.folders(): List<String> =
    mapNotNull { it.folder }.distinct().sortedBy { it.lowercase() }

fun List<UserPlaylist>.withRename(playlistId: String, name: String): List<UserPlaylist> {
    val clean = name.trim()
    if (clean.isEmpty()) return this
    return map { p -> if (p.id == playlistId) p.copy(name = clean) else p }
}

/** Moves the song at [from] to [to] inside the playlist. Out-of-range indexes are ignored. */
fun List<UserPlaylist>.withMove(playlistId: String, from: Int, to: Int): List<UserPlaylist> =
    map { p ->
        if (p.id != playlistId || from == to || from !in p.songs.indices || to !in p.songs.indices) p
        else p.copy(songs = p.songs.toMutableList().apply { add(to, removeAt(from)) })
    }

class PlaylistStore private constructor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("oris-library", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val playlists: StateFlow<List<UserPlaylist>> = flow

    fun create(name: String): String {
        val id = UUID.randomUUID().toString()
        update(flow.value.withNew(id, name))
        return id
    }

    fun add(playlistId: String, song: SavedSong) = update(flow.value.withSong(playlistId, song))
    fun remove(playlistId: String, songId: String) = update(flow.value.withoutSong(playlistId, songId))
    fun delete(playlistId: String) = update(flow.value.without(playlistId))
    fun rename(playlistId: String, name: String) = update(flow.value.withRename(playlistId, name))
    /** Reorder, written through so it survives the process being killed right after the drop. */
    fun move(playlistId: String, from: Int, to: Int) = persist(flow.value.withMove(playlistId, from, to), durable = true)
    fun setFolder(playlistId: String, folder: String?) = update(flow.value.withFolder(playlistId, folder))
    fun setTags(playlistId: String, tags: List<String>) = update(flow.value.withTags(playlistId, tags))

    /** A song's length turned up (it played, or arrived with one): fill it in wherever it is listed without one. */
    fun learnDuration(songId: String, seconds: Int) {
        if (seconds <= 0) return
        val next = flow.value.map { p ->
            if (p.songs.none { it.id == songId && it.durationSec == 0 }) p
            else p.copy(songs = p.songs.map { if (it.id == songId && it.durationSec == 0) it.copy(durationSec = seconds) else it })
        }
        if (next != flow.value) update(next)
    }

    private fun update(next: List<UserPlaylist>) = persist(next, durable = false)

    /**
     * A reorder is the one edit a person makes deliberately and would notice losing, so it is
     * written through synchronously: apply() is asynchronous and a playlist reordered just before
     * the app was killed could otherwise come back in the old order.
     */
    private fun persist(next: List<UserPlaylist>, durable: Boolean) {
        flow.value = next
        val array = JSONArray()
        next.forEach { p ->
            val songs = JSONArray()
            p.songs.forEach { s ->
                songs.put(s.toJson())
            }
            array.put(JSONObject().put("id", p.id).put("name", p.name).put("songs", songs).apply {
                p.folder?.let { put("folder", it) }
                if (p.tags.isNotEmpty()) put("tags", JSONArray(p.tags))
            })
        }
        val editor = prefs.edit().putString("playlists", array.toString())
        if (durable) editor.commit() else editor.apply()
    }

    private fun read(): List<UserPlaylist> = runCatching {
        val array = JSONArray(prefs.getString("playlists", "[]"))
        (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            val songs = o.getJSONArray("songs")
            UserPlaylist(
                id = o.getString("id"),
                name = o.getString("name"),
                songs = (0 until songs.length()).map { j ->
                    savedSongFromJson(songs.getJSONObject(j))
                },
                folder = o.optString("folder", "").takeIf { it.isNotBlank() },
                tags = o.optJSONArray("tags")?.let { t -> (0 until t.length()).map { t.getString(it) } }
                    ?: emptyList(),
            )
        }
    }.getOrDefault(emptyList())

    companion object {
        @Volatile private var instance: PlaylistStore? = null
        fun get(context: Context): PlaylistStore =
            instance ?: synchronized(this) { instance ?: PlaylistStore(context).also { instance = it } }
    }
}
