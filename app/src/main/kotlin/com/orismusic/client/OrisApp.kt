package com.orismusic.client

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.datastore.preferences.core.edit
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.toBitmap
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.svg.SvgDecoder
import coil3.request.CachePolicy
import coil3.request.allowHardware
import coil3.request.crossfade
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltAndroidApp
class OrisApp : Application(), SingletonImageLoader.Factory {

    @Inject
    lateinit var applicationScope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        com.orismusic.client.lyrics.LyricsRepository.init(this)

        if (BuildConfig.DEBUG) {
            Timber.plant(Timber.DebugTree())
        }

        // Initialize notification channel for media playback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "media_playback",
                getString(R.string.media_playback_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.media_playback_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(channel)
        }

        // Warm the playback engine (player config, cipher, PoToken) off the first tap path.
        runCatching { com.orismusic.client.utils.InnerTubeXResolver.init(this) }

        applicationScope.launch(Dispatchers.IO) {
            // Background initialization tasks
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // Covers are cheap to keep and expensive to fetch again, so only a real low-memory signal
        // trims them. Going to the background used to empty three quarters of the cache every
        // time the app was left, and every cover then had to be fetched a second time.
        if (level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
            level == android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
        ) {
            SingletonImageLoader.get(this).memoryCache?.let { cache ->
                cache.trimToSize(cache.size / 2)
            }
        }
    }

    /** How many times each address has been asked for again after a failure. */
    private val retryCount = java.util.concurrent.ConcurrentHashMap<String, Int>()

    private val retryScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO,
    )

    override fun newImageLoader(context: PlatformContext): ImageLoader {
        return ImageLoader.Builder(this).apply {
            components {
                add(SvgDecoder.Factory())
                add(com.orismusic.client.ui.components.YouTubeThumbnailFallbackInterceptor())
            }
            crossfade(300)
            allowHardware(Build.VERSION.SDK_INT >= Build.VERSION_CODES.P)
            // Every cover the app decodes is kept for the media session too: the card and the
            // notification then answer from memory instead of fetching the thumbnail again.
            eventListener(
                object : coil3.EventListener() {
                    // A picture that failed is asked for again, twice, instead of leaving a hole
                    // where artwork should be. Covers and list thumbnails both come through here.
                    override fun onError(request: coil3.request.ImageRequest, result: coil3.request.ErrorResult) {
                        val url = request.data as? String ?: return
                        if (!url.startsWith("http")) return
                        val tries = retryCount[url] ?: 0
                        if (tries >= 2) return
                        retryCount[url] = tries + 1
                        Timber.tag("OrisCover").i("retry ${tries + 1} for ${url.substringAfter("//").substringBefore("/")}")
                        retryScope.launch {
                            kotlinx.coroutines.delay(1200L * (tries + 1))
                            SingletonImageLoader.get(this@OrisApp).execute(request)
                        }
                    }

                    override fun onSuccess(request: coil3.request.ImageRequest, result: coil3.request.SuccessResult) {
                        val url = request.data as? String ?: return
                        if (!url.startsWith("http")) return
                        // Only the cover the player is showing is worth copying: the session and the
                        // card need that one, and copying every thumbnail turned each screen into
                        // megabytes of bitmap churn that evicted the covers it had just cached.
                        if (!com.orismusic.client.playback.SessionArtCache.wants(url)) return
                        val bitmap = runCatching { result.image.toBitmap() }.getOrNull() ?: return
                        com.orismusic.client.playback.SessionArtCache.remember(url, bitmap)
                    }
                }
            )

            memoryCache {
                MemoryCache.Builder()
                    .maxSizePercent(context, 0.30)
                    .build()
            }
            diskCache(
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil"))
                    .maxSizeBytes(
                        getSharedPreferences("storage", Context.MODE_PRIVATE)
                            .getInt("image_cache_mb", 256)
                            .coerceIn(32, 4096) * 1024 * 1024L
                    )
                    .build()
            )
        }.build()
    }
}