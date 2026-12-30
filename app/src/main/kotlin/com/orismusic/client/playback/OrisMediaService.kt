package com.orismusic.client.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.AudioAttributes as AndroidAudioAttributes
import android.net.ConnectivityManager
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import com.orismusic.client.extensions.metadata
import com.orismusic.client.extensions.toMediaItem
import com.orismusic.client.utils.GuestAccessRefused
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionToken
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.MoreExecutors
import com.orismusic.client.MainActivity
import com.orismusic.client.R
import com.orismusic.client.constants.AudioNormalizationKey
import com.orismusic.client.constants.MixWithOtherAppsKey
import com.orismusic.client.constants.RepeatModeKey
import com.orismusic.client.constants.ResumeOnBluetoothConnectKey
import com.orismusic.client.constants.ShuffleModeKey
import com.orismusic.client.lyrics.LyricsRepository
import com.orismusic.client.settings.LyricsPreferences
import com.orismusic.client.settings.PlaybackPreferences
import com.orismusic.client.di.AudioFxService
import com.orismusic.client.di.AudioLabStore
import com.orismusic.client.di.AudioSpectrum
import com.orismusic.client.di.CarLyrics
import com.orismusic.client.di.CastConnectionHandler
import com.orismusic.client.di.CustomStreamResult
import com.orismusic.client.di.DownloadCache
import com.orismusic.client.di.EqualizerService
import com.orismusic.client.di.ForcedRoute
import com.orismusic.client.di.LoudnessEnhancer
import com.orismusic.client.di.LyricsHelper
import com.orismusic.client.di.MochyWidgetManager
import com.orismusic.client.di.MusicDatabase
import com.orismusic.client.di.NetworkConnectivityObserver
import com.orismusic.client.di.PlayerCache
import com.orismusic.client.di.ReplayGainTags
import com.orismusic.client.di.Scrobbler
import com.orismusic.client.di.SleepTimer
import com.orismusic.client.di.SongTuning
import com.orismusic.client.di.SourceModules
import com.orismusic.client.di.SyncUtils
import com.orismusic.client.di.WatchEndpoint
import com.orismusic.client.playback.queues.EmptyQueue
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.playback.queues.Queue
import com.orismusic.client.playback.queues.filterExplicit
import com.orismusic.client.utils.YTPlayerUtils
import com.orismusic.client.utils.YTPlayerUtils.PlaybackData
import com.orismusic.client.utils.dataStore
import com.orismusic.client.utils.dataStoreGet
import com.orismusic.client.utils.get
import com.orismusic.client.utils.reportException
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.plus
import okhttp3.OkHttpClient
import timber.log.Timber
import java.time.LocalDateTime
import javax.inject.Inject
import kotlin.coroutines.coroutineContext
import kotlin.time.Duration.Companion.seconds

private const val INSTANT_SILENCE_SKIP_STEP_MS = 15_000L
private const val INSTANT_SILENCE_SKIP_SETTLE_MS = 350L
private const val SpeedApplyGapMs = 60L
private const val PositionWakeUs = 100_000L

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@androidx.annotation.OptIn(UnstableApi::class)
/** A stream that failed at [startedAt] (elapsedRealtime) and skips to the next track [timeoutMs] later. */
data class StreamFailure(val startedAt: Long, val timeoutMs: Long)

@AndroidEntryPoint
class OrisMediaService : MediaLibraryService(), Player.Listener, PlaybackStatsListener.Callback {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var lyricsHelper: LyricsHelper

    @Inject
    lateinit var syncUtils: SyncUtils

    @Inject
    lateinit var mediaLibrarySessionCallback: MediaLibrarySessionCallback

    @Inject
    lateinit var equalizerService: EqualizerService

    @Inject
    lateinit var audioLab: AudioLabStore

    @Inject
    lateinit var audioFx: AudioFxService

    @Inject
    lateinit var songTuning: SongTuning

    @Inject
    lateinit var scrobbler: Scrobbler

    @Inject
    lateinit var sourceModules: SourceModules

    @Inject
    lateinit var widgetManager: MochyWidgetManager

    private lateinit var audioManager: AudioManager
    private var audioFocusRequest: AudioFocusRequest? = null
    private var legacyFocusListener: AudioManager.OnAudioFocusChangeListener? = null
    private var lastAudioFocusState = AudioManager.AUDIOFOCUS_NONE
    // One place decides whether a pause caused by another app may be undone, so a reel
    // that flickers between clips produces one pause and one resume instead of a loop.
    private var pausedByUser = false
    private var wasPlayingBeforeAudioFocusLoss = false
    // A queue restored from disk comes back READY and paused. Only an explicit play may start
    // it, so the automatic paths ask this first: true only once this process has actually
    // produced sound, which a restore never does.
    private var sessionProducedSound = false
    private var hasAudioFocus = false
    private var reentrantFocusGain = false
    private var ducked = false
    private var mixWithOtherApps = false
    private var wasPlayingBeforeCall = false
    private var wasPlayingBeforeVolumeMute = false
    private var isPausedByVolumeMute = false
    var preferredDeviceId: Int? = null
        private set

    private var scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val binder = MusicBinder()

    inner class MusicBinder : Binder() {
        val service: OrisMediaService
            get() = this@OrisMediaService
    }

    // MainActivity binds with an explicit intent (no action); media session
    // controllers always use MediaSessionService's interface action. Route
    // the local binding to MusicBinder, keep the session contract for the rest.
    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.action == null) binder else super.onBind(intent)

    private lateinit var connectivityManager: ConnectivityManager
    lateinit var connectivityObserver: NetworkConnectivityObserver
    val waitingForNetworkConnection = MutableStateFlow(false)
    val streamFailure = MutableStateFlow<StreamFailure?>(null)
    private var failureJob: Job? = null
    private val isNetworkConnected = MutableStateFlow(false)

    private lateinit var ipVersion: Any // IpVersion placeholder

    private var currentQueue: Queue = EmptyQueue
    private lateinit var shuffleRepeatMemory: ShuffleRepeatMemory
    var queueTitle: String? = null

    private var queueGeneration = 0
    private var initialQueueLoading = false
    private var runwayJob: Job? = null

    private var infiniteSource: Queue? = null
    private val usedInfiniteSeeds = java.util.HashSet<String>()
    private val failedInfiniteSeeds = java.util.HashSet<String>()

    private var runwayRetryJob: Job? = null
    private var runwayRetries = 0

    private var pendingInfiniteQueue: Boolean? = null

    private var autoplayPreviewRetryAt = 0L

    val currentMediaMetadata = MutableStateFlow<androidx.media3.common.MediaMetadata?>(null)
    private val currentSong =
        currentMediaMetadata
            .flatMapLatest { mediaMetadata ->
                kotlinx.coroutines.flow.flow { emit(null) }
            }.stateIn(scope, SharingStarted.Lazily, null)
    private val currentFormat =
        currentMediaMetadata.flatMapLatest { mediaMetadata ->
            kotlinx.coroutines.flow.flow { emit(null) }
        }

    lateinit var playerVolume: MutableStateFlow<Float>
    val isMuted = MutableStateFlow(false)

    fun toggleMute() {
        val newMutedState = !isMuted.value
        isMuted.value = newMutedState

        player.volume = if (newMutedState) 0f else playerVolume.value
    }

    fun setMuted(muted: Boolean) {
        isMuted.value = muted

        player.volume = if (muted) 0f else playerVolume.value
    }

    /** The output the listener picked in the tray sheet; null follows the system route. */
    val preferredOutput = MutableStateFlow<Int?>(null)

    fun setPreferredAudioDevice(deviceId: Int?) {
        preferredDeviceId = deviceId
        preferredOutput.value = deviceId
        val manager = getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        val device = deviceId?.let { id ->
            manager.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == id }
        }
        if (::player.isInitialized) runCatching { player.setPreferredAudioDevice(device) }
    }

    lateinit var sleepTimer: SleepTimer

    @Inject
    @PlayerCache
    lateinit var playerCache: SimpleCache

    @Inject
    @DownloadCache
    lateinit var downloadCache: SimpleCache

    private val resolvedStreamSources = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val failedSources = java.util.concurrent.ConcurrentHashMap<String, java.util.Set<String>>()
    private val failedSourcesAt = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val moduleStreamHeaders = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()
    private val resolvedSourceIds = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val forcedRoutes = java.util.concurrent.ConcurrentHashMap<String, ForcedRoute>()
    private val _playingFrom = MutableStateFlow<Map<String, CustomStreamResult>>(emptyMap())
    val playingFrom = _playingFrom.asStateFlow()
    val streamFacts = MutableStateFlow<Map<String, CustomStreamResult>>(emptyMap())
    private data class DecoderNotice(val text: String, val from: String?)
    private val decoderNotices = java.util.concurrent.ConcurrentHashMap<String, DecoderNotice>()
    private var lastAnnouncedSourceMediaId: String? = null

    lateinit var player: ExoPlayer
        private set

    @Volatile private var skipBlend = false
    @Volatile private var blendAhead = 1
    private var prefetchJob: Job? = null

    @Volatile private var studioForVideos = false
    private var fadingLoudnessEnhancer: LoudnessEnhancer? = null
    private var loudnessEnhancerSessionId = C.AUDIO_SESSION_ID_UNSET
    // Minimal TransportTransitions
    val transport = object {
        val host = object {}
    }

    private val playingStreams = java.util.concurrent.ConcurrentHashMap<String, Any>() // CustomStreamResult placeholder
    private val listeningOnlyStreams: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    // Minimal VideoAudioSync (as regular class)
    private class VideoAudioSync {
        inner class Source(
            val uri: android.net.Uri,
            val key: String,
            val listeningOnly: Boolean
        )
        inner class SongVideoMap(
            val songStartMs: Long,
            val videoStartMs: Long,
            val confidence: Float
        )
        suspend fun match(source1: Source, source2: Source): SongVideoMap? = null
    }
    private val videoAudioSync = VideoAudioSync()

    suspend fun matchSongToVideo(songId: String, videoId: String): Any? {
        return null
    }

    private fun lyricsAudioSource(item: MediaItem): Pair<android.net.Uri, String> {
        val stream = playingStreams[item.mediaId]
        if (stream != null) {
            // placeholder for stream.streamUrl and stream.cacheKey
        }
        return (item.localConfiguration?.uri ?: item.mediaId.toUri()) to item.mediaId
    }

    // Minimal LyricsAutoSync
    private val lyricsAutoSync = object {
        suspend fun start(
            songId: String,
            uri: android.net.Uri,
            key: String,
            durationMs: Long,
            lines: List<Any>,
            currentOffsetMs: Int
        ) {}
    }

    fun autoSyncLyrics(lines: List<Any>, currentOffsetMs: Int) {
        // placeholder
    }

    private fun announceLyricsSync(state: Any) {
        // Handle lyrics sync result
    }

    private lateinit var mediaSession: MediaLibrarySession

    private var carLyrics: CarLyrics? = null

    val platformSessionToken: android.media.session.MediaSession.Token
        get() = mediaSession.platformToken

    private val playerInitialized = MutableStateFlow(false)
    private var historyRecorder: PlaybackHistoryRecorder? = null
    private var scrobbleManager: com.orismusic.client.scrobble.ScrobbleManager? = null
    val isPlayerReady: StateFlow<Boolean> = playerInitialized.asStateFlow()

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow = _playerFlow.asStateFlow()

    private val playerReplayGain = java.util.HashMap<Player, ReplayGainTags>()
    private val playerSpectra = java.util.WeakHashMap<Player, AudioSpectrum>()

    fun spectrumOf(player: Player): AudioSpectrum? = playerSpectra[player]

    private val instantSilenceSkipEnabled = MutableStateFlow(false)

    private var isAudioEffectSessionOpened = false
    private var loudnessEnhancer: LoudnessEnhancer? = null

    // Minimal ScrobbleTimer
    private val scrobbleTimer = object {
        val scopeProvider: () -> CoroutineScope = { scope }
        val scrobbler: Any by lazy { this@OrisMediaService.scrobbler }
    }

    // Minimal YouTubePlayReporter
    private val playReporter = object {
        val scopeProvider: () -> CoroutineScope = { scope }
        val getCurrentPosition: () -> Long = { player.currentPosition }
    }

    val automixItems = MutableStateFlow<List<MediaItem>>(emptyList())

    private var originalQueueSize: Int = 0

    private val skipWalkGuard = ConsecutiveFailureGuard()
    private var lastStopCause = StopCause.Other
    private var pausedForExplicitRetry = false
    private var retryJob: Job? = null
    private var retryCount = 0
    private var silenceSkipJob: Job? = null

    private val songUrlCache = java.util.HashMap<String, Pair<String, Long>>()

    private val songStreamHeaders = java.util.concurrent.ConcurrentHashMap<String, Map<String, String>>()

    private val musicVideoAudioSongs = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
    private var lastMusicVideoNoticeId: String? = null

    private val bypassCacheForQualityChange = java.util.HashSet<String>()

    private var currentMediaIdRetryCount = java.util.HashMap<String, Int>()
    private val MAX_RETRY_PER_SONG = 3
    private val RETRY_DELAY_MS = 1000L
    private val STREAM_RETRY_INTERVAL_MS = 5000L

    private val recentlyFailedSongs = java.util.HashSet<String>()
    private var failedSongsClearJob: Job? = null

    var castConnectionHandler: CastConnectionHandler? = null
        private set

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            super.onAudioDevicesAdded(addedDevices)
            // The equalizer curve belongs to the output, so a headset appearing switches it.
            EqualizerController.refreshOutput(this@OrisMediaService)
            val hasBluetooth = addedDevices?.any {
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            } == true

            if (hasBluetooth) {
                if (dataStoreGet(ResumeOnBluetoothConnectKey, false)) {
                    // A restored queue is READY and paused too, so a headset connecting would
                    // otherwise start music nobody asked for. This session must have played
                    // already before a device connection may resume anything.
                    if (sessionProducedSound &&
                        player.playbackState == Player.STATE_READY && !player.isPlaying
                    ) {
                        player.play()
                    }
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            super.onAudioDevicesRemoved(removedDevices)
            // Back to the phone speaker: that output has its own curve again.
            EqualizerController.refreshOutput(this@OrisMediaService)
        }
    }

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        EvenVolume.enabled = dataStoreGet(com.orismusic.client.constants.AudioNormalizationKey, false)

        playerInitialized.value = false
        com.orismusic.client.utils.InnerTubeXResolver.resumeBackgroundWork()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(NotificationManager::class.java)
                nm?.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        getString(R.string.music_player),
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
                nm?.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID_MIN,
                        getString(R.string.music_player),
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
                // the old minimized channel sat at IMPORTANCE_MIN, which OriginOS and friends
                // hide from the shade entirely; it is frozen at that importance, so retire it
                nm?.deleteNotificationChannel("media_playback_min")
            }
            // Enter foreground immediately with a placeholder so the media notification
            // always has a live record to update. Without this, Media3's deferred first
            // post can be dropped entirely on aggressive OEM builds, leaving playback
            // running with no notification and the service unprotected in background.
            startForegroundCompat(buildPlaceholderNotification())
        } catch (e: Exception) {
            Timber.tag("OrisMediaService").e(e, "Failed to create foreground notification")
            reportException(e)
        }

        applyNotificationStyle()
        notifPrefsListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "playback_notification") applyNotificationStyle()
        }
        getSharedPreferences("playback_behavior", MODE_PRIVATE)
            .registerOnSharedPreferenceChangeListener(notifPrefsListener)
        player = createExoPlayer()
        _playerFlow.value = player
        player.addListener(this)
        com.orismusic.client.scrobble.ScrobbleSettings.init(this)
        com.orismusic.client.scrobble.PendingScrobbleStore.init(java.io.File(filesDir, "pending_scrobbles.json"))
        scrobbleManager = com.orismusic.client.scrobble.ScrobbleManager(scope).also {
            com.orismusic.client.scrobble.ScrobbleReporter.manager = it
        }
        // Persists shuffle/repeat however they change (tray, notification, other
        // controllers); restores them below together with the queue snapshot.
        shuffleRepeatMemory = ShuffleRepeatMemory(this, scope, player).also(player::addListener)
        if (historyRecorder == null) {
            historyRecorder = PlaybackHistoryRecorder { song ->
                com.orismusic.client.library.LibraryStore.get(this).recordPlay(song)
                com.orismusic.client.library.PlaylistStore.get(this).learnDuration(song.id, song.durationSec)
            }.also(player::addListener)
        }
        EqualizerController.watch(this, player, player)
        crossfadeEngine = CrossfadeEngine(this, player, scope).also { it.start() }
        playerInitialized.value = true
        Timber.d("OrisMediaService created")

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        setupAudioFocus()

        mediaLibrarySessionCallback.apply {
            service = this@OrisMediaService
        }
        mediaSession =
            MediaLibrarySession.Builder(this, player, mediaLibrarySessionCallback)
                .setBitmapLoader(CoilBitmapLoader(this, scope))
                .setSessionActivity(
                    PendingIntent.getActivity(
                        this,
                        0,
                        Intent(this, MainActivity::class.java),
                        PendingIntent.FLAG_IMMUTABLE
                    )
                )
                .build()

        // Applied inline instead of through playQueue's coroutine: the restore must be complete
        // before onCreate returns, or playback that begins in that window (a controller bind, a
        // media button, a quick tap) can be replaced by the late apply. Raw player calls bypass
        // playQueue's generation check, so ordering is the only safe arbitration here.
        if (com.orismusic.client.settings.PlaybackPreferences(this).persistentQueue) {
            QueueSnapshotStore.load(this)?.let { snap ->
                val restoredItems = snap.items.map { it.toMediaItem() }
                if (restoredItems.isNotEmpty()) {
                    // Modes first: setMediaItems keeps player-level repeat/shuffle, and the
                    // restored index is a natural timeline position, so the same song resumes.
                    shuffleRepeatMemory.savedModes()?.let { (shuffle, repeat) ->
                        player.repeatMode = repeat
                        player.shuffleModeEnabled = shuffle
                    }
                    queueGeneration++
                    currentQueue = com.orismusic.client.playback.queues.ListQueue(snap.title, restoredItems, snap.index, snap.positionMs)
                    queueTitle = snap.title
                    pinnedMediaId = restoredItems.getOrNull(snap.index)?.mediaId
                    player.setMediaItems(restoredItems, snap.index, snap.positionMs)
                    // The snapshot already carries the place in the song it restores; the per-file
                    // resume must not step in and move it.
                    resumeCheckedId = restoredItems.getOrNull(snap.index)?.mediaId
                    player.playWhenReady = false
                    player.prepare()
                    fillUpcomingMusic()
                }
            }
        }
        // Restore decision is made (snapshot applied or skipped); mode events from
        // controllers and the UI persist from here on.
        shuffleRepeatMemory.beginPersisting()

        connectivityManager = getSystemService(ConnectivityManager::class.java)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        }

        loadPreferences()
        applyAudioQualitySettings()
    }

    private fun loadPreferences() {
        scope.launch {
            dataStore.data.collect { prefs ->
                mixWithOtherApps = prefs[MixWithOtherAppsKey] ?: false
            }
        }
    }

    private fun applyAudioQualitySettings() {
        // Apply audio quality settings
    }

    private fun setupAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AndroidAudioAttributes.Builder()
                        .setUsage(AndroidAudioAttributes.USAGE_MEDIA)
                        .setContentType(AndroidAudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setOnAudioFocusChangeListener(
                    { focusChange -> onAudioFocusChange(focusChange) },
                    Handler(Looper.getMainLooper())
                )
                .setWillPauseWhenDucked(false)
                .setAcceptsDelayedFocusGain(true)
                .build()
        } else {
            legacyFocusListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
                onAudioFocusChange(focusChange)
            }
        }
    }

    /**
     * Asks the system for the sound. Nothing called this before, which is why a focus loss from
     * another app never reached us and only the active-playback watcher ever paused a track.
     * A delayed grant is not a refusal: the focus arrives later through [onAudioFocusChange].
     */
    private fun requestAudioFocus(): Boolean {
        val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager.requestAudioFocus(audioFocusRequest!!)
        } else {
            audioManager.requestAudioFocus(legacyFocusListener!!, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
        return when (result) {
            AudioManager.AUDIOFOCUS_REQUEST_GRANTED -> {
                hasAudioFocus = true
                com.orismusic.client.utils.PlaybackDiagnostic.report("focus: granted")
                true
            }
            AudioManager.AUDIOFOCUS_REQUEST_DELAYED -> {
                com.orismusic.client.utils.PlaybackDiagnostic.report("focus: delayed, waiting for the callback")
                true
            }
            else -> {
                com.orismusic.client.utils.PlaybackDiagnostic.report("focus: refused by the system")
                false
            }
        }
    }

    private fun abandonAudioFocus() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioManager.abandonAudioFocusRequest(audioFocusRequest!!)
        } else {
            audioManager.abandonAudioFocus(legacyFocusListener!!)
        }
        hasAudioFocus = false
    }

    /**
     * Ported from Echo Music's focus handler (GPL-3.0), 2026-12-17. They act only on real
     * AudioManager focus events and never watch the system's active-playback list, which is
     * what made ours flap between two timers. Kept as theirs: gain and gain-transient resume a
     * track we were playing, a transient loss pauses, a can-duck loss only lowers the volume,
     * and a permanent loss gives the focus back. Ours gates ducking behind the same setting as
     * pausing, and never resumes over a pause the user made by hand.
     */
    private fun onAudioFocusChange(focusChange: Int) {
        lastAudioFocusState = focusChange
        val focusName = when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN -> "GAIN"
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT -> "GAIN_TRANSIENT"
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> "GAIN_TRANSIENT_MAY_DUCK"
            AudioManager.AUDIOFOCUS_LOSS -> "LOSS"
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> "LOSS_TRANSIENT"
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> "LOSS_DUCK"
            else -> focusChange.toString()
        }
        // Also on the Settings diagnostic page: whether we hold the sound is the fact that was
        // missing when the pause stopped working, and it should never have to be guessed again.
        val focusLine = "focus: $focusName, playing=${player.isPlaying}, userPaused=$pausedByUser"
        Timber.tag("OrisFocus").i(focusLine)
        com.orismusic.client.utils.PlaybackDiagnostic.report(focusLine)
        when (focusChange) {
            AudioManager.AUDIOFOCUS_GAIN,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK -> {
                hasAudioFocus = true
                if (wasPlayingBeforeAudioFocusLoss && !player.isPlaying && !reentrantFocusGain && !pausedByUser) {
                    reentrantFocusGain = true
                    Handler(Looper.getMainLooper()).postDelayed({
                        if (hasAudioFocus && wasPlayingBeforeAudioFocusLoss && !player.isPlaying && !pausedByUser) {
                            // Same media item, never released, so this resumes where it stopped.
                            player.play()
                        }
                        wasPlayingBeforeAudioFocusLoss = false
                        reentrantFocusGain = false
                    }, FOCUS_GAIN_RESUME_MS)
                } else if (!wasPlayingBeforeAudioFocusLoss) {
                    reentrantFocusGain = false
                }
                ducked = false
                player.volume = if (isMuted.value) 0f else (if (::playerVolume.isInitialized) playerVolume.value else 1f)
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = player.isPlaying && com.orismusic.client.settings.PlayerSettings.focusPause
                if (player.isPlaying && com.orismusic.client.settings.PlayerSettings.focusPause) {
                    player.pause()
                }
                abandonAudioFocus()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                hasAudioFocus = false
                wasPlayingBeforeAudioFocusLoss = player.isPlaying && com.orismusic.client.settings.PlayerSettings.focusPause
                if (player.isPlaying && com.orismusic.client.settings.PlayerSettings.focusPause) {
                    player.pause()
                }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                wasPlayingBeforeAudioFocusLoss = player.isPlaying && com.orismusic.client.settings.PlayerSettings.focusPause
                if (com.orismusic.client.settings.PlayerSettings.focusPause && player.isPlaying) {
                    ducked = true
                    if (!isMuted.value) player.volume = (if (::playerVolume.isInitialized) playerVolume.value else 1f) * 0.2f
                }
            }
        }
    }

    private fun createExoPlayer(): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)

        val audioSink = DefaultAudioSink.Builder()
            .setAudioProcessors(arrayOf(
                SonicAudioProcessor(),
            ))
            .build()

        // Buffer minutes ahead like other serious players (Echo keeps six), and resume almost
        // immediately after a stall: Echo's 150/500 startup thresholds keep dips from turning
        // into multi-second pauses, while the old 500/500 made playback flap pause/play/pause.
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                180_000,
                360_000,
                150,
                500
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        return ExoPlayer.Builder(this, renderersFactory)
            // Keep the CPU and the radio awake while streaming, like every serious player does;
            // without this the OS can suspend us mid-song in the background.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setHandleAudioBecomingNoisy(true)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(createDataSourceFactory())
                .setLoadErrorHandlingPolicy(OrisLoadErrorPolicy()))
            .build()
            .apply {
                // A muxed fallback stream carries a video track this app never shows.
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .setAudioOffloadPreferences(
                        androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.Builder()
                            .setAudioOffloadMode(
                                if (com.orismusic.client.settings.PlaybackPreferences(this@OrisMediaService).audioOffload)
                                    androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_ENABLED
                                else androidx.media3.common.TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
                            )
                            .build(),
                    )
                    .build()
            }
    }

    /**
     * The second decoder a real crossfade blends on. It resolves streams exactly like
     * the main player, but it never takes audio focus, the wake lock or the noisy
     * receiver: it only sounds for the seconds of a blend, then it is released.
     */
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    internal fun newAuxPlayer(): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(this)
            .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
        return ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false,
            )
            .setMediaSourceFactory(DefaultMediaSourceFactory(createDataSourceFactory())
                .setLoadErrorHandlingPolicy(OrisLoadErrorPolicy()))
            .build()
            .apply {
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
            }
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun createDataSourceFactory(): DataSource.Factory {
        val resolving = createResolvingFactory(this)
        if (!::downloadCache.isInitialized) return resolving
        // Songs saved for offline play come from the download cache; everything else streams.
        val cached = androidx.media3.datasource.cache.CacheDataSource.Factory()
            .setCache(downloadCache)
            .setCacheWriteDataSinkFactory(null)
            .setUpstreamDataSourceFactory(resolving)
        // Downloads are stored under the song id, so a saved song plays from its copy
        // wherever it was tapped, online or off. Anything not fully saved streams as before.
        OfflineAudio.load(this)
        return ResolvingDataSource.Factory(cached) { dataSpec ->
            val id = dataSpec.uri.getQueryParameter("v")
            if (id != null && OfflineAudio.isReady(id)) dataSpec.buildUpon().setKey(id).build() else dataSpec
        }
    }

    private fun createLegacyResolvingFactory(): DataSource.Factory {
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setDefaultRequestProperties(mapOf("User-Agent" to "OrisMusic/1.0"))
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(20000)
            .setReadTimeoutMs(20000)

        val baseFactory = DefaultDataSource.Factory(this, httpDataSourceFactory)
        return ResolvingDataSource.Factory(baseFactory) { dataSpec ->
            val uri = dataSpec.uri
            val host = uri.host?.lowercase()
            val isYouTubeWatch = (host == "music.youtube.com" || host == "www.youtube.com" || host == "youtube.com") &&
                uri.path?.startsWith("/watch") == true
            if (!isYouTubeWatch) {
                dataSpec
            } else {
                val videoId = uri.getQueryParameter("v")
                if (videoId == null) {
                    dataSpec
                } else {
                    val data = runBlocking {
                        YTPlayerUtils.getPlaybackDataKbps(
                            videoId,
                            StreamQualityPicker.maxKbps(this@OrisMediaService, videoId),
                            this@OrisMediaService,
                        )
                    }
                    dataSpec.buildUpon()
                        .setUri(data.streamUrl)
                        .setHttpRequestHeaders(dataSpec.httpRequestHeaders + YTPlayerUtils.headersFor(data.streamUrl))
                        .build()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return if (!resourcesReleased && ::mediaSession.isInitialized) {
            mediaSession
        } else {
            null
        }
    }

    private var resourcesReleased = false

    // foreground immediately with the latest cached notification, then verify shortly
    // after so a spurious start cannot leave a dismissed or empty notification behind.
    private var foregroundStartCleanupJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == Intent.ACTION_MEDIA_BUTTON) {
            try {
                startForegroundCompat(
                    mediaNotificationProvider?.latestNotification?.notification
                        ?: buildPlaceholderNotification()
                )
            } catch (e: RuntimeException) {
                Timber.tag("OrisMediaService").w(e, "Media-button foreground start failed")
                stopSelf(startId)
                return START_NOT_STICKY
            }
            foregroundStartCleanupJob?.cancel()
            foregroundStartCleanupJob = scope.launch {
                delay(10_000L)
                if (::player.isInitialized && ::mediaSession.isInitialized && player.currentMediaItem != null) {
                    onUpdateNotification(mediaSession, player.isPlaying)
                }
            }
        }
        super.onStartCommand(intent, flags, startId)
        // Do not resurrect an idle playback service after Android reclaims it.
        return START_NOT_STICKY
    }

    // Echo (GPL) guards this the same way: on Android 12+, a backgrounded app cannot
    // always promote to foreground, and Media3's promotion would otherwise crash here.
    override fun startForegroundService(service: Intent): android.content.ComponentName? {
        return try {
            super.startForegroundService(service)
        } catch (e: Exception) {
            if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                e is android.app.ForegroundServiceStartNotAllowedException
            ) {
                Timber.e(e, "Suppressed ForegroundServiceStartNotAllowedException in OrisMediaService")
                null
            } else {
                throw e
            }
        }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val taskPrefs = com.orismusic.client.settings.PlaybackPreferences(this)
        if (taskPrefs.keepPlayingAfterTaskRemoval) {
            Timber.i("Task removed: background playback retained by preference")
            return
        }
        // Optional Echo-style middle ground: only stop when nothing is actively playing.
        if (taskPrefs.stopOnlyWhenPaused && ::player.isInitialized && (player.isPlaying || player.playWhenReady)) {
            Timber.i("Task removed: music keeps playing (stop-only-when-paused is on)")
            return
        }
        persistQueue()
        releasePlaybackResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        stopSelf()
        Timber.i("Task removed: playback shutdown requested")
    }

    private fun releasePlaybackResources() {
        if (resourcesReleased) return
        resourcesReleased = true
        isRunning = false
        playerInitialized.value = false
        queueGeneration++
        crossfadeEngine?.release()
        crossfadeEngine = null
        scope.cancel()
        if (::player.isInitialized) {
            player.removeListener(this)
            historyRecorder?.let(player::removeListener)
            historyRecorder = null
        }
        if (::mediaSession.isInitialized) mediaSession.release()
        if (::player.isInitialized) player.release()
        abandonAudioFocus()
        if (::audioManager.isInitialized && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        }
        SessionArtCache.onArtworkReady = null
        com.orismusic.client.utils.InnerTubeXResolver.stopBackgroundWork()
        Timber.i("Playback resources released; service work cancelled")
    }

    private var notifPrefsListener: android.content.SharedPreferences.OnSharedPreferenceChangeListener? = null

    private var crossfadeEngine: CrossfadeEngine? = null
        // read by the foreign-sound watcher, written on the player thread

    private var mediaNotificationProvider: OrisMediaNotificationProvider? = null

    private val notificationActionFactory by lazy { OrisNotificationActionFactory(this) }

    /**
     * Media3's MediaNotificationManager never posts its update in Oris (proven in CI: the
     * shade keeps the placeholder forever), so the service builds the media notification
     * itself on every player change and promotes it. Same builder media3 would have used,
     * so title, artist, artwork and controls look like every other player.
     */
    private fun refreshMediaNotification() {
        val provider = mediaNotificationProvider ?: return
        if (resourcesReleased || !::mediaSession.isInitialized || !::player.isInitialized) return
        if (player.currentMediaItem == null) return
        try {
            val mediaNotification =
                provider.createNotification(
                    mediaSession,
                    ImmutableList.of(),
                    notificationActionFactory,
                ) { updated ->
                    // Artwork resolves after the first build; repost with it.
                    if (!resourcesReleased) startForegroundCompat(updated.notification)
                }
            startForegroundCompat(mediaNotification.notification)
        } catch (e: Exception) {
            Timber.tag("OrisMediaService").w(e, "refreshMediaNotification failed")
        }
    }

    /**
     * Posts the media notification on the full or the minimized channel, per the playback setting.
     * marks it ongoing while playing, and lets the service reconcile foreground state.
     */
    private fun applyNotificationStyle() {
        val show = com.orismusic.client.settings.PlaybackPreferences(this).playbackNotification
        mediaNotificationProvider = OrisMediaNotificationProvider(
            this,
            DefaultMediaNotificationProvider(
                this,
                { NOTIFICATION_ID },
                if (show) CHANNEL_ID else CHANNEL_ID_MIN,
                R.string.music_player
            ).apply { setSmallIcon(R.drawable.ic_notification) }
        )
        setMediaNotificationProvider(checkNotNull(mediaNotificationProvider))
        // The cover often lands after the first post, and vivo keeps whatever the card was born
        // with. Repost as soon as the bytes for the current song exist instead of trusting
        // media3's own late update to redraw it.
        SessionArtCache.onArtworkReady = { url ->
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                runCatching {
                    attachArtworkData(url)
                    refreshMediaNotification()
                }
            }
        }
    }

    /**
     * Puts the cover on the current item's metadata once its bytes exist. The notification large
     * icon and the platform session's album art both come from here: a session that only carries
     * an artwork uri leaves OriginOS and other OEM cards with the generic note icon, because the
     * framework media metadata never gets a bitmap. ExoPlayer updates a same-url item in place,
     * so playback continues while the metadata changes.
     */
    private fun attachArtworkData(url: String) {
        if (resourcesReleased || !::player.isInitialized) return
        val index = player.currentMediaItemIndex
        val item = runCatching { player.getMediaItemAt(index) }.getOrNull() ?: return
        val metadata = item.mediaMetadata
        // The session advertises the app's content uri, the cache is keyed by the picture url.
        val advertised = metadata.artworkUri?.toString()
        val picture = MediaArtworkProvider.httpUrl(advertised) ?: advertised
        if (picture != url) return
        if (metadata.artworkData != null) return
        val bytes = SessionArtCache.bytes(url) ?: return
        if (!player.isCommandAvailable(Player.COMMAND_CHANGE_MEDIA_ITEMS)) return
        val updated =
            item.buildUpon()
                .setMediaMetadata(
                    metadata.buildUpon()
                        .setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                        .build(),
                )
                .build()
        runCatching { player.replaceMediaItem(index, updated) }
            .onSuccess { Timber.tag("OrisMediaService").i("cover attached to session metadata ${bytes.size}B") }
            .onFailure { Timber.tag("OrisMediaService").w(it, "cover attach failed") }
    }

    /**
     * Fetches lyrics while the song plays, so opening the panel shows them instead of waiting on
     * the network. The lookup is shared with the panel through LyricsRepository, so a panel opened
     * mid-fetch joins this one rather than starting a second.
     */
    private fun warmLyrics(mediaItem: MediaItem?) {
        if (resourcesReleased || mediaItem == null) return
        val id = mediaItem.mediaId
        if (id.isBlank()) return
        val meta = mediaItem.mediaMetadata
        val title = meta.title?.toString().orEmpty()
        if (title.isBlank()) return
        LyricsRepository.init(this)
        scope.launch {
            runCatching {
                LyricsRepository.load(
                    id,
                    title,
                    meta.artist?.toString().orEmpty(),
                    meta.albumTitle?.toString().orEmpty(),
                    ((meta.durationMs ?: 0L).coerceAtLeast(0L) / 1000).toInt(),
                    "automatic",
                    LyricsPreferences(this@OrisMediaService).read(),
                )
            }
        }
    }

    /** Starts the cover load before the notification for this song is built. */
    private fun warmCoverArt(mediaItem: MediaItem?) {
        if (resourcesReleased) return
        val url = mediaItem?.mediaMetadata?.artworkUri?.toString()
        if (url.isNullOrBlank()) return
        CoilBitmapLoader.prefetch(this, scope, url)
    }

    override fun onDestroy() {
        getSharedPreferences("playback_behavior", MODE_PRIVATE)
            .unregisterOnSharedPreferenceChangeListener(notifPrefsListener)
        releasePlaybackResources()
        stopForeground(STOP_FOREGROUND_REMOVE)
        getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        Timber.i("OrisMediaService destroyed")
        super.onDestroy()
    }

    // Player.Listener callbacks
    override fun onPlaybackStateChanged(state: Int) {
        Timber.d("Playback state changed: $state")
        if (state == Player.STATE_READY) errorRetries = 0
        if (state == Player.STATE_READY) resumeLongLocalIfNeeded()
        // A boundary that lands in buffering is a gap between the two songs: the player had to
        // stop and fetch instead of handing the audio straight over. It is written down so a
        // gap has a record with a time, since only ears can confirm the seamless case.
        if (state == Player.STATE_BUFFERING &&
            BoundaryStall.followsAutoTransition(lastAutoTransitionAt, android.os.SystemClock.elapsedRealtime())
        ) {
            com.orismusic.client.utils.PlaybackDiagnostic.note(
                "boundary buffered after an automatic track change; the two songs may not be seamless",
            )
            lastAutoTransitionAt = 0L
        }
        if (state == Player.STATE_READY) measureLocalLoudnessIfNeeded()
        if (state == Player.STATE_ENDED) forgetFinishedLocal()
        if (state == Player.STATE_READY) pokeScrobbler()
        if (state == Player.STATE_READY || state == Player.STATE_ENDED) fillUpcomingMusic()
        // BUFFERING is followed by READY within a moment; refreshing on both builds the
        // notification twice for no visible change.
        if (state != Player.STATE_BUFFERING) refreshMediaNotification()
    }

    /** The stream facts the error line carries, for failures that arrive without a PlaybackException. */
    private fun streamFacts(): String {
        val mime = com.orismusic.client.utils.YTPlayerUtils.lastResolvedMime ?: "?"
        val opus = runCatching {
            android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals("audio/opus", ignoreCase = true) }
            }
        }.getOrNull()
        return "stream=" + mime + " | opusDecoder=" + opus
    }

    /**
     * A stream this device has no decoder for is not a network failure, and retrying it is the one
     * thing that cannot help. Null when the stream is not an Opus one or the device can decode it.
     */
    private fun codecVerdict(): String? {
        val mime = com.orismusic.client.utils.YTPlayerUtils.lastResolvedMime ?: return null
        if (!mime.contains("opus", ignoreCase = true) && !mime.contains("webm", ignoreCase = true)) return null
        val decoder = runCatching {
            android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals("audio/opus", ignoreCase = true) }
            }
        }.getOrNull() ?: return null
        return if (decoder) null else " This stream is " + mime + " and this device has no Opus decoder, so retrying cannot help."
    }

    override fun onPlayerError(error: PlaybackException) {
        Timber.e(error, "Player error")
        // A resolved stream that will not play is the failure the user actually hears, so the
        // format it was resolved to, and whether this device can decode it at all, go to the log
        // and the on-device diagnostic together with the error.
        val mime = com.orismusic.client.utils.YTPlayerUtils.lastResolvedMime
        val opus = runCatching {
            android.media.MediaCodecList(android.media.MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
                !info.isEncoder && info.supportedTypes.any { it.equals("audio/opus", ignoreCase = true) }
            }
        }.getOrNull()
        // Whether the minted URL itself was refused, and how much of it arrived before that.
        var httpRefusal: String? = null
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && httpRefusal == null && depth < 8) {
            if (cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) {
                // Enough of the refused request to tell a stale URL from a refused range: where in the
                // file it asked, whether the URL carries its own range, which client minted it, and
                // how long before its own expiry the refusal came. No token or signature is logged.
                val refused = cause.dataSpec
                val q = refused.uri
                val expiresIn = q.getQueryParameter("expire")?.toLongOrNull()
                    ?.let { it - System.currentTimeMillis() / 1000L }
                // Kept short on purpose: every field after the host is one that tells a stale
                // URL apart from a refused range or a client the host no longer accepts, and the
                // diagnostic dialog has to show all of it without clipping.
                httpRefusal = "HTTP " + cause.responseCode + " " + refused.uri.host +
                    " client=" + (q.getQueryParameter("c") ?: "?") +
                    " range=" + (q.getQueryParameter("range") != null) +
                    " expiresIn=" + (expiresIn?.let { it.toString() + "s" } ?: "?") +
                    " pos=" + refused.position +
                    " len=" + refused.length
            } else if (cause is androidx.media3.datasource.HttpDataSource.HttpDataSourceException) {
                httpRefusal = "fetch failed (" + cause.type + ") from " + cause.dataSpec.uri.host
            }
            cause = cause.cause
            depth++
        }
        val summary = describeError(error)
        Timber.tag("OrisPlayback").w(
            "playback error: %s | stream=%s | opusDecoder=%s | fetch=%s",
            summary,
            mime,
            opus,
            httpRefusal ?: "no http refusal in the chain",
        )
        httpRefusal?.let { com.orismusic.client.utils.PlaybackDiagnostic.note("stream fetch: $it") }
        // When the host has refused both routes for this track, saying "try again" is a lie:
        // trying again is exactly what cannot help. Say what happened instead.
        val errorTrack = player.currentMediaItem?.mediaId
        val bothRefused = errorTrack != null && com.orismusic.client.utils.refusedMediaUrl(error) != null &&
            com.orismusic.client.utils.YTPlayerUtils.mediaRefusalCount(errorTrack) >= 2
        if (bothRefused) {
            com.orismusic.client.utils.PlaybackDiagnostic.reportFailure(
                "The music service refused this stream on both routes. Another try will get the same answer; play something else, or a saved copy.",
                errorTrack,
            )
        }
        com.orismusic.client.utils.PlaybackDiagnostic.note(
            "playback error: " + summary.take(220) + " | stream=" + (mime ?: "?") + " opusDecoder=" + opus +
                " | fetch=" + (httpRefusal ?: "none"),
        )
        handlePlaybackError(error)
    }

    override fun onPlaybackStatsReady(eventTime: AnalyticsListener.EventTime, playbackStats: PlaybackStats) {
        // Handle playback stats
    }

    private var errorRetries = 0
    private var errorMediaId: String? = null

    /** The song a fresh queue was started from. It gets more patience: skipping past it would
     *  quietly play something the user did not tap. */
    private var pinnedMediaId: String? = null

    private fun describeCauses(error: PlaybackException): String {
        val parts = mutableListOf<String>()
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 6) {
            parts += "${cause::class.simpleName}: ${cause.message.orEmpty().take(120)}"
            cause = cause.cause
            depth++
        }
        return if (parts.isEmpty()) error.message.orEmpty().take(160) else parts.joinToString(" <- ")
    }

    /** The whole error in one line, top level first. Causes alone hid the real failure behind
     *  the retry that followed it, so the code the player itself reported leads the line. */
    private fun describeError(error: PlaybackException): String {
        val head = error.errorCodeName + "(" + error.errorCode + "): " + error.message.orEmpty().take(160)
        val parts = mutableListOf(head)
        var cause: Throwable? = error.cause
        var depth = 0
        while (cause != null && depth < 8) {
            parts += "${cause::class.simpleName}: ${cause.message.orEmpty().take(140)}"
            cause = cause.cause
            depth++
        }
        return parts.joinToString(" <- ")
    }

    /** A stream that fails to load used to leave the player idle, so the user had to tap play again. Retry, then skip. */
    private fun handlePlaybackError(error: PlaybackException) {
        val id = player.currentMediaItem?.mediaId
        if (com.orismusic.client.utils.hasGuestRefusal(error)) {
            // Known refusal (bot check): the loader already declines retries, and automatic
            // re-prepares would storm the same refusal. resolveFresh has already surfaced
            // the human message; only a user action starts a new attempt.
            val chain = generateSequence<Throwable>(error) { it.cause }.take(6).joinToString(" <- ") { it::class.simpleName.orEmpty() }
            com.orismusic.client.utils.PlaybackDiagnostic.report("Guest refusal ended ${id ?: "unknown"}: ${error.errorCodeName} [$chain]; no automatic retry.")
            return
        }
        if (id != errorMediaId) { errorMediaId = id; errorRetries = 0 }
        errorRetries++
        lastStopCause = classifyStop(error.errorCodeName, generateSequence<Throwable>(error) { it.cause }.take(6).map { it::class.simpleName.orEmpty() }.toList())
        val keepPlaying = player.playWhenReady
        val pinned = id != null && id == pinnedMediaId
        // A decoder or parser failure is about the stream's format, not the connection: one
        // re-resolve with a different format, then stop rather than looping on the same one.
        val formatFailure = error.errorCodeName.contains("DECODER") || error.errorCodeName.contains("PARSING")
        val maxRetries = if (formatFailure) 1 else if (pinned) 6 else 3
        if (errorRetries == 1) {
            com.orismusic.client.utils.PlaybackDiagnostic.reportFailure(
                "Stream error (${error.errorCodeName}) on ${id ?: "unknown"}: ${describeCauses(error)}" +
                    (codecVerdict() ?: " Retrying."),
            )
            // The stream itself is the suspect when the format failed or it was Opus on a device
            // that may not decode it: the retry then asks for AAC instead of the same stream.
            if (id != null && (formatFailure || YTPlayerUtils.isOpusMime(YTPlayerUtils.lastResolvedMime))) {
                YTPlayerUtils.markFormatFailed(id)
            }
            // Drop the cached stream so the retry resolves a fresh one.
            if (id != null) YTPlayerUtils.evict(id)
        }
        // A 416 or a cut body is the stream URL being throttled, not the resolve: after the
        // second one, the next resolve goes to another client family instead of hammering
        // the same kind of URL.
        if (id != null && errorRetries >= 2 &&
            (error.errorCodeName == "ERROR_CODE_IO_BAD_HTTP_STATUS" || error.errorCodeName == "ERROR_CODE_IO_UNSPECIFIED")
        ) {
            YTPlayerUtils.markFetchFailed(id)
        }
        // A 403 on the media host is the minted URL being refused outright, and the next resolve
        // of the same kind gets the same answer. Do not spend the first retries finding that out:
        // go to the other route on the very next resolve.
        if (id != null && com.orismusic.client.utils.refusedMediaUrl(error) != null) {
            YTPlayerUtils.markFetchFailed(id)
        }
        scope.launch {
            if (errorRetries <= maxRetries) {
                delay((500L * errorRetries).coerceAtMost(2000L))
                if (player.currentMediaItem?.mediaId != id) return@launch
                player.prepare()
                player.playWhenReady = keepPlaying
            } else {
                if (player.currentMediaItem?.mediaId != id) return@launch
                val exhausted = retriesExhausted(pinned, player.hasNextMediaItem(), skipWalkGuard)
                // "Skip failed songs" off turns a walk to the next song into a stop in place.
                val outcome = if (exhausted == RetriesExhausted.SkipToNext &&
                    !com.orismusic.client.settings.PlaybackPreferences(applicationContext).skipFailedSongs
                ) RetriesExhausted.StopInPlace else exhausted
                when (outcome) {
                    RetriesExhausted.SkipToNext -> {
                        errorRetries = 0
                        player.seekToNextMediaItem()
                        player.prepare()
                        player.playWhenReady = keepPlaying
                    }
                    RetriesExhausted.PauseForStreak -> {
                        // Stop walking the queue silently: pause and say why. A fresh user
                        // action starts a fresh streak, so reset here too.
                        errorRetries = 0
                        skipWalkGuard.onUserAction()
                        pausedForExplicitRetry = true
                        player.pause()
                        com.orismusic.client.utils.PlaybackDiagnostic.reportFailure(
                            streakPauseMessage(skipWalkGuard.limit),
                        )
                        return@launch
                    }
                    RetriesExhausted.StopInPlace -> {
                        // Nowhere to walk to: pause on the failed song with its own reason
                        // (never a streak). Tapping play re-prepares with a fresh budget.
                        errorRetries = 0
                        pausedForExplicitRetry = true
                        player.pause()
                        com.orismusic.client.utils.PlaybackDiagnostic.reportFailure(
                            terminalStopMessage(lastStopCause),
                        )
                        return@launch
                    }
                }
            }
        }
    }

    private fun pokeScrobbler(newPlayback: Boolean = false) {
        val manager = scrobbleManager ?: return
        val item = runCatching { player.currentMediaItem }.getOrNull()
        manager.onPlayerStateChanged(player.isPlaying, scrobbleSongFor(item), newPlayback)
    }

    private fun scrobbleSongFor(item: MediaItem?): com.orismusic.client.scrobble.ScrobbleSong? {
        val meta = item?.mediaMetadata ?: return null
        val title = meta.title?.toString().orEmpty()
        if (title.isBlank()) return null
        val duration = runCatching { player.duration }.getOrDefault(androidx.media3.common.C.TIME_UNSET)
        return com.orismusic.client.scrobble.ScrobbleSong(
            id = item.mediaId,
            title = title,
            artist = meta.artist?.toString().orEmpty(),
            album = meta.albumTitle?.toString(),
            durationSeconds = duration.takeIf { it > 0 && it != androidx.media3.common.C.TIME_UNSET }?.let { it / 1000 },
        )
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        // A fresh queue is a fresh start: its first long local file gets its saved place again.
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED) resumeCheckedId = null
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            lastAutoTransitionAt = android.os.SystemClock.elapsedRealtime()
        }
        pokeScrobbler(newPlayback = reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT)
        currentMediaMetadata.value = mediaItem?.mediaMetadata
        if (mediaItem?.mediaId != pinnedMediaId) pinnedMediaId = null
        // Warm the stream for the songs just ahead while this one plays. Two ahead, not one: the
        // resolve is a network round trip, and asking for it at the boundary is what a gap between
        // two tracks is made of. This only moves that work earlier - it does not make playback
        // gapless by itself, which is Media3's job and his ears to confirm on a two-track run.
        warmStreamsFrom(player.currentMediaItemIndex + 1)
        if (!resourcesReleased) {
            runCatching { player.getMediaItemAt(player.currentMediaItemIndex + 1) }.getOrNull()
                ?.let { warmLyrics(it) }
        }
        persistQueue()
        fillUpcomingMusic()
        refreshAutomixPreview()
        warmCoverArt(mediaItem)
        warmLyrics(mediaItem)
        refreshMediaNotification()
    }

    override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
        warmCoverArt(player.currentMediaItem)
        refreshMediaNotification()
        OrisWidget.State.title = mediaMetadata.title?.toString().orEmpty()
        OrisWidget.State.artist = (mediaMetadata.artist ?: mediaMetadata.albumArtist)?.toString().orEmpty()
        OrisWidget.State.artwork = mediaMetadata.artworkUri?.toString()
        OrisWidget.State.hasItem = player.currentMediaItem != null
        OrisWidget.pushUpdate(this)
        OrisReplayWidget.pushUpdate(this)
    }

    private var positionPersistJob: kotlinx.coroutines.Job? = null

    /**
     * When the last automatic track change happened, so a stall right after it can be told apart
     * from a stall in the middle of a song. Gapless playback is the player handing one track's
     * audio straight to the next; a boundary that has to buffer is the audible sign it did not.
     */
    private var lastAutoTransitionAt = 0L

    /** The long local file whose saved place has already been applied in this queue. */
    private var resumeCheckedId: String? = null
    private var lastResumeSaveAt = 0L

    override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
        // The guard's pause is retried by tapping play again. PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST
        // cannot tell that tap apart from the service's own retry calls (ExoPlayer reports
        // USER_REQUEST for every setPlayWhenReady), so only the explicit pausedForExplicitRetry
        // flag marks this path. It is set by the guard's streak pause and by a terminal
        // stop on a song with nowhere left to walk; either way the tap is the retry. An error drops the player to IDLE, where play() alone is a
        // no-op, so the failed song needs a fresh prepare to actually retry.
        if (playWhenReady && pausedForExplicitRetry) {
            pausedForExplicitRetry = false
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        // A pause that we did not cause and that no foreign app asked for is the user's own
        // decision, and no focus change may undo it.
        if (!isPlaying &&
            lastAudioFocusState != AudioManager.AUDIOFOCUS_LOSS &&
            lastAudioFocusState != AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        ) {
            // Nothing took the sound away, so this pause is the user's own and stands.
            pausedByUser = true
        }
        if (isPlaying) {
            // Hold the sound for real. Without a request the system never tells us another app
            // took it, so the pause-for-other-sounds setting had nothing to act on.
            if (!hasAudioFocus) requestAudioFocus()
            pausedByUser = false
            sessionProducedSound = true
        }
        pokeScrobbler()
        refreshMediaNotification()
        OrisWidget.State.playing = isPlaying
        OrisWidget.pushUpdate(this)
        if (isPlaying) {
            com.orismusic.client.utils.PlaybackDiagnostic.reportStarted(player.currentMediaItem?.mediaId)
            skipWalkGuard.onPlaybackStarted()
            player.currentMediaItem?.mediaId?.let { StreamQualityPicker.noteSuccess(it) }
        }
        if (!isPlaying) {
            positionPersistJob?.cancel()
            positionPersistJob = null
            persistQueue()
            rememberLocalResume(force = true)
            return
        }
        // Save the position every few seconds while playing, so a system/OEM kill in the
        // background restores the song where it actually stopped instead of at 0:00.
        if (positionPersistJob?.isActive == true) return
        positionPersistJob = scope.launch {
            while (true) {
                kotlinx.coroutines.delay(5000)
                persistQueue()
                rememberLocalResume()
            }
        }
    }

    private fun persistQueue() {
        if (resourcesReleased || !::player.isInitialized || player.mediaItemCount == 0) return
        if (!com.orismusic.client.settings.PlaybackPreferences(this).persistentQueue) return
        val title = queueTitle
        val items = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).metadata }
        if (items.isEmpty()) return
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        scope.launch(Dispatchers.IO) {
            runCatching { QueueSnapshotStore.save(this@OrisMediaService, title, items, index, position) }
        }
    }

    /** A long local file picks up where it was left, once, when it first becomes ready. */
    private fun resumeLongLocalIfNeeded() {
        if (!::player.isInitialized || resourcesReleased) return
        val id = player.currentMediaItem?.mediaId ?: return
        if (id == resumeCheckedId) return
        resumeCheckedId = id
        val duration = player.duration
        if (!LocalResumeStore.isLongLocal(id, duration)) return
        val saved = LocalResumeStore.position(this, id)
        if (saved > 0L && saved < duration - 5_000L) runCatching { player.seekTo(saved) }
    }

    /** Remember the place in a long local file, so a pause or a kill does not lose it. */
    private fun rememberLocalResume(force: Boolean = false) {
        if (!::player.isInitialized || resourcesReleased) return
        val id = player.currentMediaItem?.mediaId ?: return
        val duration = player.duration
        if (!LocalResumeStore.isLongLocal(id, duration)) return
        val now = System.currentTimeMillis()
        if (!force && now - lastResumeSaveAt < 30_000L) return
        lastResumeSaveAt = now
        val position = player.currentPosition
        val ctx = applicationContext
        scope.launch(Dispatchers.IO) { runCatching { LocalResumeStore.remember(ctx, id, position, duration) } }
    }

    /**
     * A local file brings no loudness figure, so even volume has nothing to work from. Measure one
     * in the background and keep it under the file's id; the gain is applied at the next track
     * boundary, so the first play of a file is untouched and every later play is levelled.
     */
    private fun measureLocalLoudnessIfNeeded() {
        if (!EvenVolume.enabled || !::player.isInitialized || resourcesReleased) return
        val id = player.currentMediaItem?.mediaId ?: return
        if (!id.startsWith("content://")) return
        if (EvenVolume.gainFor(id) != 1f) return
        val ctx = applicationContext
        scope.launch(Dispatchers.IO) {
            val loudness = LocalLoudness.measure(ctx, id) ?: return@launch
            EvenVolume.remember(id, loudnessDb = loudness - EvenVolume.TARGET_LUFS, perceptualLoudnessDb = null)
        }
    }

    /** A long local file that played to its end starts from the top next time. */
    private fun forgetFinishedLocal() {
        val id = player.currentMediaItem?.mediaId ?: return
        if (!id.startsWith("content://")) return
        val ctx = applicationContext
        scope.launch(Dispatchers.IO) { runCatching { LocalResumeStore.forget(ctx, id) } }
    }

    /** Resolves the streams for [count] songs from [from], quietly, so a boundary never waits on the network. */
    private fun warmStreamsFrom(from: Int, count: Int = 2) {
        if (resourcesReleased) return
        for (offset in 0 until count) {
            val item = runCatching { player.getMediaItemAt(from + offset) }.getOrNull() ?: break
            scope.launch {
                runCatching {
                    YTPlayerUtils.getPlaybackDataKbps(
                        item.mediaId,
                        StreamQualityPicker.maxKbps(this@OrisMediaService, item.mediaId),
                        this@OrisMediaService,
                        quiet = true,
                    )
                }
            }
        }
    }

    private fun fillUpcomingMusic() {
        if (resourcesReleased || initialQueueLoading || runwayJob?.isActive == true) return
        if (player.mediaItemCount - player.currentMediaItemIndex > 3) return
        if (!currentQueue.hasNextPage()) { continueWithSimilar(); return }
        val source = currentQueue
        val generation = queueGeneration
        runwayJob = scope.launch {
            try {
                val additions = source.nextPage().filterExplicit(PlaybackPreferences(this@OrisMediaService).hideExplicit)
                if (generation != queueGeneration || source !== currentQueue) return@launch
                val wasEnded = player.playbackState == Player.STATE_ENDED
                val firstAdded = player.mediaItemCount
                if (additions.isNotEmpty()) {
                    player.addMediaItems(additions)
                    if (wasEnded) { player.seekTo(firstAdded, 0L); player.prepare() }
                    // The page just arrived: start its first songs resolving now rather than at the boundary.
                    warmStreamsFrom(firstAdded)
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Timber.w(failure, "Could not extend music queue; existing songs remain playable")
            }
        }
    }

    // Queue methods for PlayerConnection
    fun playQueue(queue: Queue, playWhenReady: Boolean = true) {
        skipWalkGuard.onUserAction()
        pausedForExplicitRetry = false
        queueGeneration++
        val generation = queueGeneration
        runwayJob?.cancel()
        scope.launch {
            initialQueueLoading = true
            try {
                // Explicit songs are left out as the queue is built; the current song is never pulled.
                val status = queue.getInitialStatus().filterExplicit(PlaybackPreferences(this@OrisMediaService).hideExplicit)
                if (generation != queueGeneration) return@launch
                currentQueue = queue
                queueTitle = status.title
                if (status.items.isNotEmpty()) {
                    pinnedMediaId = status.items.getOrNull(status.mediaItemIndex)?.mediaId
                    player.setMediaItems(status.items, status.mediaItemIndex, status.position)
                    // One queue at a time: a blend started for the previous list stops with it,
                    // so the old queue cannot keep sounding over the new one.
                    crossfadeEngine?.onQueueReplaced()
                    // Intent to play goes down before prepare so autoplay starts the moment the
                    // stream is ready, and a slow resolve never leaves a loaded-but-stopped queue.
                    player.playWhenReady = playWhenReady
                    player.prepare()
                    val tappedId = pinnedMediaId
                    scope.launch {
                        delay(7000)
                        if (generation == queueGeneration && playWhenReady && player.playWhenReady &&
                            !player.isPlaying && player.playbackState == Player.STATE_IDLE &&
                            player.currentMediaItem?.mediaId == tappedId
                        ) {
                            Timber.w("Tap watchdog: idle 7s after a tap; preparing again")
                            // A player that sits idle after a successful resolve is a failure with no
                            // PlaybackException behind it, so it writes the same facts the error line
                            // does; otherwise the panel shows a dead player with no stream in it.
                            com.orismusic.client.utils.PlaybackDiagnostic.note(
                                "playback stalled: no error event | " + streamFacts() + " | fetch=none | preparing again",
                            )
                            player.prepare()
                        }
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Timber.e(failure, "Could not load selected queue")
                // Nothing else writes a line when the queue itself fails to load.
                com.orismusic.client.utils.PlaybackDiagnostic.reportFailure(
                    "Could not load the queue: " + (failure::class.simpleName ?: "error") + ": " +
                        (failure.message ?: "no detail"),
                )
            } finally {
                if (generation == queueGeneration) { initialQueueLoading = false; fillUpcomingMusic(); refreshAutomixPreview() }
            }
        }
    }

    private var similarGeneration = -1

    /** A finished list keeps going with songs like the last one, once per queue. */
    private fun continueWithSimilar() {
        if (currentQueue === EmptyQueue || similarGeneration == queueGeneration) return
        if (player.repeatMode != Player.REPEAT_MODE_OFF) return
        if (!com.orismusic.client.settings.PlaybackPreferences(this).keepPlayingSimilar) return
        val count = player.mediaItemCount
        if (count == 0) return
        val last = player.getMediaItemAt(count - 1).mediaId
        if (last.isBlank() || last.startsWith("addon_")) return
        similarGeneration = queueGeneration
        val known = (0 until count).map { player.getMediaItemAt(it).mediaId }
        currentQueue = com.orismusic.client.playback.queues.MusicRadioQueue(
            queueTitle ?: "Radio", emptyList(), last, seedId = last, knownIds = known,
        )
        fillUpcomingMusic()
    }

    private var automixPreviewJob: Job? = null
    private var automixPreviewSeed: String? = null

    /** A quiet look at what autoplay would serve next, so the queue page can show suggestions
     *  instead of dead space. Gated on the same keep-playing-similar setting as autoplay itself. */
    fun refreshAutomixPreview() {
        if (resourcesReleased) return
        if (!com.orismusic.client.settings.PlaybackPreferences(this).keepPlayingSimilar) {
            automixItems.value = emptyList()
            return
        }
        val seed = player.currentMediaItem?.mediaId ?: return
        if (seed.isBlank() || seed.startsWith("addon_")) { automixItems.value = emptyList(); return }
        if (seed == automixPreviewSeed && automixItems.value.isNotEmpty()) return
        if (System.currentTimeMillis() < autoplayPreviewRetryAt) return
        // The player is main-thread only, and this coroutine runs on IO: reading the queue inside it
        // threw IllegalStateException and killed the preview with a stack in the log instead of a
        // suggestion in the queue page. The queue is read here, on the caller's thread, and the IO
        // block touches nothing but the network and the flow.
        val known = (0 until player.mediaItemCount).mapNotNull {
            runCatching { player.getMediaItemAt(it).mediaId }.getOrNull()
        }.toSet()
        automixPreviewSeed = seed
        automixPreviewJob?.cancel()
        automixPreviewJob = scope.launch(Dispatchers.IO) {
            try {
                val endpoint = com.music.innertube.models.WatchEndpoint(videoId = seed, playlistId = "RDAMVM$seed")
                val page = com.music.innertube.YouTube.next(endpoint).getOrThrow()
                val picks = page.items.filter { it.id != seed && it.id !in known }
                    .map { it.toMediaItem() }
                if (picks.isNotEmpty() && automixPreviewSeed == seed) automixItems.value = picks
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Timber.w(failure, "Automix preview failed; the queue page simply shows no suggestions")
                autoplayPreviewRetryAt = System.currentTimeMillis() + 60_000L
            }
        }
    }

    /** A suggestion the listener tapped in the queue: it joins the queue and starts right away. */
    fun playAutomixItem(item: MediaItem) {
        if (resourcesReleased) return
        skipWalkGuard.onUserAction()
        automixItems.value = automixItems.value.filter { it.mediaId != item.mediaId }
        player.addMediaItem(item)
        player.seekTo(player.mediaItemCount - 1, 0L)
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) player.prepare()
        player.playWhenReady = true
        fillUpcomingMusic()
    }

    /** A suggestion dragged up out of the picks: it becomes a real queue row where he dropped it. */
    fun promoteAutomixItem(item: MediaItem, queueIndex: Int) {
        if (resourcesReleased) return
        automixItems.value = automixItems.value.filter { it.mediaId != item.mediaId }
        val at = queueIndex.coerceIn(player.currentMediaItemIndex + 1, player.mediaItemCount)
        player.addMediaItem(at, item)
    }

    /** A queue row dragged down into the picks: it leaves the queue and the list covers it instead. */
    fun demoteQueueItem(queueIndex: Int, pickIndex: Int) {
        if (resourcesReleased) return
        if (queueIndex <= player.currentMediaItemIndex || queueIndex >= player.mediaItemCount) return
        val item = runCatching { player.getMediaItemAt(queueIndex) }.getOrNull() ?: return
        player.removeMediaItem(queueIndex)
        val picks = automixItems.value.toMutableList()
        picks.add(pickIndex.coerceIn(0, picks.size), item)
        automixItems.value = picks
    }

    /** A pick dragged within the picks themselves. */
    fun moveAutomixItem(from: Int, to: Int) {
        val picks = automixItems.value.toMutableList()
        if (from !in picks.indices || to !in picks.indices || from == to) return
        val item = picks.removeAt(from)
        picks.add(to, item)
        automixItems.value = picks
    }

    /** Keep the current song playing and replace what comes after it with this song's radio. */
    fun startRadioSeamlessly(jumpToFirst: Boolean = false) {
        val current = player.currentMediaItem ?: return
        queueGeneration++
        runwayJob?.cancel()
        queueTitle = "Radio"
        currentQueue = com.orismusic.client.playback.queues.MusicRadioQueue("Radio", emptyList(), current.mediaId, seedId = current.mediaId)
        val after = player.currentMediaItemIndex + 1
        if (after < player.mediaItemCount) player.removeMediaItems(after, player.mediaItemCount)
        fillUpcomingMusic()
    }

    fun playNext(items: List<MediaItem>) {
        Timber.d("playNext called with ${items.size} items")
        val insertIndex = player.currentMediaItemIndex + 1
        player.addMediaItems(insertIndex, items)
        player.prepare()
    }

    fun addToQueue(items: List<MediaItem>) {
        Timber.d("addToQueue called with ${items.size} items")
        player.addMediaItems(items)
        player.prepare()
    }

    data class ClearedQueueState(
        val removedItems: List<MediaItem>,
        val startIndex: Int,
        val previousQueue: Queue,
        val previousQueueTitle: String?,
        val originalQueueSize: Int,
        val currentMediaId: String?,
        val queueGeneration: Long,
        val wasShuffled: Boolean,
        val preservedPlaybackOrder: List<Int>?,
    )

    fun clearQueue(): ClearedQueueState? {
        if (player.mediaItemCount == 0) return null
        val currentIndex = player.currentMediaItemIndex
        val upcomingItems = mutableListOf<MediaItem>()
        for (i in currentIndex + 1 until player.mediaItemCount) {
            upcomingItems.add(player.getMediaItemAt(i))
        }
        if (upcomingItems.isEmpty()) return null

        player.removeMediaItems(currentIndex + 1, player.mediaItemCount)

        return ClearedQueueState(
            removedItems = upcomingItems,
            startIndex = currentIndex + 1,
            previousQueue = currentQueue,
            previousQueueTitle = queueTitle,
            originalQueueSize = originalQueueSize,
            currentMediaId = player.currentMediaItem?.mediaId,
            queueGeneration = queueGeneration.toLong(),
            wasShuffled = player.shuffleModeEnabled,
            preservedPlaybackOrder = null,
        )
    }

    /**
     * Keeps the queue as it stands, song and position included, without touching playback: he
     * can keep the queue he is listening to and carry on hearing it. The name comes from the
     * queue itself (the album, playlist or radio it was started from), so the list reads as
     * music rather than as timestamps.
     */
    fun keepCurrentQueue(): Boolean {
        if (resourcesReleased || !::player.isInitialized || player.mediaItemCount == 0) return false
        val items = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).metadata }
        if (items.isEmpty()) return false
        val index = player.currentMediaItemIndex.coerceIn(0, items.size - 1)
        val name = queueTitle?.takeIf { it.isNotBlank() }
            ?: items.getOrNull(index)?.let { meta ->
                meta.album?.title?.takeIf { it.isNotBlank() }
                    ?: meta.artists.firstOrNull()?.name?.takeIf { it.isNotBlank() }
            }
            ?: "Queue"
        return KeptQueueStore.keep(this, name, items, index, player.currentPosition) != null
    }

    fun keptQueues(): List<KeptQueueStore.Entry> = KeptQueueStore.list(this)

    /**
     * A search asked for by a controller: Assistant, a car head unit, anything that asks the
     * session for results instead of opening the app. The songs come back through [onResult] on
     * the main thread; a search that fails or finds nothing answers with an empty list rather
     * than leaving the caller waiting.
     */
    fun searchForController(query: String, onResult: (List<MediaItem>) -> Unit) {
        val clean = query.trim()
        if (clean.isEmpty()) { onResult(emptyList()); return }
        scope.launch {
            val items = runCatching {
                com.music.innertube.YouTube.search(clean, com.music.innertube.YouTube.SearchFilter.FILTER_SONG)
                    .getOrNull()?.items
                    ?.filterIsInstance<com.music.innertube.models.SongItem>()
                    ?.map { it.toMediaItem() }
                    .orEmpty()
            }.getOrElse { emptyList() }
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) { onResult(items) }
        }
    }

    fun removeKeptQueue(key: String) = KeptQueueStore.remove(this, key)

    /** Switches to a kept queue at the song and position it was kept at, through the ordinary
     *  queue path so a kept queue behaves like any other queue once it is playing. */
    fun playKeptQueue(key: String): Boolean {
        val entry = KeptQueueStore.get(this, key) ?: return false
        val items = entry.items.map { it.toMediaItem() }
        if (items.isEmpty()) return false
        playQueue(ListQueue(entry.name, items, entry.index, entry.positionMs))
        return true
    }

    fun restoreQueue(state: ClearedQueueState) {
        player.addMediaItems(state.startIndex, state.removedItems)
        currentQueue = state.previousQueue
        queueTitle = state.previousQueueTitle
        originalQueueSize = state.originalQueueSize
    }

    fun toggleLike() {
        Timber.d("toggleLike called")
    }

    fun toggleLibrary() {
        Timber.d("toggleLibrary called")
    }

    fun toggleLikeForMediaId(mediaId: String) {
        Timber.d("toggleLikeForMediaId: $mediaId")
    }

    fun playNextMediaId(mediaId: String) {
        Timber.d("playNextMediaId: $mediaId")
    }

    fun dismissFromQueue(mediaId: String) {
        Timber.d("dismissFromQueue: $mediaId")
    }

    fun followArtist(mediaId: String) {
        Timber.d("followArtist: $mediaId")
    }

    fun unfollowArtist(mediaId: String) {
        Timber.d("unfollowArtist: $mediaId")
    }

    private fun buildPlaceholderNotification(): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName) ?: android.content.Intent()
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.music_player))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        // v2 channels: channel importance is frozen at creation, and the originals were created
        // at LOW/MIN, which some phones hide from the shade. New ids give every install the
        // default-visible importance.
        const val CHANNEL_ID = "media_playback_v2"
        // kept the field name, but this is now a LOW channel: quiet, yet visible on phones
        // that hide IMPORTANCE_MIN from the shade and the lock screen (vivo, some others)
        const val CHANNEL_ID_MIN = "media_playback_low"
        // Long enough that a reel changing clip inside the same app reads as one event.
        const val FOCUS_GAIN_RESUME_MS = 300L
        // Two resumes this close together mean we are fighting the other app, not sharing.
        const val NOTIFICATION_ID = 1
        var isRunning = false
    }

    // AudioQuality enum for settings
    enum class AudioQuality {
        LOW, MEDIUM, HIGH, LOSSLESS, AUTO
    }
}