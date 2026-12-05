package com.orismusic.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.orismusic.client.settings.*

/** The record player's own rows, shared by the Player settings page and the face's Edit sheet. */
@Composable
internal fun VinylOptionRows() {
    val v = VinylSettings
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChoiceRow("Record size", VinylSize.entries, v.size, { it.label }) { v.size = it; v.save() }
        ChoiceRow("Record, left or right", VinylShift.entries, v.shift, { it.label }) { v.shift = it; v.save() }
        ChoiceRow("Record, up or down", VinylHeight.entries, v.height, { it.label }) { v.height = it; v.save() }
        ChoiceRow("Label size", VinylLabel.entries, v.label, { it.label }) { v.label = it; v.save() }
        ToggleRow("Tap the record to pause", "Only a tap on the record itself plays or pauses. The rest of the player ignores taps.", v.tapToPause) { v.tapToPause = it; v.save() }
        ToggleRow("Volume fader", "A little studio slider at the right edge of the record. Drag it to set the volume.", v.knob) { v.knob = it; v.save() }
        ToggleRow("Spin", "Turn the record while music plays.", v.spins) { v.spins = it; v.save() }
        ChoiceRow("Spin speed", VinylSpeed.entries, v.speed, { it.label }) { v.speed = it; v.save() }
        ChoiceRow("Grooves", VinylGroove.entries, v.grooves, { it.label }) { v.grooves = it; v.save() }
        ChoiceRow("Sheen", VinylGlow.entries, v.sheen, { it.label }) { v.sheen = it; v.save() }
        ToggleRow("Tonearm", "The arm that follows the song. Drag it to seek.", v.arm) { v.arm = it; v.save() }
        ChoiceRow("Tonearm side", VinylSide.entries, v.armSide, { it.label }) { v.armSide = it; v.save() }
        ChoiceRow("Tonearm length", VinylArmLength.entries, v.armLength, { it.label }) { v.armLength = it; v.save() }
        ToggleRow("Seek ring", "The red ring around the record.", v.ring) { v.ring = it; v.save() }
        ChoiceRow("Ring thickness", VinylRing.entries, v.ringWidth, { it.label }) { v.ringWidth = it; v.save() }
        ToggleRow("Lyrics under the record", "Show the synced lines on the player.", v.lyrics) { v.lyrics = it; v.save() }
        ChoiceRow("Lyrics position", VinylLyricsPos.entries, v.lyricsPos, { it.label }) { v.lyricsPos = it; v.save() }
        ChoiceRow("Buttons side", VinylSide.entries, v.controlsSide, { it.label }) { v.controlsSide = it; v.save() }
        TextButton(onClick = { v.reset() }) { Text("Reset record") }
    }
}
