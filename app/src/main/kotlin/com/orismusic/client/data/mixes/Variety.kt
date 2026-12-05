package com.orismusic.client.data.mixes

import kotlin.math.ln
import kotlin.math.pow

/**
 * What keeps the mixes from going round in circles: how much a song the listener
 * knows is held back today, a weighted draw so every song that fits gets its
 * turn, and an arrangement that spreads artists out. Pure functions, so they are
 * easy to test apart from where the songs come from.
 */
object Variety {
    /**
     * 0..1, how much of a known song's weight it keeps today. [playsLately] is
     * plays in the last [LATELY_DAYS] days, [hoursSinceLast] the hours since it
     * last played (null: never), [servedDaysAgo] days since a mix last offered
     * it (null: never).
     */
    fun rest(playsLately: Int, hoursSinceLast: Double?, servedDaysAgo: Int?): Double {
        var keep = 1.0
        if (hoursSinceLast != null) keep *= (hoursSinceLast / 48.0).coerceIn(0.15, 1.0)
        if (playsLately > 2) keep *= 0.6.pow((playsLately - 2).coerceAtMost(4))
        if (servedDaysAgo != null) keep *= when (servedDaysAgo) {
            0 -> 0.05
            1 -> 0.2
            2 -> 0.45
            3 -> 0.7
            else -> 1.0
        }
        return keep.coerceIn(0.0, 1.0)
    }

    /**
     * [n] of [items] drawn without putting back, each in proportion to [weight].
     * [seed] makes a day's draw the same all day; [sharpness] above 1 favours
     * the heavy ones more.
     */
    fun <T> sample(items: List<T>, n: Int, seed: Long, sharpness: Double = 1.0, weight: (T) -> Double): List<T> {
        if (n <= 0 || items.isEmpty()) return emptyList()
        val rnd = java.util.Random(seed)
        return items.mapNotNull { item ->
            val w = weight(item).coerceAtLeast(0.0).pow(sharpness)
            if (w <= 0.0) null else item to ln(rnd.nextDouble().coerceAtLeast(1e-12)) / w
        }.sortedByDescending { it.second }.take(n).map { it.first }
    }

    /**
     * A mix of [size] from [known] and [fresh] (each best first): fresh songs
     * make up [freshShare] of it, spread through it; no artist more than
     * [perArtist] times; never the same artist twice running; and the known
     * songs taken in turn across their artists.
     */
    fun <T> arrange(
        known: List<T>,
        fresh: List<T>,
        size: Int,
        freshShare: Double,
        perArtist: Int,
        artistOf: (T) -> String,
    ): List<T> {
        val k = roundRobin(known, artistOf).toMutableList()
        val f = fresh.toMutableList()
        val out = ArrayList<T>(size)
        val count = HashMap<String, Int>()
        var freshTaken = 0
        fun fits(t: T, strict: Boolean): Boolean {
            val a = artistOf(t)
            if (a.isBlank()) return true
            if ((count[a] ?: 0) >= perArtist) return false
            return !strict || out.isEmpty() || artistOf(out.last()) != a
        }
        while (out.size < size && (k.isNotEmpty() || f.isNotEmpty())) {
            val wantFresh = f.isNotEmpty() && (k.isEmpty() || freshTaken < (out.size + 1) * freshShare - 0.001)
            val first = if (wantFresh) f else k
            val second = if (wantFresh) k else f
            val pick = sequenceOf(first to true, second to true, first to false, second to false)
                .firstNotNullOfOrNull { (list, strict) -> list.firstOrNull { fits(it, strict) }?.let { list to it } }
                ?: break
            val (list, item) = pick
            list.remove(item)
            if (list === f) freshTaken++
            out += item
            artistOf(item).takeIf { it.isNotBlank() }?.let { count.merge(it, 1, Int::plus) }
        }
        return out
    }

    /** [list] (best first) reordered so its artists take turns. */
    fun <T> roundRobin(list: List<T>, artistOf: (T) -> String): List<T> {
        val queues = LinkedHashMap<String, ArrayDeque<T>>()
        list.forEach { queues.getOrPut(artistOf(it).lowercase()) { ArrayDeque() }.addLast(it) }
        val out = ArrayList<T>(list.size)
        while (queues.values.any { it.isNotEmpty() }) queues.values.forEach { q -> q.removeFirstOrNull()?.let(out::add) }
        return out
    }

    /** A day's seed for [sample], different for each [salt] (a mix's id). */
    fun daySeed(day: String, salt: String): Long = (day + "|" + salt).hashCode().toLong() * 2654435761L

    const val LATELY_DAYS = 7
}
