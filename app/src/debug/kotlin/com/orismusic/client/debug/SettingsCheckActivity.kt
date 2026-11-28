package com.orismusic.client.debug
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orismusic.client.ui.theme.OrisTheme
import com.orismusic.client.ui.screens.*
import com.orismusic.client.ui.player.StyledArtwork
import com.orismusic.client.settings.*
class SettingsCheckActivity: ComponentActivity() {
 override fun onCreate(state: Bundle?) { super.onCreate(state)
  val page=intent.getStringExtra("page") ?: "settings"
  if (page=="detail_held") holdDownloads()
  setContent { OrisTheme { Surface(color=MaterialTheme.colorScheme.background, contentColor=MaterialTheme.colorScheme.onSurface) {
   when(page) {
    "player" -> PlayerSettingsPage({ finish() })
    "lyrics" -> LyricsProviderSettings({ finish() })
    "home" -> HomeSettingsPage({ finish() })
    "appearance" -> AppearanceSettingsPage({ finish() })
    "detail", "detail_held" -> DetailPage(
      DetailTarget("album", "fixture-album", "Fixture album", null),
      DetailState.Ready(DetailContent("Fixture album", "Layout fixture, not live data", null,
        (1..6).map { com.music.innertube.models.SongItem(id = "fixture-detail-$it", title = "Fixture track $it",
          artists = listOf(com.music.innertube.models.Artist("Fixture artist", null)), thumbnail = "") }, emptyList())),
      null, { finish() }, {}, {})
    "artwork" -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
     Text("Artwork styles", style=MaterialTheme.typography.titleLarge)
     ArtworkStyle.entries.chunked(2).forEach { row -> Row(Modifier.fillMaxWidth()) {
      row.forEach { style -> Column(Modifier.weight(1f)) { StyledArtwork(null, style.label, Modifier.size(145.dp), style, sample=true); Text(style.label) } }
     } }
    }
    else -> SettingsScreen({ finish() })
   }
  } } }
 }
 private fun holdDownloads() {
  val server = java.net.ServerSocket(0, 8, java.net.InetAddress.getByName("127.0.0.1"))
  com.orismusic.client.playback.OfflineAudio.fixtureUri = "http://127.0.0.1:${server.localPort}/held.mp3"
  Thread {
   while (true) {
    val socket = try { server.accept() } catch (e: Exception) { return@Thread }
    Thread {
     try {
      val input = socket.getInputStream().bufferedReader()
      while (input.readLine().orEmpty().isNotEmpty()) {}
      val out = socket.getOutputStream()
      out.write("HTTP/1.1 200 OK\r\nContent-Type: audio/mpeg\r\nContent-Length: 50000000\r\n\r\n".toByteArray())
      val chunk = ByteArray(1024)
      while (true) { out.write(chunk); out.flush(); Thread.sleep(400) }
     } catch (e: Exception) { runCatching { socket.close() } }
    }.start()
   }
  }.start()
 }
}
