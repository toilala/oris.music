/*
 * Oris Music stream resolution.
 *
 * Oris direct-client implementation informed by the anonymous playback
 * Resolves a YouTube Music
 * video id to a playable audio stream through the app's InnerTubeXResolver
 * headers each resolved stream requires.
 */
package com.orismusic.client.utils

import com.orismusic.client.constants.AudioQuality
import java.io.IOException
import com.music.innertube.YouTube
import com.music.innertube.models.YouTubeClient.Companion.VISIONOS
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.CancellationException
import com.metrolist.innertubex.extraction.StreamResolveException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import timber.log.Timber

object YTPlayerUtils {
    private val visitorLock = Mutex()
    private val directHeaders = ConcurrentHashMap<String, Map<String, String>>()

    // Informed by foundation's anonymous visitor bootstrap and VISIONOS-first
    // strategy. A refusal is not treated as proof that an account is required.
    private suspend fun directAnonymous(videoId: String, maxKbps: Int, quiet: Boolean): PlaybackData? {
        visitorLock.withLock {
            if (YouTube.visitorData.isNullOrBlank()) {
                YouTube.refreshVisitorData().onFailure {
                    Timber.tag(TAG).w("Anonymous visitor bootstrap failed: ${it::class.simpleName}")
                }
            }
        }
        val response = YouTube.player(videoId, null, VISIONOS, null, null).getOrElse {
            if (it is CancellationException) throw it
            Timber.tag(TAG).w("Direct client request failed: ${it::class.simpleName}")
            return null
        }
        if (response.playabilityStatus.status != "OK") {
            val status = response.playabilityStatus.status
            val reason = response.playabilityStatus.reason.orEmpty()
                .replace(Regex("[\\r\\n]+"), " ").take(240)
            if (!quiet) PlaybackDiagnostic.reportFailure("YouTube refused the guest request ($status). $reason", videoId)
            Timber.tag(TAG).w("Direct client refusal: status=$status reason=$reason")
            if (status == "LOGIN_REQUIRED" && reason.contains("bot", ignoreCase = true)) {
                throw GuestAccessRefused("YouTube asked this connection to confirm it is not a bot. Automatic retries stopped. This does not mean all songs require sign-in.")
            }
            Timber.tag(TAG).w("Direct VISIONOS status=${response.playabilityStatus.status}")
            return null
        }
        // The same response that resolved the stream says how many views the video has. Kept so
        // the player can show it: the number comes from YouTube, never from anything we invent.
        SongViews.note(videoId, response.videoDetails?.viewCount)
        val formats = response.streamingData?.adaptiveFormats.orEmpty().filter {
            it.isAudio && it.isOriginal && !it.url.isNullOrBlank() &&
                it.signatureCipher.isNullOrBlank() && it.cipher.isNullOrBlank() &&
                android.net.Uri.parse(it.url).getQueryParameter("n") == null
        }
        // A stream this device cannot decode is never worth its bitrate, and a track whose last
        // stream would not play comes back AAC only: pick what can play first, then the highest
        // bitrate under the cap.
        val strictAac = preferAacFor.contains(videoId)
        fun playable(mime: String?): Boolean = canDecode(mime) && !(strictAac && isOpusMime(mime))
        val usable = formats.filter { playable(it.mimeType) }.ifEmpty { formats }
        // No cap means every playable format is in play; a cap keeps the highest one under it.
        val under = if (maxKbps <= 0) usable else usable.filter { it.bitrate.toLong() <= maxKbps.toLong() * 1000 }.ifEmpty { usable }
        val format = under.maxWithOrNull(compareBy({ playable(it.mimeType) }, { it.bitrate })) ?: return null
        val url = format.url ?: return null
        val uri = android.net.Uri.parse(url)
        if (uri.scheme != "https" || uri.host?.endsWith(".googlevideo.com") != true) return null
        if (directHeaders.size > 64) directHeaders.clear()
        directHeaders[url] = mapOf(
            "User-Agent" to VISIONOS.userAgent,
            "Accept" to "*/*",
            "Accept-Language" to "en-US,en;q=0.9",
            "Referer" to "https://www.youtube.com/",
            "Origin" to "https://www.youtube.com",
        )
        Timber.tag(TAG).d("Resolved $videoId via VISIONOS-direct (${format.bitrate / 1000}kbps)")
        return PlaybackData(url, videoId, mimeType = format.mimeType.substringBefore(';'), bitrate = format.bitrate)
    }
    private const val TAG = "YTPlayerUtils"

    @Volatile var forceOpusEnabled: Boolean = false

    @Volatile
    var playbackEngine: PlaybackEngine = PlaybackEngine.AUTO

    data class PlaybackData(
        val streamUrl: String,
        val cacheKey: String?,
        val isHls: Boolean = false,
        val isDash: Boolean = false,
        val widevineLicense: String? = null,
        val decryptionKey: String? = null,
        val mimeType: String = "audio/mp4",
        val bitrate: Int = 0,
    )

    fun initialize() {
        // Engine warmup is owned by OrisApp through InnerTubeXResolver.init().
    }

    /** Fresh resolutions, kept briefly so retries and the next song cost no network. */
    internal val resolved = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, PlaybackData>>()
    private const val RESOLVED_TTL_MS = 10 * 60 * 1000L

    /** Hard bound on one resolve attempt, so failure feedback reaches the user in seconds
     *  even when the OS still shows a network but packets go nowhere. */
    // Var (not const) so unit tests can shrink it; production leaves the default.
    internal var resolveTimeoutMs = 30_000L

    /** How long the catalog waits for the direct route before it starts its own leg. A track
     *  the direct route serves never touches the catalog; a slow one still starts its fallback
     *  well inside the direct route's old leash. Var so unit tests can shrink it. */
    internal var catalogHeadStartMs = 1_200L

    /** The format of the last stream handed to the player. A playback error can then be read
     *  against the format it failed on instead of guessing from the error alone. */
    @Volatile
    var lastResolvedMime: String? = null

    /** Whether this device has a decoder for Opus at all. The codec list does not change while
     *  the app runs, so it is read once. Unknown means yes: a device we cannot ask is not a
     *  device to narrow the choice on. */
    private val hasOpusDecoder: Boolean by lazy {
        runCatching {
            android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals("audio/opus", ignoreCase = true) }
            }
        }.getOrDefault(true)
    }

    /** Tracks whose last stream would not play, so the next resolve asks for AAC instead of
     *  handing the player the same format again. */
    private val preferAacFor = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /** The next resolve of this track asks for AAC, and skips an Opus stream if it is offered. */
    fun markFormatFailed(videoId: String) {
        preferAacFor.add(videoId)
    }

    /** True for the Opus-in-WebM family, the one a device without an Opus decoder cannot play. */
    internal fun isOpusMime(mime: String?): Boolean {
        val m = mime?.lowercase().orEmpty()
        return m.contains("opus") || m.contains("webm")
    }

    /** True when this device can decode a stream of this format. */
    internal fun canDecode(mime: String?): Boolean = if (isOpusMime(mime)) hasOpusDecoder else true

    /** Forget a resolved stream, for example after it failed to play. */
    fun evict(videoId: String) {
        resolved.keys.removeIf { it.startsWith("$videoId|") }
    }

    /** A stream that got refused at fetch time (416, cut body) usually means that client
     *  family is being throttled, so a fresh URL of the same kind will likely fail too.
     *  Remember briefly; the next resolve tries another client family instead. */
    private val directFetchFailedAt = ConcurrentHashMap<String, Long>()
    private const val DIRECT_FETCH_FAILURE_TTL_MS = 10 * 60 * 1000L
    fun markFetchFailed(videoId: String) {
        if (directFetchFailedAt.size > 128) directFetchFailedAt.clear()
        directFetchFailedAt[videoId] = System.currentTimeMillis()
        // A refused stream can also mean the visitor token itself is being throttled, so the
        // next resolve bootstraps a fresh one instead of reusing a poisoned token.
        YouTube.visitorData = null
    }

    /**
     * How often the media host has refused a freshly minted URL for a track, with the time of
     * the last refusal. A refusal of the direct route makes the next resolve take the catalog,
     * so a count of two means both routes have been refused for this track and another attempt
     * would only repeat the same answer.
     */
    private val mediaRefusals = ConcurrentHashMap<String, Pair<Int, Long>>()
    private const val REFUSAL_WINDOW_MS = 10 * 60 * 1000L

    fun noteMediaRefusal(videoId: String): Int {
        if (mediaRefusals.size > 128) mediaRefusals.clear()
        val now = System.currentTimeMillis()
        val previous = mediaRefusals[videoId]
        val count = if (previous != null && now - previous.second < REFUSAL_WINDOW_MS) previous.first + 1 else 1
        mediaRefusals[videoId] = count to now
        return count
    }

    /** Refusals still inside the window; zero once it has passed. */
    fun mediaRefusalCount(videoId: String): Int {
        val entry = mediaRefusals[videoId] ?: return 0
        return if (System.currentTimeMillis() - entry.second < REFUSAL_WINDOW_MS) entry.first else 0
    }

    /** A stream that played clears the track's refusals. */
    fun clearMediaRefusals(videoId: String) {
        mediaRefusals.remove(videoId)
    }

    /** Forget a resolved stream by its minted media address, for example after the
     *  media fetch was refused. Covers both minting stages. */
    internal fun evictUrl(url: String) {
        directHeaders.remove(url)
        resolved.entries.removeIf { it.value.second.streamUrl == url }
    }

    /** Warm the resolver for an upcoming song; failures are ignored. */
    suspend fun prefetch(videoId: String, audioQuality: AudioQuality, context: android.content.Context) {
        runCatching { getPlaybackData(videoId, audioQuality, context, quiet = true) }
    }

    /**
     * Resolve [videoId] to a playable audio stream.
     *
     * Throws [IOException] when no stream can be resolved so the loading
     * DataSource fails the request cleanly instead of playing silence.
     */
    suspend fun getPlaybackData(
        videoId: String,
        audioQuality: AudioQuality,
        context: android.content.Context,
        quiet: Boolean = false,
    ): PlaybackData {
        val maxKbps = when (audioQuality) {
            AudioQuality.LOW -> 64
            AudioQuality.MEDIUM -> 128
            // Auto asks for the best stream the host offers; the player takes what arrives.
            AudioQuality.AUTO -> 0
            AudioQuality.HIGH -> 256
            else -> Int.MAX_VALUE
        }
        return getPlaybackDataKbps(videoId, maxKbps, context, quiet)
    }

    /** Resolve at an explicit bitrate cap; the adaptive picker computes the cap from the
     *  stream-quality setting, the measured connection speed and recent failures. */
    suspend fun getPlaybackDataKbps(
        videoId: String,
        maxKbps: Int,
        context: android.content.Context,
        quiet: Boolean = false,
    ): PlaybackData = withContext(IO) {
        val key = "$videoId|$maxKbps"
        resolved[key]?.let { (at, data) ->
            if (System.currentTimeMillis() - at < RESOLVED_TTL_MS) {
                Timber.tag(TAG).d("Reusing fresh stream for $videoId")
                return@withContext data
            }
        }
        val data = resolveFresh(videoId, maxKbps, context, quiet)
        resolved[key] = System.currentTimeMillis() to data
        data
    }

    // Test seams. Production never overrides these; unit tests use them to drive
    // failure paths deterministically without a network.
    internal var networkOnline: (android.content.Context) -> Boolean = { ctx ->
        val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val active = cm.activeNetwork
        active != null &&
            cm.getNetworkCapabilities(active)?.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }
    internal val defaultResolveStage: suspend (String, Int, Boolean, Int) -> PlaybackData =
        { v, k, q, a -> resolveInner(v, k, q, a) }
    internal var resolveStage: suspend (String, Int, Boolean, Int) -> PlaybackData = defaultResolveStage
    internal val defaultDirectStage: suspend (String, Int, Boolean) -> PlaybackData? =
        { v, k, q -> directAnonymous(v, k, q) }
    internal var directStage: suspend (String, Int, Boolean) -> PlaybackData? = defaultDirectStage
    internal val defaultExtractStage: suspend (String, Int) -> InnerTubeXResolver.Extracted? =
        { v, k ->
            InnerTubeXResolver.extract(
                videoId = v,
                maxKbps = k,
                requireM4a = !hasOpusDecoder || preferAacFor.contains(v),
            )
        }
    internal var extractStage: suspend (String, Int) -> InnerTubeXResolver.Extracted? = defaultExtractStage

    private suspend fun resolveFresh(
        videoId: String,
        maxKbps: Int,
        context: android.content.Context,
        quiet: Boolean,
    ): PlaybackData = withContext(IO) {
        if (!quiet) PlaybackDiagnostic.report("Resolving selected song anonymously...")
        if (!quiet) {
            val tier = if (maxKbps <= 0) "none, best the host offers" else "$maxKbps kbps"
            PlaybackDiagnostic.note("stream cap: $tier")
        }
        val attempt = PlaybackDiagnostic.beginResolveAttempt(videoId)
        Timber.tag(TAG).d("Resolving stream for $videoId (maxKbps=$maxKbps, attempt=r$attempt)")
        // Fail fast when the OS reports no network at all. OS state can only prove
        // absence, never reachability, so this only short-circuits doomed attempts.
        if (!networkOnline(context)) {
            PlaybackDiagnostic.endResolveAttempt(videoId, attempt, "failed: no network (OS)")
            if (!quiet) PlaybackDiagnostic.reportFailure("No playable stream came back. NETWORK", videoId)
            throw IOException("Cannot resolve $videoId: no network")
        }
        val startedAt = System.nanoTime()
        try {
            return@withContext withTimeout(resolveTimeoutMs) {
                resolveStage(videoId, maxKbps, quiet, attempt)
            }.also { Timber.tag(TAG).d("Resolved $videoId (r$attempt) in ${(System.nanoTime() - startedAt) / 1_000_000}ms") }
        } catch (timeout: TimeoutCancellationException) {
            Timber.tag(TAG).w("Resolve of $videoId (r$attempt) timed out after ${(System.nanoTime() - startedAt) / 1_000_000}ms")
            PlaybackDiagnostic.endResolveAttempt(videoId, attempt, "failed: timed out after ${resolveTimeoutMs / 1000}s")
            if (!quiet) PlaybackDiagnostic.reportFailure("No playable stream came back. TIMED OUT", videoId)
            throw IOException("Cannot resolve $videoId: timed out", timeout)
        }
    }

    /** One leg of the race, carrying what it produced and how long it took. */
    private sealed interface Leg {
        class Direct(val data: PlaybackData, val ms: Long) : Leg
        class DirectEmpty(val ms: Long) : Leg
        class DirectRefused(val refused: GuestAccessRefused, val ms: Long) : Leg
        class Catalog(val extracted: InnerTubeXResolver.Extracted, val ms: Long) : Leg
        class CatalogEmpty(val ms: Long) : Leg
        class CatalogFailed(val failure: Throwable, val ms: Long) : Leg
    }

    private fun elapsedMs(startedAt: Long): Long = (System.nanoTime() - startedAt) / 1_000_000

    /**
     * Resolve through the direct guest route first, with the catalog as a fallback that starts
     * on a short head start rather than waiting for the direct route to give up.
     *
     * The catalog costs real extraction work on every song, so it is not asked for a track the
     * direct route serves: it waits [catalogHeadStartMs] for the direct answer, or for the
     * direct route to settle early (a refusal or an empty answer releases it at once). A slow
     * direct route therefore starts its fallback at the head start instead of the old four
     * second leash, and the first usable answer wins while the loser is cancelled.
     */
    private suspend fun resolveInner(
        videoId: String,
        maxKbps: Int,
        quiet: Boolean,
        attempt: Int,
    ): PlaybackData = coroutineScope {
        val directFailedAt = directFetchFailedAt[videoId]
        val directThrottled = directFailedAt != null && System.currentTimeMillis() - directFailedAt < DIRECT_FETCH_FAILURE_TTL_MS
        if (directThrottled && !quiet) {
            PlaybackDiagnostic.report("The direct stream was refused mid-play earlier; trying the catalog instead.")
        }
        val legs = Channel<Leg>(Channel.UNLIMITED)
        // Completed when the direct route has its answer, so the catalog can skip its head
        // start instead of waiting it out after a fast refusal.
        val directSettled = CompletableDeferred<Unit>()
        // A refusal of the direct route rules out that route, not the connection: the catalog
        // is the supported fallback for a challenged one (innertubex classifies LOGIN_REQUIRED
        // as a per-client token failure, not a stop signal).
        val directJob = if (directThrottled) null else launch(IO) {
            val started = System.nanoTime()
            val leg = try {
                val data = directStage(videoId, maxKbps, quiet)
                if (data != null) Leg.Direct(data, elapsedMs(started)) else Leg.DirectEmpty(elapsedMs(started))
            } catch (refused: GuestAccessRefused) {
                Leg.DirectRefused(refused, elapsedMs(started))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                Timber.tag(TAG).i("stage direct threw ${failure::class.simpleName} in ${elapsedMs(started)}ms for $videoId")
                Leg.DirectEmpty(elapsedMs(started))
            }
            // Only a route that did not answer releases the catalog early; a direct success
            // leaves the catalog parked so the loop can cancel it before it costs anything.
            if (leg !is Leg.Direct) directSettled.complete(Unit)
            legs.send(leg)
        }
        val catalogJob = launch(IO) {
            // Head start: never charge the catalog's extraction for a track the direct route
            // serves. A refusal or an empty direct answer releases this at once.
            if (directJob != null) withTimeoutOrNull(catalogHeadStartMs) { directSettled.await() }
            val started = System.nanoTime()
            val leg = try {
                val extracted = extractStage(videoId, maxKbps)
                if (extracted != null) Leg.Catalog(extracted, elapsedMs(started)) else Leg.CatalogEmpty(elapsedMs(started))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Throwable) {
                Leg.CatalogFailed(failure, elapsedMs(started))
            }
            legs.send(leg)
        }
        var remaining = (if (directJob != null) 1 else 0) + 1
        var winner: PlaybackData? = null
        var guestRefusal: GuestAccessRefused? = null
        var catalogFailure: Throwable? = null
        while (remaining > 0 && winner == null) {
            when (val leg = legs.receive()) {
                is Leg.Direct -> {
                    Timber.tag(TAG).i("stage direct won in ${leg.ms}ms for $videoId")
                    lastResolvedMime = leg.data.mimeType
                    PlaybackDiagnostic.endResolveAttempt(videoId, attempt, "ok VISIONOS-direct")
                    if (!quiet) PlaybackDiagnostic.report("Stream resolved through VISIONOS-direct at ${leg.data.bitrate / 1000} kbps. Listen and check that the playback time advances.")
                    winner = leg.data
                }
                is Leg.DirectEmpty -> Timber.tag(TAG).i("stage direct empty in ${leg.ms}ms for $videoId")
                is Leg.DirectRefused -> {
                    Timber.tag(TAG).i("stage direct refused in ${leg.ms}ms for $videoId")
                    guestRefusal = leg.refused
                }
                is Leg.Catalog -> {
                    Timber.tag(TAG).i("stage catalog won via ${leg.extracted.clientName} in ${leg.ms}ms for $videoId")
                    lastResolvedMime = leg.extracted.mimeType
                    PlaybackDiagnostic.endResolveAttempt(
                        videoId,
                        attempt,
                        "ok ${leg.extracted.clientName} pot=${InnerTubeXResolver.poTokenReady}",
                    )
                    Timber.tag(TAG).d("Resolved $videoId via ${leg.extracted.clientName} (${leg.extracted.kbps}kbps ${leg.extracted.mimeType})")
                    if (!quiet) PlaybackDiagnostic.report("Stream resolved through ${leg.extracted.clientName} at ${leg.extracted.kbps} kbps. Listen and check that playback time advances.")
                    winner = playbackDataOf(videoId, leg.extracted)
                }
                is Leg.CatalogEmpty -> {
                    Timber.tag(TAG).i("stage catalog empty in ${leg.ms}ms for $videoId")
                    catalogFailure = null
                }
                is Leg.CatalogFailed -> {
                    Timber.tag(TAG).i("stage catalog failed in ${leg.ms}ms for $videoId: ${leg.failure.reasonOrName()}")
                    catalogFailure = leg.failure
                }
            }
            remaining--
        }
        // Abandon whichever route did not answer. Cancelling here is what keeps the race from
        // leaving a second extraction running behind a song that already plays.
        directJob?.cancel()
        catalogJob?.cancel()
        winner ?: throw noStreamFailure(videoId, attempt, quiet, guestRefusal, catalogFailure)
    }

    private fun playbackDataOf(videoId: String, extracted: InnerTubeXResolver.Extracted): PlaybackData = PlaybackData(
        streamUrl = extracted.url,
        cacheKey = videoId,
        mimeType = extracted.mimeType.substringBefore(';').ifBlank { "audio/mp4" },
        bitrate = extracted.bitrate ?: extracted.kbps * 1000,
    )

    /** Outcomes that mean YouTube answered and refused this track for that client. A client that
     *  simply was not selected is not a refusal and stays in the catalog. */
    private fun String.isRefusal(): Boolean {
        val outcome = lowercase()
        return outcome.contains("no_playable") || outcome.contains("po_token_unavailable") ||
            outcome.contains("unsupported") || outcome.contains("forbidden") ||
            outcome.contains("login_required")
    }

    private fun Throwable.reasonOrName(): String = when (this) {
        is StreamResolveException -> reason.name
        else -> this::class.simpleName.orEmpty()
    }

    /** What to throw when both routes came back empty: the catalog's reason when it gave one,
     *  with the direct refusal kept on the error so retry suppression still engages. */
    private fun noStreamFailure(
        videoId: String,
        attempt: Int,
        quiet: Boolean,
        guestRefusal: GuestAccessRefused?,
        catalogFailure: Throwable?,
    ): IOException {
        val streamFailure = catalogFailure as? StreamResolveException
        if (streamFailure == null) {
            PlaybackDiagnostic.endResolveAttempt(videoId, attempt, "failed: no playable stream")
            if (!quiet) PlaybackDiagnostic.reportFailure(guestRefusal?.message ?: "No playable stream came back. UNKNOWN", videoId)
            return IOException("No playable stream found for $videoId").also { io -> guestRefusal?.let(io::addSuppressed) }
        }
        PlaybackDiagnostic.endResolveAttempt(videoId, attempt, "failed: ${streamFailure.reason}")
        if (!quiet) PlaybackDiagnostic.reportFailure(guestRefusal?.message ?: "No playable stream came back. ${streamFailure.reason}", videoId)
        Timber.tag(TAG).w("Extraction failed for $videoId: ${streamFailure.reason}")
        val tokenReady = InnerTubeXResolver.poTokenReady
        streamFailure.diagnostics?.attempts?.forEach { attempt ->
            Timber.tag(TAG).w("Client ${attempt.clientName}/${attempt.profileId}: ${attempt.outcome}")
            // The sweep just told us which clients answered and refused this track. Remember them
            // so the next attempt for the same song starts past them instead of repeating them.
            val profileId = attempt.profileId
            if (profileId != null && attempt.outcome.isRefusal()) {
                InnerTubeXResolver.exclude(videoId, profileId)
            }
            PlaybackDiagnostic.note(
                "client ${attempt.clientName}/${profileId ?: "-"} ${attempt.outcome} pot=$tokenReady",
            )
        }
        // The sweep just told us which client families exist; a later resolve can narrow to the
        // one that works instead of paying the whole sweep again.
        InnerTubeXResolver.rememberTried(streamFailure.diagnostics?.attempts?.mapNotNull { it.profileId }.orEmpty())
        // ExoPlayer's loading contract expects IOException for a normal network or extraction
        // failure, not an unexpected runtime exception.
        return IOException("Cannot resolve $videoId: ${streamFailure.reason}", streamFailure).also { io ->
            guestRefusal?.let(io::addSuppressed)
        }
    }

    /**
     * Resolve [videoId] to a muxed (picture and sound in one file) stream for video mode.
     * Video sits on top of audio playback, so this never throws: null means the song has
     * no usable video and the button stays hidden.
     */
    suspend fun getVideoPlaybackData(videoId: String): PlaybackData? = withContext(IO) {
        resolved["$videoId|video"]?.let { (at, data) ->
            if (System.currentTimeMillis() - at < RESOLVED_TTL_MS) return@withContext data
        }
        val data = runCatching {
            withTimeout(resolveTimeoutMs) { resolveVideo(videoId) }
        }.getOrElse {
            if (it is CancellationException && it !is TimeoutCancellationException) throw it
            Timber.tag(TAG).w("Video resolve failed for $videoId: ${it::class.simpleName}")
            null
        } ?: return@withContext null
        resolved["$videoId|video"] = System.currentTimeMillis() to data
        data
    }

    private suspend fun resolveVideo(videoId: String): PlaybackData? {
        visitorLock.withLock {
            if (YouTube.visitorData.isNullOrBlank()) {
                YouTube.refreshVisitorData().onFailure {
                    Timber.tag(TAG).w("Anonymous visitor bootstrap failed: ${it::class.simpleName}")
                }
            }
        }
        // The picture plays muted over the song, so a video-only stream is as good as a muxed one.
        // Each client is tried in turn: one that refuses or returns nothing usable falls through to the next.
        val clients = listOf(
            VISIONOS,
            com.music.innertube.models.YouTubeClient.ANDROID_VR_1_65_10,
            com.music.innertube.models.YouTubeClient.TVHTML5,
            com.music.innertube.models.YouTubeClient.ANDROID_VR_1_43_32,
        )
        for (client in clients) {
            val response = try {
                YouTube.player(videoId, null, client, null, null).getOrNull()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            } ?: continue
            if (response.playabilityStatus.status != "OK") continue
            SongViews.note(videoId, response.videoDetails?.viewCount)
            val streaming = response.streamingData ?: continue
            val pictures = (streaming.formats.orEmpty() + streaming.adaptiveFormats).filter {
                (it.width != null || it.mimeType.startsWith("video/")) && !it.url.isNullOrBlank() &&
                    it.signatureCipher.isNullOrBlank() && it.cipher.isNullOrBlank()
            }
            // Streams without the throttling parameter first: the others can stall.
            val open = pictures.filter { android.net.Uri.parse(it.url).getQueryParameter("n") == null }
            val pool = open.ifEmpty { pictures }
            val format = pool.filter { (it.height ?: 0) in 1..720 && it.mimeType.contains("mp4", ignoreCase = true) }.maxByOrNull { it.height ?: 0 }
                ?: pool.filter { (it.height ?: 0) in 1..720 }.maxByOrNull { it.height ?: 0 }
                ?: pool.minByOrNull { it.height ?: Int.MAX_VALUE }
                ?: continue
            val url = format.url ?: continue
            val uri = android.net.Uri.parse(url)
            if (uri.scheme != "https" || uri.host?.endsWith(".googlevideo.com") != true) continue
            if (directHeaders.size > 64) directHeaders.clear()
            directHeaders[url] = mapOf(
                "User-Agent" to client.userAgent,
                "Accept" to "*/*",
                "Accept-Language" to "en-US,en;q=0.9",
                "Referer" to "https://www.youtube.com/",
                "Origin" to "https://www.youtube.com",
            )
            Timber.tag(TAG).d("Resolved video for $videoId via ${client.clientName} (${format.qualityLabel})")
            return PlaybackData(url, videoId, mimeType = format.mimeType.substringBefore(';'), bitrate = format.bitrate)
        }
        return null
    }

    /** Headers a media fetch for [url] must carry, when the engine minted it. */
    fun headersFor(url: String): Map<String, String> =
        directHeaders[url] ?: InnerTubeXResolver.headersFor(url) ?: emptyMap()

    enum class PlaybackEngine {
        POTOKEN,
        BRAVEPIPE,
        AUTO,
    }
}

/**
 * What YouTube says a song's video has been viewed. Filled from the player response that resolved
 * the stream, so it costs no extra request, and shown on the player beside the artist. A song
 * whose count we have not seen shows nothing rather than a number we made up.
 */
object SongViews {
    private val counts = androidx.compose.runtime.mutableStateMapOf<String, Long>()

    fun note(videoId: String, raw: String?) {
        val n = raw?.toLongOrNull() ?: return
        if (n > 0L) counts[videoId] = n
    }

    fun of(videoId: String?): Long? = videoId?.let { counts[it] }

    /** 1.2M views, 340K views, 87 views. */
    fun format(count: Long): String {
        val text = when {
            count >= 1_000_000_000L -> oneDecimal(count / 1_000_000_000.0) + "B"
            count >= 1_000_000L -> oneDecimal(count / 1_000_000.0) + "M"
            count >= 1_000L -> oneDecimal(count / 1_000.0) + "K"
            else -> count.toString()
        }
        return "$text views"
    }

    private fun oneDecimal(value: Double): String {
        val rounded = Math.round(value * 10.0) / 10.0
        return if (rounded == Math.floor(rounded)) rounded.toLong().toString()
        else java.lang.String.format(java.util.Locale.US, "%.1f", rounded)
    }
}
