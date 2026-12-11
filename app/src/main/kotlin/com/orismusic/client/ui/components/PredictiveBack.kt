package com.orismusic.client.ui.components

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import kotlin.coroutines.cancellation.CancellationException

/**
 * The held-back gesture on its own, for a screen that already owns its layout: the caller draws
 * its own preview from the returned progress while the system back gesture is held, and the
 * close runs when it is released past the threshold.
 */
@Composable
fun rememberBackProgress(
    enabled: Boolean,
    onBack: () -> Unit,
): androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val progress = remember { Animatable(0f) }
    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect { progress.snapTo(it.progress) }
            progress.animateTo(1f, tween(160))
            onBack()
            progress.snapTo(0f)
        } catch (e: CancellationException) {
            progress.animateTo(0f, tween(220))
        }
    }
    return progress
}

/**
 * Holds a screen while the system back gesture is held: the page shrinks, slides toward the
 * swipe edge and rounds its corners, so whatever sits underneath shows through as the preview.
 * Letting go past the threshold finishes the close, letting go early springs the page back.
 */
@Composable
fun PredictiveBackLayer(
    enabled: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val edge = remember { androidx.compose.runtime.mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    PredictiveBackHandler(enabled = enabled) { events ->
        try {
            events.collect {
                edge.intValue = it.swipeEdge
                progress.snapTo(it.progress)
            }
            progress.animateTo(1f, tween(160))
            onBack()
            progress.snapTo(0f)
        } catch (e: CancellationException) {
            progress.animateTo(0f, tween(220))
        }
    }
    Box(
        modifier
            .graphicsLayer {
                val p = progress.value
                val k = 1f - 0.1f * p
                scaleX = k
                scaleY = k
                val dir = if (edge.intValue == BackEventCompat.EDGE_LEFT) 1f else -1f
                translationX = dir * 20.dp.toPx() * p
                alpha = 1f - 0.15f * p
            }
            .clip(RoundedCornerShape((28 * progress.value).dp)),
    ) { content() }
}
