// Ported from Mochy Music (https://github.com/realidkroo/Mochy-Music), GPL-3.0.
//
// The flagship player's chevron menu: a dim over the sheet with the round labelled buttons
// stacked over the chevron, springing in one by one from the bottom. ExpandMenuOverlay,
// OverlayChevron, chevronMenuLabelStyle and the blur bleed helper, adapted to Oris's actions.

package com.orismusic.client.ui.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.media3.common.Player
import com.orismusic.client.R
import com.orismusic.client.ui.theme.InterFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// how dark the sheet gets under the open menu
internal const val ChevronMenuDim = 0.72f

// the blur on a row entering needs this much room past its edges not to smear them
private val MenuItemBlurRoom = 20.dp

/** the chevron menu's actions, top to bottom as they stack over the chevron */
internal enum class OrisMenuAction(val label: String, val icon: Int) {
    OTHER_MENU("Other menu", R.drawable.more_horiz),
    SLEEP_TIMER("Sleep timer", R.drawable.sleep_timer),
    SHUFFLE("Shuffle", R.drawable.shuffle),
    REPEAT("Repeat", R.drawable.repeat),
}

// one RenderEffect per blur radius; the entering rows animate blur per frame
private object BlurEffectCache {
    private val cache = HashMap<Int, android.graphics.RenderEffect>()
    fun element(blurPx: Float, tileMode: android.graphics.Shader.TileMode): android.graphics.RenderEffect? {
        if (blurPx <= 0.5f) return null
        val key = blurPx.roundToInt()
        return cache.getOrPut(key) { android.graphics.RenderEffect.createBlurEffect(key.toFloat(), key.toFloat(), tileMode) }
    }
}

/** the words beside the chevron menu's round buttons */
@Composable
internal fun chevronMenuLabelStyle(color: Color, fontSize: androidx.compose.ui.unit.TextUnit): TextStyle {
    val density = LocalDensity.current
    return remember(color, fontSize, density) {
        // a very soft shade, dark under light words and light under dark ones, so it lifts them without a hard edge
        val shade = if (color.luminance() > 0.5f) Color.Black else Color.White
        TextStyle(
            color = color,
            fontFamily = InterFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            letterSpacing = (-0.035).em,
            shadow = with(density) { Shadow(shade.copy(alpha = 0.35f), androidx.compose.ui.geometry.Offset(0f, 1.dp.toPx()), 8.dp.toPx()) },
        )
    }
}

/**
 * Grows the layer that follows by [room] on every side without changing the layout footprint:
 * pair with `.padding(room)` after the layer. Lets a blur render past the content's edges
 * instead of being cut off at them.
 */
private fun Modifier.blurBleedRoom(room: Dp): Modifier =
    layout { measurable, constraints ->
        val pad = room.roundToPx()
        val placeable = measurable.measure(constraints.offset(horizontal = 2 * pad, vertical = 2 * pad))
        val width = constraints.constrainWidth(placeable.width - 2 * pad)
        val height = constraints.constrainHeight(placeable.height - 2 * pad)
        layout(width, height) { placeable.place(-pad, -pad) }
    }

@Composable
internal fun ChevronMenuOverlay(
    visible: () -> Boolean,
    onDismiss: () -> Unit,
    slots: List<OrisMenuAction>,
    isActive: (OrisMenuAction) -> Boolean,
    onAction: (OrisMenuAction) -> Unit,
    repeatMode: Int,
    getChevronRect: () -> Rect?,
    screenWidth: Dp,
    screenHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val menuItems = slots.map { it.label to it.icon }

    val density = LocalDensity.current
    // one per item, so an added item gets its own set instead of reading past the end
    val itemProgress = remember(menuItems.size) { List(menuItems.size) { Animatable(0f) } }
    val bgAlpha = remember { Animatable(0f) }
    var isRendered by remember { mutableStateOf(false) }
    val isVisible = visible()

    if (isVisible) BackHandler(onBack = onDismiss)

    LaunchedEffect(isVisible) {
        if (isVisible) {
            isRendered = true
            launch {
                bgAlpha.animateTo(
                    targetValue = ChevronMenuDim,
                    animationSpec = tween(durationMillis = 350, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            itemProgress.forEachIndexed { index, anim ->
                launch {
                    delay((menuItems.size - 1 - index) * 40L)
                    anim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.54f, stiffness = 320f)
                    )
                }
            }
        } else if (isRendered) {
            val bgJob = launch {
                bgAlpha.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 260, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
                )
            }
            val itemsJob = launch {
                val exitJobs = itemProgress.mapIndexed { index, anim ->
                    launch {
                        delay(index * 25L)
                        anim.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
                        )
                    }
                }
                exitJobs.forEach { it.join() }
            }
            bgJob.join()
            itemsJob.join()
            isRendered = false
        }
    }

    if (isRendered) {
        val chevronRect = getChevronRect()
        val chevronBottomDp = if (chevronRect != null) {
            val screenHeightPx = with(density) { screenHeight.toPx() }
            val bottomPx = (screenHeightPx - chevronRect.bottom).coerceAtLeast(0f)
            with(density) { bottomPx.toDp() }
        } else {
            (screenHeight * 0.19f) + 93.dp
        }

        val menuBottomDp = if (chevronRect != null) {
            val screenHeightPx = with(density) { screenHeight.toPx() }
            val topPx = (screenHeightPx - chevronRect.top).coerceAtLeast(0f)
            with(density) { (topPx + 14.dp.toPx()).toDp() }
        } else {
            chevronBottomDp + 48.dp
        }

        // a chevron on the screen's left opens the menu the other way round:
        // the buttons up from it on its own line, their names to their right
        val fromLeft = chevronRect != null && chevronRect.center.x < with(density) { screenWidth.toPx() } / 2f
        val chevronStartDp = with(density) { (chevronRect?.left ?: 0f).toDp() }
        val chevronSizeDp = with(density) { (chevronRect?.width ?: 0f).toDp() }.coerceAtLeast(34.dp)

        // the right edge of the chevron actually tapped, not an assumed padding
        val chevronEndDp = if (chevronRect != null) {
            val screenWidthPx = with(density) { screenWidth.toPx() }
            with(density) { (screenWidthPx - chevronRect.right).coerceAtLeast(0f).toDp() }
        } else {
            32.dp
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // read while drawing, so the dim fading in doesn't recompose the menu every frame
                .drawBehind { drawRect(Color.Black, alpha = bgAlpha.value) }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { onDismiss() })
                }
        ) {
            // the buttons stacked directly over the chevron
            Column(
                modifier = modifier
                    .then(
                        if (fromLeft) {
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = chevronStartDp + (chevronSizeDp - 34.dp) / 2, bottom = menuBottomDp)
                        } else {
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = chevronEndDp, bottom = menuBottomDp)
                        }
                    )
                    // only a list too tall for the room above the chevron scrolls, from its end; a scroll would clip the rows sliding in
                    .then(
                        if ((34.dp + MenuItemBlurRoom * 2 + 16.dp) * menuItems.size > screenHeight - menuBottomDp) {
                            Modifier.verticalScroll(rememberScrollState(), reverseScrolling = true)
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = if (fromLeft) Alignment.Start else Alignment.End
            ) {
                menuItems.forEachIndexed { index, item ->
                    val itemAnim = itemProgress[index]
                    // the spring itself is read in the row's layer, never here
                    val itemShown by remember(itemAnim) { derivedStateOf { itemAnim.value > 0.005f } }
                    if (itemShown) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .blurBleedRoom(MenuItemBlurRoom)
                                .graphicsLayer {
                                    val progress = itemAnim.value.coerceIn(0f, 1.25f)
                                    alpha = progress.coerceIn(0f, 1f)
                                    translationY = (1f - progress) * 55f
                                    val scale = (0.7f + 0.3f * progress).coerceAtLeast(0.01f)
                                    scaleX = scale
                                    scaleY = scale
                                    val blurPx = (1f - progress.coerceIn(0f, 1f)) * 20f
                                    renderEffect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                        // DECAL only exists on API 31+; keep the reference inside
                                        // the check so older devices never resolve it.
                                        BlurEffectCache.element(blurPx, android.graphics.Shader.TileMode.DECAL)?.asComposeRenderEffect()
                                    } else {
                                        null
                                    }
                                }
                                .padding(MenuItemBlurRoom)
                        ) {
                            val action = slots[index]
                            val isToggled = isActive(action)
                            val label: @Composable () -> Unit = {
                                Text(
                                    text = item.first,
                                    style = chevronMenuLabelStyle(Color.White, 14.sp),
                                    modifier = Modifier.padding(start = if (fromLeft) 4.dp else 0.dp, end = if (fromLeft) 0.dp else 4.dp)
                                )
                            }

                            val iconTint = if (isToggled) Color.White else Color.White.copy(alpha = 0.85f)
                            val containerColor = if (isToggled) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.16f)

                            if (!fromLeft) label()
                            PressScaleActionButton(
                                icon = item.second,
                                label = item.first,
                                tint = iconTint,
                                containerColor = containerColor,
                                badgeText = if (action == OrisMenuAction.REPEAT &&
                                    repeatMode == Player.REPEAT_MODE_ONE
                                ) "1" else null,
                                onClick = {
                                    when (action) {
                                        // toggles stay open, so the change shows on the button
                                        OrisMenuAction.REPEAT,
                                        OrisMenuAction.SHUFFLE -> onAction(action)
                                        else -> { onDismiss(); onAction(action) }
                                    }
                                }
                            )
                            if (fromLeft) label()
                        }
                    }
                }
            }

            // the menu's own chevron over the dim, directly tappable
            Box(
                modifier = Modifier
                    .then(
                        if (fromLeft) {
                            Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = chevronStartDp, bottom = chevronBottomDp)
                        } else {
                            Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = chevronEndDp, bottom = chevronBottomDp)
                        }
                    )
            ) {
                OverlayChevron(
                    open = isVisible,
                    onClick = onDismiss,
                    size = if (fromLeft) chevronSizeDp else 34.dp,
                )
            }
        }
    }
}

// the menu's own chevron over the dim, apart so its colour fade recomposes only this button
@Composable
private fun OverlayChevron(open: Boolean, onClick: () -> Unit, size: Dp) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (open) 180f else 0f,
        label = "overlayChevronRot",
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f)
    )
    val chevronScale by animateFloatAsState(
        targetValue = if (open) 0.86f else 1f,
        label = "overlayChevronScale",
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 380f)
    )
    val overlayChevronBgColor by animateColorAsState(
        targetValue = if (open) Color.White.copy(alpha = 0.32f) else Color.White.copy(alpha = 0.15f),
        label = "overlayChevronBgColor",
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
    )
    val overlayChevronTint by animateColorAsState(
        targetValue = if (open) Color.White else Color.White.copy(alpha = 0.90f),
        label = "overlayChevronTint",
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
    )
    PressScaleActionButton(
        icon = R.drawable.flagship_expand_less,
        label = if (open) "Close menu" else "Open menu",
        tint = overlayChevronTint,
        containerColor = overlayChevronBgColor,
        onClick = onClick,
        size = size,
        modifier = Modifier.graphicsLayer {
            rotationZ = chevronRotation
            scaleX = chevronScale
            scaleY = chevronScale
        }
    )
}
