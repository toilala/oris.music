package com.orismusic.client.playback

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * A loudness figure for a local file, the way a stream brings its own.
 *
 * Even volume works from the loudness a stream reports. A file on the phone reports nothing, so
 * with even volume on, local music and audiobooks played at whatever level they were mastered at.
 * This decodes a few seconds of the file, reads how loud it actually is, and keeps that figure
 * under the file's id, so the gain EvenVolume applies at the next track boundary reaches local
 * files too. The first play of a file measures it; from then on it is remembered.
 */
object LocalLoudness {
    private const val PREFS = "local_loudness"
    /** Seconds of audio read before deciding; enough to include a chorus, short enough to be quick. */
    private const val WANT_SAMPLES = 44100L * 12
    /**
     * Rough calibration from RMS decibels to the K-weighted loudness figure even volume targets.
     * A plain RMS of a mastered track sits about this far above its LUFS reading, so the figure
     * below is close enough for a gain that is capped to +3 dB anyway.
     */
    private const val RMS_TO_LOUDNESS = 6.0

    /** The remembered loudness for this file, or null when it has never been measured. */
    fun cached(context: Context, mediaId: String): Double? {
        val store = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val value = store.getFloat(key(mediaId), Float.NaN)
        return if (value.isFinite()) value.toDouble() else null
    }

    /**
     * Loudness of the file in the same units a stream reports, or null when it cannot be read.
     * Call from a background thread: this decodes audio.
     */
    fun measure(context: Context, mediaId: String): Double? {
        cached(context, mediaId)?.let { return it }
        val lufs = decode(context, Uri.parse(mediaId)) ?: return null
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putFloat(key(mediaId), lufs.toFloat()).apply()
        return lufs
    }

    private fun key(mediaId: String) = mediaId

    private fun decode(context: Context, uri: Uri): Double? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(i)
                val mime = candidate.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    track = i
                    format = candidate
                    break
                }
            }
            if (track < 0 || format == null) return null
            extractor.selectTrack(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val decoder = MediaCodec.createDecoderByType(mime)
            codec = decoder
            decoder.configure(format, null, null, 0)
            decoder.start()

            var sum = 0.0
            var count = 0L
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = decoder.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buffer = decoder.getInputBuffer(inIndex)
                        if (buffer == null) {
                            inputDone = true
                        } else {
                            val size = extractor.readSampleData(buffer, 0)
                            if (size < 0) {
                                decoder.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                decoder.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                }
                when (val outIndex = decoder.dequeueOutputBuffer(info, 10_000)) {
                    MediaCodec.INFO_TRY_AGAIN_LATER -> Unit
                    MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                    else -> if (outIndex >= 0) {
                        val out = decoder.getOutputBuffer(outIndex)
                        if (out != null && info.size > 0) {
                            out.position(info.offset)
                            out.limit(info.offset + info.size)
                            val samples = out.order(ByteOrder.nativeOrder()).asShortBuffer()
                            while (samples.hasRemaining()) {
                                val value = samples.get() / 32768.0
                                sum += value * value
                                count++
                            }
                        }
                        decoder.releaseOutputBuffer(outIndex, false)
                        val ended = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                        if (ended || count >= WANT_SAMPLES) outputDone = true
                    }
                }
            }
            // A sliver of audio is not a measurement; a file that short plays untouched.
            if (count < 44_100L) return null
            val rms = sqrt(sum / count)
            if (rms <= 0.0) return null
            return 20.0 * log10(rms) - RMS_TO_LOUDNESS
        } catch (_: Throwable) {
            return null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}
