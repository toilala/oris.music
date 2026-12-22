package com.orismusic.client.playback

import com.orismusic.client.settings.StreamQuality
import org.junit.Assert.assertEquals
import org.junit.Test

/** The tier decision, pure: the setting's own cap and this song's recent failures. */
class StreamQualityPickerTest {

    @Test
    fun fixedSettingsKeepTheirOwnCeiling() {
        assertEquals(256, StreamQualityPicker.capFor(StreamQuality.High, 0))
        assertEquals(64, StreamQualityPicker.capFor(StreamQuality.Low, 0))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.DataSaver, 0))
    }

    @Test
    fun autoNeverGuessesACeiling() {
        // Auto means the best the host will carry: no cap, whatever the meter says.
        assertEquals(0, StreamQualityPicker.capFor(StreamQuality.Auto, 0))
        assertEquals(0, StreamQualityPicker.capForTier(StreamQuality.Auto))
    }

    @Test
    fun failuresStepDownATierAtATime() {
        assertEquals(128, StreamQualityPicker.capFor(StreamQuality.Auto, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.Auto, 2))
        assertEquals(128, StreamQualityPicker.capFor(StreamQuality.High, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.High, 2))
        // Already on a small tier: a failure drops to the floor, never below.
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.Low, 1))
        assertEquals(48, StreamQualityPicker.capFor(StreamQuality.DataSaver, 2))
    }
}
