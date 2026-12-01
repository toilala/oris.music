/*
 * Ported from Echo Music (GPL-3.0): canvas/YouTubeVideoCanvasProvider.kt
 * Copyright (C) 2024-2026 Echo Music contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package com.orismusic.client.canvas

import com.music.innertube.YouTube
import com.music.innertube.models.SongItem
import com.music.innertube.models.YouTubeClient
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber

object VideoCanvasProvider {
    private const val TAG = "VideoCanvasProvider"
    /** An album track on YouTube Music: its video is the still cover. */
    private const val STATIC_ART_TYPE = "MUSIC_VIDEO_TYPE_ATV"
    private val cache = ConcurrentHashMap<String, CanvasArtwork>()

    private suspend fun findOfficialVideoId(title: String, artist: String): String? {
        val cleanTitle =
            title
                .replace(Regex("""\s*[\(\[].*?[\)\]]\s*"""), " ")
                .replace(Regex("""\s*[-|/].*"""), " ")
                .trim()
        val cleanArtist =
            artist
                .split(',', '&', 'x', 'X', '/', ';')
                .firstOrNull()
                ?.replace(Regex("""\s*[\(\[].*?[\)\]]\s*"""), " ")
                ?.trim() ?: artist.trim()

        val titleKeywords =
            cleanTitle
                .lowercase(Locale.ROOT)
                .split(' ')
                .map { it.trim().filter { c -> c.isLetterOrDigit() } }
                .filter { it.length > 2 }

        val artistKeywords =
            cleanArtist
                .lowercase(Locale.ROOT)
                .split(' ')
                .map { it.trim().filter { c -> c.isLetterOrDigit() } }
                .filter { it.length > 2 }

        val negativeKeywords =
            listOf(
                "mashup", "mash up", "mash-up", "remix", "dj", "chillout", "slowed", "reverb",
                "speed up", "sped up", "nightcore", "bass boosted", "lofi", "lo-fi", "8d audio",
                "8d", "status", "short", "shorts", "tiktok", "reels", "cover", "reaction",
                "review", "bts", "behind the scenes", "making of", "teaser", "trailer", "promo",
                "karaoke", "instrumental", "lyrics", "lyric video", "lyrics video", "full audio",
                "audio only", "jukebox", "live performance", "concert", "unplugged", "acoustic",
                "dance cover", "choreography", "fan edit", "edit", "whatsapp status", "scene",
                "scenes", "dialogue", "movie scene", "episode",
                // Uploads of the audio alone show one still picture: as a canvas, the cover
                // zoomed and frozen.
                "audio", "visualizer", "visualiser", "visual", "official art track", "topic",
                "static", "testo", "letra", "paroles",
            )

        val queries =
            listOf(
                "\"$cleanTitle\" $cleanArtist official music video",
                "\"$cleanTitle\" $cleanArtist official video",
                "$cleanTitle $cleanArtist official video",
                "$cleanTitle $cleanArtist",
            )

        for (query in queries) {
            try {
                val result = YouTube.search(query, YouTube.SearchFilter.FILTER_VIDEO).getOrNull()
                val items = result?.items.orEmpty()

                val scored = items.mapNotNull { item ->
                    val itemTitle = item.title.lowercase(Locale.ROOT)
                    val itemArtists =
                        (item as? SongItem)?.artists.orEmpty().map { it.name.lowercase(Locale.ROOT) }

                    val hasNegative = negativeKeywords.any { neg ->
                        itemTitle.contains(neg) && !cleanTitle.lowercase(Locale.ROOT).contains(neg)
                    }
                    if (hasNegative) return@mapNotNull null

                    val lowerCleanTitle = cleanTitle.lowercase(Locale.ROOT)
                    val hasExactTitle = itemTitle.contains(lowerCleanTitle)
                    val matchedTitleKeywordsCount = titleKeywords.count { kw -> itemTitle.contains(kw) }

                    val titleMatches =
                        when {
                            hasExactTitle -> true
                            titleKeywords.isEmpty() -> true
                            titleKeywords.size <= 2 -> matchedTitleKeywordsCount == titleKeywords.size
                            else -> matchedTitleKeywordsCount.toFloat() / titleKeywords.size >= 0.75f
                        }
                    if (!titleMatches) return@mapNotNull null

                    val matchesArtist =
                        artistKeywords.isEmpty() ||
                            artistKeywords.any { kw -> itemTitle.contains(kw) } ||
                            itemArtists.any { a -> artistKeywords.any { kw -> a.contains(kw) } }

                    var score = 0
                    if (hasExactTitle) score += 50 else score += matchedTitleKeywordsCount * 15
                    if (matchesArtist) score += 40
                    if (itemTitle.contains("official music video") ||
                        itemTitle.contains("official video") ||
                        itemTitle.contains("official mv")
                    ) {
                        score += 40
                    } else if (itemTitle.contains("music video") || itemTitle.contains("mv")) {
                        score += 20
                    }
                    if (item is SongItem && item.isVideoSong) score += 35

                    if (score >= 80 && item.id.isNotBlank()) Pair(item, score) else null
                }

                val best = scored.maxByOrNull { it.second }?.first
                if (best != null) {
                    Timber.tag(TAG).d("Found verified official video: '${best.title}' id=${best.id}")
                    return best.id
                }
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "Error searching for official video query: $query")
            }
        }
        return null
    }

    suspend fun getCanvasForVideo(
        videoId: String,
        title: String? = null,
        artist: String? = null,
        durationSec: Long? = null,
        knownMusicVideoType: String? = null,
    ): CanvasArtwork? {
        if (videoId.isBlank() || videoId.length < 5) return null
        cache[videoId]?.let { return it }

        return withContext(Dispatchers.IO) {
            // An album track's "video" is its still cover: cropped and zoomed it replaced the
            // sharp cover with a softer copy of itself, so skip it up front.
            if (knownMusicVideoType == STATIC_ART_TYPE) return@withContext null

            val officialVideoId =
                if (!title.isNullOrBlank()) findOfficialVideoId(title, artist.orEmpty()) else null

            val targetVideoId = officialVideoId ?: videoId
            Timber.tag(TAG).d("Resolving canvas stream for $targetVideoId (original: $videoId)")

            var videoUrl: String? = null
            val needsVideoCheck = officialVideoId == null
            var isRealVideo = knownMusicVideoType != null
            var totalDurationSec: Long =
                if (targetVideoId == videoId) (durationSec?.takeIf { it > 0 } ?: 0L) else 0L

            val clients =
                listOf(
                    YouTubeClient.VISIONOS,
                    YouTubeClient.TVHTML5,
                    YouTubeClient.ANDROID_VR_1_65_10,
                    YouTubeClient.ANDROID_VR_1_43_32,
                )

            for (client in clients) {
                try {
                    val response = YouTube.player(videoId = targetVideoId, client = client).getOrNull()
                    if (needsVideoCheck) {
                        val type = response?.videoDetails?.musicVideoType
                        if (type == STATIC_ART_TYPE) {
                            Timber.tag(TAG).d("$targetVideoId is an album track: no canvas")
                            return@withContext null
                        }
                        if (type != null) isRealVideo = true
                    }
                    val streamingData = response?.streamingData ?: continue

                    if (totalDurationSec <= 0L) {
                        totalDurationSec = response.videoDetails?.lengthSeconds?.toLongOrNull() ?: 0L
                    }

                    val formats =
                        (streamingData.formats.orEmpty() + streamingData.adaptiveFormats).filter { format ->
                            val isVideo = format.width != null || format.mimeType.startsWith("video/")
                            val hasUrl = !format.url.isNullOrBlank()
                            isVideo && hasUrl
                        }

                    val candidate =
                        formats
                            .filter { it.mimeType.contains("mp4", ignoreCase = true) && (it.height ?: 0) in 1080..1440 }
                            .maxByOrNull { it.height ?: 0 }
                            ?: formats.filter { (it.height ?: 0) in 1080..1440 }.maxByOrNull { it.height ?: 0 }
                            ?: formats
                                .filter { it.mimeType.contains("mp4", ignoreCase = true) && (it.height ?: 0) in 720..1079 }
                                .maxByOrNull { it.height ?: 0 }
                            ?: formats.filter { (it.height ?: 0) in 720..1079 }.maxByOrNull { it.height ?: 0 }
                            ?: formats.filter { it.mimeType.contains("mp4", ignoreCase = true) }.maxByOrNull { it.height ?: 0 }
                            ?: formats.maxByOrNull { it.height ?: 0 }

                    if (candidate != null && !candidate.url.isNullOrBlank()) {
                        videoUrl = candidate.url
                        Timber.tag(TAG).d("Found ${candidate.height}p stream via ${client.clientName} for $targetVideoId")
                        break
                    }
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "Client ${client.clientName} failed for $targetVideoId")
                }
            }

            if (needsVideoCheck && !isRealVideo) {
                Timber.tag(TAG).d("Could not tell whether $targetVideoId is a real video: no canvas")
                return@withContext null
            }

            if (videoUrl.isNullOrBlank()) {
                Timber.tag(TAG).w("No video stream found for canvas $targetVideoId")
                return@withContext null
            }

            // Five seconds from the center of the video.
            val totalDurationMs = if (totalDurationSec > 0) totalDurationSec * 1000L else 180_000L
            val clipDurationMs = 5_000L
            val centerMs = totalDurationMs / 2
            val startMs = (centerMs - clipDurationMs / 2).coerceAtLeast(0L)
            val endMs = (startMs + clipDurationMs).coerceAtMost(totalDurationMs)

            val artwork =
                CanvasArtwork(
                    name = title,
                    artist = artist,
                    videoUrl = videoUrl,
                    clipStartMs = startMs,
                    clipEndMs = endMs,
                )

            cache[videoId] = artwork
            if (targetVideoId != videoId) cache[targetVideoId] = artwork
            artwork
        }
    }
}
