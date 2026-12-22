package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.player.ClusterButton
import com.orismusic.client.ui.player.FlagshipTransportRow
import com.orismusic.client.ui.player.GhostSkipButton
import com.orismusic.client.ui.player.OrbitPlayButton
import com.orismusic.client.ui.player.PlayerChipShape
import com.orismusic.client.ui.player.PlayerTextButtonColor
import com.orismusic.client.ui.theme.OrisIcons
import com.orismusic.client.utils.formatTime

/**
 * The player chrome every skin shares: the slim seek track with its times, the same transport
 * the default player shows, and the soft-square chips. Skins move and resize these pieces to
 * fit their own layout; they never invent new ones.
 */
@Composable
internal fun SkinSeekRow(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val view = LocalView.current
    var scrub by remember { mutableStateOf<Float?>(null) }
    var lastTick by remember { mutableStateOf(-1) }
    val duration = state.duration.coerceAtLeast(1L)
    val ink = PlayerTextButtonColor
    // The times read the same position the bar draws, including a finger mid scrub.
    val shown = (scrub ?: (state.position().toFloat() / duration)).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth()) {
        // The bar is ours, not the toolkit's: the same line, weight and 44dp band the faces had,
        // drawn and read in the draw phase so a moving playhead never recomposes it. Material's
        // Slider stopped taking a composable track, and a seek bar is too much of the player's
        // character to hand to whatever the toolkit decides it should look like.
        Box(
            Modifier.fillMaxWidth().height(44.dp)
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { at -> scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
                        onDragEnd = {
                            scrub?.let { state.onSeekTo((it * duration).toLong()) }
                            scrub = null
                            lastTick = -1
                        },
                        onDragCancel = { scrub = null; lastTick = -1 },
                    ) { change, _ ->
                        change.consume()
                        val f = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        scrub = f
                        val tick = (f * 20).toInt()
                        if (tick != lastTick) {
                            lastTick = tick
                            if (PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                        }
                    }
                }
                .pointerInput(duration) {
                    detectTapGestures { at ->
                        state.onSeekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * duration).toLong())
                    }
                },
        ) {
            Canvas(Modifier.fillMaxWidth().height(44.dp)) {
                val fraction = (scrub ?: (state.position().toFloat() / duration)).coerceIn(0f, 1f)
                val middle = size.height / 2f
                val thickness = PlayerSettings.seekWeight.weightDp * density
                val radius = thickness / 2f
                drawRoundRect(
                    ink.copy(alpha = 0.4f),
                    topLeft = Offset(0f, middle - radius),
                    size = Size(size.width, thickness),
                    cornerRadius = CornerRadius(radius),
                )
                if (fraction > 0f) {
                    drawRoundRect(
                        ink,
                        topLeft = Offset(0f, middle - radius),
                        size = Size(size.width * fraction, thickness),
                        cornerRadius = CornerRadius(radius),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime((shown * duration).toLong()), style = MaterialTheme.typography.labelMedium,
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
