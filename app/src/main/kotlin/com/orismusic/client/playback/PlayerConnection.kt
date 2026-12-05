package com.orismusic.client.playback

import android.content.Context
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM
import androidx.media3.common.Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM
import androidx.media3.common.Player.REPEAT_MODE_OFF
import androidx.media3.common.Player.STATE_ENDED
import androidx.media3.common.Timeline
import androidx.media3.exoplayer.ExoPlayer
import com.orismusic.client.playback.OrisMediaService.MusicBinder
import com.orismusic.client.playback.queues.Queue
import com.orismusic.client.settings.PlayerSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerConnection(
    context: Context,
    binder: MusicBinder,
    val database: com.orismusic.client.di.MusicDatabase,
    parentScope: CoroutineScope,
) : Player.Listener {

    private companion object {
        private const val TAG = "PlayerConnection"
        private const val PLAYER_INIT_TIMEOUT_MS = 5000L
    }

    // its own job under the parent's, so dispose() can stop the pollers and flows this connection started
    val scope: CoroutineScope =
        CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))

    val context: Context = context.applicationContext

    val service = binder.service
    private var fadeJob: Job? = null
    private var crossfadeWatchJob: Job? = null
    private var tailFadedForId: String? = null

    /** The steady-state volume for the song that is on: 1, or its even-volume gain. */
    private fun norm(): Float = EvenVolume.gainFor(player.currentMediaItem?.mediaId)
    private val playerReadinessFlow = service.isPlayerReady

    private fun getPlayerSafe(): ExoPlayer {
        return try {
            if (!playerReadinessFlow.value) {
                Timber.tag(TAG).w("Player accessed before service initialization complete; returning best-effort reference")
            }
            service.player
        } catch (e: UninitializedPropertyAccessException) {
            Timber.tag(TAG).e(e, "Fatal: player property accessed but not initialized")
            throw IllegalStateException("OrisMediaService.player not initialized; possible race condition in service startup", e)
        }
    }

    val player: ExoPlayer
        get() = getPlayerSafe()

    val isPlayerInitialized = MutableStateFlow(service.isPlayerReady.value)

    val playbackState: MutableStateFlow<Int>
    private val playWhenReady: MutableStateFlow<Boolean>
    private val actualPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = actualPlaying

    init {
        Timber.tag(TAG).d("PlayerConnection init: playerReady=${playerReadinessFlow.value}")

        val initialState = try {
            val initialPlayer = getPlayerSafe()
            Triple(initialPlayer.playbackState, initialPlayer.playWhenReady,
                   initialPlayer.isPlaying)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error during PlayerConnection initialization, using defaults")
            Triple(Player.STATE_IDLE, false, false)
        }

        playbackState = MutableStateFlow(initialState.first)
        playWhenReady = MutableStateFlow(initialState.second)
        actualPlaying.value = initialState.third

        scope.launch {
            playerReadinessFlow.collect { ready ->
                isPlayerInitialized.value = ready
                if (ready) {
                    Timber.tag(TAG).d("Service player initialization detected by PlayerConnection")
                }
            }
        }

        Timber.tag(TAG).d("PlayerConnection state flows initialized successfully")
    }

    val isEffectivelyPlaying = combine(
        isPlaying,
        service.castConnectionHandler?.isCasting ?: MutableStateFlow(false),
        service.castConnectionHandler?.castIsPlaying ?: MutableStateFlow(false)
    ) { localPlaying, isCasting, castPlaying ->
        if (isCasting) castPlaying else localPlaying
    }.stateIn(
        scope,
        SharingStarted.Lazily,
        isPlaying.value
    )

    val mediaMetadata = MutableStateFlow<MediaMetadata?>(null)
    val currentSong = MutableStateFlow<Any?>(null)
    val currentLyrics = MutableStateFlow<Any?>(null)
    val currentFormat = MutableStateFlow<Any?>(null)

    val duration: StateFlow<Long> =
        combine(mediaMetadata, playbackState) { _, _ ->
            try {
                player.duration
            } catch (_: Exception) {
                androidx.media3.common.C.TIME_UNSET
            }
        }.stateIn(scope, SharingStarted.Lazily, 0L)

    val currentPosition: StateFlow<Long> =
        MutableStateFlow(0L).also { flow ->
            scope.launch {
                playerReadinessFlow.first { it }
                while (true) {
                    delay(500)
                    if (playerReadinessFlow.value) {
                        flow.value = player.currentPosition
                    }
                }
            }
        }

    val currentMetadata: StateFlow<MediaMetadata?> = mediaMetadata

    val queueTitle = MutableStateFlow<String?>(null)
    val queueWindows = MutableStateFlow<List<Timeline.Window>>(emptyList())
    val currentMediaItemIndex = MutableStateFlow(-1)
    val currentWindowIndex = MutableStateFlow(-1)

    val shuffleModeEnabled = MutableStateFlow(false)
    val repeatMode = MutableStateFlow(REPEAT_MODE_OFF)

    val canSkipPrevious = MutableStateFlow(true)
    val canSkipNext = MutableStateFlow(true)

    val error = MutableStateFlow<PlaybackException?>(null)
    val isMuted = service.isMuted

    val waitingForNetworkConnection = service.waitingForNetworkConnection

    var onSkipPrevious: (() -> Unit)? = null
    var onSkipNext: (() -> Unit)? = null

    private var attachedPlayer: Player? = null

    init {
        try {

            scope.launch {
                service.playerFlow.collect { newPlayer ->
                    if (newPlayer != null && newPlayer != attachedPlayer) {
                        updateAttachedPlayer(newPlayer)
                    }
                }
            }

            scope.launch {
                service.currentMediaMetadata.collect { newMeta ->
                    if (newMeta != null) {
                        mediaMetadata.value = newMeta
                    }
                }
            }

            if (attachedPlayer == null && service.isPlayerReady.value) {
                 updateAttachedPlayer(player)
            }

            Timber.tag(TAG).d("PlayerConnection flow observer registered")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Failed to initialize PlayerConnection listener or state")

            throw e
        }
    }

    private fun updateAttachedPlayer(newPlayer: Player) {
        attachedPlayer?.removeListener(this)
        attachedPlayer = newPlayer
        newPlayer.addListener(this)

        playbackState.value = newPlayer.playbackState
        playWhenReady.value = newPlayer.playWhenReady
        actualPlaying.value = newPlayer.isPlaying
        mediaMetadata.value = newPlayer.currentMediaItem?.mediaMetadata
        queueTitle.value = service.queueTitle
        queueWindows.value = emptyList() // getQueueWindows() not available in Media3
        currentWindowIndex.value = newPlayer.currentMediaItemIndex
        currentMediaItemIndex.value = newPlayer.currentMediaItemIndex
        shuffleModeEnabled.value = newPlayer.shuffleModeEnabled
        repeatMode.value = newPlayer.repeatMode

        Timber.tag(TAG).d("Attached to new player instance: $newPlayer")
    }

    fun playQueue(queue: Queue) {
        Timber.tag("OrisTap").w("playQueue invoked: ${queue::class.simpleName}")
        if (!playerReadinessFlow.value) {
            Timber.tag(TAG).w("playQueue called before player ready; delegating to service")
        }
        try {
            service.playQueue(queue)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in playQueue")
            throw e
        }
    }

    fun startRadioSeamlessly() {

        if (!playerReadinessFlow.value) {
            Timber.tag(TAG).w("startRadioSeamlessly called before player ready; delegating to service")
        }
        try {
            service.startRadioSeamlessly()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in startRadioSeamlessly")
            throw e
        }
    }

    fun playNext(item: MediaItem) = playNext(listOf(item))

    fun playNext(items: List<MediaItem>) {
        try {
            service.playNext(items)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in playNext")
            throw e
        }
    }

    fun addToQueue(item: MediaItem) = addToQueue(listOf(item))

    fun addToQueue(items: List<MediaItem>) {
        try {
            service.addToQueue(items)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in addToQueue")
            throw e
        }
    }

    fun clearQueue(): OrisMediaService.ClearedQueueState? {
        return try {
            service.clearQueue()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in clearQueue")
            null
        }
    }

    fun restoreQueue(state: OrisMediaService.ClearedQueueState) {
        try {
            service.restoreQueue(state)
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in restoreQueue")
        }
    }

    fun toggleLike() {
        try {
            service.toggleLike()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in toggleLike")
        }
    }

    fun toggleMute() {
        service.toggleMute()
    }

    fun setMuted(muted: Boolean) {
        service.setMuted(muted)
    }

    fun toggleLibrary() {
        try {
            service.toggleLibrary()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in toggleLibrary")
        }
    }

    private fun fadeIn() {
        fadeJob?.cancel()
        val ms = PlayerSettings.transportFade.ms
        if (ms <= 0L) { player.volume = norm(); player.playWhenReady = true; return }
        fadeJob = scope.launch {
            // A ramp in, so a track never starts with a hard cut.
            val target = norm()
            player.volume = 0f
            player.playWhenReady = true
            val steps = (ms / 24L).coerceAtLeast(1)
            var i = 0L
            while (i < steps) {
                delay(24)
                i++
                player.volume = (i.toFloat() / steps).coerceAtMost(1f) * target
            }
            player.volume = target
        }
    }

    private fun fadeOutThen(block: () -> Unit) {
        fadeJob?.cancel()
        val ms = PlayerSettings.transportFade.ms
        if (ms <= 0L) { block(); player.volume = norm(); return }
        fadeJob = scope.launch {
            // A ramp out before the pause lands, so it never snaps silent.
            val from = player.volume
            val steps = (ms / 24L).coerceAtLeast(1)
            var i = 0L
            while (i < steps) {
                delay(24)
                i++
                player.volume = (1f - i.toFloat() / steps).coerceAtLeast(0f) * from
            }
            block()
            player.volume = norm()
        }
    }

    private fun fadeSkip(change: () -> Unit) {
        fadeJob?.cancel()
        val ms = PlayerSettings.transportFade.ms
        if (ms <= 0L) { change(); player.volume = norm(); return }
        fadeJob = scope.launch {
            // Ease the old song down, swap, ease the new one up: a skip that never cuts.
            val from = player.volume
            val steps = (ms / 48L).coerceAtLeast(1)
            var i = 0L
            while (i < steps) {
                delay(24)
                i++
                player.volume = (1f - i.toFloat() / steps).coerceAtLeast(0f) * from
            }
            change()
            val target = norm()
            player.volume = 0f
            player.playWhenReady = true
            var j = 0L
            while (j < steps) {
                delay(24)
                j++
                player.volume = (j.toFloat() / steps).coerceAtMost(1f) * target
            }
            player.volume = target
        }
    }

    /** Fade the incoming song in after an automatic track change. */
    private fun crossfadeInHead(ms: Long) {
        fadeJob?.cancel()
        fadeJob = scope.launch {
            val target = norm()
            player.volume = 0f
            val steps = (ms / 24L).coerceAtLeast(1)
            var i = 0L
            while (i < steps) {
                delay(24)
                i++
                player.volume = (i.toFloat() / steps).coerceAtMost(1f) * target
            }
            player.volume = target
        }
    }

    /** Watch the playhead: fade the tail out so an automatic track change lands on silence. */
    private fun startCrossfadeWatch() {
        if (crossfadeWatchJob?.isActive == true) return
        crossfadeWatchJob = scope.launch {
            while (true) {
                delay(250)
                val ms = PlayerSettings.songCrossfade.ms
                if (ms <= 0L) continue
                if (!isPlaying.value) continue
                val duration = player.duration
                if (duration <= 0L || duration == androidx.media3.common.C.TIME_UNSET) continue
                if (!player.hasNextMediaItem()) continue
                val remaining = duration - player.currentPosition
                val id = player.currentMediaItem?.mediaId
                if (remaining in 1..ms && id != null && tailFadedForId != id) {
                    tailFadedForId = id
                    fadeJob?.cancel()
                    fadeJob = scope.launch {
                        val from = player.volume
                        val steps = (remaining / 24L).coerceAtLeast(1)
                        var i = 0L
                        while (i < steps) {
                            delay(24)
                            i++
                            if (!isPlaying.value) break
                            player.volume = ((1f - i.toFloat() / steps) * from).coerceAtLeast(from * 0.05f)
                        }
                    }
                }
            }
        }
    }

    fun togglePlayPause() {
        try {
            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                if (castHandler.castIsPlaying.value) {
                    castHandler.pause()
                } else {
                    castHandler.play()
                }
            } else {
                if (player.playWhenReady) {
                    player.playWhenReady = false
                } else {
                    if (fadeJob?.isActive != true) player.volume = norm()
                    player.playWhenReady = true
                }
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in togglePlayPause")
        }
    }

    fun play() {
        try {
            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                castHandler.play()
            } else {
                if (player.playbackState == Player.STATE_ENDED) {
                    player.seekToDefaultPosition()
                }
                if (player.playbackState == Player.STATE_IDLE || player.playerError != null) {
                    player.prepare()
                }
                fadeIn()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in play")
        }
    }

    fun pause() {
        try {
            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                castHandler.pause()
            } else {
                fadeOutThen { player.playWhenReady = false }
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in pause")
        }
    }

    fun seekTo(position: Long) {
        try {
            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                castHandler.seekTo(position)
            } else {
                player.seekTo(position)
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in seekTo")
        }
    }

    fun seekToIndex(index: Int) {
        try {
            if (index in 0 until player.mediaItemCount) {
                player.seekTo(index, 0L)
                // A row can point at an item whose earlier load failed: without prepare it
                // stayed idle and only the big player's play key brought it back.
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                    player.prepare()
                }
                player.playWhenReady = true
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in seekToIndex")
        }
    }

    fun toggleShuffle() {
        try {
            player.shuffleModeEnabled = !player.shuffleModeEnabled
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in toggleShuffle")
        }
    }

    fun toggleRepeatMode() {
        try {
            player.repeatMode = when (player.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in toggleRepeatMode")
        }
    }

    fun seekToNext() {
        try {

            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                castHandler.skipToNext()
                return
            }
            fadeSkip {
                player.seekToNext()
                if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) {
                    player.prepare()
                }
                player.playWhenReady = true
            }
            onSkipNext?.invoke()
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in seekToNext")
        }
    }

    var onRestartSong: (() -> Unit)? = null

    fun seekToPrevious() {
        try {

            val castHandler = service.castConnectionHandler
            if (castHandler?.isCasting?.value == true) {
                castHandler.skipToPrevious()
                return
            }

            if (player.currentPosition > 3000 || !player.hasPreviousMediaItem()) {
                fadeSkip {
                    player.seekTo(0)
                    if (
                        player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
                    ) {
                        player.prepare()
                    }
                    player.playWhenReady = true
                }
                onRestartSong?.invoke()
            } else {
                fadeSkip {
                    player.seekToPreviousMediaItem()
                    if (
                        player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED
                    ) {
                        player.prepare()
                    }
                    player.playWhenReady = true
                }
                onSkipPrevious?.invoke()
            }
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error in seekToPrevious")
        }
    }

    override fun onIsPlayingChanged(isPlaying: Boolean) {
        actualPlaying.value = isPlaying
        if (isPlaying && PlayerSettings.songCrossfade.ms > 0) startCrossfadeWatch()
    }

    override fun onPlaybackStateChanged(state: Int) {
        actualPlaying.value = player.isPlaying
        playbackState.value = state
        error.value = player.playerError
    }

    override fun onPlayWhenReadyChanged(
        newPlayWhenReady: Boolean,
        reason: Int,
    ) {
        playWhenReady.value = newPlayWhenReady
    }

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int,
    ) {
        val meta = player.currentMediaItem?.mediaMetadata ?: player.currentMediaItem?.mediaMetadata
        if (meta != null) {
            mediaMetadata.value = meta
        }
        currentMediaItemIndex.value = player.currentMediaItemIndex
        currentWindowIndex.value = player.currentMediaItemIndex
        updateCanSkipPreviousAndNext()
    }

    override fun onMediaItemTransition(
        mediaItem: MediaItem?,
        reason: Int,
    ) {
        mediaMetadata.value = mediaItem?.mediaMetadata ?: player.currentMediaItem?.mediaMetadata
        currentMediaItemIndex.value = player.currentMediaItemIndex
        currentWindowIndex.value = player.currentMediaItemIndex
        updateCanSkipPreviousAndNext()
        if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
            tailFadedForId = null
            val ms = PlayerSettings.songCrossfade.ms
            if (ms > 0 && player.playWhenReady) crossfadeInHead(ms)
            else if (fadeJob?.isActive != true) player.volume = norm()
        }
    }

    override fun onTimelineChanged(
        timeline: Timeline,
        reason: Int,
    ) {
        currentMediaItemIndex.value = player.currentMediaItemIndex
        currentWindowIndex.value = player.currentMediaItemIndex
        updateCanSkipPreviousAndNext()
    }

    override fun onShuffleModeEnabledChanged(enabled: Boolean) {
        shuffleModeEnabled.value = enabled
        updateCanSkipPreviousAndNext()
    }

    override fun onRepeatModeChanged(mode: Int) {
        repeatMode.value = mode
        updateCanSkipPreviousAndNext()
    }

    override fun onPlayerErrorChanged(playbackError: PlaybackException?) {
        if (playbackError != null) {
            Timber.e(playbackError, "Player error")
        }
        error.value = playbackError
    }

    private fun updateCanSkipPreviousAndNext() {
        if (
            !player.currentTimeline.isEmpty &&
              player.currentMediaItemIndex != androidx.media3.common.C.INDEX_UNSET &&
              player.currentMediaItemIndex >= 0 &&
              player.currentMediaItemIndex < player.currentTimeline.windowCount
        ) {
            val window = player.currentTimeline.getWindow(player.currentMediaItemIndex, Timeline.Window())
            canSkipPrevious.value =
                player.isCommandAvailable(COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) ||
                  !window.isLive ||
                  player.isCommandAvailable(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
            canSkipNext.value =
                window.isLive && window.isDynamic ||
                  player.isCommandAvailable(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
        } else {
            canSkipPrevious.value = false
            canSkipNext.value = false
        }
    }

    fun dispose() {
        try {
            attachedPlayer?.removeListener(this)
            attachedPlayer = null
            scope.cancel()
            Timber.tag(TAG).d("PlayerConnection disposed successfully")
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Error during PlayerConnection disposal")
        }
    }
}