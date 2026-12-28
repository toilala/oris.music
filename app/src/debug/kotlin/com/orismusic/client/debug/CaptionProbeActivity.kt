package com.orismusic.client.debug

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
import androidx.lifecycle.lifecycleScope
import com.music.innertube.YouTube
import com.orismusic.client.ui.theme.OrisTheme
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Which songs actually carry a caption track, and whether youtube will translate one.
 *
 * Translated lyrics depend on the song having captions at all, which no amount of code can
 * guarantee: this asks the same calls the lyrics pane asks, for a list of candidate songs, and
 * writes the answer to logcat so a run can pick a song that really has a track instead of
 * proving the feature against a song that has none.
 */
class CaptionProbeActivity : ComponentActivity() {
    private val line = mutableStateOf("probing")

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        val ids = (intent?.getStringExtra("video_ids") ?: "wXTJBr9tt8Q")
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        setContent {
            OrisTheme {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(line.value, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        lifecycleScope.launch {
            val report = StringBuilder()
            for (id in ids) {
                val tracks = runCatching { YouTube.videoCaptions(id).getOrNull()?.tracks.orEmpty() }
                    .getOrElse { emptyList() }
                val languages = tracks.mapNotNull { it.languageCode }.distinct().joinToString("/")
                // The code matters: a track that lists es-419 does not answer a request for "es".
                // So probe several codes and log each count, which tells us whether the translation
                // route works at all and which code it wants.
                // The failure message carries the body now, so a zero and a refusal read differently.
                suspend fun count(code: String): String {
                    val result = YouTube.translatedCaptions(id, code)
                    result.getOrNull()?.let { return it.size.toString() }
                    val error = result.exceptionOrNull()
                    return "err:" + (error?.message ?: error?.let { it::class.simpleName }.orEmpty()).take(200)
                }
                val tried = listOf("es", "es-419", "de", "ja")
                // A plain loop, not joinToString: its transform is not a coroutine context, and
                // these calls suspend.
                val hitBuilder = StringBuilder()
                for (code in tried) {
                    if (hitBuilder.isNotEmpty()) hitBuilder.append(',')
                    hitBuilder.append(code).append('=').append(count(code))
                }
                val hits = hitBuilder.toString()
                val row = "probe " + id + " tracks=" + tracks.size + " langs=" + languages +
                    " translations=" + hits
                Timber.tag("OrisCaptionProbe").i(row)
                report.append(row).append('\n')
            }
            runOnUiThread { line.value = report.toString().ifBlank { "no songs probed" } }
        }
    }
}
