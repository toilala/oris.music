package com.orismusic.client.ui.screens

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
fun PlayerSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var showChooser by remember { mutableStateOf(false) }
    var editingSkin by remember { mutableStateOf<PlayerSkin?>(null) }
    Box(Modifier.fillMaxSize()) {
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Player", onBack) }) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PlayerLookPreview()
            Text("Preview · tap play or try the seek bar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SettingsGroup("Look") {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).pressClickable({ showChooser = true }, 0.98f).padding(horizontal = 4.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text("Player style", style = MaterialTheme.typography.bodyLarge)
                        Text(PlayerSettings.skin.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.outline)
                }
                ChoiceRow("Background", PlayerBackgroundStyle.entries, PlayerSettings.backgroundStyle, { it.label }) { PlayerSettings.backgroundStyle = it; PlayerSettings.save() }
                ChoiceRow("Button size", TransportSize.entries, PlayerSettings.transportSize, { it.label }) { PlayerSettings.transportSize = it; PlayerSettings.save() }
                ChoiceRow("Play glyph", PlayGlyph.entries, PlayerSettings.playGlyph, { it.label }) { PlayerSettings.playGlyph = it; PlayerSettings.save() }
                ChoiceRow("Skip buttons", SkipGlyph.entries, PlayerSettings.skipGlyph, { it.label }) { PlayerSettings.skipGlyph = it; PlayerSettings.save() }
                ChoiceRow("Transport buttons", TransportButtons.entries, PlayerSettings.transportButtons, { it.label }) { PlayerSettings.transportButtons = it; PlayerSettings.save() }
                ChoiceRow("Seek bar", PlayerSeekBar.entries, PlayerSettings.seekBar, { it.label }) { PlayerSettings.seekBar = it; PlayerSettings.save() }
                ToggleRow("Moving artwork", "Play a short video loop over the cover when one exists. Uses more data.", PlayerSettings.canvas) { PlayerSettings.canvas = it; PlayerSettings.save() }
                ToggleRow("Moving artist header", "Loop a muted video behind the artist name when one exists. Wi-Fi or other unmetered networks only.", PlayerSettings.artistVideo) { PlayerSettings.artistVideo = it; PlayerSettings.save() }
                ToggleRow("Format badge", "Codec and quality next to the song title.", PlayerSettings.showFormatBadge) { PlayerSettings.showFormatBadge = it; PlayerSettings.save() }
                ToggleRow("Sample rate in badge", "Adds the rate or bitrate next to the codec.", PlayerSettings.showFormatSampleRate) { PlayerSettings.showFormatSampleRate = it; PlayerSettings.save() }
                ToggleRow("Status bar over player", "Keep the clock visible while the player is open.", PlayerSettings.playerStatusBar) { PlayerSettings.playerStatusBar = it; PlayerSettings.save() }
                ToggleRow("Navigation bar under player", "Keep the system navigation visible while the player is open.", PlayerSettings.playerNavBar) { PlayerSettings.playerNavBar = it; PlayerSettings.save() }
            }
            SettingsFold("Gestures and playback display") {
                ChoiceRow("Artwork swipe sensitivity", SwipeSensitivity.entries, PlayerSettings.swipeSensitivity, { it.label }) { PlayerSettings.swipeSensitivity = it; PlayerSettings.save() }
                ChoiceRow("Tapping a song", TapOpen.entries, PlayerSettings.tapOpen, { it.label }) { PlayerSettings.tapOpen = it; PlayerSettings.save() }
                ToggleRow("Time left", "Show remaining time.", PlayerSettings.remaining) { PlayerSettings.remaining = it; PlayerSettings.save() }
                ToggleRow("Vibration", "A short tick on controls.", PlayerSettings.haptics) { PlayerSettings.haptics = it; PlayerSettings.save() }
                ToggleRow("Pause for other sounds", "Pause when another app plays sound, and resume right after it stops.", PlayerSettings.focusPause) { PlayerSettings.focusPause = it; PlayerSettings.save() }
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
internal fun PlayerLookPreview() {
    var playing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(.38f) }
    val bg = MaterialTheme.colorScheme.background
    val lightMode = bg.luminance() >= 0.5f
    // The preview mirrors the real wash: dark in dark mode, washed into the paper in light.
    val gradient = when(PlayerSettings.backgroundStyle) {
        PlayerBackgroundStyle.Gradient -> listOf(Color(0xFF4C3835), Color(0xFF20272F), Color(0xFF151515))
        PlayerBackgroundStyle.Blur -> listOf(Color(0xFF635B4B), Color(0xFF3B4549), Color(0xFF161E22))
        PlayerBackgroundStyle.Solid -> listOf(Color.Black, Color.Black)
    }.let { stops -> if (lightMode) stops.mapIndexed { i, c -> if (i == stops.lastIndex) bg else lerp(c, bg, 0.55f + 0.18f * i) } else stops }
    Column(Modifier.fillMaxWidth().clip(com.orismusic.client.ui.theme.OrisShapes.Panel).background(Brush.verticalGradient(gradient)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        StyledArtwork(null, "Artwork preview", Modifier.size(142.dp), sample = true)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Your next favourite", style = MaterialTheme.typography.titleSmall, color = PlayerTextButtonColor)
                Text("Artwork preview", style = MaterialTheme.typography.labelSmall, color = PlayerTextButtonColor.copy(alpha = .55f))
            }
            OrbitPlayButton(playing, { playing = !playing }, icon = if(playing) PlayerSettings.playGlyph.pause() else PlayerSettings.playGlyph.play(),
                contentDescription = "Preview play", style = PlayerSettings.playButton)
        }
        if (PlayerSettings.seekBar == PlayerSeekBar.Wave) SeekPreview(progress, MaterialTheme.colorScheme.primary) { progress = it }
        else Slider(progress, { progress = it }, modifier = Modifier.height(32.dp))
    }
}
