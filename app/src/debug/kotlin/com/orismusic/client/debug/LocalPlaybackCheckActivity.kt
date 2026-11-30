package com.orismusic.client.debug

import android.app.Activity
import android.content.*
import android.os.*
import android.widget.*
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.orismusic.client.playback.OrisMediaService
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

/** A generated tone exercises the real service/ExoPlayer without YouTube or a test server. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class LocalPlaybackCheckActivity : Activity() {
    private lateinit var status: TextView
    private var bound = false
    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val player = (binder as OrisMediaService.MusicBinder).service.player
            val rate = 8000
            val fixtures = intent.getBooleanExtra("fixtures", false)
            val samples = rate * (if (fixtures) 60 else 2)
            val bytes = ByteBuffer.allocate(44 + samples * 2).order(ByteOrder.LITTLE_ENDIAN)
            bytes.put("RIFF".toByteArray()).putInt(36 + samples * 2).put("WAVEfmt ".toByteArray())
            bytes.putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
            bytes.put("data".toByteArray()).putInt(samples * 2)
            repeat(samples) { bytes.putShort((sin(it * 2.0 * Math.PI * 220 / rate) * 2000).toInt().toShort()) }
            val file = java.io.File(cacheDir, "runtime-tone.wav").apply { writeBytes(bytes.array()) }
            val cover = java.io.File(cacheDir, "runtime-cover.png")
            val bmp = android.graphics.Bitmap.createBitmap(512, 512, android.graphics.Bitmap.Config.ARGB_8888)
            android.graphics.Canvas(bmp).apply {
                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                drawColor(0xFF0B0D1F.toInt())
                val rnd = java.util.Random(7)
                val tints = intArrayOf(0x2B2FB8, 0x5B2A86, 0x1D4E89, 0x8E3B6E)
                repeat(8) {
                    val cx = rnd.nextFloat() * 512f
                    val cy = rnd.nextFloat() * 512f
                    val r = 90f + rnd.nextFloat() * 150f
                    val c = tints[it % 4]
                    paint.shader = android.graphics.RadialGradient(cx, cy, r, c or 0xB0000000.toInt(), c, android.graphics.Shader.TileMode.CLAMP)
                    drawCircle(cx, cy, r, paint)
                }
                paint.shader = null
                paint.style = android.graphics.Paint.Style.STROKE
                paint.strokeWidth = 2f
                repeat(40) {
                    paint.color = 0xB9B6FF or ((60 + rnd.nextInt(160)) shl 24)
                    var x = rnd.nextFloat() * 512f
                    var y = rnd.nextFloat() * 512f
                    repeat(5) {
                        val nx = x + rnd.nextFloat() * 60f - 30f
                        val ny = y + rnd.nextFloat() * 60f - 30f
                        drawLine(x, y, nx, ny, paint)
                        x = nx
                        y = ny
                    }
                }
                paint.style = android.graphics.Paint.Style.FILL
                paint.color = 0xB0D8D8E8.toInt()
                drawRect(60f, 210f, 452f, 262f, paint)
            }
            cover.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    status.text = if (isPlaying) "Local audio playing" else "Local audio stopped"
                }
            })
            player.setMediaItem(MediaItem.Builder().setUri(file.toURI().toString())
                .setMediaId("runtime-local-tone")
                .setMediaMetadata(MediaMetadata.Builder().setTitle("Runtime local tone").setArtist("Oris test").setArtworkUri(android.net.Uri.fromFile(cover)).build()).build())
            if (fixtures) seedFixtures(player, file, cover)
            player.repeatMode = Player.REPEAT_MODE_ONE
            player.prepare()
            player.play()
        }
        override fun onServiceDisconnected(name: ComponentName?) {}
    }
    /** Controlled content for layout checks only: it says nothing about live lyrics or library data. */
    private fun seedFixtures(player: androidx.media3.common.Player, tone: java.io.File, cover: java.io.File) {
        val art = android.net.Uri.fromFile(cover)
        val titles = listOf("Paper Lanterns", "Slow Burn Summer", "Eleven Windows", "A Very Long Song Title That Should Wrap Or Truncate Cleanly", "Night Bus Home", "Salt and Pepper Skies", "Glass Hour", "Tin Roof Rain", "Second Wind", "Harbour Lights", "The Quiet Part Loud", "Last Train Out")
        titles.forEachIndexed { i, title ->
            player.addMediaItem(MediaItem.Builder().setUri(tone.toURI().toString())
                .setMediaId("runtime-fixture-" + (i + 2))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(if (i % 3 == 0) "Oris test" else "Fixture Artist " + (i + 1)).setArtworkUri(art).build()).build())
        }
        val text = listOf(
            "Paper lanterns on the water tonight", "Every little light is leaving", "I counted all the windows on the street",
            "And not a single one was dark", "So I stayed a little longer than I meant to", "Long enough to learn the names of the boats",
            "Slow burn summer, hold the line", "Hold it till the morning comes", "Eleven windows, eleven stories",
            "None of them were mine", "Say it once and say it plainly", "Say it like you mean it this time",
            "Harbour lights keep turning home", "Last train out is leaving soon", "Carry what you can and let the rest go",
            "The water keeps the lanterns now",
        )
        com.orismusic.client.lyrics.LyricsRepository.fixtures["runtime-local-tone"] = com.orismusic.client.lyrics.LyricsDocument(
            "Fixture", text.mapIndexed { i, line -> com.orismusic.client.lyrics.LyricLine(i * 3500L + 500L, line) },
            listOf(com.orismusic.client.lyrics.LyricCredit("Layout fixture, not live lyrics", "")),
        )
        val library = com.orismusic.client.library.LibraryStore.get(this)
        val playlists = com.orismusic.client.library.PlaylistStore.get(this)
        val songs = titles.mapIndexed { i, title ->
            com.orismusic.client.library.SavedSong("runtime-fixture-" + (i + 2), title, "Fixture Artist " + (i + 1), art.toString())
        }
        if (library.liked.value.isNotEmpty()) return
        songs.take(7).reversed().forEach { library.toggleLike(it) }
        songs.takeLast(8).forEach { library.recordPlay(it) }
        val id = playlists.create("Fixture mix")
        songs.take(6).forEach { playlists.add(id, it) }
        playlists.create("Late night")
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        status = TextView(this).apply { text = "Preparing local audio"; textSize = 24f }
        val remove = Button(this).apply {
            text = "Remove this task"
            isAllCaps = false
            setOnClickListener { finishAndRemoveTask() }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 72, 24, 24)
            addView(status)
            addView(remove)
        })
        startService(Intent(this, OrisMediaService::class.java))
        bound = bindService(Intent(this, OrisMediaService::class.java), connection, Context.BIND_AUTO_CREATE)
    }
    override fun onDestroy() {
        if (bound) unbindService(connection)
        super.onDestroy()
    }
}
