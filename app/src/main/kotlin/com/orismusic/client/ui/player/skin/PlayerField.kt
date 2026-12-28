package com.orismusic.client.ui.player.skin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp

/**
 * The player's colour field: the cover's own colour, lifted at the top so the top of the page is
 * the brightest part of it, deepened at the foot so the words have their ground, with the cover's
 * picture blurred underneath so the light belongs to the artwork rather than to a colour picked off
 * it. One definition, so the face and the words page cannot drift apart.
 */
internal class PlayerField(val page: Color, val picture: ImageBitmap?)

@Composable
internal fun rememberPlayerField(artUrl: String?, preview: ImageBitmap?): PlayerField {
    val tone = rememberCoverTone(artUrl, preview)
    val page: Color = animateColorAsState(WashColour.page(tone.dominant), tween(700), label = "player field").value
    return PlayerField(page, tone.picture)
}

@Composable
internal fun PlayerFieldSurface(field: PlayerField, modifier: Modifier = Modifier) {
    val page = field.page
    Box(
        modifier.fillMaxSize().background(
            Brush.verticalGradient(
                colorStops = arrayOf<Pair<Float, Color>>(
                    0f to lerp(page, Color.White, 0.16f),
                    0.46f to page,
                    1f to lerp(page, Color.Black, 0.52f),
                ),
            ),
        ),
    ) {
        field.picture?.let { picture ->
            Image(
                bitmap = picture,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 1.14f; scaleY = 1.14f }
                    .blur(110.dp),
            )
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        colorStops = arrayOf<Pair<Float, Color>>(
                            0f to page.copy(alpha = 0.30f),
                            0.44f to page.copy(alpha = 0.40f),
                            1f to page.copy(alpha = 0.62f),
                        ),
                    ),
                ),
            )
        }
    }
}
