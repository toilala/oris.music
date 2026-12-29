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
            val dark = intent.getBooleanExtra("darkcover", false)
            val cover = java.io.File(cacheDir, "runtime-cover.jpg")
            if (intent.getBooleanExtra("brightcover", false)) {
                // A pale cover with large white lettering low down, the case a hard fade shows on.
                val bmp = android.graphics.Bitmap.createBitmap(1200, 1200, android.graphics.Bitmap.Config.ARGB_8888)
                val c = android.graphics.Canvas(bmp)
                val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                p.shader = android.graphics.LinearGradient(0f, 0f, 0f, 1200f, 0xFFE8D9C4.toInt(), 0xFFB89A7C.toInt(), android.graphics.Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, 1200f, 1200f, p)
                p.shader = null
                p.color = 0xFFF4F1EC.toInt()
                c.drawCircle(600f, 380f, 230f, p)
                c.drawRect(260f, 600f, 940f, 1000f, p)
                p.color = android.graphics.Color.WHITE
                p.textSize = 330f
                p.typeface = android.graphics.Typeface.DEFAULT_BOLD
                p.textAlign = android.graphics.Paint.Align.CENTER
                c.drawText("SAMPURNA", 600f, 1070f, p)
                cover.outputStream().use { bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, it) }
            } else {
                // A cover pushed by the frame harness wins over the built-in fixture, so the
                // frames are shot on real album art instead of the one test portrait.
                val pushed = intent.getStringExtra("coverpath")?.let { java.io.File(it) }
                if (pushed != null && pushed.exists()) {
                    pushed.inputStream().use { input -> cover.outputStream().use { input.copyTo(it) } }
                } else {
                    assets.open(if (dark) "fixture-cover-dark.jpg" else "fixture-cover.jpg").use { input -> cover.outputStream().use { input.copyTo(it) } }
                }
            }
            val toneId = file.toURI().toString()
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    status.text = if (isPlaying) "Local audio playing" else "Local audio stopped"
                }
            })
            // The id is the file's own URI. Anything that rebuilds a media item from its id maps a
            // bare id to a watch URL, and a local file handed to the stream resolver fails as an
            // unavailable track; an id that is already a URI is passed through untouched.
            // The artist is a plain name and nothing else, which is the case the artist line has
            // to answer: a check can name one the service knows, so a tap has somewhere to go.
            val artistName = intent.getStringExtra("artist") ?: "Oris test"
            player.setMediaItem(MediaItem.Builder().setUri(toneId)
                .setMediaId(toneId)
                .setMediaMetadata(MediaMetadata.Builder().setTitle("Runtime local tone").setArtist(artistName).setArtworkUri(android.net.Uri.fromFile(cover)).build()).build())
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
                .setMediaId(tone.toURI().toString() + "#" + (i + 2))
                .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(if (i % 3 == 0) "Oris test" else "Fixture Artist " + (i + 1)).setArtworkUri(art).build()).build())
        }
        // Word-timed lines, one long instrumental gap after the sixth line, and two duet-tagged
        // (v2) lines, so the static frames can show karaoke, the gap dots and the duet alignment.
        // The gap sits at 26.5s-34s so the second lyrics frame lands inside it.
        val agents = mapOf(1 to "v2", 3 to "v2")
        val text = listOf(
            "Paper lanterns on the water tonight", "Every little light is leaving", "I counted all the windows on the street",
            "And not a single one was dark", "So I stayed a little longer than I meant to", "Long enough to learn the names of the boats",
            "Slow burn summer, hold the line", "Hold it till the morning comes", "Eleven windows, eleven stories",
            "None of them were mine", "Say it once and say it plainly", "Say it like you mean it this time",
            "Harbour lights keep turning home", "Last train out is leaving soon", "Carry what you can and let the rest go",
            "The water keeps the lanterns now",
        )
        com.orismusic.client.lyrics.LyricsRepository.fixtures[tone.toURI().toString()] = com.orismusic.client.lyrics.LyricsDocument(
            "Fixture", text.mapIndexed { i, line ->
                val starts = listOf(1000L, 5000L, 9000L, 18000L, 21500L, 25000L) + List(10) { 34000L + it * 3500L }
                val start = starts[i]
                val parts = line.split(" ")
                com.orismusic.client.lyrics.LyricLine(start, line, parts.mapIndexed { wi, w -> com.orismusic.client.lyrics.LyricWord(start + wi * 220L, w) }, agent = agents[i])
            },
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
