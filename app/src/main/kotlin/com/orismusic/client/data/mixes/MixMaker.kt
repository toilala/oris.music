package com.orismusic.client.data.mixes

/**
 * Builds the daily mixes from two pools: songs the listener already knows
 * (weighed down by how much they were heard lately) and new songs gathered from
 * related tracks, radios and the top songs of the artists they play. Familiar
 * songs are drawn by weighted chance so the mix changes every day instead of
 * repeating the same favourites.
 */
object MixMaker {

    /** How much one known song carries its past plays into a mix. */
    data class Known(val id: String, val weight: Double)

    /** A song that may be new to the listener, gathered from a source. */
    data class Fresh(val id: String, val score: Double)

    data class Mix(val id: String, val title: String, val songIds: List<String>)

    data class Taste(
        val familiar: List<Known>, // best first, rest already applied
        val artistWeights: Map<String, Double>, // lowercased artist name -> weight
        val latelyPlayedIds: Set<String>,
    )

    interface Sources {
        /** Song ids related to this one. */
        suspend fun related(songId: String): List<Pair<String, Double>>
        /** Song ids from the radio seeded on this one. */
        suspend fun radio(songId: String): List<Pair<String, Double>>
        /** Top song ids for an artist. */
        suspend fun artistTop(artist: String): List<Pair<String, Double>>
    }

    /**
     * Builds [count] mixes of [size] songs for [day] (yyyy-MM-dd).
     * [freshShare] of each mix is new music, the rest familiar.
     */
    suspend fun build(
        day: String,
        taste: Taste,
        sources: Sources,
        count: Int = 3,
        size: Int = 25,
        freshShare: Double = 0.35,
        servedBefore: Map<String, Int> = emptyMap(), // song id -> days since last served
        artistOf: (String) -> String = { "" }, // song id -> artist name, for spreading artists
    ): List<Mix> {
        if (taste.familiar.isEmpty()) return emptyList()
        val seedArtists = taste.artistWeights.entries
            .sortedByDescending { it.value }.take(8).map { it.key }
        val freshPool = LinkedHashMap<String, Fresh>()
        for (artist in seedArtists) {
            runCatching { sources.artistTop(artist) }.getOrDefault(emptyList())
                .forEach { (id, s) -> freshPool.merge(id, Fresh(id, s * 0.6)) { a, b -> a.copy(score = a.score + b.score) } }
        }
        val seedSongs = taste.familiar.take(12).map { it.id }
        for (id in seedSongs) {
            runCatching { sources.related(id) }.getOrDefault(emptyList()).take(15)
                .forEach { (sid, s) -> freshPool.merge(sid, Fresh(sid, s)) { a, b -> a.copy(score = a.score + b.score) } }
            runCatching { sources.radio(id) }.getOrDefault(emptyList()).take(15)
                .forEach { (sid, s) -> freshPool.merge(sid, Fresh(sid, s * 0.8)) { a, b -> a.copy(score = a.score + b.score) } }
        }
        val knownIds = taste.familiar.map { it.id }.toHashSet()
        val fresh = freshPool.values
            .filter { it.id !in knownIds && it.id !in taste.latelyPlayedIds }
            .sortedByDescending { it.score }
        if (fresh.isEmpty() && taste.familiar.size < size) return emptyList()

        val mixes = ArrayList<Mix>(count)
        val served = HashSet<String>()
        for (m in 0 until count) {
            val salt = "mix-$m"
            val known = Variety.sample(
                items = taste.familiar,
                n = (size * (1.0 - freshShare)).toInt() + 4,
                seed = Variety.daySeed(day, salt),
                weight = { it.weight * restBoost(it.id, servedBefore) },
            ).filter { it.id !in served }.map { it.id }
            val freshPicks = Variety.sample(
                items = fresh.filter { it.id !in served },
                n = (size * freshShare).toInt() + 3,
                seed = Variety.daySeed(day, "$salt-fresh"),
                weight = { it.score },
            ).map { it.id }
            val ids = Variety.arrange(
                known = known, fresh = freshPicks, size = size,
                freshShare = freshShare, perArtist = 3, artistOf = artistOf,
            )
            if (ids.size < size / 2) continue
            served += ids
            mixes += Mix(id = salt, title = mixTitle(m), songIds = ids)
        }
        return mixes
    }

    private fun restBoost(id: String, servedBefore: Map<String, Int>): Double =
        servedBefore[id]?.let { if (it <= 1) 0.2 else 1.0 } ?: 1.0

    private fun mixTitle(index: Int): String = when (index) {
        0 -> "Daily mix 1"
        1 -> "Daily mix 2"
        2 -> "Daily mix 3"
        else -> "Daily mix ${index + 1}"
    }
}
