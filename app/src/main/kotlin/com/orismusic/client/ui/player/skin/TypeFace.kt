package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.components.rememberArtworkColor
import com.orismusic.client.ui.player.PlayerInkColor
import com.orismusic.client.ui.player.LocalPlayerInkDark
import com.orismusic.client.ui.utils.stableStatusBarsPadding

/**
 * Type: the words are the face. The artist is set small and tracked above, the title large and
 * centred, and the cover is demoted to a thumbnail in the corner, because this is the face for
 * someone who reads the song rather than looks at it. Its motion is the words arriving: the title
 * rises and settles on a track change while the rest of the face stays still, which is the
 * opposite of the Oris face, where the cover moves and the words hold.
 */
@Composable
internal fun TypeFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    // Its own backdrop, and its own ink from it: the cover's colour as a wash at the top over the
    // page, so a bright sleeve lightens the top of the face and the words stay readable.
    val tint = rememberArtworkColor(state.artUrl)
    val base = MaterialTheme.colorScheme.background
    val washTop = tint?.copy(alpha = 0.22f) ?: Color.Transparent
    val darkInk = remember(tint, base) {
        val c = tint ?: base
        val lum = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
        // the wash is a fifth of the page at the top and nothing under the words, so the words
        // are judged against the page, not against the picture
        lum > 0.62f
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPlayerInkDark provides darkInk,
    ) {
        Box(
            modifier
                .fillMaxSize()
                .background(base)
                .background(Brush.verticalGradient(listOf(washTop, Color.Transparent), endY = 620f)),
        ) {
            // The title arrives rather than appearing: one movement, on the words only.
            val arrival = remember(state.title) { Animatable(0f) }
            LaunchedEffect(state.title) {
                arrival.snapTo(0f)
                arrival.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f))
            }
            Column(
                Modifier.fillMaxSize().stableStatusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    Modifier.fillMaxWidth().height(96.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The generated preview cover in the chooser, the real artwork in the
                    // player, so a card never waits on the network.
                    FaceArtwork(
                        state = state,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.size(84.dp),
                        px = 240,
                        crop = true,
                    )
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                        Icon(Icons.Rounded.MoreVert, "More", tint = PlayerInkColor.copy(alpha = 0.8f), modifier = Modifier.size(26.dp))
                    }
                    Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = PlayerInkColor.copy(alpha = 0.8f), modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(Modifier.weight(1f))

                Text(
                    state.artist.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = PlayerInkColor.copy(alpha = 0.6f),
                    letterSpacing = 4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    state.title,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = PlayerInkColor,
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer {
                        alpha = arrival.value
                        translationY = (1f - arrival.value) * 28.dp.toPx()
                    },
                )

                Spacer(Modifier.weight(1.15f))

                SkinTransportRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                SkinExtrasRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.height(18.dp))
                SkinSeekRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
