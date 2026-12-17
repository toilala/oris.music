package com.orismusic.client.playback

import android.content.Context
import com.orismusic.client.models.MediaMetadata
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Writes the current queue to a small JSON file so a cold start (or a killed process) can bring
 * here is a plain file, no copied code.
 */
object QueueSnapshotStore {
    private const val FILE_NAME = "queue_snapshot.json"

    data class Snapshot(
        val title: String?,
        val items: List<MediaMetadata>,
        val index: Int,
        val positionMs: Long,
    )

    /** Call from the player's thread with already-read state; only the file write happens here. */
    fun save(context: Context, title: String?, items: List<MediaMetadata>, index: Int, positionMs: Long) {
        if (items.isEmpty()) return
        val root = JSONObject().apply {
            if (title != null) put("title", title)
            put("items", itemsToJson(items))
            put("index", index.coerceIn(0, items.size - 1))
            put("position", positionMs.coerceAtLeast(0L))
        }
        File(context.filesDir, FILE_NAME).writeText(root.toString())
    }

    /** The item list as JSON. The kept-queue file reads and writes the same shape, so one
     *  song description cannot drift between the live queue and the queues he kept. */
    internal fun itemsToJson(items: List<MediaMetadata>): JSONArray {
        val arr = JSONArray()
        items.forEach { meta ->
            arr.put(JSONObject().apply {
                put("id", meta.id)
                put("title", meta.title)
                put("artists", JSONArray(meta.artists.map { it.name }))
                put("duration", meta.duration)
                if (meta.thumbnailUrl != null) put("thumb", meta.thumbnailUrl)
                if (meta.album != null) {
                    put("albumId", meta.album.id)
                    put("albumTitle", meta.album.title)
                }
            })
        }
        return arr
    }

    internal fun itemsFromJson(arr: JSONArray): List<MediaMetadata> {
        val items = mutableListOf<MediaMetadata>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val names = o.optJSONArray("artists") ?: JSONArray()
            val id = o.optString("id")
            if (id.isBlank()) continue
            items += MediaMetadata(
                id = id,
                title = o.optString("title"),
                artists = (0 until names.length()).map { MediaMetadata.Artist(id = null, name = names.getString(it)) },
                duration = o.optInt("duration"),
                thumbnailUrl = if (o.has("thumb")) o.getString("thumb") else null,
                album = if (o.has("albumId")) MediaMetadata.Album(id = o.getString("albumId"), title = o.optString("albumTitle")) else null,
            )
        }
        return items
    }

    fun load(context: Context): Snapshot? = runCatching {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return null
        val root = JSONObject(file.readText())
        val items = itemsFromJson(root.getJSONArray("items"))
        if (items.isEmpty()) return null
        Snapshot(
            title = if (root.has("title")) root.getString("title") else null,
            items = items,
            index = root.optInt("index").coerceIn(0, items.size - 1),
            positionMs = root.optLong("position"),
        )
    }.getOrNull()
}
