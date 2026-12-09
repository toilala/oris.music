package com.orismusic.client.debug

import android.app.Activity
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Bundle
import android.widget.TextView
import kotlin.concurrent.thread
import kotlin.math.sin

/** Makes noise like a short-video app: audible playback with no audio focus request. The
 *  service must pause while this sounds and resume after it stops. */
class NoisyNeighbourCheckActivity : Activity() {
    @Volatile private var track: AudioTrack? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val label = TextView(this).apply {
            text = "Noisy neighbour playing"
            textSize = 20f
            setPadding(40, 200, 40, 40)
        }
        setContentView(label)
        val ms = intent.getLongExtra("duration_ms", 5000L)
        val rate = 8000
        val count = (rate * (ms / 1000.0)).toInt()
        val pcm = ShortArray(count) { (sin(it * 2.0 * Math.PI * 330 / rate) * 3000).toInt().toShort() }
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(rate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track = t
        t.write(pcm, 0, pcm.size)
        t.play()
        thread {
            Thread.sleep(ms + 500)
            runCatching { t.stop(); t.release() }
            track = null
            runOnUiThread { label.text = "Noisy neighbour done" }
            finish()
        }
    }

    override fun onDestroy() {
        track?.let { runCatching { it.stop(); it.release() } }
        track = null
        super.onDestroy()
    }
}
