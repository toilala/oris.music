package com.orismusic.client.extensions

import android.net.Uri
import android.os.Bundle
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata.MEDIA_TYPE_MUSIC
import com.music.innertube.models.SongItem
import com.orismusic.client.models.MediaMetadata
import com.orismusic.client.models.toMediaMetadata
import java.util.Locale

val MediaItem.metadata: MediaMetadata?
  get() =
    (localConfiguration?.tag as? MediaMetadata)
      ?: run {
        val meta = mediaMetadata
        val titleStr = (meta.title ?: meta.displayTitle)?.toString()
        if (!titleStr.isNullOrBlank() || mediaId.isNotBlank()) {
          MediaMetadata(
            id = mediaId,
            title = titleStr.orEmpty(),
            artists =
              listOfNotNull(
                meta.artist
                  ?.toString()
                  ?.takeIf { it.isNotBlank() }
                  ?.let { MediaMetadata.Artist(id = null, name = it) }
              ),
            duration = 0,
            thumbnailUrl = meta.artworkUri?.toString() ?: meta.extras?.getString("artwork_uri")
          )
        } else null
      }

private fun playbackSeedUri(mediaId: String): String {
  val scheme = mediaId.toUri().scheme?.lowercase(Locale.US)
  return when (scheme) {
    "content",
    "file",
    "android.resource",
    "http",
    "https" -> mediaId
    else -> "https://music.youtube.com/watch?v=${Uri.encode(mediaId)}"
  }
}

fun MediaMetadata.toMediaItem() =
  MediaItem.Builder()
    .setMediaId(id)
    .setUri(playbackSeedUri(id))
    .setCustomCacheKey(id)
    .setTag(this)
    .setMediaMetadata(
      androidx.media3.common.MediaMetadata.Builder()
        .setTitle(title)
        .setSubtitle(artists.joinToString { it.name })
        .setArtist(artists.joinToString { it.name })
        .setArtworkUri(com.orismusic.client.playback.MediaArtworkProvider.artworkUri(com.orismusic.client.BuildConfig.APPLICATION_ID, thumbnailUrl) ?: thumbnailUrl?.toUri())
        .apply { com.orismusic.client.playback.SessionArtCache.bytes(thumbnailUrl)?.let { setArtworkData(it, androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER) } }
        .setAlbumTitle(album?.title)
        .setAlbumArtist(artists.firstOrNull()?.name)
        .setDisplayTitle(title)
        .setMediaType(MEDIA_TYPE_MUSIC)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(Bundle().apply { thumbnailUrl?.let { putString("artwork_uri", it) }; artists.firstOrNull()?.id?.let { putString("artist_id", it) }; if (duration > 0) putInt("duration_sec", duration); album?.id?.let { putString("album_id", it) } })
        .build()
    )
    .build()

fun SongItem.toMediaItem() =
  MediaItem.Builder()
    .setMediaId(id)
    .setUri(playbackSeedUri(id))
    .setCustomCacheKey(id)
    .setTag(toMediaMetadata())
    .setMediaMetadata(
      androidx.media3.common.MediaMetadata.Builder()
        .setTitle(title)
        .setSubtitle(artists.joinToString { it.name })
        .setArtist(artists.joinToString { it.name })
        .setArtworkUri(
          com.orismusic.client.playback.MediaArtworkProvider.artworkUri(
            com.orismusic.client.BuildConfig.APPLICATION_ID,
            thumbnail.resize(1200, 1200),
          ) ?: thumbnail.resize(1200, 1200).toUri(),
        )
        .apply {
          val bytes =
            com.orismusic.client.playback.SessionArtCache.bytes(thumbnail.resize(1200, 1200))
              ?: com.orismusic.client.playback.SessionArtCache.bytes(thumbnail)
          bytes?.let { setArtworkData(it, androidx.media3.common.MediaMetadata.PICTURE_TYPE_FRONT_COVER) }
        }
        .setAlbumTitle(album?.name)
        .setAlbumArtist(artists.firstOrNull()?.name)
        .setDisplayTitle(title)
        .setMediaType(MEDIA_TYPE_MUSIC)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(Bundle().apply { putString("artwork_uri", thumbnail.resize(1200, 1200)); artists.firstOrNull()?.id?.let { putString("artist_id", it) } })
        .build()
    )
    .build()

fun SongItem.toMediaMetadata(): MediaMetadata =
  MediaMetadata(
    id = id,
    title = title,
    artists = artists.map { MediaMetadata.Artist(it.id, it.name) },
    duration = duration ?: 0,
    thumbnailUrl = thumbnail,
    album = album?.let { MediaMetadata.Album(it.id, it.name) },
    musicVideoType = musicVideoType,
    explicit = explicit,
    setVideoId = setVideoId,
    libraryAddToken = libraryAddToken,
    libraryRemoveToken = libraryRemoveToken,
  )

fun String.resize(width: Int, height: Int): String =
  if (this.contains("w${width}-h${height}") || this.contains("w$width-h$height")) this
  else this.replace(Regex("=w\\d+-h\\d+"), "=w$width-h$height")