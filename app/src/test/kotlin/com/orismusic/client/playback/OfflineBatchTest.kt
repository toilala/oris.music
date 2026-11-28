package com.orismusic.client.playback

import com.orismusic.client.library.SavedSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.delay
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineBatchTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val busy = MutableStateFlow<Set<String>>(emptySet())
    private val started = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val stopped = java.util.Collections.synchronizedList(mutableListOf<String>())
    private val runner = BatchRunner(scope, busy,
        start = { s -> started += s.id; busy.value = busy.value + s.id },
        stop = { id -> stopped += id; busy.value = busy.value - id })

    @After fun tearDown() = scope.cancel()

    private fun song(id: String) = SavedSong(id, "t$id", "a", null)
    private fun until(what: () -> Boolean) = runBlocking { withTimeout(3_000) { while (!what()) delay(10) } }
    private fun settle() = runBlocking { delay(150) }

    @Test fun `songs start one at a time and the next waits for the owning download to end`() {
        runner.enqueue(listOf(song("a"), song("b"), song("c")))
        until { started == listOf("a") }
        settle()
        assertEquals(listOf("a"), started.toList())
        assertEquals(setOf("b", "c"), runner.waiting.value)
        busy.value = busy.value - "a"
        until { started == listOf("a", "b") }
        settle()
        assertEquals(listOf("a", "b"), started.toList())
        assertEquals(setOf("c"), runner.waiting.value)
    }

    @Test fun `cancel with one active and two waiting starts nothing further`() {
        runner.enqueue(listOf(song("a"), song("b"), song("c")))
        until { started == listOf("a") }
        runner.cancel(listOf("a", "b", "c"))
        assertEquals(emptySet<String>(), runner.waiting.value)
        assertEquals(listOf("a"), stopped.toList())
        settle(); settle()
        assertEquals(listOf("a"), started.toList())
        assertTrue(busy.value.isEmpty())
    }

    @Test fun `cancel leaves songs outside the page alone`() {
        runner.enqueue(listOf(song("a"), song("b"), song("x")))
        until { started == listOf("a") }
        runner.cancel(listOf("a", "b"))
        until { started == listOf("a", "x") }
        assertFalse("b" in started)
    }

    @Test fun `a song already busy or already waiting is not queued twice`() {
        busy.value = setOf("a")
        runner.enqueue(listOf(song("a"), song("b"), song("b")))
        until { started == listOf("b") }
        settle()
        assertEquals(listOf("b"), started.toList())
    }

    @Test fun `a download that fails and leaves the busy set lets the next one run`() {
        runner.enqueue(listOf(song("a"), song("b")))
        until { started == listOf("a") }
        busy.value = emptySet()
        until { started == listOf("a", "b") }
    }
}
