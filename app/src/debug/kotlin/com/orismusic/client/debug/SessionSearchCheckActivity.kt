package com.orismusic.client.debug

import android.content.ComponentName
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaBrowser
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.orismusic.client.playback.OrisMediaService
import com.orismusic.client.ui.theme.OrisTheme
import timber.log.Timber

/**
 * Asks the app's own media session for a search, the way Assistant or a car head unit does:
 * a browser connects to the library session, requests a search, then reads the page of songs
 * back. The answer is shown on screen and written to logcat, so a run proves the two session
 * callbacks return real songs instead of only compiling.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class SessionSearchCheckActivity : ComponentActivity() {
    private var browserFuture: ListenableFuture<MediaBrowser>? = null
    private val line = mutableStateOf("connecting to the session")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val query = intent?.getStringExtra("query")?.takeIf { it.isNotBlank() } ?: "yesterday"
        setContent {
            OrisTheme {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(line.value, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        val token = SessionToken(this, ComponentName(this, OrisMediaService::class.java))
        val future = MediaBrowser.Builder(this, token).buildAsync()
        browserFuture = future
        future.addListener({
            // The future work runs on its own thread: a blocking get on the main thread would
            // deadlock against the session that has to answer it.
            Thread {
                runCatching {
                    val browser = future.get()
                    browser.search(query, null).get()
                    val page = browser.getSearchResult(query, 0, 20, null).get()
                    val songs = page.value.orEmpty()
                    val first = songs.firstOrNull()?.mediaMetadata?.title?.toString() ?: "none"
                    val text = "search " + query + ": " + songs.size + " songs, first: " + first
                    Timber.tag("OrisSessionSearch").i(text)
                    runOnUiThread { line.value = text }
                }.onFailure { failure ->
                    val text = "search failed: " + (failure.message ?: failure::class.simpleName)
                    Timber.tag("OrisSessionSearch").e(failure, "search failed")
                    runOnUiThread { line.value = text }
                }
            }.start()
        }, MoreExecutors.directExecutor())
    }

    override fun onDestroy() {
        browserFuture?.let { runCatching { MediaBrowser.releaseFuture(it) } }
        browserFuture = null
        super.onDestroy()
    }
}
