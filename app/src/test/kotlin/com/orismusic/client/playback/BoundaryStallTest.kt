package com.orismusic.client.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The boundary rule: buffering soon after an automatic change is a gap, later is the song. */
class BoundaryStallTest {

    @Test
    fun bufferingRightAfterATrackChangeIsABoundaryStall() {
        assertTrue(BoundaryStall.followsAutoTransition(lastAutoTransitionAt = 1_000L, nowMs = 1_400L))
    }

    @Test
    fun bufferingLongAfterIsTheSongAndNotTheBoundary() {
        assertFalse(BoundaryStall.followsAutoTransition(lastAutoTransitionAt = 1_000L, nowMs = 9_000L))
    }

    @Test
    fun withNoAutomaticChangeThereIsNoBoundaryToBlame() {
        assertFalse(BoundaryStall.followsAutoTransition(lastAutoTransitionAt = 0L, nowMs = 5_000L))
    }

    @Test
    fun theWindowEndsAtThreeSeconds() {
        assertTrue(BoundaryStall.followsAutoTransition(lastAutoTransitionAt = 1_000L, nowMs = 4_000L))
        assertFalse(BoundaryStall.followsAutoTransition(lastAutoTransitionAt = 1_000L, nowMs = 4_001L))
    }
}
