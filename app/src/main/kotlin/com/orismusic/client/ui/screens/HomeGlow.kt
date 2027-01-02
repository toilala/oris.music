package com.orismusic.client.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.Dp

/**
 * The wash of colour at the top of Home: the first cover tints the left corner, the second the
 * right, and the two meet across the middle so the header sits in its own light instead of on a
 * flat page.
 *
 * Ported from Mochy Music's HomeTopGlow.kt (GPL-3.0, same licence as this app): its two-corner
 * radial wash, the 0.9 peak, the eased falloff to nothing at the bottom edge, and the 700ms colour
 * tween when the covers change. What is ours: the colours come from Oris's own cover tone sampler
 * (rememberCoverTone), and the wash is drawn with Compose brushes rather than a native shader so it
 * costs one layer and no bitmap.
 */
@Composable
fun HomeTopGlow(
    left: Color,
    right: Color,
    depth: Dp,
    visibility: () -> Float,
    modifier: Modifier = Modifier,
) {
    val leftNow by animateColorAsState(left, tween(700), label = "home glow left")
    val rightNow by animateColorAsState(right, tween(700), label = "home glow right")
    Spacer(
        modifier
            // The scroll fade only moves this layer's alpha, so scrolling never redraws the wash.
            .graphicsLayer {
                alpha = visibility().coerceIn(0f, 1f)
                compositingStrategy = CompositingStrategy.ModulateAlpha
            }
            .drawWithCache {
                val l = leftNow
                val r = rightNow
                val h = depth.toPx()
                if (size.width <= 0f || h <= 0f || (l.alpha == 0f && r.alpha == 0f)) {
                    return@drawWithCache onDrawBehind {}
                }
                val w = size.width
                onDrawBehind {
                    glow(l, Offset(w * 0.08f, 0f), h)
                    glow(r, Offset(w * 0.92f, 0f), h)
                }
            },
    )
}

/**
 * One corner of the wash: a radial gradient out of the top edge, stretched sideways so the two
 * corners overlap instead of leaving a seam down the middle, and eased to nothing by its bottom so
 * there is no line where it ends.
 */
private fun DrawScope.glow(colour: Color, centre: Offset, height: Float) {
    scale(scaleX = 2.2f, scaleY = 1f, pivot = centre) {
        drawRect(
            brush = Brush.radialGradient(
                0f to colour.copy(alpha = 0.55f),
                0.35f to colour.copy(alpha = 0.30f),
                0.70f to colour.copy(alpha = 0.10f),
                1f to Color.Transparent,
                center = centre,
                radius = height,
            ),
        )
    }
}

/**
 * The page's opening statement. Not a second title: the bar already names the app, so this says
 * what the page is for, at display size, once — the way an editorial home opens with a sentence
 * rather than a list. It scrolls away with the feed and the bar takes over.
 *
 * The idea is Aether's masthead (ui/home/Home.kt:261-302): an opening block sized off the window
 * that gives way to a compact bar. Ours is type and the cover wash, not a film loop.
 */
@Composable
fun HomeMasthead(
    line: String,
    modifier: Modifier = Modifier,
    title: String = "Made for you",
) {
    androidx.compose.foundation.layout.Column(
        modifier
            .fillMaxWidth()
            .padding(start = 36.dp, end = 36.dp, top = 4.dp, bottom = 2.dp),
    ) {
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 34.sp,
            lineHeight = 40.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1.2).sp,
            maxLines = 1,
        )
        Text(
            line,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.24).sp,
            maxLines = 1,
        )
    }
}
