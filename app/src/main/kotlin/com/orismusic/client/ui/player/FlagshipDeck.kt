// Card deck adapted from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
package com.orismusic.client.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.components.Artwork
import kotlin.math.abs
import kotlinx.coroutines.launch

internal val FlagshipCardHeight = 46.dp
private val CardCorner = 24.dp
private val PeekOffset = 7.dp
internal val FlagshipDeckHeight = FlagshipCardHeight + PeekOffset
private val BottomBleed = 100.dp
private val PeekInset = 10.dp
private const val BackCardScale = 0.94f
private val FlipDistance = 70.dp
private val ArtworkSize = 28.dp
private val ContentStart = 16.dp
private val QueueContentStart = 14.dp
private const val FlightFadeEnd = 0.38f
private const val FrontFill = 0.025f
private const val FrontBorder = 0.08f
private const val BackFill = 0.012f
private const val BackBorder = 0.04f
private val BorderWidth = 1.15.dp

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

@Composable
internal fun FlagshipDeck(
    lyricLines: List<com.orismusic.client.lyrics.LyricLine>,
    lyricPositionProvider: () -> Long,
    lyricPlayingProvider: () -> Boolean,
    nextTitle: String?,
    nextArtist: String?,
    nextArtwork: String?,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    morph: CardMorphState? = null,
    transition: PlayerPageTransition? = null,
) {
    val scope = rememberCoroutineScope()
    val flip = remember { Animatable(0f) }
    var front by remember { mutableIntStateOf(0) }
    val deckDensity = androidx.compose.ui.platform.LocalDensity.current
    val flipPx = with(deckDensity) { FlipDistance.toPx() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(FlagshipDeckHeight)
            .onGloballyPositioned { coords ->
                if (morph != null) {
                    val b = coords.boundsInRoot()
                    morph.cardRect = with(deckDensity) { androidx.compose.ui.geometry.Rect(b.left, b.bottom - FlagshipCardHeight.toPx(), b.right, b.bottom + BottomBleed.toPx()) }
                }
            }
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var claimed = false
                    var travelled = 0f
                    var accum = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val dy = change.positionChange().y
                        travelled += dy
                        if (!claimed) {
                            if (travelled < -slop) { claimed = true; accum = 0f } else if (travelled > slop) break
                        }
                        if (claimed) {
                            change.consume()
                            accum += -dy
                            val frac = (abs(accum) / flipPx).coerceIn(0f, 1f)
                            scope.launch { flip.snapTo(if (front == 0) frac else 1f - frac) }
                        }
                    }
                    if (claimed) {
                        if (abs(accum) >= flipPx * 0.4f) front = 1 - front
                        scope.launch {
                            flip.animateTo(front.toFloat(), spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow))
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onLongPress = { onLongPress() },
                    onTap = { if (flip.value >= 0.5f) onOpenQueue() else onOpenLyrics() },
                )
            },
    ) {
        val queueFront = flip.value >= 0.5f
        val order = if (queueFront) listOf(0, 1) else listOf(1, 0)
        for (page in order) {
            androidx.compose.runtime.key(page) {
                val asPage = if (page == 0) PlayerPage.LYRICS else PlayerPage.QUEUE
                DeckCard(
                    page = asPage,
                    frontness = { if (page == 1) flip.value else 1f - flip.value },
                    morph = morph,
                    transition = transition,
                ) {
                    if (page == 0) {
                        val slot by remember(lyricLines) {
                            snapshotFlow { tickerSlot(lyricLines, lyricPositionProvider()) }.distinctUntilChanged()
                        }.collectAsState(initial = tickerSlot(lyricLines, lyricPositionProvider()))
                        MiniLyricsTicker(slot, lyricLines, lyricPositionProvider, lyricPlayingProvider, morph, Modifier.fillMaxSize().padding(horizontal = ContentStart))
                    } else NextSongRow(nextTitle, nextArtist, nextArtwork)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.DeckCard(
    page: PlayerPage,
    frontness: () -> Float,
    morph: CardMorphState?,
    transition: PlayerPageTransition?,
    content: @Composable () -> Unit,
) {
    val cardDensity = androidx.compose.ui.platform.LocalDensity.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(FlagshipCardHeight)
            .align(Alignment.BottomCenter)
            .graphicsLayer {
                val f = frontness().coerceIn(0f, 1f)
                val s = mix(BackCardScale, 1f, f)
                scaleX = s
                scaleY = s
                translationY = -mix(PeekOffset.toPx(), 0f, f)
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .drawBehind {
                val f = frontness().coerceIn(0f, 1f)
                val inset = mix(PeekInset.toPx(), 0f, f)
                val corner = CardCorner.toPx()
                val scale = mix(BackCardScale, 1f, f)
                val otherF = 1f - f
                val otherScale = mix(BackCardScale, 1f, otherF)
                val base = FlagshipCardHeight.toPx()
                val thisTop = size.height * scale + mix(PeekOffset.toPx(), 0f, f)
                val otherTop = base * otherScale + mix(PeekOffset.toPx(), 0f, otherF)
                val exposed = (thisTop - otherTop) / scale
                val bottom = size.height + BottomBleed.toPx()
                val visibleBottom = if (exposed > 0f) minOf(exposed, bottom) else bottom
                if (visibleBottom <= 0f) return@drawBehind
                clipRect(bottom = visibleBottom) {
                    val topLeft = Offset(inset, 0f)
                    val cardSize = Size(size.width - inset * 2f, bottom)
                    drawRoundRect(Color.White.copy(alpha = mix(BackFill, FrontFill, f)), topLeft, cardSize, CornerRadius(corner, corner))
                    drawRoundRect(
                        Color.White.copy(alpha = mix(BackBorder, FrontBorder, f)), topLeft, cardSize,
                        CornerRadius(corner, corner), style = Stroke(width = BorderWidth.toPx()),
                    )
                }
            },
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    // Measured only at rest in front: mid-flip the card is scaled, mid-flight the
                    // numbers would chase themselves.
                    val t = transition
                    if (morph == null || t == null) return@onGloballyPositioned
                    if (t.linked == page && t.headerProgress > 0.0005f) return@onGloballyPositioned
                    if (frontness() < 0.999f) return@onGloballyPositioned
                    val r = coords.boundsInRoot()
                    with(cardDensity) {
                        val rowCenter = r.top + FlagshipCardHeight.toPx() / 2f
                        if (page == PlayerPage.LYRICS) {
                            morph.cardLyricAnchor = Offset(r.left + ContentStart.toPx(), rowCenter)
                        } else {
                            morph.cardArtAnchor = Offset(r.left + QueueContentStart.toPx(), rowCenter - ArtworkSize.toPx() / 2f)
                        }
                    }
                }
                .graphicsLayer {
                    val f = frontness().coerceIn(0f, 1f)
                    val t = transition
                    val e = if (t != null && t.linked == page) t.headerProgress else 0f
                    if (e <= 0.0005f) {
                        alpha = f * f * (3f - 2f * f)
                        return@graphicsLayer
                    }
                    alpha = 1f - smoothstepF(e / FlightFadeEnd)
                    val source: Offset
                    val target: Offset
                    val grow: Float
                    if (page == PlayerPage.LYRICS) {
                        val a = morph?.cardLyricAnchor ?: Offset.Unspecified
                        source = if (a != Offset.Unspecified) Offset(a.x - (morph?.cardLyricScroll ?: 0f), a.y) else a
                        target = morph?.pageLyricAnchor ?: Offset.Unspecified
                        grow = 1f / CardToPageLyricScale
                    } else {
                        source = morph?.cardArtAnchor ?: Offset.Unspecified
                        target = morph?.pageArtAnchor ?: Offset.Unspecified
                        grow = 1f / CardToPageArtScale
                    }
                    if (source == Offset.Unspecified || target == Offset.Unspecified) {
                        // Nothing on the page to become: lift off and fade.
                        translationY = -e * 40.dp.toPx()
                        return@graphicsLayer
                    }
                    // Pivot on the anchor itself, so scaling grows the content out of that point
                    // and the translation carries the point along the path.
                    val start = if (page == PlayerPage.LYRICS) {
                        ContentStart.toPx() - (morph?.cardLyricScroll ?: 0f)
                    } else {
                        QueueContentStart.toPx()
                    }
                    val rowCenter = FlagshipCardHeight.toPx() / 2f
                    val pivotY = if (page == PlayerPage.LYRICS) {
                        rowCenter
                    } else {
                        rowCenter - ArtworkSize.toPx() / 2f
                    }
                    transformOrigin = TransformOrigin(
                        (start / size.width).coerceIn(-4f, 4f),
                        pivotY / size.height,
                    )
                    val s = mix(1f, grow, e)
                    scaleX = s
                    scaleY = s
                    translationX = (target.x - source.x) * e
                    translationY = (target.y - source.y) * e
                },
        ) { content() }
    }
}

@Composable
private fun NextSongRow(title: String?, artist: String?, artwork: String?) {
    Row(Modifier.fillMaxWidth().height(FlagshipCardHeight).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (artwork != null) {
            Artwork(artwork, Modifier.size(ArtworkSize), RoundedCornerShape(ArtworkSize * 0.3f), null, px = 100)
        } else {
            Box(Modifier.size(ArtworkSize).clip(RoundedCornerShape(ArtworkSize * 0.3f)).background(Color.White.copy(alpha = 0.10f)))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "Next song",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 11.sp),
                color = Color.White.copy(alpha = 0.5f),
            )
            Text(
                text = if (title != null) listOfNotNull(title, artist?.takeIf { it.isNotBlank() }).joinToString(" - ") else "End of queue",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 15.sp),
                fontWeight = FontWeight.SemiBold,
                color = if (title != null) Color.White else Color.White.copy(alpha = 0.55f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
    }
}
