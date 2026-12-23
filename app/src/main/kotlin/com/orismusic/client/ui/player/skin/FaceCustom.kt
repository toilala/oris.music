/*
 * The customization every face shares: one seek, one transport, one set of rows, driven by the
 * same settings. A face is not a fixed screen you can only look at; it draws these and gains the
 * whole set in its own sheet, previewed above the rows where it is changed.
 */
package com.orismusic.client.ui.player.skin

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import com.orismusic.client.settings.FaceButtonDesign
import com.orismusic.client.settings.FaceSeekDesign
import com.orismusic.client.settings.PlayGlyph
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.SeekThumb
import com.orismusic.client.settings.SeekWeight
import com.orismusic.client.settings.SkipGlyph
import com.orismusic.client.settings.TransportSize
import com.orismusic.client.ui.screens.ChoiceRow

/**
 * The seek every face draws. One band, three designs: our line, a thick capsule with a standing
 * pill for a thumb, or the wave. Weight and thumb are the same settings on all three.
 */
@Composable
internal fun FaceSeek(
    state: PlayerFaceState,
    ink: Color,
    accent: Color = ink,
    modifier: Modifier = Modifier,
    showTimes: Boolean = true,
    timeLeft: Boolean = false,
    timeAlpha: Float = 0.85f,
) {
    val duration = state.duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    val resting = if (PlayerSettings.seekThumb == SeekThumb.Always) 9f else 0f
    val thumb by animateFloatAsState(
        targetValue = if (scrub != null) 11f else resting,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 1200f),
        label = "faceThumb",
    )
    val design = PlayerSettings.faceSeekDesign
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(44.dp)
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
                // Read in the draw phase: the playhead moves without a recomposition.
                val fraction = scrub ?: (state.position().toFloat() / duration).coerceIn(0f, 1f)
                when (design) {
                    FaceSeekDesign.Line -> drawFaceLine(fraction, ink, accent, thumb)
                    FaceSeekDesign.Capsule -> drawFaceCapsule(fraction, ink, accent)
                    FaceSeekDesign.Wave -> drawFaceWave(fraction, ink, accent)
                }
            }
        }
        if (showTimes) {
            val elapsed = (state.position()).coerceIn(0L, duration)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    faceClock(elapsed),
                    color = ink.copy(alpha = timeAlpha),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    if (timeLeft) "\u2212" + faceClock((duration - elapsed).coerceAtLeast(0L)) else faceClock(duration),
                    color = ink.copy(alpha = timeAlpha),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

internal fun faceClock(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(total / 60, total % 60)
}

/** Our line: the played part at the song's colour, the rest a whisper, a thumb that can wait. */
private fun DrawScope.drawFaceLine(fraction: Float, ink: Color, accent: Color, thumb: Float) {
    val middle = size.height / 2f
    val thickness = PlayerSettings.seekWeight.weightDp * density
    val radius = thickness / 2f
    drawRoundRect(
        ink.copy(alpha = 0.18f),
        topLeft = Offset(0f, middle - radius),
        size = Size(size.width, thickness),
        cornerRadius = CornerRadius(radius),
    )
    drawRoundRect(
        accent,
        topLeft = Offset(0f, middle - radius),
        size = Size(size.width * fraction, thickness),
        cornerRadius = CornerRadius(radius),
    )
    if (thumb > 0.5f) {
        val t = thumb.dp.toPx()
        drawRoundRect(
            ink,
            topLeft = Offset(
                (size.width * fraction - t / 2f).coerceIn(0f, size.width - t),
                middle - t / 2f,
            ),
            size = Size(t, t),
            cornerRadius = CornerRadius(t / 2f),
        )
    }
}

/** A thick capsule with a gap either side of a standing pill, and a dot at the far end. */
private fun DrawScope.drawFaceCapsule(fraction: Float, ink: Color, accent: Color) {
    val middle = size.height / 2f
    val track = 14.dp.toPx()
    val radius = CornerRadius(track / 2f)
    val thumbWidth = 5.dp.toPx()
    val thumbHeight = 38.dp.toPx()
    val clearance = 9.dp.toPx()
    val center = (fraction * size.width).coerceIn(thumbWidth / 2f, size.width - thumbWidth / 2f)
    val activeEnd = (center - clearance).coerceIn(0f, size.width)
    val inactiveStart = (center + clearance).coerceIn(0f, size.width)
    if (activeEnd > 0f) {
        drawRoundRect(
            accent,
            topLeft = Offset(0f, middle - track / 2f),
            size = Size(activeEnd, track),
            cornerRadius = radius,
        )
    }
    if (inactiveStart < size.width) {
        drawRoundRect(
            ink.copy(alpha = 0.24f),
            topLeft = Offset(inactiveStart, middle - track / 2f),
            size = Size(size.width - inactiveStart, track),
            cornerRadius = radius,
        )
        drawCircle(
            ink.copy(alpha = 0.90f),
            radius = 2.dp.toPx(),
            center = Offset(size.width - track / 2f, middle),
        )
    }
    drawRoundRect(
        Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(center - thumbWidth / 2f - 1.dp.toPx(), middle - thumbHeight / 2f - 1.dp.toPx()),
        size = Size(thumbWidth + 2.dp.toPx(), thumbHeight + 2.dp.toPx()),
        cornerRadius = CornerRadius((thumbWidth + 2.dp.toPx()) / 2f),
    )
    drawRoundRect(
        accent,
        topLeft = Offset(center - thumbWidth / 2f, middle - thumbHeight / 2f),
        size = Size(thumbWidth, thumbHeight),
        cornerRadius = CornerRadius(thumbWidth / 2f),
    )
}

/** Three lobes over the played part, flattened at both ends, with a round thumb. */
private fun DrawScope.drawFaceWave(fraction: Float, ink: Color, accent: Color) {
    val width = size.width
    val centerY = size.height / 2f + 7.dp.toPx()
    val thumbX = (fraction.coerceIn(0f, 1f) * width).coerceIn(0f, width)
    val trackPx = 4.5.dp.toPx()
    val topY = centerY - trackPx / 2f
    drawLine(ink.copy(alpha = 0.24f), Offset(0f, centerY), Offset(width, centerY), trackPx, StrokeCap.Round)
    if (thumbX > 0f) {
        val transition = minOf(44.dp.toPx(), thumbX * 0.48f)
        val inverse = if (transition > 0f) 1f / transition else 0f
        val step = 1.5.dp.toPx()
        fun smootherstep(t: Float): Float {
            val c = t.coerceIn(0f, 1f)
            return c * c * c * (c * (c * 6f - 15f) + 10f)
        }
        fun contour(wavelengthDp: Float, amplitudeDp: Float, phase: Float): Path {
            val amplitude = amplitudeDp.dp.toPx()
            val k = (2 * kotlin.math.PI / wavelengthDp.dp.toPx()).toFloat()
            val path = Path()
            path.moveTo(0f, topY)
            var x = 0f
            while (x < thumbX) {
                val envelope = if (inverse > 0f) {
                    smootherstep(x * inverse) * smootherstep((thumbX - x) * inverse)
                } else {
                    1f
                }
                path.lineTo(x, topY - (0.5f + 0.5f * kotlin.math.sin(x * k - phase)) * amplitude * envelope)
                x += step
            }
            path.lineTo(thumbX, topY)
            return path
        }
        clipRect(left = -trackPx, right = thumbX + trackPx) {
            drawPath(
                contour(160f, 13f, 2.2f),
                accent.copy(alpha = 0.40f),
                style = Stroke(1.0.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                contour(125f, 10f, 1.2f),
                accent.copy(alpha = 0.68f),
                style = Stroke(1.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(
                contour(95f, 7.5f, 0f),
                accent.copy(alpha = 0.95f),
                style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(accent, Offset(0f, centerY), Offset(thumbX, centerY), trackPx, StrokeCap.Round)
        }
    }
    val thumbRadius = 7.5.dp.toPx()
    val center = Offset(thumbX, centerY)
    drawCircle(accent.copy(alpha = 0.35f), thumbRadius + 3.5.dp.toPx(), center)
    drawCircle(accent, thumbRadius, center)
    drawCircle(ink.copy(alpha = 0.55f), thumbRadius, center, style = Stroke(1.2.dp.toPx()))
}

/**
 * The transport every face draws: ours by default, the copy's own when that is picked. Size comes
 * from the same setting on both, so a face can be made bigger or smaller without redrawing it.
 */
@Composable
internal fun FaceTransport(
    state: PlayerFaceState,
    modifier: Modifier = Modifier,
    copyButtons: @Composable (Modifier) -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (PlayerSettings.faceButtonDesign) {
            FaceButtonDesign.Ours -> SkinTransportRow(state, Modifier.fillMaxWidth())
            FaceButtonDesign.Copy -> copyButtons(Modifier.fillMaxWidth())
        }
    }
}

/**
 * The rows every face carries. One list, so a face never ends up with a shorter set than another,
 * and each row changes the real thing in the preview above it.
 */
@Composable
internal fun FaceCustomRows() {
    ChoiceRow("Seek design", FaceSeekDesign.entries, PlayerSettings.faceSeekDesign, { it.label }) {
        PlayerSettings.faceSeekDesign = it; PlayerSettings.save()
    }
    ChoiceRow("Seek weight", SeekWeight.entries, PlayerSettings.seekWeight, { it.label }) {
        PlayerSettings.seekWeight = it; PlayerSettings.save()
    }
    ChoiceRow("Seek thumb", SeekThumb.entries, PlayerSettings.seekThumb, { it.label }) {
        PlayerSettings.seekThumb = it; PlayerSettings.save()
    }
    ChoiceRow("Buttons", FaceButtonDesign.entries, PlayerSettings.faceButtonDesign, { it.label }) {
        PlayerSettings.faceButtonDesign = it; PlayerSettings.save()
    }
    ChoiceRow("Button size", TransportSize.entries, PlayerSettings.transportSize, { it.label }) {
        PlayerSettings.transportSize = it; PlayerSettings.save()
    }
    ChoiceRow("Skip glyph", SkipGlyph.entries, PlayerSettings.skipGlyph, { it.label }) {
        PlayerSettings.skipGlyph = it; PlayerSettings.save()
    }
    ChoiceRow("Play glyph", PlayGlyph.entries, PlayerSettings.playGlyph, { it.label }) {
        PlayerSettings.playGlyph = it; PlayerSettings.save()
    }
}
