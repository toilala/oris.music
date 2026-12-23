/*
 * Oris is free software under the GPL-3.0. This face is a copy of Metrolist's now-playing screen,
 * reproduced from its source so the arrangement is theirs and not mine:
 *   Metrolist (GPL-3.0), shared/src/commonMain/kotlin/com/metrolist/shared/ui/player/PlayerScreen.kt
 *   (the MODERN layout, its default), player/PlayerProgressSlider.kt (the slider and the times
 *   under it) and components/PlayerControls.kt (PlayerPrimaryControls: previous, play-pause and
 *   next at weights 0.6 / 1.9 / 0.6, 72dp tall, 8dp apart, round tonal side buttons with 24dp
 *   glyphs, a play plate with a 20dp corner playing and 48dp paused).
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.ui.components.pressClickable

/** Metrolist's now-playing screen, copied: its artwork, its slider, its three controls, its type. */
@Composable
fun MetrolistFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val ink = Color.White
    Box(modifier.fillMaxSize().facePull(state)) {
        // Its backdrop: the cover itself, blurred and darkened, so the page is the record.
        if (state.artUrl != null) {
            AsyncImage(
                model = state.artUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(60.dp),
            )
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.42f)))

        Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
            Spacer(Modifier.height(36.dp))
            // The thumbnail: a centred square with its own corner, the whole picture.
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))) {
                    if (state.previewArt != null) {
                        Image(
                            state.previewArt,
                            state.title,
                            Modifier.fillMaxWidth().aspectRatio(1f),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        AsyncImage(
                            model = state.artUrl,
                            contentDescription = state.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            // Its title and artist, centred, at its own type scale, with the menu beside them.
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(end = 48.dp)) {
                    Text(
                        state.title,
                        color = ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        // A long title wraps to two lines rather than losing its end to an ellipsis.
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        state.artist,
                        color = ink.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().then(Modifier.artistTap(state)),
                    )
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        "More",
                        tint = ink.copy(alpha = 0.9f),
                        modifier = Modifier.size(24.dp).pressClickable({ state.onOpenTray() }, 0.9f),
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            MetrolistSlider(state, ink)
            Spacer(Modifier.height(16.dp))

            // Its three controls: previous, play-pause and next, at its weights and heights.
            Row(
                Modifier.fillMaxWidth().height(72.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.weight(0.6f).fillMaxSize().clip(CircleShape)
                        .background(ink.copy(alpha = 0.14f))
                        .pressClickable({ state.onPrevious() }, 0.92f),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipPrevious, "Previous", tint = ink, modifier = Modifier.size(24.dp))
                }
                Box(
                    Modifier.weight(1.9f).fillMaxSize()
                        .clip(RoundedCornerShape(if (state.playing) 20.dp else 48.dp))
                        .background(ink)
                        .pressClickable({ state.onPlayPause() }, 0.92f),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        if (state.playing) "Pause" else "Play",
                        tint = Color(0xFF14110F),
                        modifier = Modifier.size(28.dp),
                    )
                }
                Box(
                    Modifier.weight(0.6f).fillMaxSize().clip(CircleShape)
                        .background(ink.copy(alpha = 0.14f))
                        .pressClickable({ state.onNext() }, 0.92f),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SkipNext, "Next", tint = ink, modifier = Modifier.size(24.dp))
                }
            }

            Spacer(Modifier.height(8.dp))
            // Its action row, on the same 48dp targets it uses.
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.FormatQuote,
                        "Lyrics",
                        tint = ink.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp).pressClickable({ state.onOpenLyrics() }, 0.9f),
                    )
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (state.liked) "Unlike" else "Like",
                        tint = if (state.liked) ink else ink.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp).then(state.likeTargetModifier)
                            .pressClickable({ state.onToggleLike() }, 0.9f),
                    )
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.QueueMusic,
                        "Queue",
                        tint = ink.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp).pressClickable({ state.onOpenQueue() }, 0.9f),
                    )
                }
                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        "Player menu",
                        tint = ink.copy(alpha = 0.82f),
                        modifier = Modifier.size(24.dp).pressClickable({ state.onOpenTray() }, 0.9f),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

/** Metrolist's slider: a thin track, a round thumb, the times under the two ends. */
@Composable
private fun MetrolistSlider(state: PlayerFaceState, ink: Color) {
    val duration = state.duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(24.dp)
                .pointerInput(duration) {
                    detectHorizontalDragGestures(
                        onDragStart = { at -> scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
                        onDragEnd = {
                            scrub?.let { state.onSeekTo((it * duration).toLong()) }
                            scrub = null
                        },
                        onDragCancel = { scrub = null },
                    ) { change, _ ->
                        scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(duration) {
                    detectTapGestures { at ->
                        state.onSeekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * duration).toLong())
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val fraction = scrub ?: (state.position().toFloat() / duration).coerceIn(0f, 1f)
                val middle = size.height / 2f
                val track = 3.dp.toPx()
                drawRoundRect(
                    ink.copy(alpha = 0.30f),
                    topLeft = Offset(0f, middle - track / 2f),
                    size = Size(size.width, track),
                    cornerRadius = CornerRadius(track / 2f),
                )
                drawRoundRect(
                    ink,
                    topLeft = Offset(0f, middle - track / 2f),
                    size = Size(size.width * fraction, track),
                    cornerRadius = CornerRadius(track / 2f),
                )
                drawCircle(ink, radius = 7.dp.toPx(), center = Offset(size.width * fraction, middle))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(clock(state.position()), color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
            Text(clock(duration), color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

private fun clock(ms: Long): String {
    val total = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(total / 60, total % 60)
}
