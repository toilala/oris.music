package com.orismusic.client.ui.utils

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

// The further past the end, the less each move adds, never more than reach.
internal fun rubberBand(over: Float, reach: Float): Float {
    if (over == 0f) return 0f
    val d = abs(over)
    return sign(over) * (1f - 1f / (d * 0.55f / reach + 1f)) * reach
}

private val StretchMax = 26.dp
private val StretchBack = spring<Float>(dampingRatio = 0.45f, stiffness = 420f)

/** A finger dragged past an end stretches the bar out after it, a little thinner like a band pulled tight. */
fun Modifier.dragStretch(
    stretch: MutableFloatState,
    dragged: State<Boolean>,
    settle: Array<Job?>,
    scope: CoroutineScope,
): Modifier = this
    .pointerInput(Unit) {
        val reach = StretchMax.toPx()
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            settle[0]?.cancel()
            // Only watching: the slider still takes the drag, this just sees where the finger has gone.
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull() ?: break
                if (!change.pressed) break
                val x = change.position.x
                val over = when {
                    !dragged.value -> 0f
                    x > size.width -> x - size.width
                    x < 0f -> x
                    else -> 0f
                }
                stretch.floatValue = rubberBand(over, reach)
            }
            val from = stretch.floatValue
            if (from != 0f) {
                settle[0] = scope.launch {
                    animate(from, 0f, animationSpec = StretchBack) { value, _ -> stretch.floatValue = value }
                }
            }
        }
    }
    .graphicsLayer {
        val s = stretch.floatValue
        if (s == 0f || size.width <= 0f) return@graphicsLayer
        val pull = (abs(s) / StretchMax.toPx()).coerceIn(0f, 1f)
        scaleX = (size.width + abs(s)) / size.width
        scaleY = 1f - 0.18f * pull
        // Grows out from the far end, toward the finger.
        transformOrigin = TransformOrigin(if (s > 0f) 0f else 1f, 0.5f)
    }
