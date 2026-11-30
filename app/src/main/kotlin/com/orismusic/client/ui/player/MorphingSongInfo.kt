// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0:
// ui/player/MorphingSongInfo.kt. Adapted to Oris data (title/artist strings instead of
// TrackInfo) and to the Oris header, whose title row has no trailing chip, so the
// queue-chip end room from the original is dropped.

package com.orismusic.client.ui.player

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val TargetX = 36.dp + 60.dp + 18.dp

/** In the header the title stops this far from the screen's right edge: the cover's margin on the left. */
private val HeaderEndMargin = 36.dp

/** A title too long for the header fades out over this much of its right end. */
private val TitleEndFade = 20.dp

/** The player row's own edge fade, so the flying title lands looking exactly like the one it hands over to. */
private val RowEndFade = 10.dp

private val CollapsedTitleSize = 18.sp
private val CollapsedArtistSize = 14.sp

/**
 * The player's title and artist, drawn once at the player's size and flown up into the page
 * header as [lyricsProgressProvider] goes 0 to 1, shrinking by drawing smaller rather than
 * laying the text out again on every frame. It stays composed as the header's title while the
 * page is open.
 */
@Composable
fun MorphingSongInfo(
    title: String,
    artist: String,
    lyricsProgressProvider: () -> Float,
    sourceRectProvider: () -> Rect?,
    targetY: Dp,
    screenWidth: Dp,
    modifier: Modifier = Modifier,
) {
    val shown by remember {
        derivedStateOf { lyricsProgressProvider() > 0f }
    }
    if (!shown) return

    val density = LocalDensity.current
    val targetXPx = with(density) { TargetX.toPx() }
    val targetYPx = with(density) { targetY.toPx() }

    val titleStyle = MaterialTheme.typography.titleLarge
    val artistStyle = MaterialTheme.typography.titleMedium
    val titleEndScale = CollapsedTitleSize.value / titleStyle.fontSize.value
    val artistEndScale = CollapsedArtistSize.value / artistStyle.fontSize.value
    val headerWidth = (screenWidth - TargetX - HeaderEndMargin).coerceAtLeast(0.dp)
    val headerWidthPx = with(density) { headerWidth.toPx() }
    val layoutWidth = maxOf(headerWidth / minOf(titleEndScale, artistEndScale), screenWidth)
    val window = remember { TitleWindow() }

    Column(
        modifier = modifier
            .width(layoutWidth)
            .graphicsLayer {
                val progress = lyricsProgressProvider()
                val source = sourceRectProvider()?.takeIf { it.width > 1f && it.height > 1f }
                // flies from the player's title; with no usable rect for it, it fades in in place
                alpha = if (source != null) 1f else (progress / 0.35f).coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 0f)
                translationX = if (source != null) androidx.compose.ui.util.lerp(source.left, targetXPx, progress) else targetXPx
                translationY = if (source != null) androidx.compose.ui.util.lerp(source.top, targetYPx, progress) else targetYPx
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    val progress = lyricsProgressProvider().coerceIn(0f, 1f)
                    val sourceWidth = sourceRectProvider()?.width?.takeIf { it > 1f } ?: headerWidthPx
                    val shownWidth = androidx.compose.ui.util.lerp(sourceWidth, headerWidthPx, progress)
                    clipRect(right = shownWidth) { this@drawWithContent.drawContent() }
                    val fadePx = androidx.compose.ui.util.lerp(RowEndFade.toPx(), TitleEndFade.toPx(), progress)
                    drawRect(
                        brush = window.fadeAt(shownWidth, fadePx),
                        size = size.copy(width = shownWidth),
                        blendMode = BlendMode.DstIn,
                    )
                }
        ) {
            Text(
                text = title,
                style = titleStyle,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                color = PlayerTextButtonColor,
                modifier = Modifier
                    .width(headerWidth / titleEndScale)
                    .graphicsLayer {
                        val scale = androidx.compose.ui.util.lerp(1f, titleEndScale, lyricsProgressProvider().coerceIn(0f, 1f))
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        initialDelayMillis = 2500,
                        repeatDelayMillis = 2500,
                        velocity = 26.dp,
                    ),
            )
            if (artist.isNotBlank()) {
                Text(
                    text = artist,
                    style = artistStyle,
                    maxLines = 1,
                    softWrap = false,
                    color = PlayerTextButtonColor.copy(alpha = 0.7f),
                    modifier = Modifier
                        .width(headerWidth / artistEndScale)
                        .graphicsLayer {
                            val progress = lyricsProgressProvider().coerceIn(0f, 1f)
                            val scale = androidx.compose.ui.util.lerp(1f, artistEndScale, progress)
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .basicMarquee(
                            iterations = Int.MAX_VALUE,
                            initialDelayMillis = 2500,
                            repeatDelayMillis = 2500,
                            velocity = 26.dp,
                        ),
                )
            }
        }
    }
}

/** The fade at the end of the title's window, built again only when the window's width changes. */
private class TitleWindow {
    private var width = -1f
    private var brush: Brush = Brush.horizontalGradient(listOf(Color.Black, Color.Black))

    private var fade = -1f

    fun fadeAt(shownWidth: Float, fadePx: Float): Brush {
        if (shownWidth != width || fadePx != fade) {
            width = shownWidth
            fade = fadePx
            brush = Brush.horizontalGradient(
                0f to Color.Black,
                1f to Color.Transparent,
                startX = (shownWidth - fadePx).coerceAtLeast(0f),
                endX = shownWidth.coerceAtLeast(1f),
            )
        }
        return brush
    }
}
