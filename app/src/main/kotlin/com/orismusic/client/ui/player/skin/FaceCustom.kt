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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.settings.FaceButtonDesign
import com.orismusic.client.settings.FaceSeekDesign
import com.orismusic.client.settings.FaceSeekThumb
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
/**
 * One seek band for the whole app.
 *
 * The touch, the scrub, the thumb spring and the times live here once; a surface only says how the
 * track is drawn. Every seek in the player is this component, so a change to how a seek behaves
 * lands everywhere instead of in one face.
 */
@Composable
internal fun SeekBand(
    position: () -> Long,
    duration: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    bandHeight: androidx.compose.ui.unit.Dp = 44.dp,
    thumbResting: Float = if (PlayerSettings.seekThumb == SeekThumb.Always) 9f else 0f,
    draw: androidx.compose.ui.graphics.drawscope.DrawScope.(fraction: Float, thumb: Float, dragging: Boolean) -> Unit,
    times: (@Composable (Long, Long) -> Unit)? = null,
) {
    val total = duration.coerceAtLeast(1L)
    var scrub by remember { mutableStateOf<Float?>(null) }
    val thumb by animateFloatAsState(
        targetValue = if (scrub != null) 11f else thumbResting,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 1200f),
        label = "seek thumb",
    )
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth().height(bandHeight)
                .pointerInput(total) {
                    detectHorizontalDragGestures(
                        onDragStart = { at -> scrub = (at.x / size.width.toFloat()).coerceIn(0f, 1f) },
                        onDragEnd = {
                            scrub?.let { onSeekTo((it * total).toLong()) }
                            scrub = null
                        },
                        onDragCancel = { scrub = null },
                    ) { change, _ ->
                        scrub = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                    }
                }
                .pointerInput(total) {
                    detectTapGestures { at ->
                        onSeekTo(((at.x / size.width.toFloat()).coerceIn(0f, 1f) * total).toLong())
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                // Read in the draw phase: the playhead moves without a recomposition.
                val fraction = scrub ?: (position().toFloat() / total).coerceIn(0f, 1f)
                draw(fraction, thumb, scrub != null)
            }
        }
        if (times != null) times(position(), total)
    }
}

/** The seek every face draws, through the one band. */
@Composable
internal fun FaceSeek(
    state: PlayerFaceState,
    ink: Color,
    accent: Color = ink,
    modifier: Modifier = Modifier,
    showTimes: Boolean = true,
    timeLeft: Boolean = false,
    // One readout on the face: the time still to come, on the right, with no elapsed number
    // beside it. A second number turns the seek row into a dashboard.
    elapsed: Boolean = true,
    timeAlpha: Float = 0.85f,
    // The thumb's own ink, when the line's ink would swallow it: on the Oris face the played part
    // of the track is white, so a white handle on it was a disc the same colour as the line it sat
    // on. The face passes its page colour and the handle reads as a notch in the line instead.
    thumbInk: Color = ink,
    // A face's own chip or badge, drawn between the two times.
    centerSlot: (@Composable () -> Unit)? = null,
) {
    val duration = state.duration.coerceAtLeast(1L)
    val design = PlayerSettings.faceSeekDesign
    SeekBand(
        position = { state.position() },
        duration = duration,
        onSeekTo = state.onSeekTo,
        modifier = modifier,
        draw = { fraction, thumb, dragging -> drawChosenSeek(design, fraction, ink, accent, thumb, dragging, thumbInk = thumbInk) },
        times = { at, total ->
            if (showTimes) {
                val elapsedAt = at.coerceIn(0L, total)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (elapsed) {
                        Text(
                            faceClock(elapsedAt),
                            color = ink.copy(alpha = timeAlpha),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (centerSlot != null) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { centerSlot() }
                    }
                    Text(
                        if (timeLeft) "\u2212" + faceClock((total - elapsedAt).coerceAtLeast(0L)) else faceClock(total),
                        color = ink.copy(alpha = timeAlpha),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
    )
}

/** One place that says how each chosen design is drawn, so no surface keeps its own copy. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawChosenSeek(
    design: FaceSeekDesign,
    fraction: Float,
    ink: Color,
    accent: Color,
    thumb: Float,
    dragging: Boolean,
    squareThumb: Boolean = false,
    thumbInk: Color = ink,
) {
    when (design) {
        FaceSeekDesign.Line -> drawFaceLine(fraction, ink, accent, thumb, squareThumb, dragging, thumbInk)
        FaceSeekDesign.Capsule -> drawFaceCapsule(fraction, ink, accent)
        FaceSeekDesign.Wave -> drawFaceWave(fraction, ink, accent)
        FaceSeekDesign.Stretch -> drawFaceStretch(fraction, ink, accent, dragging)
        FaceSeekDesign.Thicken -> drawFaceThicken(fraction, ink, accent, dragging, thumb, squareThumb)
        FaceSeekDesign.Bars -> drawFaceBars(fraction, ink, accent)
        FaceSeekDesign.Squiggle -> drawFaceSquiggle(fraction, ink, accent, dragging)
        FaceSeekDesign.Lens -> drawFaceLens(fraction, ink, accent)
        FaceSeekDesign.Settle -> drawFaceSettle(fraction, ink, accent, dragging)
        FaceSeekDesign.Block -> drawFaceBlock(fraction, ink, accent)
    }
}

internal fun faceClock(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1000L
    return "%d:%02d".format(total / 60, total % 60)
}

/** Our line: the played part at the song's colour, the rest a whisper, a thumb that can wait. */
/** One seek design, drawn by the same code the face uses: this is what makes an option's
 *  thumbnail honest rather than a picture of a stand-in. */
internal fun DrawScope.drawSeekDesign(
    design: com.orismusic.client.settings.FaceSeekDesign,
    fraction: Float,
    ink: Color,
    accent: Color,
    thumb: Float = 0.42f,
) {
    when (design) {
        com.orismusic.client.settings.FaceSeekDesign.Line -> drawFaceLine(fraction, ink, accent, thumb)
        com.orismusic.client.settings.FaceSeekDesign.Capsule -> drawFaceCapsule(fraction, ink, accent)
        com.orismusic.client.settings.FaceSeekDesign.Wave -> drawFaceWave(fraction, ink, accent)
        com.orismusic.client.settings.FaceSeekDesign.Stretch -> drawFaceStretch(fraction, ink, accent, false)
        com.orismusic.client.settings.FaceSeekDesign.Thicken -> drawFaceThicken(fraction, ink, accent, false, thumb)
        com.orismusic.client.settings.FaceSeekDesign.Bars -> drawFaceBars(fraction, ink, accent)
        com.orismusic.client.settings.FaceSeekDesign.Squiggle -> drawFaceSquiggle(fraction, ink, accent, false)
        com.orismusic.client.settings.FaceSeekDesign.Lens -> drawFaceLens(fraction, ink, accent)
        com.orismusic.client.settings.FaceSeekDesign.Settle -> drawFaceSettle(fraction, ink, accent, false)
        com.orismusic.client.settings.FaceSeekDesign.Block -> drawFaceBlock(fraction, ink, accent)
    }
}

internal fun DrawScope.drawFaceLine(
    fraction: Float,
    ink: Color,
    accent: Color,
    thumb: Float,
    square: Boolean = false,
    dragging: Boolean = false,
    thumbInk: Color = ink,
) {
    val middle = size.height / 2f
    val base = PlayerSettings.seekWeight.weightDp * density
    // A finger on the line lifts it: the bar thickens under the touch and the thumb grows with it.
    // Without this the one control on the page with no other feedback did nothing at all.
    val thickness = if (dragging) base * 1.9f else base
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
    if (thumb > 0.5f) drawFaceThumb(size.width * fraction, middle, thumbInk, square, if (dragging) 1f else 0f)
}

/** The thumb a line-type seek carries, at the playhead. `lift` grows it while a finger is on it. */
internal fun DrawScope.drawFaceThumb(
    centerX: Float,
    middle: Float,
    color: Color,
    square: Boolean = false,
    lift: Float = 0f,
) {
    val grow = 1f + 0.4f * lift
    val cx = centerX.coerceIn(0f, size.width)
    // The thumb speaks the page it sits on: a disc on the faces, a square on the print page. The
    // setting picks which thumb; the look picks its shape.
    val corner = if (square) 0f else 1f
    when (PlayerSettings.faceSeekThumb) {
        FaceSeekThumb.Hidden -> Unit
        FaceSeekThumb.Dot -> if (square) {
            drawRect(color, Offset(cx - 5.5.dp.toPx() * grow, middle - 5.5.dp.toPx() * grow), Size(11.dp.toPx() * grow, 11.dp.toPx() * grow))
        } else {
            // The handle, not a light: at full white on a mid-tone page the disc was the brightest
            // thing on the row and pulled the eye off the transport. Held just under full so it
            // still reads as the thing you grab. A ring was the other option and reads as an
            // outlined control instead of a handle.
            drawCircle(color.copy(alpha = 0.88f), 5.5.dp.toPx() * grow, Offset(cx, middle))
        }
        FaceSeekThumb.Bar -> drawRoundRect(
            color,
            topLeft = Offset(cx - 2.5.dp.toPx(), middle - 9.dp.toPx()),
            size = Size(5.dp.toPx(), 18.dp.toPx()),
            cornerRadius = CornerRadius(2.5.dp.toPx() * corner),
        )
        FaceSeekThumb.Pill -> drawRoundRect(
            color,
            topLeft = Offset(cx - 6.dp.toPx(), middle - 6.dp.toPx()),
            size = Size(12.dp.toPx(), 12.dp.toPx()),
            cornerRadius = CornerRadius(6.dp.toPx() * corner),
        )
        FaceSeekThumb.Spinner -> {
            drawCircle(color.copy(alpha = 0.30f), 7.dp.toPx(), Offset(cx, middle), style = Stroke(2.dp.toPx()))
            drawArc(
                color, 20f, 120f, false,
                topLeft = Offset(cx - 7.dp.toPx(), middle - 7.dp.toPx()),
                size = Size(14.dp.toPx(), 14.dp.toPx()),
                style = Stroke(2.dp.toPx(), cap = StrokeCap.Round),
            )
        }
    }
}

/** A wave whose thumb stretches while a finger is on it. */
internal fun DrawScope.drawFaceStretch(fraction: Float, ink: Color, accent: Color, dragging: Boolean) {
    val width = size.width
    val middle = size.height / 2f
    val thumbX = fraction.coerceIn(0f, 1f) * width
    val track = 5.dp.toPx()
    drawLine(ink.copy(alpha = 0.22f), Offset(0f, middle), Offset(width, middle), track, StrokeCap.Round)
    if (thumbX > 0f) {
        val amp = 9.dp.toPx()
        val step = 1.5.dp.toPx()
        val edge = 18.dp.toPx().coerceAtLeast(1f)
        val path = Path()
        path.moveTo(0f, middle)
        var x = 0f
        while (x < thumbX) {
            val envelope = minOf(1f, (thumbX - x) / edge)
            path.lineTo(x, middle - kotlin.math.sin(x / (14.dp.toPx())) * amp * envelope)
            x += step
        }
        path.lineTo(thumbX, middle)
        drawPath(path, accent, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawLine(accent, Offset(0f, middle), Offset(thumbX, middle), track, StrokeCap.Round)
    }
    val halfWidth = (if (dragging) 10.dp else 5.dp).toPx()
    val halfHeight = (if (dragging) 9.dp else 11.dp).toPx()
    val left = (thumbX - halfWidth).coerceIn(0f, (width - halfWidth * 2f).coerceAtLeast(0f))
    drawRoundRect(
        accent,
        topLeft = Offset(left, middle - halfHeight),
        size = Size(halfWidth * 2f, halfHeight * 2f),
        cornerRadius = CornerRadius(halfWidth),
    )
}

/** A flat bar that thickens under a finger, so the seek reads while it is being dragged. */
internal fun DrawScope.drawFaceThicken(fraction: Float, ink: Color, accent: Color, dragging: Boolean, thumb: Float, square: Boolean = false) {
    val middle = size.height / 2f
    val base = PlayerSettings.seekWeight.weightDp * density
    val thickness = if (dragging) base * 2.6f else base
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
    if (thumb > 0.5f || dragging) drawFaceThumb(size.width * fraction, middle, ink, square)
}

/** Bars: the song drawn as a waveform, played bars at full colour. */
internal fun DrawScope.drawFaceBars(fraction: Float, ink: Color, accent: Color) {
    val count = 44
    val gap = 2.dp.toPx()
    val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
    val middle = size.height / 2f
    val played = (count * fraction.coerceIn(0f, 1f)).toInt()
    for (i in 0 until count) {
        val height = (0.30f + 0.70f * kotlin.math.abs(kotlin.math.sin(i * 0.7f) * kotlin.math.cos(i * 0.23f))) * size.height * 0.62f
        drawRoundRect(
            if (i < played) accent else ink.copy(alpha = 0.22f),
            topLeft = Offset(i * (barWidth + gap), middle - height / 2f),
            size = Size(barWidth, height),
            cornerRadius = CornerRadius(barWidth / 2f),
        )
    }
}

/** A squiggle running the width of the seek, travelling with the playhead. */
internal fun DrawScope.drawFaceSquiggle(fraction: Float, ink: Color, accent: Color, dragging: Boolean) {
    val middle = size.height / 2f
    val amplitude = (if (dragging) 3.dp else 6.dp).toPx()
    val period = (26.dp).toPx().coerceAtLeast(1f)
    val split = size.width * fraction.coerceIn(0f, 1f)
    fun contour(from: Float, to: Float): Path {
        val path = Path()
        var x = from
        path.moveTo(x, middle + kotlin.math.sin(x / period * 6.2832f) * amplitude)
        val step = 1.5.dp.toPx()
        while (x < to) {
            x += step
            path.lineTo(x, middle + kotlin.math.sin(x / period * 6.2832f) * amplitude)
        }
        return path
    }
    drawPath(contour(split, size.width), ink.copy(alpha = 0.24f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    if (split > 0f) drawPath(contour(0f, split), accent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    drawCircle(accent, 5.dp.toPx(), Offset(split, middle))
}

/** A glass lens riding the track, with the light on its shoulder. */
internal fun DrawScope.drawFaceLens(fraction: Float, ink: Color, accent: Color) {
    val middle = size.height / 2f
    val track = PlayerSettings.seekWeight.weightDp * density
    drawRoundRect(
        ink.copy(alpha = 0.16f),
        topLeft = Offset(0f, middle - track / 2f),
        size = Size(size.width, track),
        cornerRadius = CornerRadius(track / 2f),
    )
    val x = size.width * fraction.coerceIn(0f, 1f)
    drawRoundRect(
        accent,
        topLeft = Offset(0f, middle - track / 2f),
        size = Size(x, track),
        cornerRadius = CornerRadius(track / 2f),
    )
    val radius = 11.dp.toPx()
    drawCircle(ink.copy(alpha = 0.18f), radius, Offset(x, middle))
    drawCircle(ink.copy(alpha = 0.55f), radius, Offset(x, middle), style = Stroke(1.dp.toPx()))
    drawCircle(Color.White.copy(alpha = 0.75f), radius * 0.32f, Offset(x - radius * 0.30f, middle - radius * 0.35f))
}

/** A squiggle that settles into a line as it reaches the playhead. */
internal fun DrawScope.drawFaceSettle(fraction: Float, ink: Color, accent: Color, dragging: Boolean) {
    val middle = size.height / 2f
    val thumbX = size.width * fraction.coerceIn(0f, 1f)
    val track = (PlayerSettings.seekWeight.weightDp * density).coerceAtLeast(2.dp.toPx())
    drawRoundRect(
        ink.copy(alpha = 0.16f),
        topLeft = Offset(0f, middle - track / 2f),
        size = Size(size.width, track),
        cornerRadius = CornerRadius(track / 2f),
    )
    if (thumbX > 0f) {
        val amplitude = (if (dragging) 2.dp else 5.dp).toPx()
        val period = (22.dp).toPx().coerceAtLeast(1f)
        val settle = (30.dp).toPx().coerceAtLeast(1f)
        val path = Path()
        path.moveTo(0f, middle)
        var x = 0f
        val step = 1.5.dp.toPx()
        while (x < thumbX) {
            val envelope = ((thumbX - x) / settle).coerceIn(0f, 1f)
            path.lineTo(x, middle - kotlin.math.sin(x / period * 6.2832f) * amplitude * envelope)
            x += step
        }
        path.lineTo(thumbX, middle)
        drawPath(path, accent, style = Stroke(track, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawCircle(ink, 5.dp.toPx(), Offset(thumbX, middle))
}

/** A block seek: one thick bar, the played part solid. */
internal fun DrawScope.drawFaceBlock(fraction: Float, ink: Color, accent: Color) {
    val middle = size.height / 2f
    val track = 20.dp.toPx()
    val corner = CornerRadius(7.dp.toPx())
    drawRoundRect(
        ink.copy(alpha = 0.16f),
        topLeft = Offset(0f, middle - track / 2f),
        size = Size(size.width, track),
        cornerRadius = corner,
    )
    drawRoundRect(
        accent,
        topLeft = Offset(0f, middle - track / 2f),
        size = Size((size.width * fraction).coerceAtLeast(track * 0.5f), track),
        cornerRadius = corner,
    )
}

/** A thick capsule with a gap either side of a standing pill, and a dot at the far end. */
internal fun DrawScope.drawFaceCapsule(fraction: Float, ink: Color, accent: Color) {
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
internal fun DrawScope.drawFaceWave(fraction: Float, ink: Color, accent: Color) {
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
                // Flatten only at the playhead: an envelope on both ends turned the first few
                // centimetres into a hill instead of a wave.
                val envelope = if (inverse > 0f) smootherstep((thumbX - x) * inverse) else 1f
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
    ink: Color,
    modifier: Modifier = Modifier,
    copyButtons: @Composable (Modifier) -> Unit,
) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        when (PlayerSettings.faceButtonDesign) {
            FaceButtonDesign.Ours -> SkinTransportRow(state, Modifier.fillMaxWidth())
            FaceButtonDesign.Copy -> copyButtons(Modifier.fillMaxWidth())
            FaceButtonDesign.Plate -> FacePlateTransport(state, ink)
            FaceButtonDesign.Bare -> FaceBareTransport(state, ink)
            FaceButtonDesign.Corner -> FaceCornerTransport(state, ink)
            FaceButtonDesign.Morph -> FaceMorphTransport(state, ink)
        }
    }
}

/** A white plate between bare glyphs, the way a deck's own transport reads. */
@Composable
private fun FacePlateTransport(state: PlayerFaceState, ink: Color) {
    val k = PlayerSettings.transportSize.k
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.SkipPrevious, "Previous", tint = ink.copy(alpha = 0.88f),
            modifier = Modifier.size((30 * k).dp).pressClickable({ state.onPrevious() }, 0.88f),
        )
        Box(
            Modifier.size((66 * k).dp, (52 * k).dp)
                .clip(RoundedCornerShape((16 * k).dp)).background(ink)
                .pressClickable({ state.onPlayPause() }, 0.92f),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (state.playing) "Pause" else "Play",
                tint = Color(0xFF14110F),
                modifier = Modifier.size((30 * k).dp),
            )
        }
        Icon(
            Icons.Rounded.SkipNext, "Next", tint = ink.copy(alpha = 0.88f),
            modifier = Modifier.size((30 * k).dp).pressClickable({ state.onNext() }, 0.88f),
        )
    }
}

/** No containers at all: three glyphs with room around them. */
@Composable
private fun FaceBareTransport(state: PlayerFaceState, ink: Color) {
    val k = PlayerSettings.transportSize.k
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(36.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.SkipPrevious, "Previous", tint = ink.copy(alpha = 0.80f),
            modifier = Modifier.size((32 * k).dp).pressClickable({ state.onPrevious() }, 0.88f),
        )
        Icon(
            if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            if (state.playing) "Pause" else "Play",
            tint = ink,
            modifier = Modifier.size((40 * k).dp).pressClickable({ state.onPlayPause() }, 0.9f),
        )
        Icon(
            Icons.Rounded.SkipNext, "Next", tint = ink.copy(alpha = 0.80f),
            modifier = Modifier.size((32 * k).dp).pressClickable({ state.onNext() }, 0.88f),
        )
    }
}

/** One container whose corner follows the play state: round while playing, squarer when paused. */
@Composable
private fun FaceCornerTransport(state: PlayerFaceState, ink: Color) {
    val k = PlayerSettings.transportSize.k
    val corner by animateDpAsState(if (state.playing) 26.dp else 40.dp, label = "cornerTransport")
    Row(
        Modifier.fillMaxWidth().height((58 * k).dp).clip(RoundedCornerShape(corner))
            .background(ink.copy(alpha = 0.12f)).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).fillMaxHeight().pressClickable({ state.onPrevious() }, 0.92f), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = ink.copy(alpha = 0.88f), modifier = Modifier.size((28 * k).dp))
        }
        Box(Modifier.weight(1.4f).fillMaxHeight().pressClickable({ state.onPlayPause() }, 0.92f), contentAlignment = Alignment.Center) {
            Icon(
                if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (state.playing) "Pause" else "Play",
                tint = ink,
                modifier = Modifier.size((32 * k).dp),
            )
        }
        Box(Modifier.weight(1f).fillMaxHeight().pressClickable({ state.onNext() }, 0.92f), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SkipNext, "Next", tint = ink.copy(alpha = 0.88f), modifier = Modifier.size((28 * k).dp))
        }
    }
}

/** Bare glyphs whose play mark breathes between the two states instead of swapping. */
@Composable
private fun FaceMorphTransport(state: PlayerFaceState, ink: Color) {
    val k = PlayerSettings.transportSize.k
    val scale by animateFloatAsState(
        targetValue = if (state.playing) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
        label = "morphGlyph",
    )
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(30.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Rounded.SkipPrevious, "Previous", tint = ink.copy(alpha = 0.85f),
            modifier = Modifier.size((30 * k).dp).pressClickable({ state.onPrevious() }, 0.88f),
        )
        Box(
            Modifier.size((56 * k).dp)
                .graphicsLayer { scaleX = scale; scaleY = scale },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (state.playing) "Pause" else "Play",
                tint = ink,
                modifier = Modifier.size((38 * k).dp).pressClickable({ state.onPlayPause() }, 0.9f),
            )
        }
        Icon(
            Icons.Rounded.SkipNext, "Next", tint = ink.copy(alpha = 0.85f),
            modifier = Modifier.size((30 * k).dp).pressClickable({ state.onNext() }, 0.88f),
        )
    }
}

/**
 * The rows every face carries. One list, so a face never ends up with a shorter set than another,
 * and each row changes the real thing in the preview above it.
 */
@Composable
internal fun FaceCustomRows() {
    // The seek designs are shown as themselves, drawn by the same code the face draws with, so a
    // choice is made by looking at the thing rather than at its name.
    Text("Seek design", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(6.dp))
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FaceSeekDesign.entries.forEach { design ->
            SeekOptionTile(
                design = design,
                selected = PlayerSettings.faceSeekDesign == design,
                ink = MaterialTheme.colorScheme.onSurface,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { PlayerSettings.faceSeekDesign = design; PlayerSettings.save() },
            )
        }
    }
    Spacer(Modifier.height(10.dp))
    ChoiceRow("Seek weight", SeekWeight.entries, PlayerSettings.seekWeight, { it.label }) {
        PlayerSettings.seekWeight = it; PlayerSettings.save()
    }
    ChoiceRow("Seek thumb", FaceSeekThumb.entries, PlayerSettings.faceSeekThumb, { it.label }) {
        PlayerSettings.faceSeekThumb = it; PlayerSettings.save()
    }
    Text("Buttons", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    Spacer(Modifier.height(6.dp))
    androidx.compose.foundation.layout.Row(
        Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FaceButtonDesign.entries.forEach { design ->
            ButtonsOptionTile(
                design = design,
                selected = PlayerSettings.faceButtonDesign == design,
                ink = MaterialTheme.colorScheme.onSurface,
                accent = MaterialTheme.colorScheme.primary,
                onClick = { PlayerSettings.faceButtonDesign = design; PlayerSettings.save() },
            )
        }
    }
    Spacer(Modifier.height(10.dp))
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
