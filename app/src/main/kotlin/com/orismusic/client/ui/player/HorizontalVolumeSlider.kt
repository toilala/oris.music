package com.orismusic.client.ui.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.StrokeCap

/**
 * A plain horizontal volume slider for the phone's media volume, shared by both player
 * themes. It takes the touch the moment a finger lands and keeps it, so page gestures
 * never see it, and it follows the hardware keys while idle.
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
    val track = PlayerTextButtonColor.copy(alpha = 0.25f)
    val fill = PlayerTextButtonColor.copy(alpha = 0.9f)
    fun set(x: Float, width: Float) {
        val next = (x / width).coerceIn(0f, 1f)
        val step = Math.round(next * maxStep)
        if (step != Math.round(level.floatValue * maxStep)) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, step, 0)
        }
        level.floatValue = next
    }
    Canvas(
        modifier.fillMaxWidth().height(36.dp).pointerInput(Unit) {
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
        val pad = 12.dp.toPx()
        val left = pad
        val right = size.width - pad
        val tx = left + (right - left) * level.floatValue
        drawLine(track, Offset(left, cy), Offset(right, cy), 4.dp.toPx(), StrokeCap.Round)
        drawLine(fill, Offset(left, cy), Offset(tx, cy), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(fill, 8.dp.toPx(), Offset(tx, cy))
    }
}
