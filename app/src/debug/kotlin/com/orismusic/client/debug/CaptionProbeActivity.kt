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
                // The plain track first: it is the control. If youtube refuses the untranslated
                // track too, the refusal is about this network, not about translation, and the
                // difference decides whether there is a bug to fix at all.
                val plain = runCatching {
                    val captions = YouTube.videoCaptions(id).getOrNull()
                    val track = captions?.tracks?.firstOrNull()
                    if (captions == null || track == null) "none"
                    else runCatching { YouTube.captionCues(captions, track).getOrNull()?.size?.toString() ?: "null" }
                        .getOrElse { error -> "err:" + tail(error) }
                }.getOrElse { error -> "err:" + tail(error) }
                suspend fun count(code: String): String = runCatching {
                    YouTube.translatedCaptions(id, code).getOrNull()?.size?.toString() ?: "null"
                }.getOrElse { error -> "err:" + tail(error) }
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
                    " plain=" + plain + " translations=" + hits
                Timber.tag("OrisCaptionProbe").i(row)
                report.append(row).append('\n')
            }
            runOnUiThread { line.value = report.toString().ifBlank { "no songs probed" } }
        }
    }
}

/** ktor puts the url before the verdict, so the verdict is in the last few characters. */
private fun tail(error: Throwable): String {
    val message = error.message ?: error::class.simpleName.orEmpty()
    return message.takeLast(90).replace('\n', ' ')
}
