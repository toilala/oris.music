package com.orismusic.client.playback

import android.content.Context
import org.json.JSONObject
import java.io.File

/**
 * Where the listener stopped inside a long local file.
 *
 * A song starts at 0:00 because that is what a song wants. A chapter of an audiobook does not,
 * so a local file of ten minutes or more keeps a place and picks up there the next time it is
 * opened. Music is untouched, a place near the start or near the end is dropped, and a place
 * that has not been touched for a month is forgotten.
 */
object LocalResumeStore {
    private const val FILE_NAME = "local_resume.json"
    private const val LONG_ENOUGH_MS = 10L * 60L * 1000L
    private const val KEEP_MS = 30L * 24L * 60L * 60L * 1000L
    private const val MIN_KEEP_MS = 15_000L
    private const val NEAR_END_MS = 10_000L
    private const val MAX_ENTRIES = 200

    /** True for a media store file long enough to be a chapter rather than a song. */
    fun isLongLocal(mediaId: String?, durationMs: Long): Boolean =
        mediaId != null && mediaId.startsWith("content://") && durationMs >= LONG_ENOUGH_MS

    /** The saved place in millis, or 0 when there is none worth resuming. */
    fun position(context: Context, mediaId: String): Long {
        val entry = read(context).optJSONObject(mediaId) ?: return 0L
        val at = entry.optLong("at")
        if (at > 0L && System.currentTimeMillis() - at > KEEP_MS) return 0L
        return entry.optLong("pos")
    }

    fun remember(context: Context, mediaId: String, positionMs: Long, durationMs: Long) {
        if (!isLongLocal(mediaId, durationMs)) return
        // Too near the start to matter, or near enough the end that the file counts as finished.
        if (positionMs < MIN_KEEP_MS || durationMs - positionMs < NEAR_END_MS) {
            forget(context, mediaId)
            return
        }
        val root = read(context)
        root.put(mediaId, JSONObject().put("pos", positionMs).put("at", System.currentTimeMillis()))
        trim(root)
        write(context, root)
    }

    fun forget(context: Context, mediaId: String) {
        val root = read(context)
        if (root.has(mediaId)) {
            root.remove(mediaId)
            write(context, root)
        }
    }

    private fun trim(root: JSONObject) {
        if (root.length() <= MAX_ENTRIES) return
        val oldestFirst = root.keys().asSequence()
            .sortedBy { root.optJSONObject(it)?.optLong("at") ?: 0L }
            .toList()
        oldestFirst.take(root.length() - MAX_ENTRIES).forEach { root.remove(it) }
    }

    private fun read(context: Context): JSONObject {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrElse { JSONObject() }
    }

    private fun write(context: Context, root: JSONObject) {
        runCatching { File(context.filesDir, FILE_NAME).writeText(root.toString()) }
    }
}
