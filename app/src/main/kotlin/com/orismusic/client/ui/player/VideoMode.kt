package com.orismusic.client.ui.player

import android.graphics.Matrix
import android.view.TextureView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.FrameLayout
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.utils.YTPlayerUtils
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import kotlin.math.abs

// The picture keeps its own shape: fit it inside the view and let the black backdrop fill
// the rest, so a 16:9 video is letterboxed on a tall screen instead of stretched to it.
private fun fitPictureInsideView(texture: TextureView, videoWidth: Int, videoHeight: Int) {
    val viewWidth = texture.width
    val viewHeight = texture.height
    if (viewWidth <= 0 || viewHeight <= 0 || videoWidth <= 0 || videoHeight <= 0) return
    val viewRatio = viewWidth.toFloat() / viewHeight
    val videoRatio = videoWidth.toFloat() / videoHeight
    var scaleX = 1f
    var scaleY = 1f
    if (viewRatio > videoRatio) {
        scaleX = videoRatio / viewRatio
    } else {
        scaleY = viewRatio / videoRatio
    }
    val matrix = Matrix()
    matrix.setScale(scaleX, scaleY, viewWidth / 2f, viewHeight / 2f)
    texture.setTransform(matrix)
}

// How far the picture may drift from the music before it is pulled back onto it.
private const val MaxDriftMs = 350L

/**
 * The player's video mode: the song's own video, playing muted in a second player while the
 * music session keeps the audio. Enabling, failing or closing it never touches the music:
 * a resolve failure or a stream error just calls [onFailed] and the song plays on as audio.
 * The picture is re-aligned to the music whenever it drifts more than a third of a second.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@Composable
fun VideoModeSurface(
    videoId: String,
    isPlaying: Boolean,
    audioPosition: () -> Long,
    connection: PlayerConnection,
    onFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var ready by remember(videoId) { mutableStateOf(false) }
    var failed by remember(videoId) { mutableStateOf(false) }
    val pictureSize = remember(videoId) { mutableStateOf(0 to 0) }
    val textureViewRef = remember(videoId) { mutableStateOf<TextureView?>(null) }

    val okHttpClient = remember {
        OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val host = request.url.host
                val isYouTubeMediaHost =
                    host.endsWith("googlevideo.com") ||
                        host.endsWith("googleusercontent.com") ||
                        host.endsWith("youtube.com") ||
                        host.endsWith("youtube-nocookie.com") ||
                        host.endsWith("ytimg.com")
                if (!isYouTubeMediaHost) return@addInterceptor chain.proceed(request)
                val extraHeaders = YTPlayerUtils.headersFor(request.url.toString())
                if (extraHeaders.isEmpty()) return@addInterceptor chain.proceed(request)
                val builder = request.newBuilder()
                for ((k, v) in extraHeaders) builder.header(k, v)
                chain.proceed(builder.build())
            }
            .build()
    }
    val downloadCache = runCatching { connection.service?.downloadCache }.getOrNull()
    val mediaSourceFactory = remember(okHttpClient, downloadCache) {
        val upstreamFactory = DefaultDataSource.Factory(context, OkHttpDataSource.Factory(okHttpClient))
        val dataSourceFactory = if (downloadCache != null) {
            CacheDataSource.Factory()
                .setCache(downloadCache)
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        } else {
            upstreamFactory
        }
        DefaultMediaSourceFactory(dataSourceFactory)
    }
    val exoPlayer = remember {
        ExoPlayer.Builder(context).setMediaSourceFactory(mediaSourceFactory).build().apply {
            trackSelectionParameters =
                trackSelectionParameters.buildUpon().setForceHighestSupportedBitrate(true).build()
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                false,
            )
            videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
            volume = 0f
            playWhenReady = isPlaying
        }
    }

    LaunchedEffect(isPlaying) {
        if (exoPlayer.playWhenReady != isPlaying) exoPlayer.playWhenReady = isPlaying
    }

    LaunchedEffect(videoId) {
        val data = YTPlayerUtils.getVideoPlaybackData(videoId)
        if (data == null) {
            failed = true
            onFailed()
            return@LaunchedEffect
        }
        exoPlayer.setMediaItem(MediaItem.Builder().setUri(data.streamUrl).setMimeType(data.mimeType).build())
        exoPlayer.prepare()
        exoPlayer.seekTo(audioPosition().coerceAtLeast(0L))
        exoPlayer.playWhenReady = isPlaying
    }

    // The music is the clock; the picture catches up to it, never the other way round.
    LaunchedEffect(videoId) {
        while (true) {
            delay(2000)
            if (exoPlayer.playbackState == Player.STATE_READY && exoPlayer.isPlaying) {
                val drift = exoPlayer.currentPosition - audioPosition()
                if (abs(drift) > MaxDriftMs) exoPlayer.seekTo(audioPosition().coerceAtLeast(0L))
            }
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                ready = true
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                pictureSize.value = videoSize.width to videoSize.height
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                if (!failed) {
                    failed = true
                    YTPlayerUtils.evict(videoId)
                    onFailed()
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Re-fit whenever the picture size arrives or the view is laid out again.
    LaunchedEffect(pictureSize.value, textureViewRef.value) {
        val texture = textureViewRef.value ?: return@LaunchedEffect
        val (videoWidth, videoHeight) = pictureSize.value
        fitPictureInsideView(texture, videoWidth, videoHeight)
    }

    val alpha by animateFloatAsState(
        targetValue = if (ready) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "videoAlpha",
    )

    AndroidView(
        factory = { viewContext ->
            FrameLayout(viewContext).apply {
                layoutParams = ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                clipChildren = true
                setBackgroundColor(android.graphics.Color.BLACK)
                val textureView = TextureView(viewContext).apply {
                    layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
                }
                addView(textureView)
                exoPlayer.setVideoTextureView(textureView)
                textureViewRef.value = textureView
                textureView.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
                    val (videoWidth, videoHeight) = pictureSize.value
                    fitPictureInsideView(textureView, videoWidth, videoHeight)
                }
            }
        },
        modifier = modifier.alpha(alpha),
    )
}
