package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.rememberInfiniteTransition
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
    // The words sit on the page, not on the artwork, so the page is what the ink is judged
    // against. Reading the cover here was the bug: a dark sleeve on a cream page chose white.
    val darkInk = remember(base) {
        val lum = 0.2126f * base.red + 0.7152f * base.green + 0.0722f * base.blue
        lum > 0.45f
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalPlayerInkDark provides darkInk,
    ) {
        Box(
            modifier
                .fillMaxSize()
                // Up for the words, down to close, as on every other face.
                .facePull(state)
                .background(base)
                // The wash stops above the words: it is there to tint the header, and a tint under
                // the type would undo the contrast the ink rule just chose.
                .background(Brush.verticalGradient(listOf(washTop, Color.Transparent), endY = 420f)),
        ) {
            // The title arrives rather than appearing: one movement, on the words only.
            val arrival = remember(state.title) { Animatable(0f) }
            // A slow breath, read only in the draw phase, so a still face costs nothing.
            val breath = rememberInfiniteTransition(label = "type breath")
            val breathValue = breath.animateFloat(
                0f, 1f,
                androidx.compose.animation.core.infiniteRepeatable(
                    androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                    repeatMode = androidx.compose.animation.core.RepeatMode.Reverse,
                ),
                label = "type breath value",
            )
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
                    // The cover is a stamp, not a thumbnail: it presses in with a shadow under
                    // it and settles out of a small rotation, the way a stamp lands on paper.
                    val press = remember(state.artUrl) { Animatable(0f) }
                    LaunchedEffect(state.artUrl) {
                        press.snapTo(0f)
                        press.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 240f))
                    }
                    Box(
                        Modifier
                            .size(84.dp)
                            .graphicsLayer {
                                rotationZ = (1f - press.value) * -6f
                                scaleX = 0.86f + 0.14f * press.value
                                scaleY = 0.86f + 0.14f * press.value
                            }
                            .drawBehind {
                                drawRoundRect(
                                    Color.Black.copy(alpha = 0.35f),
                                    topLeft = androidx.compose.ui.geometry.Offset(1.dp.toPx(), 3.dp.toPx()),
                                    size = size,
                                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(20.dp.toPx()),
                                )
                            },
                    ) {
                        FaceArtwork(
                            state = state,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxSize(),
                            px = 240,
                            crop = true,
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                        Icon(Icons.Rounded.MoreVert, "More", tint = PlayerInkColor.copy(alpha = 0.8f), modifier = Modifier.size(26.dp))
                    }
                    Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                        Icon(Icons.Rounded.KeyboardArrowDown, "Close", tint = PlayerInkColor.copy(alpha = 0.8f), modifier = Modifier.size(28.dp))
                    }
                }

                Spacer(Modifier.weight(0.8f))

                Text(
                    state.artist.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = PlayerInkColor.copy(alpha = 0.6f),
                    letterSpacing = 4.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.artistTap(state),
                )
                // The rule under the name draws itself out from the centre on every track, so the
                // face has one piece of punctuation that arrives rather than fades.
                val ruleInk = PlayerInkColor.copy(alpha = 0.22f)
                Spacer(
                    Modifier.fillMaxWidth().height(9.dp).drawBehind {
                        val w = size.width * 0.42f * arrival.value
                        drawRect(
                            ruleInk,
                            topLeft = androidx.compose.ui.geometry.Offset((size.width - w) / 2f, size.height - 1.dp.toPx()),
                            size = androidx.compose.ui.geometry.Size(w, 1.dp.toPx()),
                        )
                    },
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
                        // Typographic motion, not sliding: the block breathes by a fraction of a
                        // millimetre while the music runs, and holds still when it does not.
                        val t = breathValue.value
                        translationY = (1f - arrival.value) * 28.dp.toPx() + if (state.playing) t * 1.6f else 0f
                    },
                )

                // The words own the upper part of the page and the controls follow them, with
                // the remaining space split either side of them rather than pooled into one
                // dead field between the title and the transport.
                Spacer(Modifier.weight(0.45f))

                SkinTransportRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.height(20.dp))
                SkinExtrasRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.weight(0.55f))
                SkinSeekRow(state, Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
