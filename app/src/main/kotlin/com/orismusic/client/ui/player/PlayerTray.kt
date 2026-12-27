package com.orismusic.client.ui.player

import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.ui.theme.OrisShapes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import com.orismusic.client.ui.utils.stableNavigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import com.orismusic.client.extensions.metadata
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import androidx.media3.common.Player
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.currentSavedSong
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.SleepTimer
import com.orismusic.client.ui.components.Artwork

/**
 * Everything that is not play, skip or lyrics lives here, behind one swipe up.
 * Big tiles for what you reach for most (shuffle, radio), smaller ones for the rest.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlayerTray(
    connection: PlayerConnection,
    onQueue: () -> Unit,
    onLyrics: () -> Unit = {},
    onStyle: () -> Unit = {},
    onVideo: () -> Unit = {},
    onDismiss: () -> Unit,
    // The like in the tray runs the player's own celebration, anchored on this tile, so the sheet
    // and the faces answer a like the same way.
    onLike: (() -> Unit)? = null,
    likeModifier: androidx.compose.ui.Modifier = androidx.compose.ui.Modifier,
    // The sheet is its own window, so the hearts have to be drawn inside it or they land behind it.
    likeBurst: LikeBurstState? = null,
    stopAfterSongActive: Boolean = false,
    onStopAfterSong: () -> Unit = {},
    onCancelStopAfterSong: () -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val shuffle by connection.shuffleModeEnabled.collectAsState()
    val repeat by connection.repeatMode.collectAsState()
    val index by connection.currentMediaItemIndex.collectAsState()
    val metadata by connection.currentMetadata.collectAsState()
    val song = remember(metadata, index) {
        connection.currentSavedSong()?.let { com.orismusic.client.library.TagOverrides.apply(it) }
    }
    remember { com.orismusic.client.playback.OfflineAudio.load(context) }
    val savedOffline by com.orismusic.client.playback.OfflineAudio.downloaded.collectAsState()
    val offlineBusy by com.orismusic.client.playback.OfflineAudio.inProgress.collectAsState()
    val offlineFailed by com.orismusic.client.playback.OfflineAudio.failed.collectAsState()
    val offlineStatus by com.orismusic.client.playback.OfflineAudio.status.collectAsState()
    val offline = song?.let { sg ->
        com.orismusic.client.playback.offlineRowStatus(sg.id, savedOffline.any { it.id == sg.id }, offlineBusy, offlineFailed, offlineStatus)
    }
    val player = connection.player
    val prev = remember(index) { player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let { player.getMediaItemAt(it) } }
    val next = remember(index) { player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let { player.getMediaItemAt(it) } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheet,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = OrisShapes.Sheet,
    ) {
        Box(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().stableNavigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PeekCard("Previous", prev, Modifier.weight(1f)) {
                    player.previousMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let { connection.seekToIndex(it) }; onDismiss()
                }
                PeekCard("Up next", next, Modifier.weight(1f)) {
                    player.nextMediaItemIndex.takeIf { it != C.INDEX_UNSET }?.let { connection.seekToIndex(it) }; onDismiss()
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionTile(com.orismusic.client.ui.theme.OrisIcons.Shuffle, if (shuffle) "Shuffle on" else "Shuffle", shuffle, 88.dp, Modifier.weight(1.25f)) {
                    connection.toggleShuffle()
                }
                ActionTile(com.orismusic.client.ui.theme.OrisIcons.Radio, "Radio", false, 88.dp, Modifier.weight(1f)) {
                    connection.startRadioSeamlessly()
                    android.widget.Toast.makeText(context, "Radio started from this song", android.widget.Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
                // Speed left the face's capsule, so it lives here now as well as in Settings.
                Box(Modifier.weight(1f)) {
                    var speedMenu by remember { mutableStateOf(false) }
                    val speedNow = player.playbackParameters.speed
                    val speedPrefs = remember { com.orismusic.client.settings.PlaybackPreferences(context) }
                    ActionTile(
                        Icons.Rounded.Speed,
                        if (speedNow == 1f) "Speed" else "Speed " + speedNow + "x",
                        speedNow != 1f, 88.dp, Modifier.fillMaxWidth(),
                    ) { speedMenu = true }
                    DropdownMenu(speedMenu, { speedMenu = false }) {
                        com.orismusic.client.settings.PlaybackPreferences.SPEEDS.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(if (option == 1f) "Normal speed" else option.toString() + "x") },
                                onClick = {
                                    player.setPlaybackSpeed(option)
                                    speedPrefs.playbackSpeed = option
                                    speedMenu = false
                                },
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionTile(
                    if (repeat == Player.REPEAT_MODE_ONE) com.orismusic.client.ui.theme.OrisIcons.RepeatOne else com.orismusic.client.ui.theme.OrisIcons.Repeat,
                    when (repeat) { Player.REPEAT_MODE_ONE -> "Repeat one"; Player.REPEAT_MODE_ALL -> "Repeat all"; else -> "Repeat" },
                    repeat != Player.REPEAT_MODE_OFF, 68.dp, Modifier.weight(1f),
                ) { connection.toggleRepeatMode() }
                ActionTile(com.orismusic.client.ui.theme.OrisIcons.QueueMusic, "Queue", false, 68.dp, Modifier.weight(1f)) { onDismiss(); onQueue() }
                ActionTile(
                    when (offline) {
                        com.orismusic.client.playback.OfflineStatus.READY -> Icons.Rounded.DownloadDone
                        com.orismusic.client.playback.OfflineStatus.DOWNLOADING -> Icons.Rounded.Downloading
                        com.orismusic.client.playback.OfflineStatus.FAILED,
                        com.orismusic.client.playback.OfflineStatus.PARTIAL,
                        com.orismusic.client.playback.OfflineStatus.UNKNOWN -> com.orismusic.client.ui.theme.OrisIcons.Refresh
                        null -> com.orismusic.client.ui.theme.OrisIcons.Download
                    },
                    when (offline) {
                        com.orismusic.client.playback.OfflineStatus.READY -> "Remove from offline"
                        com.orismusic.client.playback.OfflineStatus.DOWNLOADING -> "Cancel download"
                        com.orismusic.client.playback.OfflineStatus.FAILED -> "Retry download"
                        com.orismusic.client.playback.OfflineStatus.PARTIAL,
                        com.orismusic.client.playback.OfflineStatus.UNKNOWN -> "Retry download"
                        null -> "Save for offline"
                    },
                    offline == com.orismusic.client.playback.OfflineStatus.READY, 68.dp, Modifier.weight(1f),
                ) {
                    val sg = song ?: return@ActionTile
                    when (offline) {
                        com.orismusic.client.playback.OfflineStatus.DOWNLOADING -> com.orismusic.client.playback.OfflineAudio.cancel(context, sg.id)
                        com.orismusic.client.playback.OfflineStatus.READY -> com.orismusic.client.playback.OfflineAudio.remove(context, sg.id)
                        else -> com.orismusic.client.playback.OfflineAudio.download(context, sg)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val library = remember { com.orismusic.client.library.LibraryStore.get(context) }
                val liked by library.liked.collectAsState()
                val isLiked = song != null && liked.any { it.id == song.id }
                ActionTile(
                    if (isLiked) com.orismusic.client.ui.theme.OrisIcons.Favorite else com.orismusic.client.ui.theme.OrisIcons.FavoriteBorder,
                    if (isLiked) "Liked" else "Like", isLiked, 56.dp, Modifier.weight(1f).then(likeModifier),
                ) {
                    if (onLike != null) onLike() else song?.let { library.toggleLike(it) }
                }
                ActionTile(Icons.Rounded.Lyrics, "Lyrics", false, 56.dp, Modifier.weight(1f)) { onDismiss(); onLyrics() }
                val isVideoTrack = remember(metadata, index) {
                    player.currentMediaItem?.metadata?.musicVideoType == "MUSIC_VIDEO_TYPE_OMV"
                }
                // Video artwork is a setting, and the face no longer carries a button for it, so the
                // tray is where it stays reachable. It reads the setting directly, which is state,
                // so turning it here shows up on the face the moment the sheet closes.
                val canvasOn = com.orismusic.client.settings.PlayerSettings.canvas
                ActionTile(
                    Icons.Rounded.Movie,
                    if (canvasOn) "Video artwork on" else "Video artwork",
                    canvasOn, 56.dp, Modifier.weight(1f),
                ) {
                    com.orismusic.client.settings.PlayerSettings.canvas = !canvasOn
                    com.orismusic.client.settings.PlayerSettings.save()
                }
                if (isVideoTrack) ActionTile(Icons.Rounded.OndemandVideo, "Video", false, 56.dp, Modifier.weight(1f)) { onDismiss(); onVideo() }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                var playlistMenu by remember { mutableStateOf(false) }
                var creatingPlaylist by remember { mutableStateOf(false) }
                val store = PlaylistStore.get(context)
                val playlists by store.playlists.collectAsState()
                Box(Modifier.weight(1f)) {
                    ActionTile(com.orismusic.client.ui.theme.OrisIcons.PlaylistAdd, "Playlist", false, 56.dp, Modifier.fillMaxWidth()) { playlistMenu = true }
                    if (playlistMenu) {
                        com.orismusic.client.ui.components.SongActionsSheet(
                            title = song?.title ?: "Nothing playing",
                            subtitle = song?.artist,
                            thumbnail = song?.thumbnail,
                            actions = mutableListOf<com.orismusic.client.ui.components.SongAction>().apply {
                                add(com.orismusic.client.ui.components.SongAction("New playlist",
                                    enabled = song != null) { creatingPlaylist = true; playlistMenu = false })
                                playlists.forEach { p ->
                                    add(com.orismusic.client.ui.components.SongAction(p.name,
                                        enabled = song != null) { song?.let { store.add(p.id, it) }; playlistMenu = false })
                                }
                            },
                            onDismiss = { playlistMenu = false },
                        )
                    }
                    if (creatingPlaylist) {
                        com.orismusic.client.ui.components.CreatePlaylistDialog(
                            onCreate = { name ->
                                val id = store.create(name)
                                song?.let { store.add(id, it) }
                                creatingPlaylist = false
                            },
                            onDismiss = { creatingPlaylist = false },
                        )
                    }
                }
                var timerMenu by remember { mutableStateOf(false) }
                val timerEnd by SleepTimer.endsAt.collectAsState()
                if (com.orismusic.client.settings.AppearanceSettings.sleepTimerButton) Box(Modifier.weight(1f)) {
                    ActionTile(com.orismusic.client.ui.theme.OrisIcons.Timer, "Sleep", timerEnd != null || stopAfterSongActive, 56.dp, Modifier.fillMaxWidth()) { timerMenu = true }
                    DropdownMenu(timerMenu, { timerMenu = false }) {
                        if (timerEnd != null || stopAfterSongActive) DropdownMenuItem({ Text("Turn off timer") }, { SleepTimer.cancel(); onCancelStopAfterSong(); timerMenu = false })
                        DropdownMenuItem({ Text("Stop when this song ends") }, { onStopAfterSong(); timerMenu = false })
                        listOf(15, 30, 45, 60).forEach { minutes ->
                            DropdownMenuItem({ Text("Stop after $minutes min") }, { onCancelStopAfterSong(); SleepTimer.start(minutes) { connection.pause() }; timerMenu = false })
                        }
                    }
                }
                ActionTile(Icons.Rounded.Tune, "Style", false, 56.dp, Modifier.weight(1f)) { onStyle() }
                ActionTile(Icons.Rounded.Share, "Share", false, 56.dp, Modifier.weight(1f)) {
                    val id = player.currentMediaItem?.mediaId.orEmpty()
                    if (id.isNotBlank()) runCatching {
                        val text = (metadata?.title?.toString().orEmpty() + " https://music.youtube.com/watch?v=" + id).trim()
                        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(android.content.Intent.createChooser(send, "Share song").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
            if (likeBurst != null) LikeBurstOverlay(likeBurst, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun ActionTile(
    icon: ImageVector,
    label: String,
    on: Boolean,
    height: androidx.compose.ui.unit.Dp,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, OrisMotion.press(), label = "tile press")
    val container = if (on) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceContainerHighest
    val tint = if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Surface(
        onClick = onClick,
        interactionSource = press,
        shape = OrisShapes.Panel,
        color = container,
        modifier = modifier.height(height).graphicsLayer { scaleX = scale; scaleY = scale },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(if (height >= 80.dp) 30.dp else 24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun PeekCard(label: String, item: androidx.media3.common.MediaItem?, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = item != null,
        shape = OrisShapes.Panel,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.height(64.dp),
    ) {
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            val nextTags = com.orismusic.client.library.TagOverrides.of(item?.mediaId.orEmpty())
            Artwork(nextTags?.cover ?: item?.mediaMetadata?.artworkUri?.toString(), Modifier.size(48.dp), OrisShapes.Thumb, px = 200)
            Column(Modifier.padding(start = 10.dp)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    nextTags?.title ?: item?.mediaMetadata?.title?.toString() ?: "Nothing yet",
                    style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
