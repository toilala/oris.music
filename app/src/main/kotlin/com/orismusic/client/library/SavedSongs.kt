package com.orismusic.client.library

import android.content.Context
import androidx.media3.common.MediaItem
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.models.MediaMetadata
import com.orismusic.client.playback.PlayerConnection
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** A song the user liked or played, kept small so it can live in plain preferences. */
data class SavedSong(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
    /** Length in seconds when known; 0 until the app has seen it. */
    val durationSec: Int = 0,
    val album: String = "",
    val albumId: String? = null,
    /** When it was liked or played, in millis; 0 for songs saved before this was recorded. */
    val addedAt: Long = 0L,
)

fun SavedSong.toJson(): JSONObject = JSONObject().put("id", id).put("title", title).put("artist", artist).apply {
    thumbnail?.let { put("thumb", it) }
    if (durationSec > 0) put("dur", durationSec)
    if (album.isNotBlank()) put("alb", album)
    albumId?.let { put("albid", it) }
    if (addedAt > 0) put("at", addedAt)
}

fun savedSongFromJson(o: JSONObject): SavedSong = SavedSong(
    id = o.getString("id"),
    title = o.getString("title"),
    artist = o.optString("artist"),
    thumbnail = if (o.has("thumb")) o.getString("thumb") else null,
    durationSec = o.optInt("dur", 0),
    album = o.optString("alb"),
    albumId = if (o.has("albid")) o.getString("albid") else null,
    addedAt = o.optLong("at", 0L),
)

const val HISTORY_LIMIT = 100

/** Liking something already liked removes it. Newest like goes first. */
fun List<SavedSong>.toggled(song: SavedSong): List<SavedSong> =
    if (any { it.id == song.id }) filterNot { it.id == song.id } else listOf(song) + this

/** Most recent play first, no repeats, bounded. */
fun List<SavedSong>.withPlay(song: SavedSong, limit: Int = HISTORY_LIMIT): List<SavedSong> =
    (listOf(song) + filterNot { it.id == song.id }).take(limit)

/** Local filter over songs already on the phone: title or artist, case-insensitive.
 *  A blank query keeps everything. */
fun List<SavedSong>.matching(query: String): List<SavedSong> {
    val q = query.trim()
    if (q.isEmpty()) return this
    return filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
}

fun SavedSong.toPlayableItem(): MediaItem =
    MediaMetadata(
        id = id,
        title = title,
        artists = listOf(MediaMetadata.Artist(id = null, name = artist)),
        duration = -1,
        thumbnailUrl = thumbnail,
    ).toMediaItem()

fun MediaItem.toSavedSong(): SavedSong? {
    if (mediaId.isBlank()) return null
    val meta = mediaMetadata
    val title = meta.title?.toString().orEmpty()
    if (title.isBlank()) return null
    return SavedSong(
        id = mediaId,
        title = title,
        artist = meta.artist?.toString().orEmpty(),
        thumbnail = meta.artworkUri?.toString() ?: meta.extras?.getString("artwork_uri"),
        durationSec = meta.extras?.getInt("duration_sec", 0) ?: 0,
        album = meta.albumTitle?.toString().orEmpty(),
        albumId = meta.extras?.getString("album_id"),
    )
}

/** An artist the account subscribes to, kept small so it can live in plain preferences. */
data class AccountArtist(
    val id: String,
    val name: String,
    val thumbnail: String?,
)

private fun accountArtistFromJson(o: JSONObject): AccountArtist = AccountArtist(
    id = o.getString("id"),
    name = o.getString("name"),
    thumbnail = if (o.has("thumb")) o.getString("thumb") else null,
)

/** An album saved to the account's library, kept small so it can live in plain preferences. */
data class AccountAlbum(
    val id: String,
    val title: String,
    val artist: String,
    val thumbnail: String?,
)

private fun accountAlbumFromJson(o: JSONObject): AccountAlbum = AccountAlbum(
    id = o.getString("id"),
    title = o.getString("title"),
    artist = o.optString("artist"),
    thumbnail = if (o.has("thumb")) o.getString("thumb") else null,
)

fun PlayerConnection.currentSavedSong(): SavedSong? {
    val song = runCatching { player.currentMediaItem }.getOrNull()?.toSavedSong() ?: return null
    if (song.durationSec > 0) return song
    val ms = runCatching { player.duration }.getOrDefault(-1L)
    return if (ms > 0L && ms != androidx.media3.common.C.TIME_UNSET) song.copy(durationSec = (ms / 1000L).toInt()) else song
}

/** A tag someone fixed on this phone: only the fields they changed are set. */
data class TagOverride(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val cover: String? = null,
)

/**
 * Tag edits made on the phone, kept beside the songs and written back to the same preferences
 * file, so a fixed title, artist, album or cover survives a restart. A song is matched by its id,
 * which is the video id, so the edit follows it wherever it is shown.
 */
object TagOverrides {
    private var store: android.content.SharedPreferences? = null
    private var coverDir: java.io.File? = null
    private val flow = MutableStateFlow<Map<String, TagOverride>>(emptyMap())
    val overrides: StateFlow<Map<String, TagOverride>> = flow

    fun init(context: android.content.Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("oris-library", android.content.Context.MODE_PRIVATE)
        store = p
        flow.value = runCatching {
            val root = org.json.JSONObject(p.getString("tags", "{}"))
            root.keys().asSequence().mapNotNull { id ->
                val o = root.optJSONObject(id) ?: return@mapNotNull null
                id to TagOverride(
                    title = o.optString("title", "").takeIf { it.isNotEmpty() },
                    artist = o.optString("artist", "").takeIf { it.isNotEmpty() },
                    album = o.optString("album", "").takeIf { it.isNotEmpty() },
                    cover = o.optString("cover", "").takeIf { it.isNotEmpty() },
                )
            }.toMap()
        }.getOrDefault(emptyMap())
        coverDir = java.io.File(context.applicationContext.filesDir, "tagcovers")
        sweepCovers()
    }

    /** Cover files still named by some song's tags. */
    private fun usedCovers(): Set<String> =
        flow.value.values.mapNotNull { it.cover }.toSet()

    /** Deletes a cover file nothing points at any more; only ever inside our own cover folder. */
    private fun deleteCoverIfUnused(uri: String?) {
        if (uri.isNullOrBlank() || uri in usedCovers()) return
        runCatching {
            val path = android.net.Uri.parse(uri).path ?: return
            val file = java.io.File(path)
            if (file.parentFile?.name == "tagcovers") file.delete()
        }
    }

    /** Drops cover files left behind by a crash, a reinstall of tags or an older version. */
    fun sweepCovers() {
        val dir = coverDir ?: return
        val used = usedCovers()
        runCatching {
            dir.listFiles()?.forEach { file ->
                if (android.net.Uri.fromFile(file).toString() !in used) file.delete()
            }
        }
    }

    fun of(songId: String): TagOverride? = flow.value[songId]

    fun set(songId: String, override: TagOverride) {
        val previous = flow.value[songId]?.cover
        val next = if (override == TagOverride()) flow.value - songId else flow.value + (songId to override)
        flow.value = next
        val root = org.json.JSONObject()
        next.forEach { (id, o) ->
            root.put(id, org.json.JSONObject().apply {
                o.title?.let { put("title", it) }
                o.artist?.let { put("artist", it) }
                o.album?.let { put("album", it) }
                o.cover?.let { put("cover", it) }
            })
        }
        store?.edit()?.putString("tags", root.toString())?.apply()
        // The replaced image is ours and nothing else names it now, so it goes with the change.
        if (previous != override.cover) deleteCoverIfUnused(previous)
    }

    /** The song with its edits applied, or the song itself when nothing was changed. */
    fun apply(song: SavedSong): SavedSong = song.withTags(flow.value[song.id])
}

/** This song with [o]'s fields laid over it; a null override leaves it untouched. */
fun SavedSong.withTags(o: TagOverride?): SavedSong = if (o == null) this else copy(
    title = o.title ?: title,
    artist = o.artist ?: artist,
    album = o.album ?: album,
    thumbnail = o.cover ?: thumbnail,
)

/** Liked songs and play history, saved on the phone. */
class LibraryStore private constructor(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("oris-library", Context.MODE_PRIVATE)
    private val likedFlow = MutableStateFlow(read("liked"))
    private val historyFlow = MutableStateFlow(read("history"))
    private val logFlow = MutableStateFlow(read("playlog"))
    private val accountLikedFlow = MutableStateFlow(read("accountLiked"))
    private val accountArtistsFlow = MutableStateFlow(readArtists())
    private val accountAlbumsFlow = MutableStateFlow(readAlbums())
    private var likedSyncedAt = prefs.getLong("likedSyncAt", 0L)
    private var artistsSyncedAt = prefs.getLong("artistsSyncAt", 0L)
    private var albumsSyncedAt = prefs.getLong("albumsSyncAt", 0L)

    private val countsFlow = MutableStateFlow(readCounts())
    /** How many times each song was started on this phone. Songs played before counting began are not in here. */
    val playCounts: StateFlow<Map<String, Int>> = countsFlow
    val liked: StateFlow<List<SavedSong>> = likedFlow
    /** Likes from the signed-in account, refreshed by syncAccountLikes. Shown merged with the local likes. */
    val accountLiked: StateFlow<List<SavedSong>> = accountLikedFlow
    /** Subscribed artists from the signed-in account, refreshed by syncAccountArtists. Shown merged with the local artists. */
    val accountArtists: StateFlow<List<AccountArtist>> = accountArtistsFlow
    /** Albums saved on the signed-in account, refreshed by syncAccountAlbums. Shown merged with the local albums. */
    val accountAlbums: StateFlow<List<AccountAlbum>> = accountAlbumsFlow
    val history: StateFlow<List<SavedSong>> = historyFlow
    /** Every play with its time, newest first, repeats kept. History groups these under day headings. */
    val playLog: StateFlow<List<SavedSong>> = logFlow

    fun toggleLike(song: SavedSong) {
        val nowLiked = likedFlow.value.none { it.id == song.id }
        likedFlow.value = likedFlow.value.toggled(song.copy(addedAt = System.currentTimeMillis()))
        write("liked", likedFlow.value)
        if (nowLiked && com.orismusic.client.settings.OfflineSettings.autoSaveLiked) {
            com.orismusic.client.playback.OfflineAudio.download(app, song)
        }
    }

    /** Pulls the account's liked songs and stores them next to the local likes, at most every 10 minutes. */
    suspend fun syncAccountLikes() {
        if (!com.orismusic.client.settings.AccountSettings.signedIn) return
        val now = System.currentTimeMillis()
        if (now - likedSyncedAt < 10 * 60 * 1000L) return
        val songs = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val first = com.music.innertube.YouTube.playlist("LM").getOrThrow()
                val all = first.songs.toMutableList()
                var cont = first.songsContinuation
                var pages = 1
                while (cont != null && pages < 20) {
                    val next = com.music.innertube.YouTube.playlistContinuation(cont).getOrThrow()
                    all += next.songs
                    cont = next.continuation
                    pages++
                }
                all.map {
                    SavedSong(
                        id = it.id,
                        title = it.title,
                        artist = it.artists.joinToString(", ") { a -> a.name },
                        thumbnail = it.thumbnail,
                        durationSec = it.duration ?: 0,
                        album = it.album?.name ?: "",
                        albumId = it.album?.id,
                        addedAt = System.currentTimeMillis(),
                    )
                }
            }.getOrNull()
        } ?: return
        likedSyncedAt = now
        prefs.edit().putLong("likedSyncAt", now).apply()
        accountLikedFlow.value = songs
        write("accountLiked", songs)
    }

    /** Forget when the artist list was last pulled, so subscribing from an artist page shows up
     *  in the library at once instead of after the ten minute window. */
    fun invalidateAccountArtists() {
        artistsSyncedAt = 0L
    }

    /** Pulls the account's subscribed artists and stores them next to the local artists, at most every 10 minutes. */
    suspend fun syncAccountArtists() {
        if (!com.orismusic.client.settings.AccountSettings.signedIn) return
        val now = System.currentTimeMillis()
        if (now - artistsSyncedAt < 10 * 60 * 1000L) return
        val artists = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val first = com.music.innertube.YouTube.library("FEmusic_library_corpus_artists").getOrThrow()
                val all = first.items.filterIsInstance<com.music.innertube.models.ArtistItem>().toMutableList()
                var cont = first.continuation
                var pages = 1
                while (cont != null && pages < 20) {
                    val next = com.music.innertube.YouTube.libraryContinuation(cont).getOrThrow()
                    all += next.items.filterIsInstance<com.music.innertube.models.ArtistItem>()
                    cont = next.continuation
                    pages++
                }
                all.map { AccountArtist(id = it.id, name = it.title, thumbnail = it.thumbnail) }
            }.getOrNull()
        } ?: return
        artistsSyncedAt = now
        prefs.edit().putLong("artistsSyncAt", now).apply()
        accountArtistsFlow.value = artists
        val array = JSONArray()
        artists.forEach { a ->
            array.put(JSONObject().put("id", a.id).put("name", a.name).apply { a.thumbnail?.let { put("thumb", it) } })
        }
        prefs.edit().putString("accountArtists", array.toString()).apply()
    }

    private fun readArtists(): List<AccountArtist> = runCatching {
        val array = JSONArray(prefs.getString("accountArtists", "[]"))
        (0 until array.length()).map { i -> accountArtistFromJson(array.getJSONObject(i)) }
    }.getOrDefault(emptyList())

    /** Pulls the account's saved albums and stores them next to the local albums, at most every 10 minutes. */
    suspend fun syncAccountAlbums() {
        if (!com.orismusic.client.settings.AccountSettings.signedIn) return
        val now = System.currentTimeMillis()
        if (now - albumsSyncedAt < 10 * 60 * 1000L) return
        val albums = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val first = com.music.innertube.YouTube.library("FEmusic_liked_albums").getOrThrow()
                val all = first.items.filterIsInstance<com.music.innertube.models.AlbumItem>().toMutableList()
                var cont = first.continuation
                var pages = 1
                while (cont != null && pages < 20) {
                    val next = com.music.innertube.YouTube.libraryContinuation(cont).getOrThrow()
                    all += next.items.filterIsInstance<com.music.innertube.models.AlbumItem>()
                    cont = next.continuation
                    pages++
                }
                all.map { AccountAlbum(id = it.browseId, title = it.title, artist = it.artists?.joinToString(", ") { a -> a.name } ?: "", thumbnail = it.thumbnail) }
            }.getOrNull()
        } ?: return
        albumsSyncedAt = now
        prefs.edit().putLong("albumsSyncAt", now).apply()
        accountAlbumsFlow.value = albums
        val array = JSONArray()
        albums.forEach { a ->
            array.put(JSONObject().put("id", a.id).put("title", a.title).put("artist", a.artist).apply { a.thumbnail?.let { put("thumb", it) } })
        }
        prefs.edit().putString("accountAlbums", array.toString()).apply()
    }

    private fun readAlbums(): List<AccountAlbum> = runCatching {
        val array = JSONArray(prefs.getString("accountAlbums", "[]"))
        (0 until array.length()).map { i -> accountAlbumFromJson(array.getJSONObject(i)) }
    }.getOrDefault(emptyList())

    fun recordPlay(song: SavedSong) {
        // Every play counts, including a replay of the song already at the head of history:
        // the picker weights songs by how often he starts them, and the old head check threw
        // those repeats away. Only the history entry itself is deduped, since it is a list of
        // distinct songs with the newest first.
        countsFlow.value = countsFlow.value + (song.id to ((countsFlow.value[song.id] ?: 0) + 1))
        prefs.edit().putString("counts", JSONObject(countsFlow.value as Map<*, *>).toString()).apply()
        if (historyFlow.value.firstOrNull()?.id == song.id) return
        val stamped = song.copy(addedAt = System.currentTimeMillis())
        historyFlow.value = historyFlow.value.withPlay(stamped)
        write("history", historyFlow.value)
        logFlow.value = (listOf(stamped) + logFlow.value).take(1000)
        write("playlog", logFlow.value)
    }

    fun clearHistory() {
        historyFlow.value = emptyList()
        countsFlow.value = emptyMap()
        prefs.edit().remove("counts").apply()
        write("history", emptyList())
        logFlow.value = emptyList()
        write("playlog", emptyList())
    }

    private fun readCounts(): Map<String, Int> = runCatching {
        val o = JSONObject(prefs.getString("counts", "{}"))
        o.keys().asSequence().associateWith { o.getInt(it) }
    }.getOrDefault(emptyMap())

    private fun read(key: String): List<SavedSong> = runCatching {
        val array = JSONArray(prefs.getString(key, "[]"))
        (0 until array.length()).map { i ->
            savedSongFromJson(array.getJSONObject(i))
        }
    }.getOrDefault(emptyList())

    private fun write(key: String, songs: List<SavedSong>) {
        val array = JSONArray()
        songs.forEach { array.put(it.toJson()) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    companion object {
        @Volatile private var instance: LibraryStore? = null
        fun get(context: Context): LibraryStore =
            instance ?: synchronized(this) { instance ?: LibraryStore(context).also { instance = it } }
    }
}
