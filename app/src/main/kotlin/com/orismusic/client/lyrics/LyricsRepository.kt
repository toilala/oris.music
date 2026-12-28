package com.orismusic.client.lyrics

import com.music.innertube.YouTube
import com.music.innertube.models.WatchEndpoint
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.io.IOException

private class LyricsHttpFailure(val status: Int) : IOException("Lyrics source returned $status")

/** Bounded, independently written adapters. No copied keys or client impersonation. */
object LyricsRepository {
    private val cache = ConcurrentHashMap<String, LyricsDocument>()
    private val http = OkHttpClient.Builder().connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS).callTimeout(8, TimeUnit.SECONDS).build()
    private fun encode(value: String) = URLEncoder.encode(value, "UTF-8")

    private suspend fun get(url: String): String = suspendCancellableCoroutine { continuation ->
        val call = http.newCall(Request.Builder().url(url)
            .header("User-Agent", "OrisMusic (+https://github.com/toilala/oris.music)").build())
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, error: IOException) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
            override fun onResponse(call: Call, response: Response) {
                try {
                    val text = response.use {
                        if (!it.isSuccessful) throw LyricsHttpFailure(it.code)
                        val body = it.body ?: error("Empty lyrics response")
                        check(body.contentLength() <= 2_000_000) { "Lyrics response too large" }
                        body.source().let { input ->
                            input.request(2_000_001)
                            check(input.buffer.size <= 2_000_000) { "Lyrics response too large" }
                            input.buffer.readUtf8()
                        }.also { value ->
                            check(value.length <= 2_000_000) { "Lyrics response too large" }
                        }
                    }
                    if (continuation.isActive) continuation.resume(text)
                } catch (error: Exception) {
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
            }
        })
    }

    private val failedUntil = ConcurrentHashMap<String, Long>()

    /** Debug builds put fixed documents here to exercise the lyrics layout without a network. */
    val fixtures = ConcurrentHashMap<String, LyricsDocument>()

    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
    private val inflight = ConcurrentHashMap<String, kotlinx.coroutines.Deferred<LyricsDocument?>>()
    private val errors = ConcurrentHashMap<String, Boolean>()
    private val upgradeEvents = kotlinx.coroutines.flow.MutableSharedFlow<Pair<String, LyricsDocument>>(extraBufferCapacity = 16)

    /** Timed lyrics that arrived after a plain-text answer was already on screen, keyed the same way. */
    val upgrades: kotlinx.coroutines.flow.Flow<Pair<String, LyricsDocument>> = upgradeEvents

    @Volatile private var cacheDir: java.io.File? = null

    /** Persistent cache, so a cold start is not a cold lookup. */
    fun init(context: android.content.Context) {
        if (cacheDir != null) return
        cacheDir = java.io.File(context.applicationContext.filesDir, "lyrics").apply { runCatching { mkdirs() } }
    }

    /** One identity per track, source and source list, so a prefetch and the panel share one entry. */
    fun keyOf(id: String, source: String, options: LyricsOptions): String {
        val choices = options.enabled().filter { source == "automatic" || it.id == source }
        return "$id|$source|${choices.map { it.id }}"
    }

    /** The song's caption track translated into [language] by youtube, or null when it has none. */
    suspend fun translated(id: String, language: String): List<com.music.innertube.CaptionCue>? =
        com.music.innertube.YouTube.translatedCaptions(id, language).getOrNull()?.takeIf { it.isNotEmpty() }

    /** True when the last lookup for this key failed on the network rather than finding nothing. */
    fun failed(key: String): Boolean = errors[key] == true

    /** Already-fetched lyrics for this exact request, so the screen can show them with no wait. */
    fun cached(id: String, title: String, artist: String, album: String, durationSeconds: Int,
        source: String, options: LyricsOptions): LyricsDocument? {
        val key = keyOf(id, source, options)
        return fixtures[id] ?: cache[key] ?: readDisk(key)?.also { cache[key] = it }
    }

    suspend fun load(id: String, title: String, artist: String, album: String, durationSeconds: Int,
        source: String, options: LyricsOptions = restoreLyricsOptions(emptyList(), null)): LyricsDocument? {
        android.util.Log.d("OrisLyrics", "Lookup artistPresent=${artist.isNotBlank()} duration=$durationSeconds source=$source")
        val choices = options.enabled().filter { source == "automatic" || it.id == source }
        val key = keyOf(id, source, options)
        fixtures[id]?.let { return it }
        cache[key]?.let { return it }
        readDisk(key)?.let { android.util.Log.d("OrisLyrics", "stored lyrics for $id"); cache[key] = it; return it }
        val job = scope.async(start = kotlinx.coroutines.CoroutineStart.LAZY) {
            gather(key, id, title, artist, album, durationSeconds, source, choices)
        }
        val shared = inflight.putIfAbsent(key, job) ?: job.also { it.start() }
        android.util.Log.d("OrisLyrics", if (shared === job) "lookup start $id" else "lookup joined $id")
        return try {
            shared.await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("OrisLyrics", "lookup failed: ${error.javaClass.simpleName}: ${error.message}")
            null
        } finally {
            inflight.remove(key, shared)
        }
    }

    /**
     * Every enabled source is asked at once under one overall budget. The first useful answer
     * wins, plain text included, so a song with no timed lyrics stops here instead of walking
     * the whole list one provider at a time. A timed answer that lands later is published as an
     * upgrade for the panel that is already showing the plain one.
     */
    private suspend fun gather(key: String, id: String, title: String, artist: String, album: String,
        durationSeconds: Int, source: String, choices: List<LyricsSource>): LyricsDocument? = kotlinx.coroutines.coroutineScope {
        if (choices.isEmpty()) return@coroutineScope null
        errors.remove(key)
        val budget = 6_000L
        val failedCount = java.util.concurrent.atomic.AtomicInteger()
        val results = kotlinx.coroutines.channels.Channel<LyricsDocument>(kotlinx.coroutines.channels.Channel.UNLIMITED)
        val asked = java.util.concurrent.atomic.AtomicInteger()
        choices.forEach { choice ->
            if (source == "automatic" && (failedUntil[choice.id] ?: 0) > System.currentTimeMillis()) return@forEach
            asked.incrementAndGet()
            launch {
                val lines = try {
                    withTimeoutOrNull(budget) { linesFor(choice, id, title, artist, album, durationSeconds) }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    android.util.Log.w("OrisLyrics", "${choice.id}: ${error.javaClass.simpleName}: ${error.message}")
                    // Only an explicit rate limit puts a provider on a short break.
                    if (error is LyricsHttpFailure && error.status == 429) failedUntil[choice.id] = System.currentTimeMillis() + 45_000
                    failedCount.incrementAndGet()
                    null
                }
                android.util.Log.d("OrisLyrics", "${choice.id}: lines=${lines?.count { it.text.isNotBlank() } ?: 0}")
                val useful = lines?.takeIf { rows -> rows.any { it.text.isNotBlank() } } ?: return@launch
                results.send(LyricsDocument(choice.name, useful, listOf(LyricCredit("Lyrics from ${choice.name}", choice.website))))
            }
        }
        val total = asked.get()
        if (total == 0) return@coroutineScope null
        val deadline = System.currentTimeMillis() + budget
        var plain: LyricsDocument? = null
        var seen = 0
        while (seen < total) {
            val left = deadline - System.currentTimeMillis()
            if (left <= 0) break
            val document = withTimeoutOrNull(left) { results.receive() } ?: break
            seen++
            if (document.timed) {
                remember(key, document)
                if (plain != null) upgradeEvents.tryEmit(key to document)
                return@coroutineScope document
            }
            if (plain == null) {
                plain = document
                remember(key, document)
                if (source != "automatic") return@coroutineScope document
            }
        }
        if (plain == null && failedCount.get() >= total) errors[key] = true
        plain
    }

    private suspend fun linesFor(choice: LyricsSource, id: String, title: String, artist: String, album: String, durationSeconds: Int): List<LyricLine> {
        return when (choice.id) {
            "lrclib" -> catalog(title, artist, album, durationSeconds)
            "better", "kugou" -> {
                val path = if (choice.id == "better") "getLyrics" else "kugou/getLyrics"
                val query = "s=${encode(title)}&a=${encode(artist)}&al=${encode(album)}&d=${durationSeconds.coerceAtLeast(0)}"
                val payload = JSONObject(get("https://lyrics-api.boidu.dev/$path?$query"))
                if (choice.id == "better") {
                    val ttml = payload.optString("ttml")
                    if (ttml.isNotBlank()) readTtml(ttml) else emptyList()
                } else {
                    readLrc(payload.optString("lyrics"))
                }
            }
            "youly" -> ExtraLyricsSources.youly(title, artist, album, durationSeconds, ::get)?.lines ?: emptyList()
            "pax" -> ExtraLyricsSources.pax(title, artist, album, durationSeconds, ::get)?.lines ?: emptyList()
            "unison" -> ExtraLyricsSources.unison(id, title, artist, durationSeconds, ::get)?.lines ?: emptyList()
            "youtube_subtitles" -> {
                val transcript = YouTube.transcript(id).getOrNull()
                if (transcript != null) readLrc(transcript) else emptyList()
            }
            "youtube_music" -> {
                val endpoint = YouTube.next(WatchEndpoint(videoId = id)).getOrNull()?.lyricsEndpoint
                val lyrics = if (endpoint != null) YouTube.lyrics(endpoint).getOrNull() else null
                if (lyrics != null) readLrc(lyrics) else emptyList()
            }
            else -> emptyList()
        }
    }

    private fun diskFile(key: String): java.io.File? {
        val dir = cacheDir ?: return null
        val digest = java.security.MessageDigest.getInstance("MD5").digest(key.toByteArray())
        return java.io.File(dir, digest.joinToString("") { "%02x".format(it) } + ".json")
    }

    private fun readDisk(key: String): LyricsDocument? {
        val file = diskFile(key) ?: return null
        if (!file.isFile) return null
        return runCatching {
            val json = JSONObject(file.readText())
            if (json.optString("key") != key) return@runCatching null
            val lineArray = json.getJSONArray("lines")
            val lines = (0 until lineArray.length()).map { index ->
                val row = lineArray.getJSONObject(index)
                val wordArray = row.optJSONArray("words")
                val words = wordArray?.let { array ->
                    (0 until array.length()).map { w ->
                        val word = array.getJSONObject(w)
                        LyricWord(word.getLong("s"), word.getString("t"))
                    }
                }
                LyricLine(
                    if (row.isNull("t")) null else row.getLong("t"),
                    row.getString("x"),
                    words,
                    if (row.isNull("a")) null else row.getString("a"),
                    row.optBoolean("bg"),
                )
            }
            if (lines.none { it.text.isNotBlank() }) return@runCatching null
            val creditArray = json.optJSONArray("credits")
            val credits = creditArray?.let { array ->
                (0 until array.length()).map { c ->
                    val credit = array.getJSONObject(c)
                    LyricCredit(credit.getString("l"), credit.getString("u"))
                }
            }.orEmpty()
            LyricsDocument(json.getString("source"), lines, credits)
        }.getOrNull()
    }

    private fun writeDisk(key: String, document: LyricsDocument) {
        val file = diskFile(key) ?: return
        runCatching {
            val lines = JSONArray()
            document.lines.forEach { line ->
                val row = JSONObject()
                if (line.timeMs != null) row.put("t", line.timeMs) else row.put("t", JSONObject.NULL)
                row.put("x", line.text)
                if (line.agent != null) row.put("a", line.agent)
                if (line.isBackground) row.put("bg", true)
                line.words?.let { words ->
                    val array = JSONArray()
                    words.forEach { word -> array.put(JSONObject().put("s", word.startMs).put("t", word.text)) }
                    row.put("words", array)
                }
                lines.put(row)
            }
            val credits = JSONArray()
            document.credits.forEach { credit -> credits.put(JSONObject().put("l", credit.label).put("u", credit.url)) }
            file.writeText(JSONObject().put("key", key).put("source", document.source).put("lines", lines).put("credits", credits).toString())
        }
    }

    private fun remember(key: String, document: LyricsDocument): LyricsDocument {
        if (cache.size >= 30) cache.clear()
        cache[key] = document
        writeDisk(key, document)
        return document
    }

    private val noiseInBrackets = Regex("\\s*[\\(\\[][^\\)\\]]*(feat|ft\\.|remaster|official|video|lyric|audio|live|version|edit)[^\\)\\]]*[\\)\\]]", RegexOption.IGNORE_CASE)
    private val noiseAfterDash = Regex("\\s+-\\s+(remaster(ed)?|\\d{4}|single version|radio edit|live).*$", RegexOption.IGNORE_CASE)
    private val artistSplit = Regex("\\s*(,|&|;)\\s*|\\s+(feat\\.?|ft\\.?|x|and)\\s+", RegexOption.IGNORE_CASE)

    /** The song name without the tags services add: remaster years, feat. credits, video labels. */
    private fun plainTitle(title: String) = title.replace(noiseInBrackets, "").replace(noiseAfterDash, "").trim().ifBlank { title }

    /** The main artist: no "- Topic" channel suffix, and only the first of a list. */
    private fun mainArtist(artist: String) =
        artist.replace(Regex("\\s*-\\s*Topic$", RegexOption.IGNORE_CASE), "").split(artistSplit).first().trim()

    private suspend fun catalog(title: String, artist: String, album: String, duration: Int): List<LyricLine> {
        // Exact names first, then the same song with its tags and extra artists dropped, then a loose search.
        val tries = listOf(title to artist, plainTitle(title) to mainArtist(artist), plainTitle(title) to "").distinct()
        var first = true
        for ((name, by) in tries) {
            if (name.isBlank()) continue
            val query = if (by.isBlank()) "q=${encode(name + " " + mainArtist(artist))}" else "track_name=${encode(name)}&artist_name=${encode(by)}"
            val found = try {
                val url = "https://lrclib.net/api/search?$query"
                val response = JSONArray(try { get(url) } catch (e: java.io.IOException) { get(url) })
                val entries = (0 until response.length()).map { response.getJSONObject(it) }.map {
                    LyricsCandidate(it.optString("trackName"), it.optString("artistName"), it.optString("albumName"),
                        it.optDouble("duration", 0.0), it.optString("syncedLyrics").validText(), it.optString("plainLyrics").validText(),
                        it.optString("lyricsfile").validText(), it.optBoolean("hasWordSync"))
                }
                val wanted = by.ifBlank { mainArtist(artist) }
                chooseLyricsCandidate(entries, name, wanted, album, duration)
                    ?: chooseLyricsCandidate(entries.map { it.copy(artist = mainArtist(it.artist)) }, name, wanted, album, duration)
            } catch (cancelled: CancellationException) { throw cancelled }
            catch (error: Exception) { if (first) throw error else null }
            first = false
            if (found != null) {
                // LRCLIB's lyricsfile carries word-by-word timings for karaoke; fall back to the LRC text.
                if (found.lyricsfile.isNotBlank()) {
                    val wordSynced = readLyricsfile(found.lyricsfile)
                    if (wordSynced.any { !it.words.isNullOrEmpty() }) return wordSynced
                }
                return readLrc(found.synced.ifBlank { found.plain })
            }
        }
        return emptyList()
    }
    private fun String.validText() = takeUnless { it == "null" }.orEmpty()
}
