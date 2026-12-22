package com.orismusic.client.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Every shape a shared song link arrives in, and the addresses that are not songs. */
class PlayLinkTest {

    @Test
    fun readsTheIdOutOfEveryYoutubeAddress() {
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://youtube.com/watch?v=dQw4w9WgXcQ&list=RDAMVM"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://m.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://www.youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
    }

    @Test
    fun findsTheLinkInsideAShare() {
        val shared = "listen to this https://youtu.be/dQw4w9WgXcQ it is great"
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId(shared))
        assertEquals("dQw4w9WgXcQ", PlayLink.videoId("  dQw4w9WgXcQ  "))
    }

    @Test
    fun ignoresWhatIsNotASong() {
        assertNull(PlayLink.videoId(null))
        assertNull(PlayLink.videoId(""))
        assertNull(PlayLink.videoId("https://example.com/watch?v=dQw4w9WgXcQ"))
        assertNull(PlayLink.videoId("https://www.youtube.com/watch?v=short"))
        assertNull(PlayLink.videoId("just some words"))
    }

    @Test
    fun theIntakeHandsTheSongOverOnce() {
        LinkIntake.take()
        assertEquals(true, LinkIntake.offer("https://youtu.be/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", LinkIntake.pending.value)
        assertEquals("dQw4w9WgXcQ", LinkIntake.take())
        assertNull(LinkIntake.pending.value)
        assertEquals(false, LinkIntake.offer("no link here"))
    }
}
