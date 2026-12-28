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
                val translated = runCatching { YouTube.translatedCaptions(id, "es").getOrNull()?.size ?: 0 }
                    .getOrElse { 0 }
                val row = "probe " + id + " tracks=" + tracks.size + " langs=" + languages +
                    " translation_es=" + translated
                Timber.tag("OrisCaptionProbe").i(row)
                report.append(row).append('\n')
            }
            runOnUiThread { line.value = report.toString().ifBlank { "no songs probed" } }
        }
    }
}
