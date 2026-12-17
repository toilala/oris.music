package com.orismusic.client.playback

import android.content.Context
import com.orismusic.client.models.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Queues he asked to keep, with the song each was on and how far into it he was.
 *
 * The live queue keeps its own snapshot file and its persistent-queue setting untouched, so
 * resume on a cold start behaves exactly as before. This is a second file beside it holding a
 * list, which is what makes more than one queue possible: the live one keeps playing, and the
 * kept ones wait here until he switches back to one.
 */
object KeptQueueStore {
    private const val FILE_NAME = "kept_queues.json"
    private const val MAX_KEPT = 12

    data class Entry(
        val key: String,
        val name: String,
        val items: List<MediaMetadata>,
        val index: Int,
        val positionMs: Long,
        val savedAt: Long,
    )

    fun list(context: Context): List<Entry> = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        val arr = JSONArray(file.readText())
        (0 until arr.length()).mapNotNull { i -> entryOf(arr.optJSONObject(i)) }
    }.getOrElse { emptyList() }

    fun get(context: Context, key: String): Entry? = list(context).firstOrNull { it.key == key }

    /**
     * Keeps [items] under [name]. Keeping the same name again replaces that entry, so a queue he
     * keeps twice does not fill the list with near copies of itself. Nothing about playback is
     * touched here: the caller reads the player and hands the state over.
     */
    fun keep(context: Context, name: String, items: List<MediaMetadata>, index: Int, positionMs: Long): Entry? {
        if (items.isEmpty()) return null
        val cleanName = name.trim().ifBlank { "Queue" }
        val entry = Entry(
            key = "kept-" + cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-'),
            name = cleanName,
            items = items,
            index = index.coerceIn(0, items.size - 1),
            positionMs = positionMs.coerceAtLeast(0L),
            savedAt = System.currentTimeMillis(),
        )
        val others = list(context).filterNot { it.key == entry.key }
        write(context, (listOf(entry) + others).take(MAX_KEPT))
        return entry
    }

    fun remove(context: Context, key: String) {
        write(context, list(context).filterNot { it.key == key })
    }

    private fun entryOf(o: JSONObject?): Entry? {
        o ?: return null
        val items = QueueSnapshotStore.itemsFromJson(o.optJSONArray("items") ?: return null)
        if (items.isEmpty()) return null
        val key = o.optString("key")
        if (key.isBlank()) return null
        return Entry(
            key = key,
            name = o.optString("name").ifBlank { "Queue" },
            items = items,
            index = o.optInt("index").coerceIn(0, items.size - 1),
            positionMs = o.optLong("position").coerceAtLeast(0L),
            savedAt = o.optLong("savedAt"),
        )
    }

    private fun write(context: Context, entries: List<Entry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(JSONObject().apply {
                put("key", e.key)
                put("name", e.name)
                put("items", QueueSnapshotStore.itemsToJson(e.items))
                put("index", e.index)
                put("position", e.positionMs)
                put("savedAt", e.savedAt)
            })
        }
        runCatching { File(context.filesDir, FILE_NAME).writeText(arr.toString()) }
    }
}
