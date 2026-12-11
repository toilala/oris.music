package com.orismusic.client.ui.screens

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.innertube.models.SongItem
import com.orismusic.client.canvas.CanvasArtwork
import com.orismusic.client.canvas.CanvasArtworkPlayer
import com.orismusic.client.canvas.VideoCanvasProvider
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.theme.OrisIcons

private fun onMeteredNetwork(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    manager.isActiveNetworkMetered
}.getOrDefault(false)

/**
 * Full-width artist header: the photo runs under the status bar and fades into the page, with the
 * name and play buttons laid over its lower edge. When the moving header setting is on, a muted
 * loop of the artist's official video plays over the photo on unmetered networks.
 */
@Composable
internal fun ArtistHero(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    songs: List<SongItem>,
    connection: PlayerConnection?,
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    /** null while the account's follow state is unknown, so the control never guesses */
    subscribed: Boolean? = null,
    subscribeBusy: Boolean = false,
    onToggleSubscribe: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val background = MaterialTheme.colorScheme.background
    val firstSong = songs.firstOrNull()?.id
    val allowVideo = PlayerSettings.artistVideo && !onMeteredNetwork(context)
    var clip by remember(firstSong) { mutableStateOf<CanvasArtwork?>(null) }
    LaunchedEffect(allowVideo, firstSong) {
        clip = null
        if (!allowVideo) return@LaunchedEffect
        for (song in songs.take(3)) {
            val found = VideoCanvasProvider.getCanvasForVideo(
                song.id, song.title, song.artists.joinToString { it.name }, song.duration?.toLong(), null,
            )
            if (found?.preferredAnimationUrl != null) {
                clip = found
                break
            }
        }
    }
    Box(modifier.fillMaxWidth().height(460.dp)) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        clip?.let {
            CanvasArtworkPlayer(
                primaryUrl = it.animated,
                fallbackUrl = it.videoUrl,
                isPlaying = true,
                connection = connection,
                clipStartMs = it.clipStartMs,
                clipEndMs = it.clipEndMs,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.35f),
                    0.25f to Color.Transparent,
                    0.5f to Color.Transparent,
                    1f to background,
                ),
            ),
        )
        IconButton(
            onClick = onBack,
            modifier = Modifier.statusBarsPadding().padding(8.dp).size(40.dp)
                .clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
        }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                fontFamily = com.orismusic.client.ui.theme.DisplayHeavy,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                if (subscribed != null && onToggleSubscribe != null) {
                    androidx.compose.material3.FilledTonalButton(
                        onClick = onToggleSubscribe,
                        enabled = !subscribeBusy,
                    ) {
                        Text(if (subscribed) "Subscribed" else "Subscribe", style = MaterialTheme.typography.labelLarge)
                    }
                }
                FilledTonalIconButton(onClick = onShuffle, enabled = connection != null, modifier = Modifier.size(48.dp)) {
                    Icon(OrisIcons.Shuffle, contentDescription = "Shuffle")
                }
                FilledIconButton(onClick = onPlay, enabled = connection != null, modifier = Modifier.size(64.dp)) {
                    Icon(OrisIcons.PlayArrow, contentDescription = "Play", modifier = Modifier.size(32.dp))
                }
            }
        }
    }
}
