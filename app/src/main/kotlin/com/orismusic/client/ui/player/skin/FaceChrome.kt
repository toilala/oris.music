package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.player.ClusterButton
import com.orismusic.client.ui.player.FlagshipTransportRow
import com.orismusic.client.ui.player.GhostSkipButton
import com.orismusic.client.ui.player.OrbitPlayButton
import com.orismusic.client.ui.player.InvisibleSliderThumb
import com.orismusic.client.ui.player.PlayerChipShape
import com.orismusic.client.ui.player.PlayerTextButtonColor
import com.orismusic.client.ui.player.SlimSliderTrack
import com.orismusic.client.ui.theme.OrisIcons
import com.orismusic.client.utils.formatTime

/**
 * The player chrome every skin shares: the slim seek track with its times, the same transport
 * the default player shows, and the soft-square chips. Skins move and resize these pieces to
 * fit their own layout; they never invent new ones.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SkinSeekRow(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val view = LocalView.current
    val sliderPosition = remember { mutableStateOf<Float?>(null) }
    val lastTick = remember { mutableStateOf(-1) }
    val duration = state.duration.coerceAtLeast(1L)
    val fraction = (sliderPosition.value ?: (state.position().toFloat() / duration)).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth()) {
        Slider(
            value = fraction,
            onValueChange = { v ->
                sliderPosition.value = v
                val tick = (v * 20).toInt()
                if (tick != lastTick.value) {
                    lastTick.value = tick
                    if (PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                }
            },
            onValueChangeFinished = {
                sliderPosition.value?.let { state.onSeekTo((it * duration).toLong()) }
                sliderPosition.value = null
                lastTick.value = -1
            },
            thumb = { InvisibleSliderThumb() },
            // The line stays slim, the band you can hit it in does not: a 20dp strip on a full
            // screen face is under a fingertip, and every miss was a tap on the artwork.
            track = { SlimSliderTrack(fraction, Modifier.fillMaxWidth().height(44.dp), PlayerSettings.seekWeight.weightDp.dp) },
            modifier = Modifier.fillMaxWidth().height(44.dp),
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime((fraction * duration).toLong()), style = MaterialTheme.typography.labelMedium,
                color = PlayerTextButtonColor.copy(alpha = 0.85f))
            Spacer(Modifier.weight(1f))
            Text(formatTime(state.duration), style = MaterialTheme.typography.labelMedium,
                color = PlayerTextButtonColor.copy(alpha = 0.85f))
        }
    }
}

@Composable
internal fun SkinTransportRow(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val player = state.player
    if (player == null) {
        Row(
            modifier.height(88.dp),
            horizontalArrangement = Arrangement.spacedBy(34.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GhostSkipButton(state.onPrevious, state.canPrevious, OrisIcons.SkipPrevious, "Previous", -1)
            OrbitPlayButton(state.playing, state.onPlayPause,
                icon = if (state.playing) OrisIcons.Pause else OrisIcons.PlayArrow,
                contentDescription = if (state.playing) "Pause" else "Play")
            GhostSkipButton(state.onNext, state.canNext, OrisIcons.SkipNext, "Next", 1)
        }
    } else {
        FlagshipTransportRow(
            player = player,
            isPlaying = state.playing,
            ended = state.ended,
            canPrevious = state.canPrevious,
            canNext = state.canNext,
            onPrevious = state.onPrevious,
            onPlayPause = state.onPlayPause,
            onNext = state.onNext,
            layout = PlayerSettings.transportButtons,
            queueOpen = state.queueOpen,
            onQueue = state.onOpenQueue,
            repeatMode = state.repeatMode,
            onRepeat = state.onRepeat,
            modifier = modifier.height(88.dp),
        )
    }
}

@Composable
internal fun SkinExtrasRow(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ClusterButton(state.onToggleLike,
            if (state.liked) OrisIcons.Favorite else OrisIcons.FavoriteBorder, "Like",
            PlayerChipShape, active = state.liked, modifier = state.likeTargetModifier)
        ClusterButton(state.onOpenLyrics, Icons.Rounded.Lyrics, "Lyrics", PlayerChipShape)
        ClusterButton(state.onOpenQueue, OrisIcons.QueueMusic, "Queue", PlayerChipShape)
    }
}
