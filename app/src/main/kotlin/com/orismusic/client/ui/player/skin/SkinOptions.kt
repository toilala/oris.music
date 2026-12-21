package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerBackgroundStyle
import com.orismusic.client.settings.PlayerSeekBar
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.PlayerSkin
import com.orismusic.client.settings.WashBar
import com.orismusic.client.settings.WashCoverHeight
import com.orismusic.client.settings.WashPillSize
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
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(skin.label + " options", style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(10.dp))
            when (skin) {
                PlayerSkin.Oris -> {
                    ChoiceRow("Background", PlayerBackgroundStyle.entries, PlayerSettings.backgroundStyle, { it.label }) { PlayerSettings.backgroundStyle = it; PlayerSettings.save() }
                    ToggleRow("Lyric line on the player", "The line being sung, shown on the card under the song without opening the lyrics.", PlayerSettings.deckLyrics) { PlayerSettings.deckLyrics = it; PlayerSettings.save() }
                    ChoiceRow("Seek bar", PlayerSeekBar.entries, PlayerSettings.seekBar, { it.label }) { PlayerSettings.seekBar = it; PlayerSettings.save() }
                }
                PlayerSkin.Label -> Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) { com.orismusic.client.ui.screens.VinylOptionRows() }
                PlayerSkin.Wash -> Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                    ToggleRow(
                        "Hide the status bar",
                        "The clock and the icons go while the player is open. The cover runs under them either way.",
                        !PlayerSettings.playerStatusBar,
                    ) { PlayerSettings.playerStatusBar = !it; PlayerSettings.save() }
                    ChoiceRow("Bottom bar height", WashBar.entries, PlayerSettings.washBar, { it.label }) {
                        PlayerSettings.washBar = it; PlayerSettings.save()
                    }
                    ChoiceRow("Play pill size", WashPillSize.entries, PlayerSettings.washPill, { it.label }) {
                        PlayerSettings.washPill = it; PlayerSettings.save()
                    }
                    ChoiceRow("Cover height", WashCoverHeight.entries, PlayerSettings.washCover, { it.label }) {
                        PlayerSettings.washCover = it; PlayerSettings.save()
                    }
                    ToggleRow(
                        "Lyric line on the player",
                        "The line being sung, in the band under the times.",
                        PlayerSettings.washLyric,
                    ) { PlayerSettings.washLyric = it; PlayerSettings.save() }
                }
                else -> Text("This face has no options of its own yet.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
