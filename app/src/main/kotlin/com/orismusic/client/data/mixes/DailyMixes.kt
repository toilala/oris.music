package com.orismusic.client.data.mixes

import android.content.Context
import com.music.innertube.YouTube
import com.music.innertube.models.Artist
import com.music.innertube.models.SongItem
import com.music.innertube.models.WatchEndpoint
import com.orismusic.client.library.DiscoveryFilterStore
import com.orismusic.client.library.LibraryStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * The daily mixes: a few song lists built once a day from what the listener
 * plays, mixed with new songs gathered from radios and related tracks. Kept in
 * preferences so the day survives restarts; rebuilt the first time a new day
 * asks, or when [refresh] is called.
 */
object DailyMixes {
    private const val PREFS = "oris-mixes"

    data class DailyMix(val id: String, val title: String, val songs: List<SongItem>)

    private val mixesFlow = MutableStateFlow<List<DailyMix>>(emptyList())
    val mixes: StateFlow<List<DailyMix>> = mixesFlow

    private val building = Mutex()
    @Volatile private var builtDay: String? = null

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    /** The day's mixes, building them if the cached ones are from another day. */
    suspend fun get(context: Context): List<DailyMix> = withContext(Dispatchers.IO) {
        val day = today()
        if (builtDay == day && mixesFlow.value.isNotEmpty()) return@withContext mixesFlow.value
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("day", null) == day) {
            val restored = restore(prefs)
            if (restored.isNotEmpty()) {
                builtDay = day
                mixesFlow.value = restored
                return@withContext restored
            }
        }
        building.withLock {
            // Another caller may have finished while we waited.
            if (builtDay == today() && mixesFlow.value.isNotEmpty()) return@withLock mixesFlow.value
            val built = runCatching { build(context) }
                .onFailure { Timber.w(it, "Daily mixes build failed") }
                .getOrDefault(emptyList())
            if (built.isNotEmpty()) {
                builtDay = today()
                mixesFlow.value = built
                persist(context, built)
            }
            mixesFlow.value
        }
    }

    /** Rebuild now, even if today already has mixes (day rollover, taste moved). */
    suspend fun refresh(context: Context) {
        builtDay = null
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove("day").apply()
        get(context)
    }

    private suspend fun build(context: Context): List<DailyMix> {
        val app = context.applicationContext
        val library = LibraryStore.get(app)
        val filters = DiscoveryFilterStore.get(app).filters.value
        val now = System.currentTimeMillis()
        val day = today()

        val playLog = library.playLog.value
        val counts = library.playCounts.value
        val liked = library.liked.value
        val byId = LinkedHashMap<String, com.orismusic.client.library.SavedSong>()
        (library.history.value + liked + playLog).forEach { byId.putIfAbsent(it.id, it) }
        val latelyCutoff = now - Variety.LATELY_DAYS * 24L * 3600_000L
        val playsLately = HashMap<String, Int>()
        val lastPlayed = HashMap<String, Long>()
        playLog.forEach { s ->
            if (s.addedAt >= latelyCutoff) playsLately.merge(s.id, 1, Int::plus)
            lastPlayed.merge(s.id, s.addedAt, ::maxOf)
        }
        val served = servedDaysAgo(app, day)
        val weightOf = { id: String ->
            val base = (counts[id] ?: 1).toDouble() * (if (liked.any { it.id == id }) 1.5 else 1.0)
            base * Variety.rest(
                playsLately = playsLately[id] ?: 0,
                hoursSinceLast = lastPlayed[id]?.let { (now - it) / 3600_000.0 },
                servedDaysAgo = served[id],
            )
        }
        val familiar = byId.keys
            .map { MixMaker.Known(it, weightOf(it)) }
            .filter { it.weight > 0.0 && !filters.blocks(it.id, listOfNotNull(byId[it.id]?.artist)) }
            .sortedByDescending { it.weight }
        if (familiar.size < 12) return emptyList() // not enough listening yet
        val artistWeights = HashMap<String, Double>()
        familiar.forEach { k ->
            byId[k.id]?.artist?.takeIf { it.isNotBlank() }?.let {
                artistWeights.merge(it.lowercase(), k.weight, Double::plus)
            }
        }
        val latelyPlayedIds = playLog.filter { it.addedAt >= now - 90L * 24 * 3600_000L }
            .map { it.id }.toHashSet()

        // id -> SongItem for everything the sources surface, so the UI can show them.
        val items = LinkedHashMap<String, SongItem>()
        val itemArtist = HashMap<String, String>()
        byId.forEach { (id, s) ->
            items[id] = SongItem(
                id = id, title = s.title,
                artists = listOf(Artist(s.artist, null)),
                thumbnail = s.thumbnail.orEmpty(),
            )
            itemArtist[id] = s.artist
        }

        val nextCache = HashMap<String, com.music.innertube.pages.NextResult?>()
        suspend fun nextFor(seed: String): com.music.innertube.pages.NextResult? =
            if (nextCache.containsKey(seed)) nextCache[seed]
            else runCatching { YouTube.next(WatchEndpoint(videoId = seed)).getOrThrow() }
                .onFailure { Timber.w(it, "radio fetch failed for $seed") }
                .getOrNull().also { nextCache[seed] = it }

        fun register(list: List<SongItem>) = list.forEach { item ->
            items.putIfAbsent(item.id, item)
            itemArtist.putIfAbsent(item.id, item.artists.firstOrNull()?.name.orEmpty())
        }

        val sources = object : MixMaker.Sources {
            override suspend fun related(songId: String): List<Pair<String, Double>> {
                val endpoint = nextFor(songId)?.relatedEndpoint ?: return emptyList()
                val page = runCatching { YouTube.related(endpoint).getOrThrow() }
                    .onFailure { Timber.w(it, "related fetch failed for $songId") }
                    .getOrNull() ?: return emptyList()
                register(page.songs)
                return page.songs.take(20).mapIndexed { i, s -> s.id to (20 - i) / 20.0 }
            }
            override suspend fun radio(songId: String): List<Pair<String, Double>> {
                val songs = nextFor(songId)?.items.orEmpty()
                register(songs)
                return songs.take(20).mapIndexed { i, s -> s.id to (20 - i) / 20.0 }
            }
            override suspend fun artistTop(artist: String): List<Pair<String, Double>> = emptyList()
        }

        val taste = MixMaker.Taste(
            familiar = familiar,
            artistWeights = artistWeights,
            latelyPlayedIds = latelyPlayedIds,
        )
        val built = MixMaker.build(
            day = day, taste = taste, sources = sources,
            servedBefore = served,
            artistOf = { itemArtist[it].orEmpty() },
        )
        return built.map { mix ->
            DailyMix(mix.id, mix.title, mix.songIds.mapNotNull { items[it] })
        }
    }

    private fun persist(context: Context, mixes: List<DailyMix>) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val day = today()
        val arr = JSONArray()
        mixes.forEach { mix ->
            val m = JSONObject().put("id", mix.id).put("title", mix.title)
            val songs = JSONArray()
            mix.songs.forEach { s ->
                songs.put(JSONObject()
                    .put("id", s.id).put("title", s.title)
                    .put("artist", s.artists.firstOrNull()?.name.orEmpty())
                    .put("thumbnail", s.thumbnail))
            }
            m.put("songs", songs)
            arr.put(m)
        }
        val servedNow = JSONObject(prefs.getString("served", "{}") ?: "{}")
        mixes.forEach { mix -> mix.songs.forEach { servedNow.put(it.id, day) } }
        prefs.edit()
            .putString("day", day)
            .putString("mixes", arr.toString())
            .putString("served", servedNow.toString())
            .apply()
    }

    private fun restore(prefs: android.content.SharedPreferences): List<DailyMix> = runCatching {
        val arr = JSONArray(prefs.getString("mixes", "[]") ?: "[]")
        (0 until arr.length()).map { i ->
            val m = arr.getJSONObject(i)
            val songs = m.getJSONArray("songs")
            DailyMix(
                id = m.getString("id"),
                title = m.getString("title"),
                songs = (0 until songs.length()).map { j ->
                    val s = songs.getJSONObject(j)
                    SongItem(
                        id = s.getString("id"),
                        title = s.getString("title"),
                        artists = listOf(Artist(s.optString("artist"), null)),
                        thumbnail = s.optString("thumbnail"),
                    )
                },
            )
        }.filter { it.songs.isNotEmpty() }
    }.getOrDefault(emptyList())

    private fun servedDaysAgo(context: Context, today: String): Map<String, Int> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("served", "{}") ?: "{}"
        return runCatching {
            val json = JSONObject(raw)
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val todayMs = fmt.parse(today)?.time ?: return emptyMap()
            buildMap {
                json.keys().forEach { key ->
                    val servedMs = fmt.parse(json.getString(key))?.time ?: return@forEach
                    put(key, ((todayMs - servedMs) / (24 * 3600_000L)).toInt())
                }
            }
        }.getOrDefault(emptyMap())
    }
}
