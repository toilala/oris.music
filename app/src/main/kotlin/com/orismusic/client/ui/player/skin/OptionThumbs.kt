package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.FaceSeekDesign

/**
 * An option drawn as itself. The seek tiles call the same drawing code the player face calls, so
 * what you pick is what the face will draw, at the size you see here. No icon stands in for a
 * design.
 */
@Composable
fun SeekOptionTile(
    design: FaceSeekDesign,
    selected: Boolean,
    ink: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(112.dp)
            .clip(RoundedCornerShape(0.dp))
            .clickable(onClick = onClick)
            .background(if (selected) ink.copy(alpha = 0.06f) else Color.Transparent)
            .border(1.dp, if (selected) accent else ink.copy(alpha = 0.25f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.CenterStart) {
            Canvas(Modifier.fillMaxWidth().height(22.dp)) {
                drawSeekDesign(design, 0.42f, ink, accent)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            design.label.uppercase(),
            color = if (selected) accent else ink,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
    }
}

/** The transport sets, each drawn as the glyphs it puts on the face. */
@Composable
fun ButtonsOptionTile(
    design: com.orismusic.client.settings.FaceButtonDesign,
    selected: Boolean,
    ink: Color,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .width(112.dp)
            .clickable(onClick = onClick)
            .background(if (selected) ink.copy(alpha = 0.06f) else Color.Transparent)
            .border(1.dp, if (selected) accent else ink.copy(alpha = 0.25f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(26.dp), contentAlignment = Alignment.CenterStart) {
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                val plate = design == com.orismusic.client.settings.FaceButtonDesign.Plate
                val bare = design == com.orismusic.client.settings.FaceButtonDesign.Bare
                val corner = design == com.orismusic.client.settings.FaceButtonDesign.Corner
                val copy = design == com.orismusic.client.settings.FaceButtonDesign.Copy
                val morph = design == com.orismusic.client.settings.FaceButtonDesign.Morph
                listOf("prev", "play", "next").forEachIndexed { i, _ ->
                    val filled = plate || (corner && i == 1)
                    val glyph = when {
                        morph && i == 1 -> "|>"
                        copy -> if (i == 1) ">" else "<"
                        else -> if (i == 1) ">" else "<"
                    }
                    Box(
                        Modifier
                            .width(if (i == 1) 30.dp else 24.dp)
                            .height(if (filled) 22.dp else 22.dp)
                            .background(if (filled) ink else Color.Transparent)
                            .border(if (bare) 0.dp else 1.dp, if (filled) ink else ink.copy(alpha = if (bare) 0f else 0.35f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            glyph,
                            color = if (filled) accent else ink,
                            fontSize = 9.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            design.label.uppercase(),
            color = if (selected) accent else ink,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontSize = 9.sp,
            letterSpacing = 1.sp,
            maxLines = 1,
        )
    }
}
