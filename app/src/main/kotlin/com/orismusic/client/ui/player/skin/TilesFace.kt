/*
 * Oris is free software under the GPL-3.0. This face is a copy of PixelPlayer's now-playing
 * screen, reproduced from its source so the arrangement is theirs and not mine:
 *   PixelPlayer (GPL-3.0), app/src/main/java/com/pixel/player/presentation/components/player/
 *   FullPlayerContent.kt (the cover at the width of the page with a 24dp corner, the title and
 *   artist at the left with the lyrics circle at the right, the seek with the times under both
 *   ends and the quality chip between them, three equal-height transport pills in an 80dp row
 *   with 6dp between them and 60dp corners, and one capsule split into three under them).
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.ui.components.pressClickable

private val TilesPage = Color(0xFF0E0E11)
private val TilesInk = Color.White

/** PixelPlayer's now-playing screen, copied: a wide cover, then three pills and a split capsule. */
@Composable
fun TilesFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(TilesPage).facePull(state)) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
            Spacer(Modifier.height(28.dp))
            // Its cover: the width of the page, one corner of 24dp, the whole picture.
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
                if (state.previewArt != null) {
                    Image(
                        bitmap = state.previewArt,
                        contentDescription = state.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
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

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        state.title,
                        color = TilesInk,
                        fontSize = 22.sp,
                        lineHeight = 28.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        state.artist,
                        color = TilesInk.copy(alpha = 0.70f),
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().then(Modifier.artistTap(state)),
                    )
                }
                Spacer(Modifier.size(12.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape).background(TilesInk.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.FormatQuote, "Lyrics",
                        tint = TilesInk.copy(alpha = 0.90f),
                        modifier = Modifier.size(22.dp).pressClickable({ state.onOpenLyrics() }, 0.9f),
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            // Its seek, with the quality chip sitting between the two times.
            FaceSeek(
                state = state,
                ink = TilesInk,
                centerSlot = { TilesQualityChip(state) },
            )
            Spacer(Modifier.height(14.dp))
            FaceTransport(state, TilesInk) { m -> TilesPills(state, m) }
            Spacer(Modifier.height(14.dp))
            TilesSplitCapsule(state)
            Spacer(Modifier.height(18.dp))
        }
    }
}

/** The chip between the times: what the stream is, as the player reports it. */
@Composable
private fun TilesQualityChip(state: PlayerFaceState) {
    val text = state.badgeText?.takeIf { it.isNotBlank() } ?: return
    Box(
        Modifier.clip(RoundedCornerShape(50)).background(TilesInk.copy(alpha = 0.12f))
            .padding(horizontal = 10.dp, vertical = 3.dp),
    ) {
        Text(
            text,
            color = TilesInk.copy(alpha = 0.85f),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

/** Its transport: three pills of equal weight in an 80dp row, the middle one filled. */
@Composable
private fun TilesPills(state: PlayerFaceState, modifier: Modifier) {
    Row(
        modifier.height(80.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TilesPill(
            shape = RoundedCornerShape(60.dp),
            filled = false,
            onClick = { state.onPrevious() },
            description = "Previous",
        ) {
            Icon(
                Icons.Rounded.SkipPrevious, "Previous",
                tint = TilesInk, modifier = Modifier.size(26.dp),
            )
        }
        TilesPill(
            shape = RoundedCornerShape(28.dp),
            filled = true,
            onClick = { state.onPlayPause() },
            description = if (state.playing) "Pause" else "Play",
        ) {
            Icon(
                if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (state.playing) "Pause" else "Play",
                tint = Color(0xFF121216),
                modifier = Modifier.size(30.dp),
            )
        }
        TilesPill(
            shape = RoundedCornerShape(60.dp),
            filled = false,
            onClick = { state.onNext() },
            description = "Next",
        ) {
            Icon(
                Icons.Rounded.SkipNext, "Next",
                tint = TilesInk, modifier = Modifier.size(26.dp),
            )
        }
    }
}

@Composable
private fun RowScope.TilesPill(
    shape: Shape,
    filled: Boolean,
    onClick: () -> Unit,
    description: String,
    content: @Composable () -> Unit,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clip(shape)
            .background(if (filled) TilesInk else TilesInk.copy(alpha = 0.12f))
            .pressClickable(onClick, 0.92f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Its bottom capsule, split into three: shuffle, repeat, like. */
@Composable
private fun TilesSplitCapsule(state: PlayerFaceState) {
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(50))
            .background(TilesInk.copy(alpha = 0.10f)).padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TilesCapsuleSegment(Icons.Rounded.Shuffle, "Shuffle", active = false, onClick = { state.onStartRadio() })
        TilesCapsuleSegment(
            icon = if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) {
                Icons.Rounded.RepeatOne
            } else {
                Icons.Rounded.Repeat
            },
            label = "Repeat",
            active = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF,
            onClick = { state.onRepeat() },
        )
        TilesCapsuleSegment(
            icon = if (state.liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            label = if (state.liked) "Unlike" else "Like",
            active = state.liked,
            onClick = { state.onToggleLike() },
            likeTarget = true,
        )
    }
}

@Composable
private fun RowScope.TilesCapsuleSegment(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    likeTarget: Boolean = false,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(50))
            .background(if (active) TilesInk.copy(alpha = 0.20f) else Color.Transparent)
            .pressClickable(onClick, 0.92f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            label,
            tint = TilesInk.copy(alpha = if (active) 1f else 0.78f),
            modifier = Modifier.size(21.dp),
        )
    }
}
