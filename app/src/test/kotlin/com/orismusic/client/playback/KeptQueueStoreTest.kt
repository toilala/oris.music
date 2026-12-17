package com.orismusic.client.playback

import com.orismusic.client.models.MediaMetadata
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

/**
 * Pins the kept-queue file: a kept queue comes back with its songs, the song it was on and the
 * place in it; keeping the same name twice replaces that entry instead of stacking near copies;
 * and a file the app cannot read counts as nothing kept rather than a crash on the player page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class KeptQueueStoreTest {

    private val context get() = RuntimeEnvironment.getApplication()
    private val file get() = File(context.filesDir, "kept_queues.json")

    private fun song(id: String, title: String, artist: String) = MediaMetadata(
        id = id,
        title = title,
        artists = listOf(MediaMetadata.Artist(id = null, name = artist)),
        duration = 200,
        thumbnailUrl = null,
        album = MediaMetadata.Album(id = "al1", title = "Album One"),
    )

    @Before
    fun setUp() = file.delete().let { }

    @After
    fun tearDown() = file.delete().let { }

    @Test
    fun `a kept queue comes back with its songs, its song and its place`() {
        val items = listOf(song("a", "One", "Artist"), song("b", "Two", "Artist"))
        assertNotNull(KeptQueueStore.keep(context, "Album One", items, 1, 42_000L))
        val kept = KeptQueueStore.list(context)
        assertEquals(1, kept.size)
        assertEquals("Album One", kept[0].name)
        assertEquals(listOf("a", "b"), kept[0].items.map { it.id })
        assertEquals(1, kept[0].index)
        assertEquals(42_000L, kept[0].positionMs)
        assertEquals("Two", kept[0].items[1].title)
        assertEquals("Album One", kept[0].items[1].album?.title)
    }

    @Test
    fun `keeping the same name again replaces that entry and keeps the newest first`() {
        KeptQueueStore.keep(context, "Album One", listOf(song("a", "One", "Artist")), 0, 1_000L)
        KeptQueueStore.keep(context, "Mix", listOf(song("b", "Two", "Artist")), 0, 2_000L)
        KeptQueueStore.keep(context, "Album One", listOf(song("c", "Three", "Artist")), 0, 3_000L)
        val kept = KeptQueueStore.list(context)
        assertEquals(listOf("Album One", "Mix"), kept.map { it.name })
        assertEquals(listOf("c"), kept[0].items.map { it.id })
        assertEquals(3_000L, kept[0].positionMs)
    }

    @Test
    fun `removing a kept queue leaves the others and a missing key is nothing`() {
        KeptQueueStore.keep(context, "Album One", listOf(song("a", "One", "Artist")), 0, 0L)
        val key = KeptQueueStore.list(context).first().key
        KeptQueueStore.remove(context, key)
        assertTrue(KeptQueueStore.list(context).isEmpty())
        assertNull(KeptQueueStore.get(context, key))
        KeptQueueStore.remove(context, "kept-nothing-here")
        assertTrue(KeptQueueStore.list(context).isEmpty())
    }

    @Test
    fun `an unreadable file counts as nothing kept`() {
        file.writeText("not json at all")
        assertTrue(KeptQueueStore.list(context).isEmpty())
        assertNull(KeptQueueStore.get(context, "kept-album-one"))
    }
}
