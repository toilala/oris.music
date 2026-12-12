/*
 * (ListenBrainz only: Last.fm, device-connect handoff and multi-account support dropped;
 * settings-driven; JSON-file pending store)
 */

package com.orismusic.client.scrobble

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import kotlin.math.min

data class ScrobbleSong(
    val id: String,
    val title: String,
    val artist: String,
    val album: String? = null,
    val durationSeconds: Long? = null,
    val isLive: Boolean = false,
)

data class ScrobbleAccount(
    val account: String,
    val credential: String,
)

class ScrobbleManager(
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val monotonicClock: () -> Long = { System.nanoTime() / 1_000_000L },
) {
    private var scrobbleJob: Job? = null
    private var totalPlayedMs = 0L
    private var lastUpdateMs: Long? = null
    private var currentSong: ScrobbleSong? = null
    private var isScrobbled = false

    private var isScrobbleInFlight = false
    private var songGeneration = 0L
    private var songStartedAtTimestamp = 0L

    @Volatile private var reportingEnabled = true

    @Volatile private var reportingGeneration = 0L

    private val submissionMutex = Mutex()

    private val retryChanges = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            PendingScrobbleStore.changes.collect { retryChanges.trySend(Unit) }
        }
        scope.launch {
            delay(5_000L)
            while (isActive) {
                val next =
                    try {
                        retryPendingScrobbles()
                        retryChanges.tryReceive()
                        val account = currentAccount()
                        if (reportingEnabled && account != null) {
                            PendingScrobbleStore.all()
                                .filter { it.account == account.account }
                                .minOfOrNull { (it.nextAttemptAtMs - clock()).takeIf { remaining -> remaining > 0L } ?: BASE_RETRY_MS }
                        } else {
                            null
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        retryChanges.tryReceive()
                        BASE_RETRY_MS
                    }
                if (next == null) retryChanges.receive() else withTimeoutOrNull(next) { retryChanges.receive() }
            }
        }
    }

    /** Called when scrobbling settings change so pending work and tickers re-evaluate. */
    fun onSettingsChanged() {
        retryChanges.trySend(Unit)
        val song = currentSong
        if (reportingEnabled && lastUpdateMs != null && song != null && !isScrobbled) {
            updatePlayedTime()
            updateNowPlaying(song)
            startTicker()
        }
    }

    fun setReportingEnabled(
        enabled: Boolean,
        song: ScrobbleSong?,
        playing: Boolean,
    ) {
        if (reportingEnabled == enabled) return
        reportingEnabled = enabled
        reportingGeneration++
        retryChanges.trySend(Unit)
        if (!enabled) {
            updatePlayedTime()
            lastUpdateMs = null
            scrobbleJob?.cancel()
            scrobbleJob = null
            return
        }
        if (song != null && playing) {
            if (currentSong?.id != song.id) {
                onSongStart(song)
            } else {
                lastUpdateMs = monotonicClock()
                if (!isScrobbled) updateNowPlaying(song)
                startTicker()
            }
        }
    }

    fun onSongStart(song: ScrobbleSong?) {
        if (song == null || currentSong?.id == song.id) return
        startPlaybackInstance(song)
    }

    private fun startPlaybackInstance(song: ScrobbleSong) {
        onSongStop()
        currentSong = song
        songGeneration++
        totalPlayedMs = 0L
        lastUpdateMs = monotonicClock()
        isScrobbled = false
        isScrobbleInFlight = false
        songStartedAtTimestamp = clock() / 1000
        if (reportingEnabled) {
            updateNowPlaying(song)
            startTicker()
        }
    }

    fun onSongResume(song: ScrobbleSong) {
        if (currentSong?.id != song.id) {
            onSongStart(song)
            return
        }
        updatePlayedTime()
        currentSong = if (song.isLive) song else song.copy(durationSeconds = song.durationSeconds?.takeIf { it > 0L } ?: currentSong?.durationSeconds)
        lastUpdateMs = monotonicClock()
        if (reportingEnabled) startTicker()
    }

    fun onSongPause() {
        updatePlayedTime()
        lastUpdateMs = null
        if (reportingEnabled) checkScrobble()
        scrobbleJob?.cancel()
        scrobbleJob = null
    }

    fun onSongStop() {
        updatePlayedTime()
        if (reportingEnabled) checkScrobble()
        songGeneration++
        scrobbleJob?.cancel()
        scrobbleJob = null
        currentSong = null
        lastUpdateMs = null
    }

    private fun startTicker() {
        scrobbleJob?.cancel()
        scrobbleJob = null
        val song = currentSong ?: return
        val remainingMs = (scrobbleThresholdMs(song) ?: return) - totalPlayedMs
        if (currentAccount() == null) return
        scrobbleJob =
            scope.launch {
                delay(remainingMs.coerceAtLeast(0L))
                updatePlayedTime()
                checkScrobble()
            }
    }

    private fun updatePlayedTime() {
        val previous = lastUpdateMs ?: return
        val now = monotonicClock()
        totalPlayedMs += (now - previous).coerceAtLeast(0L)
        lastUpdateMs = now
    }

    private fun checkScrobble() {
        val song = currentSong ?: return
        if (!reportingEnabled || isScrobbled) return
        val thresholdMs = scrobbleThresholdMs(song) ?: return
        if (totalPlayedMs >= thresholdMs) scrobbleSong(song)
    }

    private fun scrobbleThresholdMs(song: ScrobbleSong): Long? {
        if (song.isLive) return null
        val duration = song.durationSeconds?.takeIf { it > 0L && it >= ScrobbleSettings.minDurationSeconds } ?: return null
        return min(
            (duration * 1000 * ScrobbleSettings.delayPercent).toLong(),
            ScrobbleSettings.maxDelaySeconds * 1000L,
        )
    }

    private fun scrobbleSong(song: ScrobbleSong) {
        val account = currentAccount() ?: return
        if (!reportingEnabled || isScrobbled || isScrobbleInFlight) return
        isScrobbleInFlight = true
        val generation = songGeneration
        val timestamp = songStartedAtTimestamp
        launchScrobble(song, timestamp, "$timestamp:$generation:${clock()}", account) { completed ->
            if (generation == songGeneration) {
                if (completed) isScrobbled = true
                isScrobbleInFlight = false
            }
        }
    }

    private fun launchScrobble(
        song: ScrobbleSong,
        timestamp: Long,
        submissionId: String,
        account: ScrobbleAccount,
        onFinished: ((Boolean) -> Unit)? = null,
    ) {
        val reportingGeneration = reportingGeneration
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            var shouldMarkScrobbled = false
            var persisted = false
            try {
                val entry =
                    PendingScrobble(
                        id = "${account.account}:$submissionId",
                        account = account.account,
                        track = song.title,
                        artist = song.artist,
                        album = song.album,
                        duration = song.durationSeconds,
                        timestamp = timestamp,
                    )
                withContext(NonCancellable) {
                    if (currentAccount() == account) PendingScrobbleStore.upsert(entry)
                }
                persisted = true
                submissionMutex.withLock {
                    if (canReport(reportingGeneration)) {
                        val queued = PendingScrobbleStore.get(entry.id)
                        if (queued == entry) {
                            Timber.tag(REPORTING_TAG).i("scrobble attempt generation=$reportingGeneration")
                            val result = submit(account, entry.artist, entry.track, entry.timestamp, entry.album, entry.duration)
                            Timber.tag(REPORTING_TAG).i("scrobble outcome=${if (result.isSuccess) "success" else "failure"}")
                            withContext(NonCancellable) {
                                handleSubmissionResult(entry, result.exceptionOrNull())
                            }
                        }
                    }
                    shouldMarkScrobbled = true
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                shouldMarkScrobbled = persisted
            } finally {
                onFinished?.invoke(shouldMarkScrobbled)
            }
        }
    }

    private fun canReport(generation: Long): Boolean = reportingEnabled && generation == reportingGeneration

    private fun updateNowPlaying(song: ScrobbleSong) {
        if (!ScrobbleSettings.useNowPlaying) return
        val account = currentAccount() ?: return
        val reportingGeneration = reportingGeneration
        val apiRoot = apiRoot()
        scope.launch {
            if (!canReport(reportingGeneration)) return@launch
            val result =
                if (isLastFm(account)) {
                    LastFm.updateNowPlaying(
                        ScrobbleSettings.lastFmApiKey,
                        ScrobbleSettings.lastFmApiSecret,
                        account.credential,
                        song.artist,
                        song.title,
                        song.album,
                        song.durationSeconds,
                    )
                } else {
                    ListenBrainz.updateNowPlaying(
                        account.credential,
                        song.artist,
                        song.title,
                        song.album,
                        song.durationSeconds,
                        apiRoot,
                    )
                }
            Timber.tag(REPORTING_TAG).i("now-playing outcome=${if (result.isSuccess) "success" else "failure"} generation=$reportingGeneration")
        }
    }

    private suspend fun submit(
        account: ScrobbleAccount,
        artist: String,
        track: String,
        timestamp: Long,
        album: String?,
        duration: Long?,
    ): Result<Unit> =
        if (isLastFm(account)) {
            LastFm.scrobble(
                ScrobbleSettings.lastFmApiKey,
                ScrobbleSettings.lastFmApiSecret,
                account.credential,
                artist,
                track,
                timestamp,
                album,
                duration,
            )
        } else {
            ListenBrainz.scrobble(account.credential, artist, track, timestamp, album, duration, apiRoot())
        }

    private suspend fun handleSubmissionResult(
        pending: PendingScrobble,
        failure: Throwable?,
    ) {
        val apiFailure = failure as? ScrobbleApiException
        if (failure == null || apiFailure?.disposition == ScrobbleFailureDisposition.AUTHENTICATION ||
            apiFailure?.disposition == ScrobbleFailureDisposition.PERMANENT
        ) {
            PendingScrobbleStore.remove(pending.id)
        } else {
            if (currentAccount()?.account == pending.account) {
                PendingScrobbleStore.upsert(
                    pending.copy(attemptCount = 1, nextAttemptAtMs = nextAttemptAt(1, apiFailure?.retryAfterMs, pending.id.hashCode())),
                )
            }
        }
    }

    private suspend fun retryPendingScrobbles() {
        submissionMutex.withLock {
            val account = currentAccount()
            if (!reportingEnabled || account == null) return@withLock
            val reportingGeneration = reportingGeneration
            val now = clock()
            for (pending in PendingScrobbleStore.all()) {
                if (pending.nextAttemptAtMs > now || pending.account != account.account) continue
                if (!canReport(reportingGeneration)) return@withLock
                Timber.tag(REPORTING_TAG).i("retry attempt=${pending.attemptCount} generation=$reportingGeneration")
                val result =
                    submit(
                        account,
                        pending.artist,
                        pending.track,
                        pending.timestamp,
                        pending.album,
                        pending.duration,
                    )
                if (!canReport(reportingGeneration)) return@withLock
                Timber.tag(REPORTING_TAG).i("retry outcome=${if (result.isSuccess) "success" else "failure"} attempt=${pending.attemptCount}")
                val failure = result.exceptionOrNull()
                val apiFailure = failure as? ScrobbleApiException
                when {
                    failure == null -> {
                        PendingScrobbleStore.remove(pending.id)
                        delay(1_000L)
                    }

                    apiFailure?.disposition == ScrobbleFailureDisposition.AUTHENTICATION -> {
                        PendingScrobbleStore.remove(pending.id)
                    }

                    apiFailure?.disposition == ScrobbleFailureDisposition.PERMANENT -> {
                        PendingScrobbleStore.remove(pending.id)
                    }

                    else -> {
                        val attempts = pending.attemptCount + 1
                        PendingScrobbleStore.replaceIfUnchanged(
                            pending,
                            pending.copy(
                                attemptCount = attempts,
                                nextAttemptAtMs = nextAttemptAt(attempts, apiFailure?.retryAfterMs, pending.id.hashCode()),
                            ),
                        )
                        return@withLock
                    }
                }
            }
        }
    }

    /**
     * Last.fm wins when it is connected, because a session key can only exist after he went
     * through the authorise handshake himself. Otherwise ListenBrainz, when its toggle is on.
     */
    private fun currentAccount(): ScrobbleAccount? {
        val lastFmSession = ScrobbleSettings.lastFmSessionKey
        val lastFmUser = ScrobbleSettings.lastFmUsername
        if (ScrobbleSettings.lastFmEnabled && lastFmSession.isNotBlank() && lastFmUser.isNotBlank() &&
            ScrobbleSettings.lastFmApiKey.isNotBlank() && ScrobbleSettings.lastFmApiSecret.isNotBlank()
        ) {
            return ScrobbleAccount(LASTFM_PREFIX + lastFmUser, lastFmSession)
        }
        if (!ScrobbleSettings.enabled) return null
        val token = ScrobbleSettings.token
        val username = ScrobbleSettings.username
        if (token.isBlank() || username.isBlank()) return null
        return ScrobbleAccount(username, token)
    }

    private fun isLastFm(account: ScrobbleAccount): Boolean = account.account.startsWith(LASTFM_PREFIX)

    private fun apiRoot(): String = ListenBrainz.normalizeApiRoot(ScrobbleSettings.apiRoot) ?: ListenBrainz.DEFAULT_API_ROOT

    private fun nextAttemptAt(
        attempt: Int,
        retryAfterMs: Long?,
        seed: Int,
    ): Long {
        val exponent = (attempt - 1).coerceIn(0, 10)
        val backoff = (BASE_RETRY_MS * (1L shl exponent)).coerceAtMost(MAX_RETRY_MS)
        val jitter = (seed.toLong().and(0x7fffffffL) % 10_000L)
        return clock() + maxOf(backoff + jitter, retryAfterMs ?: 0L)
    }

    fun onPlayerStateChanged(
        isPlaying: Boolean,
        song: ScrobbleSong?,
        newPlayback: Boolean = false,
    ) {
        if (newPlayback && song != null && currentSong?.id == song.id) onSongStop()
        if (song == null) {
            onSongStop()
            return
        }
        if (isPlaying) {
            if (currentSong?.id != song.id) onSongStart(song) else onSongResume(song)
        } else {
            if (currentSong?.id == song.id) {
                currentSong = if (song.isLive) song else song.copy(durationSeconds = song.durationSeconds?.takeIf { it > 0L } ?: currentSong?.durationSeconds)
                onSongPause()
            } else {
                onSongStop()
            }
        }
    }

    private companion object {
        const val REPORTING_TAG = "ScrobbleReporting"
        const val BASE_RETRY_MS = 30_000L
        const val MAX_RETRY_MS = 6 * 60 * 60 * 1000L
        const val LASTFM_PREFIX = "lastfm:"
    }
}
