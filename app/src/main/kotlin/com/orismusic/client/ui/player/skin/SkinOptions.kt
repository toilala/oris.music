package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerBackgroundStyle
import com.orismusic.client.settings.SeekThumb
import com.orismusic.client.settings.SeekWeight
import com.orismusic.client.settings.FaceButtons
import com.orismusic.client.settings.FaceFont
import com.orismusic.client.settings.FaceIsland
import com.orismusic.client.settings.FaceLift
import com.orismusic.client.settings.FaceRadius
import com.orismusic.client.settings.FaceArtistAlign
import com.orismusic.client.settings.FaceTitleAlign
import com.orismusic.client.settings.FaceLyricLines
import com.orismusic.client.settings.LastWaveButtons
import com.orismusic.client.settings.LastWaveSeek
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.PlayerSkin
import com.orismusic.client.ui.screens.ChoiceRow
import com.orismusic.client.ui.screens.ToggleRow

/**
 * A face's own options, from the chooser's Edit key: a short sheet holding just what that face
 * lets you tune. Faces without options of their own say so.
 */
@Composable
fun SkinOptionsSheet(skin: PlayerSkin, onDismiss: () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x990B0B0D))
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(MaterialTheme.colorScheme.surface)
                .pointerInput(Unit) { detectTapGestures { } }
                // The sheet owns every swipe that lands on it. Without this a short downward pull
                // on the sheet fell through to the player behind it and closed the whole face,
                // which dropped him on Home with the sheet still open in his head.
                .pointerInput(Unit) {
                    detectVerticalDragGestures(onDragStart = {}, onDragEnd = {}, onDragCancel = {}) { change, _ ->
                        change.consume()
                    }
                }
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(skin.label + " options", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            // The face itself, small, from a still state: every row below changes it in place, so
            // a setting is seen here instead of being carried out to the player to check.
            // The face is laid out at the player's own size and then scaled down to fit, so the
            // sheet shows a small player rather than a full one with its rows piled on each other.
            BoxWithConstraints(
                Modifier.fillMaxWidth().height(230.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                val preview = remember { sheetFaceState() }
                val frameWidth = 393.dp
                val frameHeight = 852.dp
                val fit = minOf(maxWidth / frameWidth, maxHeight / frameHeight)
                Box(
                    Modifier.size(frameWidth, frameHeight).graphicsLayer {
                        scaleX = fit
                        scaleY = fit
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    },
                ) {
                    faceOrNull(skin)?.invoke(preview, Modifier.fillMaxSize())
                }
            }
            Spacer(Modifier.height(12.dp))
            when (skin) {
                PlayerSkin.Oris -> {
                    ChoiceRow("Background", PlayerBackgroundStyle.entries, PlayerSettings.backgroundStyle, { it.label }) { PlayerSettings.backgroundStyle = it; PlayerSettings.save() }
                    ToggleRow("Lyric line on the player", "The line being sung, shown on the card under the song without opening the lyrics.", PlayerSettings.deckLyrics) { PlayerSettings.deckLyrics = it; PlayerSettings.save() }
                    ChoiceRow("Seek weight", SeekWeight.entries, PlayerSettings.seekWeight, { it.label }) { PlayerSettings.seekWeight = it; PlayerSettings.save() }
                    ChoiceRow("Seek thumb", SeekThumb.entries, PlayerSettings.seekThumb, { it.label }) { PlayerSettings.seekThumb = it; PlayerSettings.save() }
                }
                PlayerSkin.Wash -> Column(
                    Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                ) {
                    ChoiceRow("Island", FaceIsland.entries, PlayerSettings.faceIsland, { it.label }) { PlayerSettings.faceIsland = it; PlayerSettings.save() }
                    ChoiceRow("Island and buttons", FaceLift.entries, PlayerSettings.faceLift, { it.label }) { PlayerSettings.faceLift = it; PlayerSettings.save() }
                    ChoiceRow("Island radius", FaceRadius.entries, PlayerSettings.faceRadius, { it.label }) { PlayerSettings.faceRadius = it; PlayerSettings.save() }
                    ChoiceRow("Seek weight", SeekWeight.entries, PlayerSettings.seekWeight, { it.label }) { PlayerSettings.seekWeight = it; PlayerSettings.save() }
                    ChoiceRow("Seek thumb", SeekThumb.entries, PlayerSettings.seekThumb, { it.label }) { PlayerSettings.seekThumb = it; PlayerSettings.save() }
                    ChoiceRow("Type", FaceFont.entries, PlayerSettings.faceFont, { it.label }) { PlayerSettings.faceFont = it; PlayerSettings.save() }
                    ChoiceRow("Buttons", FaceButtons.entries, PlayerSettings.faceButtons, { it.label }) { PlayerSettings.faceButtons = it; PlayerSettings.save() }
                    ChoiceRow("Title position", FaceTitleAlign.entries, PlayerSettings.faceTitleAlign, { it.label }) { PlayerSettings.faceTitleAlign = it; PlayerSettings.save() }
                    ChoiceRow("Artist position", FaceArtistAlign.entries, PlayerSettings.faceArtistAlign, { it.label }) { PlayerSettings.faceArtistAlign = it; PlayerSettings.save() }
                    ToggleRow("Album line", "The tracked album name above the artist.", PlayerSettings.faceAlbum) { PlayerSettings.faceAlbum = it; PlayerSettings.save() }
                    ToggleRow("Artist line", "The artist name above the title.", PlayerSettings.faceArtist) { PlayerSettings.faceArtist = it; PlayerSettings.save() }
                    ToggleRow("Lyric line", "The line being sung, shown between the times and the transport.", PlayerSettings.deckLyrics) { PlayerSettings.deckLyrics = it; PlayerSettings.save() }
                    ChoiceRow("Lyric lines", FaceLyricLines.entries, PlayerSettings.faceLyricLines, { it.label }) { PlayerSettings.faceLyricLines = it; PlayerSettings.save() }
                    ToggleRow(
                        "Volume bar",
                        "A second bar for the phone's volume, off unless you turn it on. Drag its speaker up or down the page to put it where you want it.",
                        PlayerSettings.faceVolumeBar,
                    ) { PlayerSettings.faceVolumeBar = it; PlayerSettings.save() }
                }
                PlayerSkin.Label -> Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) { com.orismusic.client.ui.screens.VinylOptionRows() }
                PlayerSkin.LastWave -> Column {
                    // Their screen is copied as it stands; the two rows choose whose buttons and
                    // whose seek it draws, so their exact version is one pick away.
                    ChoiceRow("Buttons", LastWaveButtons.entries, PlayerSettings.lastWaveButtons, { it.label }) { PlayerSettings.lastWaveButtons = it; PlayerSettings.save() }
                    ChoiceRow("Seek", LastWaveSeek.entries, PlayerSettings.lastWaveSeek, { it.label }) { PlayerSettings.lastWaveSeek = it; PlayerSettings.save() }
                }
                else -> Text("This face has no options of its own yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** A still face for the sheet's preview: fixed song, fixed position, no playback behind it. */
private fun sheetFaceState(): PlayerFaceState {
    val covers = PreviewCovers.all()
    return PlayerFaceState(
        title = "Slow Orbit",
        artist = "Fields of June",
        artUrl = null,
        duration = 214_000L,
        playing = true,
        liked = true,
        nextTitle = "Window Seat",
        nextArtUrl = null,
        position = { 68_000L },
        onPlayPause = {}, onNext = {}, onPrevious = {}, onSeekTo = {}, onToggleLike = {},
        onCollapse = {}, onOpenQueue = {}, onOpenLyrics = {}, onOpenTray = {}, onOpenChooser = {},
        previewArt = covers[0],
        previewArtNext = covers[1],
        lyricLines = listOf(
            com.orismusic.client.lyrics.LyricLine(58_000L, "Slow orbit, carry it along"),
            com.orismusic.client.lyrics.LyricLine(66_000L, "round the corners of the sun"),
        ),
    )
}
