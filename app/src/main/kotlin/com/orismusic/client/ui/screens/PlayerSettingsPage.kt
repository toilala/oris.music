package com.orismusic.client.ui.screens

import androidx.compose.ui.text.style.TextOverflow
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.*
import com.orismusic.client.ui.player.*
import com.orismusic.client.ui.components.pressClickable

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSettingsPage(
    onBack: () -> Unit,
    connection: com.orismusic.client.playback.PlayerConnection? = null,
) {
    BackHandler(onBack = onBack)
    var showChooser by remember { mutableStateOf(false) }
    var editingSkin by remember { mutableStateOf<PlayerSkin?>(null) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Player", onBack) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // The card is the player itself, on the song that is playing, so every row below it
            // changes what is in the card as the row changes. It used to be a hand-drawn copy of
            // the Oris face, which showed an arrangement the player never actually drew.
            PlayerFacePreviewCard(connection)
            Text("Preview · tap play or try the seek bar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsGroup("Look") {
                // Same row shape as the Playback page: a coloured mark, a title, one line saying
                // what the row does, and the current value on the right. Two settings pages that
                // read differently make the app look half finished.
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressClickable({ showChooser = true }, 0.98f).padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    SettingsRowIcon(com.orismusic.client.ui.theme.OrisIcons.PlayArrow, MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text("Player style", style = MaterialTheme.typography.bodyLarge)
                        Text("Which player design opens with a song, and what it draws.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(PlayerSettings.skin.label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    Text(" ›", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                ChoiceRow("Background", PlayerBackgroundStyle.entries, PlayerSettings.backgroundStyle, { it.label }, icon = com.orismusic.client.ui.theme.OrisIcons.Palette, tint = MaterialTheme.colorScheme.tertiary, detail = "What sits behind the artwork.") { PlayerSettings.backgroundStyle = it; PlayerSettings.save() }
                ChoiceRow("Button size", TransportSize.entries, PlayerSettings.transportSize, { it.label }, icon = Icons.Rounded.Tune, tint = MaterialTheme.colorScheme.secondary, detail = "How big the transport controls are.") { PlayerSettings.transportSize = it; PlayerSettings.save() }
                ChoiceRow("Play glyph", PlayGlyph.entries, PlayerSettings.playGlyph, { it.label }, icon = Icons.Rounded.PlayArrow, tint = MaterialTheme.colorScheme.primary, detail = "The shape of the play and pause marks.") { PlayerSettings.playGlyph = it; PlayerSettings.save() }
                ChoiceRow("Skip buttons", SkipGlyph.entries, PlayerSettings.skipGlyph, { it.label }, icon = Icons.Rounded.SkipNext, tint = MaterialTheme.colorScheme.secondary, detail = "Arrows or bars on the skip controls.") { PlayerSettings.skipGlyph = it; PlayerSettings.save() }
                ChoiceRow("Transport buttons", TransportButtons.entries, PlayerSettings.transportButtons, { it.label }, icon = Icons.Rounded.LinearScale, tint = MaterialTheme.colorScheme.tertiary, detail = "How many controls sit under the seek bar.") { PlayerSettings.transportButtons = it; PlayerSettings.save() }
                ChoiceRow("Seek weight", SeekWeight.entries, PlayerSettings.seekWeight, { it.label }, icon = Icons.Rounded.SwapHoriz, tint = MaterialTheme.colorScheme.primary, detail = "How thick the seek bar is.") { PlayerSettings.seekWeight = it; PlayerSettings.save() }
                ChoiceRow("Seek thumb", SeekThumb.entries, PlayerSettings.seekThumb, { it.label }, icon = Icons.Rounded.RadioButtonChecked, tint = MaterialTheme.colorScheme.secondary, detail = "The dot you drag along the seek bar.") { PlayerSettings.seekThumb = it; PlayerSettings.save() }
                // No volume weight row: the fader wears the seek bar's thickness, so there is
                // nothing here to set and nothing to disagree with the seek bar.
                ChoiceRow("Volume thumb", com.orismusic.client.settings.VolumeBarThumb.entries, com.orismusic.client.settings.VolumeBarSettings.thumb, { it.label }, icon = Icons.Rounded.VolumeUp, tint = MaterialTheme.colorScheme.tertiary, detail = "The dot on the volume fader.") { com.orismusic.client.settings.VolumeBarSettings.thumb = it; com.orismusic.client.settings.VolumeBarSettings.save() }
                ToggleRow("Volume vibration", "A short buzz for each step while dragging the fader.", com.orismusic.client.settings.VolumeBarSettings.haptic, icon = Icons.Rounded.Vibration, tint = MaterialTheme.colorScheme.primary) { com.orismusic.client.settings.VolumeBarSettings.haptic = it; com.orismusic.client.settings.VolumeBarSettings.save() }
                ChoiceRow("Like animation", listOf("burst", "pop", "calm"), PlayerSettings.likeAnimation, { when (it) { "pop" -> "Pop"; "calm" -> "Off"; else -> "Hearts fly" } }, icon = Icons.Rounded.Favorite, tint = MaterialTheme.colorScheme.tertiary, detail = "What happens when you like a song.") { PlayerSettings.likeAnimation = it; PlayerSettings.save() }
                ToggleRow("Video artwork", "Play a short video loop over the cover when one exists. Uses more data.", PlayerSettings.canvas, icon = Icons.Rounded.Movie, tint = MaterialTheme.colorScheme.secondary) { PlayerSettings.canvas = it; PlayerSettings.save() }
                ToggleRow("Moving artist header", "Loop a muted video behind the artist name when one exists. Wi-Fi or other unmetered networks only.", PlayerSettings.artistVideo, icon = Icons.Rounded.Animation, tint = MaterialTheme.colorScheme.primary) { PlayerSettings.artistVideo = it; PlayerSettings.save() }
                ToggleRow("Status bar over player", "Keep the clock visible while the player is open.", PlayerSettings.playerStatusBar, icon = Icons.Rounded.Smartphone, tint = MaterialTheme.colorScheme.secondary) { PlayerSettings.playerStatusBar = it; PlayerSettings.save() }
                ToggleRow("Navigation bar under player", "Keep the system navigation visible while the player is open.", PlayerSettings.playerNavBar, icon = Icons.Rounded.Navigation, tint = MaterialTheme.colorScheme.tertiary) { PlayerSettings.playerNavBar = it; PlayerSettings.save() }
            }
            SettingsFold("Gestures and playback display") {
                ToggleRow("Time left", "Show remaining time.", PlayerSettings.remaining) { PlayerSettings.remaining = it; PlayerSettings.save() }
                ToggleRow("Pause for other sounds", "Pause when another app plays sound, and resume right after it stops.", PlayerSettings.focusPause) { PlayerSettings.focusPause = it; PlayerSettings.save() }
            }
            SettingsFold("Motion") {
                ChoiceRow("Animation speed", MotionSpeed.entries, MotionSettings.speed, { it.label }) { MotionSettings.speed = it; MotionSettings.save() }
                ChoiceRow("Player animation", PlayerFeel.entries, MotionSettings.playerFeel, { it.label }) { MotionSettings.playerFeel = it; MotionSettings.save() }
            }
            SettingsFold("Vinyl record") { VinylOptionRows() }
            TextButton(onClick = { PlayerSettings.reset() }) { Text("Reset player") }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (showChooser) {
        com.orismusic.client.ui.player.skin.SkinChooser(
            onDismiss = { showChooser = false },
            onEdit = { editingSkin = it },
        )
    }
    editingSkin?.let { com.orismusic.client.ui.player.skin.SkinOptionsSheet(it, { editingSkin = null }) }
    }
}

@Composable
internal fun PlayerFacePreviewCard(
    connection: com.orismusic.client.playback.PlayerConnection?,
    modifier: Modifier = Modifier,
    fill: Boolean = false,
) {
    val frame = if (fill) modifier.fillMaxSize() else modifier.fillMaxWidth().aspectRatio(9f / 16f)
    val face = com.orismusic.client.ui.player.skin.faceOrNull(PlayerSettings.skin)
    val state = com.orismusic.client.ui.player.skin.previewFaceState(0, connection)
    Box(frame.clip(com.orismusic.client.ui.theme.OrisShapes.Panel).background(Color.Black)) {
        face?.invoke(state, Modifier.fillMaxSize())
    }
}
