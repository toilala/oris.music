// Adapted from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.orismusic.client.ui.player

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush

private const val VeilFrom = 0.3f
private const val VeilStrength = 0.7f

@Composable
internal fun CoverVeil(url: String?, alpha: () -> Float, modifier: Modifier = Modifier, from: Float = VeilFrom) {
    val own = rememberAmbientColors()
    FollowPicture(own, url)
    Spacer(
        modifier = modifier
            .fillMaxSize()
            .drawWithCache {
                val seam = own.seam()
                val veil = Brush.verticalGradient(
                    0f to seam.copy(alpha = 0f),
                    from to seam.copy(alpha = 0f),
                    1f to seam.copy(alpha = VeilStrength),
                )
                onDrawBehind {
                    val a = alpha().coerceIn(0f, 1f)
                    if (a > 0.004f) drawRect(veil, alpha = a)
                }
            },
    )
}
