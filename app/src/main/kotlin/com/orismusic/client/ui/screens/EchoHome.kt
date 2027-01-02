package com.orismusic.client.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.ui.launch.launchMarkTarget
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.music.innertube.models.SongItem
import com.orismusic.client.ui.components.Artwork
import kotlinx.coroutines.delay

/*
 * HomeShortcutTile, GridItem and ListItem in its ui/component, the hero carousel
 * in ui/screens/HomeScreen.kt and the constants in its Dimensions.kt.
 */
object EchoDims {
    val Grid = 128.dp
    val ListRow = 54.dp
    val ListThumb = 42.dp
    val Thumb = 6.dp
    val AppBar = 64.dp
    val Hero = 360.dp
}

@Composable
fun EchoTopBar(
    onSettings: () -> Unit,
    onLogoLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    titleShown: Boolean = false,
    onProfile: () -> Unit = {},
    // The bar's word once the page scrolls under it. It used to say "Home" on every page this bar
    // appears on, so a mood's shelves scrolled under a bar that named a different page.
    title: String = "Home",
) {
    val haptic = LocalHapticFeedback.current
    // the logo gives way to a plain "Home" once the feed scrolls under the bar; each side blurs out as the other comes in
    val swap by androidx.compose.animation.core.animateFloatAsState(
        if (titleShown) 1f else 0f, androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bar swap",
    )
    val canBlur = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    Row(
        modifier.fillMaxWidth().stableStatusBarsPadding().height(EchoDims.AppBar).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // The long press opens the home menu; a tap has nothing behind it, so it draws no
            // ripple rather than promising an action that never comes.
            Modifier.weight(1f).combinedClickable(
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLogoLongPress()
            }),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.graphicsLayer {
                    // The logo is gone before the title arrives: at a straight cross fade both sat in
                    // the same slot at half opacity, so the scrolled bar read as two words on top of
                    // each other instead of one giving way to the other.
                    alpha = (1f - swap * 1.8f).coerceIn(0f, 1f)
                    val k = 1f - swap * 0.25f
                    scaleX = k; scaleY = k
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    if (canBlur && swap > 0.02f) {
                        val r = swap * 15.dp.toPx()
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Decal)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (com.orismusic.client.settings.HomeSettings.logo) {
                    OrisLogo(Modifier.size(28.dp).launchMarkTarget())
                    Spacer(Modifier.width(10.dp))
                }
                Text("Oris", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    alpha = ((swap - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    if (canBlur && swap < 0.98f) {
                        val r = (1f - swap) * 15.dp.toPx()
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Decal)
                    }
                },
            )
        }
        if (com.orismusic.client.settings.ProfileSettings.homeDisc) {
            if (com.orismusic.client.settings.ProfileSettings.hasPhoto) {
                ProfileBadge(
                    com.orismusic.client.settings.ProfileSettings.display, 36.dp,
                    Modifier.clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onProfile),
                )
            } else if (com.orismusic.client.settings.ProfileSettings.name.isBlank()) {
                // Nobody has set a name yet, so there is no initial to draw. This used to print the
                // first letter of "Listener", which is where the lone "L" in the corner came from.
                // Until there is a name, the corner carries the app's own mark.
                Box(
                    Modifier.clickable(onClick = onProfile).padding(horizontal = 8.dp, vertical = 6.dp),
                    contentAlignment = androidx.compose.ui.Alignment.Center,
                ) {
                    com.orismusic.client.ui.screens.OrisLogo(Modifier.size(24.dp))
                }
            } else {
                // No disc behind it: the initial is the mark, on the page, with no fill.
                Text(
                    com.orismusic.client.settings.ProfileSettings.display.trim().take(1).uppercase(),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.clickable(onClick = onProfile).padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
    }
}

@Composable
fun EchoTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onPlayAll: (() -> Unit)? = null,
    /** Where the page edge is on this screen: the words start 12dp inside it. */
    pageInset: androidx.compose.ui.unit.Dp = 24.dp,
) {
    Row(
        // One margin for every section on the page, and room above the words so a shelf reads as
        // its own thing rather than as a caption on the shelf before it.
        // The section line, measured the way Mochy measures it (HomeCards.kt 121-183): the words
        // start on the 36dp page inset, the tap area bleeds 12dp past them, and the line sits close
        // to its shelf rather than floating between two of them.
        modifier.fillMaxWidth().padding(start = pageInset, end = pageInset, top = 18.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.Center) {
            // A small label over the title, at 45% ink, then the title at 16/19 bold and -0.06em:
            // a shelf announces itself in two weights instead of one shout.
            if (subtitle != null) Text(
                subtitle,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                fontSize = 12.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.24).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                title,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.69f),
                fontSize = 16.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.96).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // No filled disc at the end of a section line: a bare mark, the same weight as the chevron
        // Mochy puts there, so the line stays type and not a toolbar.
        if (onPlayAll != null) Box(
            Modifier.size(28.dp).pressClickable(onClick = onPlayAll),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                com.orismusic.client.ui.theme.OrisIcons.PlayArrow,
                contentDescription = "Play all",
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun <E> EchoChips(
    chips: List<Pair<E, String>>,
    current: E?,
    onUpdate: (E) -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
) {
    val ribbon = rememberScrollState()
    val reduced = com.orismusic.client.ui.components.rememberReducedMotion()
    // A ribbon that drifts on its own, the way Aether's mood capsules do (ui/home/Home.kt:303+):
    // slow enough to read as it passes, stopping the moment a finger is on it and easing back into
    // the drift after. With five chips it never gets far, so it walks to the end and back rather
    // than looping - a jump back to the start would read as a glitch, not a drift.
    val held by ribbon.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(chips.size, held, reduced) {
        if (reduced || held) return@LaunchedEffect
        while (true) {
            if (ribbon.maxValue > 0) {
                ribbon.animateScrollTo(ribbon.maxValue, androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing))
                delay(1400)
                ribbon.animateScrollTo(0, androidx.compose.animation.core.tween(9000, easing = androidx.compose.animation.core.LinearEasing))
                delay(1400)
            } else {
                delay(600)
            }
        }
    }
    Row(
        modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp).horizontalScroll(ribbon),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(20.dp))
        if (leading != null) {
            leading()
            Spacer(Modifier.width(8.dp))
        }
        chips.forEach { (value, label) ->
            val selected = current == value
            val bg by androidx.compose.animation.animateColorAsState(
                if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                animationSpec = androidx.compose.animation.core.tween(180), label = "chip bg",
            )
            val ink by androidx.compose.animation.animateColorAsState(
                if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                animationSpec = androidx.compose.animation.core.tween(180), label = "chip ink",
            )
            val edge by androidx.compose.animation.animateColorAsState(
                if (selected) Color.Transparent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f),
                animationSpec = androidx.compose.animation.core.tween(180), label = "chip edge",
            )
            Box(
                Modifier
                    .height(34.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(bg)
                    .border(1.dp, edge, RoundedCornerShape(17.dp))
                    .pressClickable(onClick = { onUpdate(value) })
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontSize = 13.sp,
                    lineHeight = 16.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                    color = ink,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(10.dp))
        }
    }
}

@Composable
fun EchoSurpriseButton(onClick: () -> Unit) {
    // A bare mark on the page, not a filled disc: the app is marks, and a filled circle here was the
    // last button that still looked like a button.
    Box(
        Modifier.size(36.dp).combinedClickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(com.orismusic.client.ui.theme.OrisIcons.Shuffle, contentDescription = "Surprise me", Modifier.size(21.dp)) }
}

@Composable
fun EchoShortcutTile(title: String, thumbnail: String?, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(8.dp)).combinedClickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Artwork(thumbnail, Modifier.size(56.dp), RoundedCornerShape(8.dp), title, px = 226)
        Text(
            title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
    }
}

@Composable
fun EchoShortcuts(entries: List<Triple<String, String?, () -> Unit>>, modifier: Modifier = Modifier) {
    // A shelf like every other shelf: one row of covers with a title under each. The two-column grid
    // it used to be was the only grid on Home and read like a search result inside a page of shelves.
    androidx.compose.foundation.lazy.LazyRow(modifier.fillMaxWidth()) {
        items(entries.size) { index ->
            val (title, thumb, onClick) = entries[index]
            EchoGridItem(title = title, subtitle = null, thumbnail = thumb, onClick = onClick)
        }
    }
}

@Composable
fun EchoGridItem(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    thumbModifier: Modifier = Modifier,
    onClick: () -> Unit,
    // A row can ask for a wider card than the grid's default: the lead shelf needs covers that
    // read from across a room, and a thumbnail size there is what made the page feel like a list.
    cardWidth: androidx.compose.ui.unit.Dp? = null,
    titleLines: Int = 1,
    // The card's words, when the page they sit on decides them. On Home the page is the cover's
    // own colour, and the theme's ink there read as grey next to the same card above it: one
    // element wearing two inks on one page. Null keeps the theme, for every page that is a page.
    ink: Color? = null,
) {
    val haptic = LocalHapticFeedback.current
    val cover = cardWidth ?: com.orismusic.client.settings.HomeSettings.coverSize.dp(EchoDims.Grid.value.toInt())
    Column(
        modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick?.let { l -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); l() } },
        ).padding(12.dp).width(cover),
    ) {
        // The art fills the card. A 16:9 still with black bars baked in used to sit letterboxed
        // inside a taller card, which read as a card with two black bands in it rather than a cover.
        Artwork(
            thumbnail, thumbModifier.size(cover),
            if (circle) CircleShape else RoundedCornerShape(EchoDims.Thumb), title, px = 400,
            deletterbox = true,
        )
        Spacer(Modifier.height(7.dp))
        // Card type from Mochy's home frames (HomeCards.kt 78-86): SemiBold 14/17 at -0.03em over a
        // Medium 12/15 at -0.02em. Two tight lines under a cover read as one block of information;
        // the theme's bodyLarge at a theme weight was what made every shelf look assembled.
        Text(
            title,
            color = ink ?: Color.Unspecified,
            fontSize = 14.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.42).sp,
            maxLines = titleLines, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
        )
        if (!subtitle.isNullOrEmpty()) Text(
            subtitle,
            color = ink?.copy(alpha = 0.72f) ?: MaterialTheme.colorScheme.secondary,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.24).sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * One card from a shelf at the size Home gives its lead row: a 240dp cover, the title on two
 * lines and a second line for who made it. The grid card is a thumbnail; this one is the
 * shelf's subject, so it gets the room, a heavier title and the artwork's own corners.
 */
@Composable
fun EchoBigCard(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    modifier: Modifier = Modifier,
    circle: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    thumbModifier: Modifier = Modifier,
    onClick: () -> Unit,
    // The card's words, when the page they sit on decides them: same rule as EchoGridItem.
    ink: Color? = null,
) {
    val haptic = LocalHapticFeedback.current
    val side = 240.dp
    Column(
        modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick?.let { l -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); l() } },
        ).padding(12.dp).width(side),
    ) {
        Artwork(
            thumbnail, thumbModifier.size(side),
            if (circle) CircleShape else RoundedCornerShape(24.dp), title, px = 600,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            color = ink ?: Color.Unspecified,
            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth(),
        )
        if (!subtitle.isNullOrEmpty()) Text(
            subtitle, style = MaterialTheme.typography.bodyMedium,
            color = ink?.copy(alpha = 0.72f) ?: MaterialTheme.colorScheme.secondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A song row on the shared ramp: 54dp tall, 42dp cover at the row's 14dp radius, 14/17 title over a 12/15 line. */
@Composable
fun EchoListItem(
    title: String,
    subtitle: String?,
    thumbnail: String?,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        Modifier.padding(vertical = 2.dp).padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(12.dp))
            .then(modifier)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { l -> { haptic.performHapticFeedback(HapticFeedbackType.LongPress); l() } },
            )
            .height(EchoDims.ListRow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = 12.dp, top = 6.dp, end = 6.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
            Artwork(thumbnail, Modifier.size(EchoDims.ListThumb), com.orismusic.client.ui.theme.OrisShapes.RowThumb, title, px = 160)
        }
        Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.42).sp,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrEmpty()) Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = (-0.24).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        trailing()
    }
}

@Composable
fun EchoMoreButton(onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    IconButton(onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onClick() }) {
        Icon(com.orismusic.client.ui.theme.OrisIcons.MoreVert, contentDescription = "More")
    }
}

/** Echo's hero carousel: one centred card per song, 8dp apart, advancing every five seconds. */
/** Pager adaptation of Echo's hero: same 360dp height, 16dp padding, 8dp spacing, 5s advance and bottom scrim. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EchoHeroCarousel(
    songs: List<SongItem>,
    modifier: Modifier = Modifier,
    onPlay: (SongItem) -> Unit,
    onMenu: (SongItem) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val current by rememberUpdatedState(songs)
    val state = rememberPagerState { current.size }
    val ids = songs.map { it.id }
    LaunchedEffect(state, ids) {
        if (state.currentPage >= current.size) state.scrollToPage(0)
        while (true) {
            delay(5000)
            val size = current.size
            if (size > 1 && !state.isScrollInProgress) state.animateScrollToPage((state.currentPage + 1) % size)
        }
    }
    val shape = RoundedCornerShape(28.dp)
    HorizontalPager(
        state = state,
        contentPadding = PaddingValues(horizontal = 16.dp),
        pageSpacing = 8.dp,
        modifier = modifier.fillMaxWidth().height(EchoDims.Hero),
    ) { index ->
        val song = songs.getOrNull(index) ?: return@HorizontalPager
        Box(
            Modifier.fillMaxSize()
                .clip(shape)
                .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
                .combinedClickable(
                    onClick = { onPlay(song) },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onMenu(song) },
                ),
        ) {
            Artwork(song.thumbnail, Modifier.fillMaxSize(), RoundedCornerShape(0.dp), song.title, uncropped = true)
            Box(
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.7f))),
                ),
            )
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                Text(
                    song.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    song.artists.joinToString { it.name }, style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The Home bar's trick, reusable on other screens: the logo shrinks and blurs into the
 *  screen's title as the list scrolls under it. Unlike EchoTopBar it takes the title and a
 *  trailing slot, and it applies no status-bar padding, the caller owns the insets. */
@Composable
fun EchoTitleBar(
    title: String,
    titleShown: Boolean,
    modifier: Modifier = Modifier,
    onLogoLongPress: () -> Unit = {},
    restLabel: String = "Oris",
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    // In the brutalist Look the bar is type over rules: the mark in mono, the page title huge in the
    // bold face, and hairlines closing both. No logo blur, no collapse animation.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        androidx.compose.foundation.layout.Column(modifier.fillMaxWidth()) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // A subpage's way back is the leftmost thing in the bar, before the mark: it is
                // navigation, not one of the actions on the right.
                leading?.invoke()
                Text(
                    "ORIS",
                    color = androidx.compose.ui.graphics.Color(0xFF101010),
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 4.sp,
                )
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                trailing?.invoke()
            }
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)),
            )
            Text(
                title.uppercase(),
                color = androidx.compose.ui.graphics.Color(0xFF101010),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                fontSize = 40.sp,
                lineHeight = 42.sp,
                letterSpacing = (-1).sp,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 16.dp),
            )
            androidx.compose.foundation.layout.Box(
                Modifier.fillMaxWidth().height(1.dp).background(androidx.compose.ui.graphics.Color(0xFF101010)),
            )
        }
        return
    }
    val haptic = LocalHapticFeedback.current
    val swap by androidx.compose.animation.core.animateFloatAsState(
        if (titleShown) 1f else 0f, androidx.compose.animation.core.tween(500, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bar swap",
    )
    val canBlur = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    Row(
        modifier.fillMaxWidth().height(EchoDims.AppBar).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // The long press opens the home menu; a tap has nothing behind it, so it draws no
            // ripple rather than promising an action that never comes.
            Modifier.weight(1f).combinedClickable(
                interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = {},
                onLongClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress); onLogoLongPress()
            }),
            contentAlignment = Alignment.CenterStart,
        ) {
            Row(
                Modifier.graphicsLayer {
                    alpha = 1f - swap
                    val k = 1f - swap * 0.25f
                    scaleX = k; scaleY = k
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                    if (canBlur && swap > 0.02f) {
                        val r = swap * 15.dp.toPx()
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Decal)
                    }
                },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (com.orismusic.client.settings.HomeSettings.logo) {
                    OrisLogo(Modifier.size(28.dp).launchMarkTarget())
                    Spacer(Modifier.width(10.dp))
                }
                Text(restLabel, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.graphicsLayer {
                    alpha = swap
                    if (canBlur && swap < 0.98f) {
                        val r = (1f - swap) * 15.dp.toPx()
                        renderEffect = androidx.compose.ui.graphics.BlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Decal)
                    }
                },
            )
        }
        trailing?.invoke()
    }
}

/** The frosted strip behind a pinned top block: it draws only what the glass recorded, the
 *  scrollable content, strongest at the top edge with a page-coloured scrim over it. */
@Composable
fun EchoGlassBackdrop(
    state: com.orismusic.client.ui.glass.GlassState,
    fade: () -> Float,
    pageColor: Color,
    modifier: Modifier = Modifier,
) {
    val mask = androidx.compose.runtime.remember {
        Brush.verticalGradient(
            0f to Color.Black,
            0.66f to Color.Black,
            1f to Color.Transparent,
        )
    }
    // Under the glass look this strip is a surface with the page behind it, not a painted band
    // over the page: the foundation drops to a thin tint and the scrim over it to about a fifth,
    // which is what lets the covers frost as they pass under the bar on every screen that uses it.
    val glass = com.orismusic.client.ui.theme.LocalGlassLook.current
    Box(modifier) {
        Box(Modifier.matchParentSize().graphicsLayer { alpha = fade() }) {
            com.orismusic.client.ui.glass.GlassPillBackground(
                state = state,
                blurRadius = { 50f * fade() },
                foundationColor = if (glass) pageColor.copy(alpha = 0.20f) else pageColor,
                mask = mask,
                progressive = if (android.os.Build.VERSION.SDK_INT >= 33) com.orismusic.client.ui.glass.BlurDirection.BottomToTop else null,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(Modifier.matchParentSize().drawBehind {
            drawRect(
                Brush.verticalGradient(
                    0f to pageColor.copy(alpha = if (glass) 0.22f else 0.55f),
                    1f to Color.Transparent,
                ),
                alpha = fade(),
            )
        })
    }
}
