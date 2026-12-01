/*
 * Ported from the Metrolist project (GPL-3.0).
 * Origin: shared/src/commonMain/kotlin/com/metrolist/shared/scrobble/PendingScrobbleStore.kt
 * (Room persistence replaced with an atomic JSON file; provider field dropped, ListenBrainz only)
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.orismusic.client.scrobble

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class PendingScrobble(
    val id: String,
    val account: String,
    val track: String,
    val artist: String,
    val album: String? = null,
    val duration: Long? = null,
    val timestamp: Long,
    val attemptCount: Int = 0,
    val nextAttemptAtMs: Long = 0L,
)

object PendingScrobbleStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val revision = MutableStateFlow(0L)
    internal val changes = revision.asStateFlow()
    private val mutex = Mutex()

    @Volatile private var file: File? = null

    fun init(file: File) {
        this.file = file
    }

    private fun requireFile(): File = file ?: error("PendingScrobbleStore.init() was not called")

    private fun readAll(): List<PendingScrobble> {
        val f = requireFile()
        if (!f.exists()) return emptyList()
        val raw = runCatching { f.readText() }.getOrNull().orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<PendingScrobble>>(raw) }.getOrElse { emptyList() }
    }

    private fun writeAll(entries: List<PendingScrobble>) {
        val f = requireFile()
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        tmp.writeText(json.encodeToString(entries))
        if (!tmp.renameTo(f)) {
            f.writeText(tmp.readText())
            tmp.delete()
        }
    }

    suspend fun all(): List<PendingScrobble> = mutex.withLock { withContext(Dispatchers.IO) { readAll() } }

    suspend fun get(id: String): PendingScrobble? = mutex.withLock { withContext(Dispatchers.IO) { readAll().firstOrNull { it.id == id } } }

    suspend fun upsert(scrobble: PendingScrobble) = upsert(listOf(scrobble))

    suspend fun upsert(scrobbles: List<PendingScrobble>) =
        mutex.withLock {
            if (scrobbles.isEmpty()) return@withLock
            withContext(Dispatchers.IO) {
                val entries = readAll().filterNot { old -> scrobbles.any { it.id == old.id } } + scrobbles
                writeAll(entries)
            }
            revision.update { it + 1L }
        }

    internal suspend fun replaceIfUnchanged(
        previous: PendingScrobble,
        updated: PendingScrobble,
    ) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val entries = readAll()
            if (entries.firstOrNull { it.id == previous.id } != previous) return@withContext
            writeAll(entries.map { if (it.id == previous.id) updated else it })
            revision.update { it + 1L }
        }
    }

    suspend fun remove(id: String) =
        mutex.withLock {
            withContext(Dispatchers.IO) { writeAll(readAll().filterNot { it.id == id }) }
            revision.update { it + 1L }
        }

    suspend fun clear() =
        mutex.withLock {
            withContext(Dispatchers.IO) { writeAll(emptyList()) }
            revision.update { it + 1L }
        }
}
