package com.orismusic.client.ui.player

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.VolumeBarSettings
import com.orismusic.client.settings.VolumeBarThumb
import com.orismusic.client.settings.VolumeBarWeight
import com.orismusic.client.ui.theme.OrisMotion

/**
 * The phone's media volume, drawn as the seek bar's sibling rather than a control of its own: the
 * same 5dp rounded track at the same 28% wash, the same 5dp by 22dp rounded thumb that grows on
 * touch, the same 44dp height and the same take-the-finger-and-keep-it drag. Only what the control
 * is (a fader for a stepped system stream) differs: the fill springs after the finger, one short
 * buzz lands as it crosses each step, and the level as a number fades in under the finger and out
 * when it is let go. No step marks: the steps are felt, not drawn as a ruler.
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
    val accent = PlayerTextButtonColor
    val track = accent.copy(alpha = 0.28f)
    // Regular is the seek bar's own 5dp track and 5dp by 22dp thumb; the rows only leave the
    // family when he asks them to.
    val strokeDp = when (VolumeBarSettings.weight) {
        VolumeBarWeight.Thin -> 3f
        VolumeBarWeight.Regular -> 5f
        VolumeBarWeight.Bold -> 7.5f
    }
    val thumbDp = when (VolumeBarSettings.thumb) {
        VolumeBarThumb.Small -> 18f to 4f
        VolumeBarThumb.Regular -> 22f to 5f
        VolumeBarThumb.Large -> 28f to 6f
    }
    // The finger is the truth while it is down; the fill eases after it instead of snapping.
    val shown by animateFloatAsState(
        level.floatValue,
        spring(dampingRatio = 0.86f, stiffness = 900f),
        label = "volume fill",
    )
    val press by animateFloatAsState(if (held.value) 1f else 0f, OrisMotion.settle(), label = "volume press")
    fun set(x: Float, width: Float) {
        val next = (x / width).coerceIn(0f, 1f)
        val step = Math.round(next * maxStep)
        if (step != Math.round(level.floatValue * maxStep)) {
            if (VolumeBarSettings.haptic) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            audio.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, step, 0)
        }
        level.floatValue = next
    }
    Row(modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (level.floatValue <= 0f) Icons.Rounded.VolumeOff
            else if (level.floatValue < 0.5f) Icons.Rounded.VolumeDown
            else Icons.Rounded.VolumeUp,
            contentDescription = "Volume",
            tint = PlayerTextButtonColor.copy(alpha = 0.75f),
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Canvas(
            Modifier.weight(1f).height(44.dp).pointerInput(Unit) {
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
            val w = size.width
            val cy = size.height / 2f
            val x = shown.coerceIn(0f, 1f) * w
            val strokeW = strokeDp.dp.toPx()
            drawLine(track, Offset(0f, cy), Offset(w, cy), strokeW, StrokeCap.Round)
            drawLine(accent, Offset(0f, cy), Offset(x, cy), strokeW, StrokeCap.Round)
            // The halo is the thumb's shadow while it is held, nothing at rest.
            if (press > 0.01f) {
                drawCircle(accent.copy(alpha = 0.16f * press), (11f + 3f * press).dp.toPx(), Offset(x, cy))
            }
            val th = (thumbDp.first + 12f * press).dp.toPx()
            val tw = thumbDp.second.dp.toPx()
            drawRoundRect(
                accent,
                topLeft = Offset(x - tw / 2f, cy - th / 2f),
                size = Size(tw, th),
                cornerRadius = CornerRadius(tw / 2f, tw / 2f),
            )
        }
        if (VolumeBarSettings.percent) {
            // Under the finger and gone when he lets go, unless he switches the number off.
            Text(
                "${Math.round(level.floatValue * 100)}%",
                color = PlayerTextButtonColor.copy(alpha = 0.85f * press),
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.End,
                modifier = Modifier.width(34.dp),
            )
        }
    }
}

/** Kept for the settings preview: the same fader at a fixed level, no system audio behind it. */
@Composable
fun VolumeFaderPreview(level: Float, modifier: Modifier = Modifier, accent: Color = PlayerTextButtonColor) {
    Canvas(modifier.fillMaxWidth().height(44.dp)) {
        val cy = size.height / 2f
        val x = level.coerceIn(0f, 1f) * size.width
        val strokeW = 5.dp.toPx()
        drawLine(accent.copy(alpha = 0.28f), Offset(0f, cy), Offset(size.width, cy), strokeW, StrokeCap.Round)
        drawLine(accent, Offset(0f, cy), Offset(x, cy), strokeW, StrokeCap.Round)
        val th = 22.dp.toPx()
        drawRoundRect(
            accent,
            topLeft = Offset(x - 2.5.dp.toPx(), cy - th / 2f),
            size = Size(5.dp.toPx(), th),
            cornerRadius = CornerRadius(2.5.dp.toPx()),
        )
    }
}
