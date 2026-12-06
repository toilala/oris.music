package com.orismusic.client.playback

import com.orismusic.client.settings.StreamQuality
import org.junit.Assert.assertEquals
import org.junit.Test

/** The adaptive tier decision, pure: setting, measured bandwidth, recent failures. */
class StreamQualityPickerTest {

    @Test
    fun fixedSettingsIgnoreTheNetwork() {
        assertEquals(256, StreamQualityPicker.capFor(StreamQuality.High, 50000, 0))
        assertEquals(256, StreamQualityPicker.capFor(StreamQuality.High, 100, 0))
        assertEquals(64, StreamQualityPicker.capFor(StreamQuality.Low, 50000, 0))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.DataSaver, 50000, 0))
    }

    @Test
    fun autoFollowsTheMeasuredSpeed() {
        // Nothing measured yet: start small so playback begins fast.
        assertEquals(64, StreamQualityPicker.capFor(StreamQuality.Auto, -1, 0))
        assertEquals(64, StreamQualityPicker.capFor(StreamQuality.Auto, 300, 0))
        assertEquals(128, StreamQualityPicker.capFor(StreamQuality.Auto, 1500, 0))
        assertEquals(256, StreamQualityPicker.capFor(StreamQuality.Auto, 20000, 0))
    }

    @Test
    fun failuresStepDownATierAtATime() {
        assertEquals(128, StreamQualityPicker.capFor(StreamQuality.Auto, 20000, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.Auto, 20000, 2))
        // Already on a small tier: a failure drops to the floor, never below.
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.Auto, 300, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.DataSaver, 300, 2))
        // High with failures never drops below the smallest tier either.
        assertEquals(128, StreamQualityPicker.capFor(StreamQuality.High, 20000, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.High, 20000, 2))
    }
}
