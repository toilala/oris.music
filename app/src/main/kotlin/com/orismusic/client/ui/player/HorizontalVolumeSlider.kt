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
    // The seek bar's own wash, so the two controls read as one family.
    val track = accent.copy(alpha = 0.4f)
    // Regular is the seek bar's own 5dp track and 5dp by 22dp thumb; the rows only leave the
    // family when he asks them to.
    // The fader is the seek bar's sibling, so it takes the seek bar's own thickness rather than
    // carrying a second choice of its own. He asked twice for the two to match; two settings for
    // one weight is how they stopped matching. Only the thumb is its own, and its resting look is
    // no thumb at all, like the seek bar.
    // The seek is one line at one of three weights now; the fader keeps the weight it has always
    // had next to it, so the two still read as one family.
    val strokeDp = 10f
    val thumbDp = when (VolumeBarSettings.thumb) {
        VolumeBarThumb.None -> 0f to 0f
        VolumeBarThumb.Small -> 18f to 4f
        VolumeBarThumb.Regular -> 22f to 5f
        VolumeBarThumb.Large -> 28f to 6f
    }
    // The seek bar's own behaviour: the fill is the level, straight away, with no easing after it.
    val shown = level.floatValue
    // Only used when a thumb is asked for; the default row has none, like the seek bar.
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
            val top = cy - strokeW / 2f
            val corner = CornerRadius(strokeW / 2f, strokeW / 2f)
            // The seek bar's own shapes: a rounded track, a rounded fill, nothing else at rest.
            drawRoundRect(track, topLeft = Offset(0f, top), size = Size(w, strokeW), cornerRadius = corner)
            if (x > 0f) {
                drawRoundRect(accent, topLeft = Offset(0f, top), size = Size(x, strokeW), cornerRadius = corner)
            }
            if (thumbDp.second > 0f) {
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
        }
    }
}

/** Kept for the settings preview: the same fader at a fixed level, no system audio behind it. */
@Composable
fun VolumeFaderPreview(level: Float, modifier: Modifier = Modifier, accent: Color = PlayerTextButtonColor) {
    Canvas(modifier.fillMaxWidth().height(44.dp)) {
        val cy = size.height / 2f
        val x = level.coerceIn(0f, 1f) * size.width
        val strokeW = 10.dp.toPx()
        val top = cy - strokeW / 2f
        val corner = CornerRadius(strokeW / 2f, strokeW / 2f)
        drawRoundRect(accent.copy(alpha = 0.4f), topLeft = Offset(0f, top), size = Size(size.width, strokeW), cornerRadius = corner)
        if (x > 0f) drawRoundRect(accent, topLeft = Offset(0f, top), size = Size(x, strokeW), cornerRadius = corner)
    }
}
