package com.orismusic.client.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.VolumeBarSettings
import com.orismusic.client.settings.VolumeBarThumb
import com.orismusic.client.settings.VolumeBarWeight

/**
 * The phone's media volume as a real control, shared by both player themes: a track with the
 * filled part drawn over it, step marks so the level is readable at a glance, a thumb that
 * grows and brightens under a finger, and the level as a number when it is switched on.
 * It takes the touch the moment a finger lands and keeps it, so page gestures never see it,
 * and it follows the hardware keys while idle.
 */
@Composable
fun HorizontalVolumeSlider(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val audio = remember { context.getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager }
    val haptic = LocalHapticFeedback.current
    val maxStep = remember { audio.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    val level = remember { mutableFloatStateOf(audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxStep) }
    val held = remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            if (!held.value) level.floatValue = audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC).toFloat() / maxStep
            kotlinx.coroutines.delay(300)
        }
    }
    remember(context) { VolumeBarSettings.init(context) }
    val track = PlayerTextButtonColor.copy(alpha = 0.20f)
    val fill = PlayerTextButtonColor.copy(alpha = 0.85f)
    val thumb = PlayerTextButtonColor
    val thick = when (VolumeBarSettings.weight) {
        VolumeBarWeight.Thin -> 3f
        VolumeBarWeight.Regular -> 5f
        VolumeBarWeight.Bold -> 7.5f
    }
    val knob = when (VolumeBarSettings.thumb) {
        VolumeBarThumb.Small -> 5.5f
        VolumeBarThumb.Regular -> 7f
        VolumeBarThumb.Large -> 8.5f
    }
    val press by animateFloatAsState(if (held.value) 1f else 0f, label = "volume press")
    fun set(x: Float, width: Float) {
        val next = (x / width).coerceIn(0f, 1f)
        val step = Math.round(next * maxStep)
        if (step != Math.round(level.floatValue * maxStep)) {
            if (VolumeBarSettings.haptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, step, 0)
        }
        level.floatValue = next
    }
    Row(modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (level.floatValue <= 0f) Icons.Rounded.VolumeOff
            else if (level.floatValue < 0.5f) Icons.Rounded.VolumeDown
            else Icons.Rounded.VolumeUp,
            contentDescription = "Volume",
            tint = PlayerTextButtonColor.copy(alpha = 0.55f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Canvas(
            Modifier.weight(1f).height(40.dp).pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    held.value = true
                    set(down.position.x, size.width.toFloat())
                    drag(down.id) { change ->
                        change.consume()
                        set(change.position.x, size.width.toFloat())
                    }
                    held.value = false
                }
            },
        ) {
            val cy = size.height / 2f
            val pad = 10.dp.toPx()
            val left = pad
            val right = size.width - pad
            val tx = left + (right - left) * level.floatValue
            val stroke = thick.dp.toPx()
            drawLine(track, Offset(left, cy), Offset(right, cy), stroke, StrokeCap.Round)
            // Step marks, so a glance reads the level without counting pixels.
            if (maxStep in 2..30) {
                for (i in 1 until maxStep) {
                    val x = left + (right - left) * (i.toFloat() / maxStep)
                    drawLine(track.copy(alpha = 0.35f), Offset(x, cy - stroke), Offset(x, cy + stroke), 1.dp.toPx(), StrokeCap.Round)
                }
            }
            drawLine(fill, Offset(left, cy), Offset(tx, cy), stroke, StrokeCap.Round)
            drawCircle(fill.copy(alpha = 0.14f + 0.10f * press), (11f + 3f * press).dp.toPx(), Offset(tx, cy))
            drawCircle(thumb, (knob + 1.5f * press).dp.toPx(), Offset(tx, cy))
        }
        if (VolumeBarSettings.percent) {
            Spacer(Modifier.width(10.dp))
            Text(
                "${Math.round(level.floatValue * 100)}%",
                color = PlayerTextButtonColor.copy(alpha = 0.55f + 0.35f * press),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
        }
    }
}
