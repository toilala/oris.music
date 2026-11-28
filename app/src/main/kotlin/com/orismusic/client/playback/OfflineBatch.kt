package com.orismusic.client.playback

import android.content.Context
import com.orismusic.client.library.SavedSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs a list of songs one at a time. A song counts as finished only once it has left the
 * busy set, i.e. after the owning download has torn down, whether it saved, failed or was
 * cancelled. Songs that have not started are only waiting here, so cancel clears them first
 * and then stops the one in flight; nothing further can start.
 */
class BatchRunner(
    private val scope: CoroutineScope,
    private val busy: StateFlow<Set<String>>,
    private val start: (SavedSong) -> Unit,
    private val stop: (String) -> Unit,
    private val startTimeoutMs: Long = 5_000,
) {
    private val pending = MutableStateFlow<List<SavedSong>>(emptyList())
    private val waitingFlow = MutableStateFlow<Set<String>>(emptySet())
    private var runner: Job? = null

    /** Ids that are queued and have not begun downloading. */
    val waiting: StateFlow<Set<String>> = waitingFlow

    @Synchronized
    fun enqueue(songs: List<SavedSong>) {
        pending.update { current ->
            val known = current.map { it.id }.toSet()
            current + songs.filter { it.id !in known && it.id !in busy.value }
        }
        waitingFlow.value = pending.value.map { it.id }.toSet()
        if (runner?.isActive != true) runner = scope.launch { drain() }
    }

    /** Drops every waiting song among [ids], then stops the downloads in flight among them. */
    @Synchronized
    fun cancel(ids: Collection<String>) {
        val drop = ids.toSet()
        pending.update { current -> current.filterNot { it.id in drop } }
        waitingFlow.value = pending.value.map { it.id }.toSet()
        busy.value.filter { it in drop }.forEach(stop)
    }

    private suspend fun drain() {
        while (true) {
            val next = synchronized(this) {
                val head = pending.value.firstOrNull()
                if (head != null) {
                    pending.value = pending.value.drop(1)
                    waitingFlow.value = pending.value.map { it.id }.toSet()
                }
                head
            } ?: return
            start(next)
            withTimeoutOrNull(startTimeoutMs) { busy.first { next.id in it } }
            busy.first { next.id !in it }
        }
    }
}

/** The app-wide batch over the real offline downloads. It outlives any page; a process restart drops what was waiting. */
object OfflineBatch {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    @Volatile private var appContext: Context? = null
    private val runner = BatchRunner(
        scope, OfflineAudio.inProgress,
        start = { song -> appContext?.let { OfflineAudio.download(it, song) } },
        stop = { id -> appContext?.let { OfflineAudio.cancel(it, id) } },
    )

    val waiting: StateFlow<Set<String>> get() = runner.waiting

    fun enqueue(context: Context, songs: List<SavedSong>) {
        appContext = context.applicationContext
        runner.enqueue(songs)
    }

    fun cancel(context: Context, ids: Collection<String>) {
        appContext = context.applicationContext
        runner.cancel(ids)
    }
}
