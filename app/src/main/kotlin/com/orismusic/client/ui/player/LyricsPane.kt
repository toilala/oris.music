package com.orismusic.client.ui.player

import com.orismusic.client.ui.components.entrance
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.lyrics.share.LYRICS_SHARE_LINE_LIMIT
import com.orismusic.client.lyrics.share.LyricsSelectionState
import com.orismusic.client.lyrics.share.LyricsShareDialog
import com.orismusic.client.lyrics.share.selectedLyricsText
import com.orismusic.client.lyrics.share.shareImage
import com.orismusic.client.lyrics.share.shareText
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.*
import com.orismusic.client.ui.player.skin.drawChosenSeek
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch
import com.orismusic.client.settings.LyricAnim
import com.orismusic.client.settings.LyricsPreferences
import com.orismusic.client.ui.screens.LyricsProviderSettings
import com.orismusic.client.lyrics.*
import com.orismusic.client.lyrics.romanize.LyricsRomanizer
import com.orismusic.client.playback.PlayerConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asComposeRenderEffect
import com.orismusic.client.ui.glass.agslRenderEffect
import com.orismusic.client.ui.glass.createAgslShader
import com.orismusic.client.ui.glass.setAgslUniform
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
/** A custom lyric colour nudged away from the backdrop when it would blend into it. */
private fun readableLyricColour(custom: Color, backdrop: Color, fallback: Color): Color {
    val dr = custom.red - backdrop.red
    val dg = custom.green - backdrop.green
    val db = custom.blue - backdrop.blue
    val dist = kotlin.math.sqrt(dr * dr + dg * dg + db * db)
    fun lum(c: Color) = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
    return if (dist < 0.22f || kotlin.math.abs(lum(custom) - lum(backdrop)) < 0.12f) lerp(custom, fallback, 0.75f) else custom
}

/** WCAG relative luminance, so a lyric colour is judged the way an eye judges it. */
private fun relativeLuminance(c: Color): Float {
    fun channel(v: Float) = if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
    return 0.2126f * channel(c.red) + 0.7152f * channel(c.green) + 0.0722f * channel(c.blue)
}

private fun contrastRatio(a: Color, b: Color): Float {
    val la = relativeLuminance(a)
    val lb = relativeLuminance(b)
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/** The colour actually behind the lyrics: the artwork wash the pane paints over its surface. */
@Composable
private fun lyricsBackdrop(glow: Color, wash: Float): Color =
    lerp(MaterialTheme.colorScheme.surface, glow, (0.8f * wash).coerceIn(0f, 1f))

/**
 * A lyric colour that cannot be read on the real backdrop falls back to the theme text colour.
 * The check is made on the colour as it is actually drawn, so the dimmed line is judged dimmed.
 */
private fun legibleLyricColour(colour: Color, backdrop: Color, alpha: Float, fallback: Color): Color {
    val drawn = lerp(backdrop, colour, alpha.coerceIn(0f, 1f))
    return if (contrastRatio(drawn, backdrop) >= 3f) colour else fallback
}

/** Cover colours read dark on most artwork. With the lighter option on, the accent is lifted toward
 *  white while keeping its hue, and the contrast guard that follows still decides whether the result
 *  is usable: a lift that fails the bar falls back to the theme colour rather than going pale grey. */
private fun coverAccent(colour: Color): Color =
    if (com.orismusic.client.settings.PlayerSettings.lyricsLighter) lerp(colour, Color.White, 0.45f) else colour

/** The sung line's accent from the lyrics colour setting: plain, artwork-derived, or a guarded custom colour. */
@Composable
private fun lyricColourAccent(artworkGlow: Color, backdrop: Color): Color {
    val mode = com.orismusic.client.settings.PlayerSettings.lyricsColourMode
    return when (mode) {
        com.orismusic.client.settings.LyricsColourMode.Off -> PlayerTextButtonColor
        com.orismusic.client.settings.LyricsColourMode.FromTheCover ->
            legibleLyricColour(coverAccent(artworkGlow), backdrop, 1f, PlayerTextButtonColor)
        com.orismusic.client.settings.LyricsColourMode.Custom ->
            legibleLyricColour(
                readableLyricColour(Color(com.orismusic.client.settings.PlayerSettings.lyricsCustomColour), artworkGlow, PlayerTextButtonColor),
                backdrop, 1f, PlayerTextButtonColor,
            )
    }
}

@Composable
fun LyricsPane(connection: PlayerConnection, onClose: () -> Unit, embedded: Boolean = false, onImmersiveChange: (Boolean) -> Unit = {}, modifier: Modifier = Modifier, pageProgress: () -> Float = { 1f }, morph: CardMorphState? = null, debugPositionMs: Long? = null) {
    // In the brutalist Look the words are a page of type, not a card that flies out of the player,
    // so the whole morphing pane is replaced rather than restyled inside.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        BrutalistLyrics(connection, onClose, modifier)
        return
    }
    val metadata by connection.currentMetadata.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val duration by connection.duration.collectAsState()
    val durationSeconds = (duration.coerceAtLeast(0) / 1000).toInt()
    val id = connection.player.currentMediaItem?.mediaId.orEmpty()
    val title = metadata?.title?.toString().orEmpty()
    val artist = metadata?.artist?.toString().orEmpty()
    val album = metadata?.albumTitle?.toString().orEmpty()
    var source by rememberSaveable { mutableStateOf("automatic") }
    val context = LocalContext.current
    val preferences = remember(context) { LyricsPreferences(context) }
    var options by remember { mutableStateOf(preferences.read()) }
    var showProviderSettings by rememberSaveable { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    if (showProviderSettings) {
        // A full-screen window of its own: inside the player the page would be squeezed into the lyrics area.
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { options = preferences.read(); showProviderSettings = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                LyricsProviderSettings(onBack = { options = preferences.read(); showProviderSettings = false })
            }
        }
    }
    val sourceName = LyricsSources.find(source)?.name ?: "Automatic"
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var document by remember(id, source, options) {
        mutableStateOf(LyricsRepository.cached(id, title, artist, album, durationSeconds, source, options))
    }
    var expanded by remember { mutableStateOf(false) }
    var sourceSheet by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    // scroll, the player's controls slide away; an upward scroll brings them back. Programmatic
    // auto-scrolls are reference-counted out of the check.
    var immersive by remember { mutableStateOf(false) }
    var autoScrollCount by remember { mutableIntStateOf(0) }
    val listDragged by list.interactionSource.collectIsDraggedAsState()
    val userScrolling by remember { derivedStateOf { listDragged || (list.isScrollInProgress && autoScrollCount == 0) } }
    DisposableEffect(Unit) { onDispose { onImmersiveChange(false) } }
    LaunchedEffect(immersive) { if (embedded) onImmersiveChange(immersive) }
    LaunchedEffect(immersive, list, embedded) {
        if (immersive || !embedded) return@LaunchedEffect
        snapshotFlow { userScrolling }.collectLatest { scrolling ->
            if (!scrolling) {
                delay(3_500L)
                if (com.orismusic.client.settings.PlayerSettings.lyricsImmersive) immersive = true
            }
        }
    }
    LaunchedEffect(list, embedded) {
        if (!embedded) return@LaunchedEffect
        var previous = -1L
        snapshotFlow { list.firstVisibleItemIndex.toLong() * 1_000_000L + list.firstVisibleItemScrollOffset }.collect { now ->
            val last = previous
            previous = now
            if (last < 0L || autoScrollCount > 0) return@collect
            val delta = now - last
            if (delta > 6L) { if (com.orismusic.client.settings.PlayerSettings.lyricsImmersive) immersive = true } else if (delta < -6L) immersive = false
        }
    }
    val shareSelection = remember(id) { LyricsSelectionState() }
    var shareDialogText by remember(id) { mutableStateOf<String?>(null) }
    if (!embedded) com.orismusic.client.ui.components.rememberBackProgress(true) { onClose() }
    BackHandler(enabled = shareSelection.isActive) { shareSelection.clear() }
    // One load per track, made with that track's settled metadata: firing straight at the
    // media-id change raced the metadata and duration updates, and a lookup made with the
    // previous song's fields or no duration could come back empty and stick on "no lyrics".
    LaunchedEffect(id, source, retry, options) {
        if (document != null) return@LaunchedEffect
        val settled = withTimeoutOrNull(2_500) {
            snapshotFlow {
                Triple(
                    metadata?.title?.toString().orEmpty(),
                    metadata?.artist?.toString().orEmpty(),
                    (duration.coerceAtLeast(0) / 1000).toInt(),
                )
            }.first { (t, _, d) -> t.isNotBlank() && d > 0 }
        }
        val settledTitle = settled?.first ?: title
        if (id.isBlank() || settledTitle.isBlank()) return@LaunchedEffect
        loading = true
        try {
            document = LyricsRepository.load(
                id,
                settledTitle,
                settled?.second ?: artist,
                metadata?.albumTitle?.toString().orEmpty(),
                settled?.third ?: durationSeconds,
                source,
                options,
            )
        } catch (cancelled: CancellationException) { throw cancelled }
        finally { loading = false }
    }
    // A plain-text answer that is upgraded to timed lyrics while the panel is open, with no reload.
    LaunchedEffect(id, source, options) {
        com.orismusic.client.lyrics.LyricsRepository.upgrades.collectLatest { (key, upgraded) ->
            if (key == com.orismusic.client.lyrics.LyricsRepository.keyOf(id, source, options)) document = upgraded
        }
    }
    val lyricOffset = com.orismusic.client.settings.LyricTiming.offset(id)
    val active = document?.let { activeLyric(it.lines, position + lyricOffset) } ?: -1
    // An untimed sheet has no sung line; the estimate is what the list follows and what it marks.
    val plainActive = if (document?.timed == true) -1 else document?.let { plainAnchorRow(it.lines, position + lyricOffset, duration.coerceAtLeast(0L)) } ?: -1
    val romanizedLines = rememberRomanizedLines(document)
    val lyricLines = rememberTranslatedLines(id, romanizedLines ?: document?.lines, document?.timed == true)
        ?: romanizedLines ?: (document?.lines ?: emptyList())
    val rows = remember(lyricLines) { buildLyricRows(lyricLines) }
    val useAgent = remember(lyricLines) { usesAgentAlignment(lyricLines) }
    val mirrored = lyricsReadRtl(lyricLines) != (LocalLayoutDirection.current == LayoutDirection.Rtl)
    val posState = rememberUpdatedState(position + lyricOffset)
    // Frame-accurate, so the sung-word sweep and the gap dots glide at the display's rate
    // instead of stepping with the 500ms position poller.
    val positionProvider = remember(id) {
        // The debug check can pin a mid-song position so frames reproduce a real open.
        if (debugPositionMs != null) {
            // Pinned, not advancing: frame captures reproduce the same sung state every run.
            val provider: () -> Long = { debugPositionMs }
            provider
        } else PlaybackClock(connection) { com.orismusic.client.settings.LyricTiming.offset(id).toLong() }
    }
    // What the card is showing: the page's copy of it (a line, or the dots of a gap) is what the card grows into.
    val cardSlot = tickerSlot(lyricLines, position + lyricOffset)
    val cardLine = if (cardSlot.kind == TickerSlot.LINE) cardSlot.index else -1
    val cardGap = if (cardSlot.kind == TickerSlot.GAP) cardSlot.index else Int.MIN_VALUE
    val rowOfLine = remember(rows) {
        val map = IntArray(lyricLines.size) { -1 }
        rows.forEachIndexed { i, row -> if (row is LyricRowItem.Line && row.index >= 0 && row.index < map.size) map[row.index] = i }
        map
    }
    val cardLineRow = rowOfLine.getOrNull(cardLine) ?: -1
    if (morph != null) {
        LaunchedEffect(morph, rows) {
            // A line or a gap row claims the anchor itself as it's placed; clearing it then raced that claim and lost the flight.
            snapshotFlow { tickerSlot(lyricLines, posState.value).kind }.collect { kind ->
                if (kind != TickerSlot.LINE && kind != TickerSlot.GAP) morph.pageLyricAnchor = Offset.Unspecified
            }
        }
    }
    val activeGap = if (document?.timed != true) Int.MIN_VALUE else activeGapAfterIndex(rows, position + lyricOffset)
    // The sung line rests just under the top of the list: 5.5% of its height, at least 72dp.
    val minPastPx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    val stagger = remember(rows) { LyricsStagger(rows.size + 1) }
    LaunchedEffect(stagger) { stagger.run() }
    // Follow playback: the sung line rests one row from the top. A user scroll pauses
    // following; a few idle seconds hand the list back to the song.
    var followPlayback by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(list) {
        snapshotFlow { userScrolling }.collect { if (it) followPlayback = false }
    }
    LaunchedEffect(followPlayback, list) {
        if (followPlayback) return@LaunchedEffect
        snapshotFlow { userScrolling }.collectLatest { scrolling ->
            if (!scrolling) {
                delay(3_500L)
                followPlayback = true
            }
        }
    }
    LaunchedEffect(followPlayback, lyricLines) {
        if (!com.orismusic.client.settings.PlayerSettings.lyricsAutoScroll || !followPlayback) return@LaunchedEffect
        snapshotFlow { document?.let { lyricAnchorRow(it.lines, position + lyricOffset, duration.coerceAtLeast(0L)) } ?: -1 }.collectLatest { target ->
            if (target !in lyricLines.indices) return@collectLatest
            val targetRow = rowOfLine.getOrNull(target) ?: return@collectLatest
            val restingOffset = maxOf(list.layoutInfo.viewportSize.height * 0.055f, minPastPx).toInt()
            autoScrollCount++
            try {
                val layoutInfo = list.layoutInfo
                val visible = layoutInfo.visibleItemsInfo.firstOrNull { it.index == targetRow }
                if (visible == null) {
                    // Far jump: land near the target, then glide the last few rows, so a long
                    // seek doesn't compose every row it passes.
                    val firstVisible = list.firstVisibleItemIndex
                    if (kotlin.math.abs(targetRow - firstVisible) > 8) {
                        val staging = (targetRow + if (targetRow > firstVisible) -4 else 4)
                            .coerceIn(0, (rows.size - 1).coerceAtLeast(0))
                        list.scrollToItem(staging, 0)
                    }
                    list.animateScrollToItem(targetRow, scrollOffset = -restingOffset)
                } else {
                    val current = visible.offset - layoutInfo.viewportStartOffset
                    // A gap row above the target collapses during this same scroll and lifts the
                    // target by its height; scroll only the rest or the line overshoots.
                    val collapsing = layoutInfo.visibleItemsInfo
                        .filter { it.index < targetRow && rows.getOrNull(it.index) is LyricRowItem.Gap }
                        .sumOf { it.size }
                    val distance = (current - restingOffset - collapsing).toFloat()
                    stagger.anchorRow = targetRow
                    list.scroll {
                        var previous = 0f
                        androidx.compose.animation.core.animate(
                            initialValue = 0f,
                            targetValue = distance,
                            animationSpec = tween(InterludeCollapseMs, easing = InterludeCollapseEasing),
                        ) { value, _ ->
                            val consumed = scrollBy(value - previous)
                            previous += consumed
                            if (consumed != 0f) {
                                for (item in list.layoutInfo.visibleItemsInfo) {
                                    if (item.index > targetRow) stagger.holdBack(item.index, consumed)
                                }
                            }
                        }
                    }
                }
            }
            finally { autoScrollCount-- }
        }
    }
    val artUrl = metadata?.artworkUri?.toString()
    val glow by androidx.compose.animation.animateColorAsState(
        com.orismusic.client.ui.components.rememberArtworkColor(artUrl) ?: MaterialTheme.colorScheme.surfaceContainerHigh,
        label = "lyrics glow")
    val look = com.orismusic.client.settings.AppearanceSettings
    val wash = if (look.adaptiveBackground && look.backgroundMode != com.orismusic.client.settings.BackgroundMode.Solid) look.intensity else 0f
    val lyricBackdrop = lyricsBackdrop(glow, wash)
    val lyricAccent = lyricColourAccent(glow, lyricBackdrop)
        val sourceMenu: @Composable (String) -> Unit = { label ->
                Box {
                    TextButton(onClick = { expanded = true }) { Text(label, style = if (embedded) MaterialTheme.typography.labelLarge else LocalTextStyle.current, color = if (embedded) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary) }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("Automatic") }, onClick = { source = "automatic"; expanded = false })
                        DropdownMenuItem(text = { Text("Provider settings") }, onClick = { expanded = false; showProviderSettings = true })
                        HorizontalDivider()
                        options.ordered().forEach { provider ->
                            val enabled = provider.available && provider.id !in options.disabled
                            DropdownMenuItem(text = { Text(provider.name + if (enabled) "" else " (disabled)") },
                                enabled = enabled, onClick = { source = provider.id; expanded = false })
                        }
                    }
                }
        }
    if (sourceSheet) LyricsSourceSheet(
        songId = id, title = title, artist = artist, album = album, durationSeconds = durationSeconds,
        options = options, source = source,
        onPick = { source = it; sourceSheet = false },
        onProviderSettings = { sourceSheet = false; showProviderSettings = true },
        onDismiss = { sourceSheet = false },
    )
    Surface(Modifier.fillMaxSize(), color = if (embedded) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background) {
        Column(modifier.fillMaxSize()
            .then(if (embedded) Modifier else Modifier
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(glow.copy(alpha = 0.8f * wash), androidx.compose.ui.graphics.Color.Transparent)))
                .stableStatusBarsPadding().navigationBarsPadding())) {
            if (!embedded) Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("Back to player") }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    sourceMenu(sourceName)
                }
            }
            if (embedded && id.isNotBlank() && com.orismusic.client.settings.PlayerSettings.lyricsSourceChip) Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (document?.source ?: sourceName) + " \u25BE",
                    Modifier.clickable { sourceSheet = true }.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall, color = PlayerTextButtonColor.copy(alpha = 0.55f),
                )
            }
            if (!embedded) {
            Text("Lyrics", Modifier.padding(horizontal=24.dp), style=MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary)
            Text(title.ifBlank { "No song selected" }, Modifier.padding(horizontal=24.dp), style = MaterialTheme.typography.titleLarge, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(artist, Modifier.padding(horizontal=24.dp, vertical=2.dp), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            when {
                loading -> LinearProgressIndicator(Modifier.fillMaxWidth().padding(24.dp))
                document == null -> Column(
                    Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (id.isBlank()) "Choose a song to see its lyrics." else if (com.orismusic.client.lyrics.LyricsRepository.failed(com.orismusic.client.lyrics.LyricsRepository.keyOf(id, source, options))) "Could not reach the lyrics sources. Check the connection and try again." else if (source == "automatic") "No lyrics found for this song." else "Lyrics unavailable from this source. Try Automatic or another source.",
                        color = PlayerTextButtonColor.copy(alpha = 0.75f), textAlign = TextAlign.Center,
                    )
                    if (source == "better" || source == "kugou") Text("Better Lyrics may only serve songs already in its public cache. Source access and coverage can vary.", Modifier.padding(top=12.dp), style=MaterialTheme.typography.bodySmall, color = PlayerTextButtonColor.copy(alpha = 0.5f), textAlign = TextAlign.Center)
                    if (id.isNotBlank()) TextButton(onClick = { retry++ }) { Text("Try again", color = PlayerTextButtonColor) }
                    if (id.isNotBlank() && embedded) TextButton(onClick = { sourceSheet = true }) { Text("Choose another source", color = PlayerTextButtonColor) }
                }
                else -> {
                    val lyrics = document!!
                    if (!embedded) {
                        Text("${lyrics.source} · ${if (lyrics.timed) "Synced lyrics" else "Plain lyrics"}",
                            Modifier.padding(horizontal=24.dp, vertical=8.dp), style=MaterialTheme.typography.labelMedium)
                        lyrics.credits.forEach { credit ->
                            TextButton(onClick = { uri.openUri(credit.url) }, contentPadding = PaddingValues(horizontal=24.dp, vertical=0.dp)) {
                                Text(credit.label, style=MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    // The list's own height sets the padding: the sung line rests one row from
                    // the top, and the last line can still reach that resting place.
                    var lyricsListHeightPx by remember { mutableIntStateOf(0) }
                    LazyColumn(
                        modifier = (if (embedded) Modifier.weight(1f) else Modifier)
                            .onSizeChanged { lyricsListHeightPx = it.height }
                            .then(if (embedded) Modifier
                                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    // One gradient: a short fade up top, a long one over the lower
                                    // third. Two full-size fades would multiply and erase the list.
                                    drawRect(
                                        androidx.compose.ui.graphics.Brush.verticalGradient(
                                            0f to androidx.compose.ui.graphics.Color.Transparent,
                                            0.10f to androidx.compose.ui.graphics.Color.Black,
                                            0.62f to androidx.compose.ui.graphics.Color.Black,
                                            1f to androidx.compose.ui.graphics.Color.Transparent,
                                        ),
                                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                                    )
                                } else Modifier),
                        state=list,
                        contentPadding=with(androidx.compose.ui.platform.LocalDensity.current) {
                            val h = lyricsListHeightPx.toDp()
                            PaddingValues(top = maxOf(h * 0.055f, 72.dp), bottom = h * 0.55f)
                        },
                    ) {
                        itemsIndexed(rows, key = { _, row -> row.key }, contentType = { _, row -> if (row is LyricRowItem.Gap) "gap" else "line" }) { listIndex, row ->
                            when (row) {
                                is LyricRowItem.Gap -> {
                                    // The card's dots grow into these when it's showing this gap.
                                    val gapGrowsFromCard = morph != null && cardGap == row.afterIndex
                                    val dotsStart = remember { floatArrayOf(Float.NaN, Float.NaN) }
                                    Box(
                                        Modifier
                                            .then(
                                                if (gapGrowsFromCard) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        if (dotsStart[0].isNaN()) return@onGloballyPositioned
                                                        // Before the row's own layer, so the flight doesn't move the point it flies to.
                                                        val origin = coords.positionInRoot()
                                                        morph!!.pageLyricAnchor = Offset(origin.x + dotsStart[0], origin.y + dotsStart[1])
                                                    }
                                                } else Modifier,
                                            )
                                            .graphicsLayer {
                                                translationY = stagger.lagOf(listIndex)
                                                val e = pageProgress()
                                                // The card draws its dots at the same size as its line, so the line's scale fits them.
                                                val flew = gapGrowsFromCard && !dotsStart[0].isNaN() && applyCardFlight(
                                                    e = e,
                                                    cardAnchor = morph!!.cardLyricAnchor,
                                                    pageAnchor = morph.pageLyricAnchor,
                                                    localAnchor = Offset(dotsStart[0], dotsStart[1]),
                                                    cardToPage = CardToPageLyricScale,
                                                )
                                                if (!flew) applyPageRowEnter(e, listIndex - cardLineRow.coerceAtLeast(0))
                                            },
                                    ) {
                                        InterludeDotsRow(
                                            startMs = row.startMs, endMs = row.endMs,
                                            accent = lyricAccent,
                                            positionProvider = positionProvider,
                                            visible = activeGap == row.afterIndex,
                                            // The gap waits on the side of whoever sings next.
                                            alignment = lyricAlignment(lyrics.lines.getOrNull(row.afterIndex + 1), useAgent, mirrored, com.orismusic.client.settings.PlayerSettings.lyricsCentered),
                                            onDotsStart = if (gapGrowsFromCard) {
                                                { at -> dotsStart[0] = at.x; dotsStart[1] = at.y }
                                            } else null,
                                        )
                                    }
                                }
                                is LyricRowItem.Line -> {
                                    val index = row.index
                                    val line = lyrics.lines[index]
                                    val lineGrowsFromCard = morph != null && index == cardLine
                                    val rowDensity = androidx.compose.ui.platform.LocalDensity.current
                                    Box(
                                        Modifier
                                            .entrance(listIndex)
                                            .then(
                                                if (lineGrowsFromCard) {
                                                    Modifier.onGloballyPositioned { coords ->
                                                        // Before the row's own layer, so the flight below doesn't move the point it flies to.
                                                        val origin = coords.positionInRoot()
                                                        with(rowDensity) {
                                                            morph!!.pageLyricAnchor = Offset(
                                                                origin.x + FlightLineAnchorX.toPx(),
                                                                origin.y + FlightLineAnchorY.toPx(),
                                                            )
                                                        }
                                                    }
                                                } else Modifier,
                                            )
                                            .graphicsLayer {
                                                translationY = stagger.lagOf(listIndex)
                                                val e = pageProgress()
                                                val flew = lineGrowsFromCard && applyCardFlight(
                                                    e = e,
                                                    cardAnchor = morph!!.cardLyricAnchor.let {
                                                        if (it == Offset.Unspecified) it else Offset(it.x - morph.cardLyricScroll, it.y)
                                                    },
                                                    pageAnchor = morph.pageLyricAnchor,
                                                    localAnchor = Offset(FlightLineAnchorX.toPx(), FlightLineAnchorY.toPx()),
                                                    cardToPage = CardToPageLyricScale,
                                                )
                                                if (!flew) applyPageRowEnter(e, listIndex - cardLineRow.coerceAtLeast(0))
                                            },
                                    ) {
                                    LyricRow(
                                        line = line, timed = lyrics.timed,
                                        accent = lyricAccent,
                                        backdrop = lyricBackdrop,
                                        lineState = when {
                                            !lyrics.timed -> when {
                                                index == plainActive -> LineActive
                                                index < plainActive -> LinePast
                                                index == plainActive + 1 -> LineUpcoming
                                                else -> LineDefault
                                            }
                                            index == active && activeGap == Int.MIN_VALUE -> LineActive
                                            index <= active -> LinePast
                                            index == active + 1 -> LineUpcoming
                                            else -> LineDefault
                                        },
                                        blurStage = when (
                                            if (!lyrics.timed) {
                                                if (plainActive >= 0) kotlin.math.abs(index - plainActive) else 0
                                            } else {
                                                kotlin.math.abs(index - active)
                                            }
                                        ) { 0 -> 0; 1 -> 1; else -> 2 },
                                        positionProvider = positionProvider, embedded = embedded,
                                        alignment = lyricAlignment(line, useAgent, mirrored, com.orismusic.client.settings.PlayerSettings.lyricsCentered),
                                        onSeek = { ms -> connection.player.seekTo((ms - lyricOffset).coerceAtLeast(0)) },
                                        selectionActive = shareSelection.isActive,
                                        rowSelected = index in shareSelection.selectedIndices,
                                        previousLine = lyrics.timed && index == active - 1,
                                        onToggleSelection = { shareSelection.toggle(index) },
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (shareSelection.isActive) {
                val doc = document
                if (doc != null) {
                    LyricsSelectionBar(
                        shareSelection,
                        lines = doc.lines,
                        onShare = { shareDialogText = selectedLyricsText(doc.lines, shareSelection.selectedIndices) },
                    )
                }
            }
            shareDialogText?.let { dialogText ->
                LyricsShareDialog(
                    text = dialogText,
                    songId = id,
                    title = title,
                    artist = artist,
                    artworkUrl = metadata?.artworkUri?.toString(),
                    exportLabel = "Share",
                    onExport = { image -> shareImage(context, image, "Share lyrics") },
                    onShareText = { shareText(context, it, "Share lyrics") },
                    onDismiss = { shareDialogText = null },
                )
            }
        }
    }
}

// (buildLyricRows, activeInterludeOf, usesAgentAlignment, alignmentFor, rememberLyricsMirrored) and
// ui/player/LyricsInterludeDots.kt. The AGSL bloom on the dots is simplified to a soft radial glow
// per dot, the same FakeGlow the sung words use below API 33; the deck-card flight hooks are dropped.
private const val MinInterludeGapMs = 4_000L

// Where the card's copy of a line lands on the page's: the anchored edge lines up with the
// artwork, mid first line. (Center- and end-aligned lines measure their true start; not ported.)
private val FlightLineAnchorX = 36.dp
private val FlightLineAnchorY = 16.dp + 20.dp
private const val LineLeadInMs = 300L
private val InterludeRowHeight = 56.dp
private val DotSize = 12.dp
private val DotGap = 7.dp
private const val DotRestAlpha = 0.3f
private const val GlowFadeMs = 900f
private const val BobPeriodMs = 2_600f
private val BobHeight = 1.8.dp
private const val BobPhaseStep = 0.9f
private const val PopStaggerMs = 70L
private const val DotFadeFraction = 0.55f
private const val FinaleFraction = 0.88f
private const val InterludeCollapseMs = 950
private val InterludeCollapseEasing = androidx.compose.animation.core.CubicBezierEasing(0.42f, 0f, 0.16f, 1f)

const val LineAlignStart = 0
const val LineAlignCenter = 1
const val LineAlignEnd = 2

@Composable
private fun LyricsSelectionBar(
    selection: LyricsSelectionState,
    lines: List<com.orismusic.client.lyrics.LyricLine>,
    onShare: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    Surface(
        modifier = modifier.fillMaxWidth().padding(12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            if (selection.limitReached) {
                Text("Up to $LYRICS_SHARE_LINE_LIMIT lines", color = MaterialTheme.colorScheme.error)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${selection.selectedIndices.size} of $LYRICS_SHARE_LINE_LIMIT selected",
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = {
                    clipboard.setText(androidx.compose.ui.text.AnnotatedString(selectedLyricsText(lines, selection.selectedIndices)))
                }) { Text("Copy") }
                TextButton(onClick = selection::clear) { Text("Cancel") }
                TextButton(onClick = onShare) { Text("Share") }
            }
        }
    }
}

/** One row of the lyrics list; instrumental gaps are rows in their own right, not a line's ornament. */
private sealed interface LyricRowItem {
    val key: Long
    data class Line(val index: Int) : LyricRowItem { override val key get() = index.toLong() }
    /** [afterIndex] is the line this gap follows, or -1 for the intro before the first line. */
    data class Gap(val afterIndex: Int, val startMs: Long, val endMs: Long) : LyricRowItem {
        override val key get() = -1_000_000L - afterIndex
    }
}

/** A word-synced line ends with its last word; without word timings it ends where the next begins. */
private fun lineEndMs(lines: List<LyricLine>, index: Int): Long {
    val entry = lines.getOrNull(index) ?: return 0L
    entry.words?.lastOrNull()?.let { return it.startMs }
    return lines.getOrNull(index + 1)?.timeMs ?: entry.timeMs ?: 0L
}

/**
 * An untimed sheet carries no timings to follow, so the line is estimated from how far the song
 * has played over how long it runs. It is an estimate, not a cue: a sheet with uneven lines
 * drifts from it, and nothing else in the document says where a line belongs.
 */
internal fun plainAnchorRow(lines: List<LyricLine>, positionMs: Long, durationMs: Long): Int {
    if (lines.isEmpty() || durationMs <= 0L || positionMs <= 0L) return -1
    val fraction = (positionMs.toDouble() / durationMs).coerceIn(0.0, 0.999999)
    return (fraction * lines.size).toInt().coerceIn(0, lines.size - 1)
}

/** The row the list rests on: the sung line, or an earlier one whose words are still running into it. */
private fun lyricAnchorRow(lines: List<LyricLine>, positionMs: Long, durationMs: Long = 0L): Int {
    if (lines.isNotEmpty() && lines.none { it.timeMs != null }) return plainAnchorRow(lines, positionMs, durationMs)
    var i = activeLyric(lines, positionMs)
    if (i <= 0 || i >= lines.size) return i
    while (i > 0) {
        if (lineEndMs(lines, i - 1) <= positionMs) return i
        i--
    }
    return i
}

private fun buildLyricRows(lines: List<LyricLine>): List<LyricRowItem> {
    if (lines.isEmpty()) return emptyList()
    val rows = ArrayList<LyricRowItem>(lines.size + 4)
    val firstAt = lines.first().timeMs
    if (firstAt != null && firstAt >= MinInterludeGapMs) rows.add(LyricRowItem.Gap(-1, 0L, firstAt))
    for (index in lines.indices) {
        rows.add(LyricRowItem.Line(index))
        val nextAt = lines.getOrNull(index + 1)?.timeMs ?: continue
        val gapStart = lineEndMs(lines, index)
        if (nextAt - gapStart >= MinInterludeGapMs) rows.add(LyricRowItem.Gap(index, gapStart, nextAt))
    }
    return rows
}

/** The gap playing right now; it ends with the same 300ms lead-in the next line starts with. */
private fun activeGapAfterIndex(rows: List<LyricRowItem>, positionMs: Long): Int =
    rows.firstOrNull { it is LyricRowItem.Gap && positionMs >= it.startMs && positionMs + LineLeadInMs < it.endMs }
        ?.let { (it as LyricRowItem.Gap).afterIndex } ?: Int.MIN_VALUE

// Left and right only mean something when the song really has more than one voice; untagged lines
// count as the lead, background ones don't count.
private fun usesAgentAlignment(lines: List<LyricLine>): Boolean =
    lines.filter { !it.isBackground }.map { it.agent ?: "v1" }.distinct().size > 1

/** v1 leads on the left, v2 answers on the right, v1000 and background vocals sit centred. */
private fun lyricAlignment(line: LyricLine?, useAgent: Boolean, mirrored: Boolean, forceCenter: Boolean): Int {
    if (line == null) return LineAlignCenter
    var side = when {
        forceCenter -> LineAlignCenter
        !useAgent -> LineAlignStart
        line.isBackground -> LineAlignCenter
        line.agent == "v2" -> LineAlignEnd
        line.agent == "v1000" -> LineAlignCenter
        else -> LineAlignStart
    }
    if (mirrored && side != LineAlignCenter) side = if (side == LineAlignStart) LineAlignEnd else LineAlignStart
    return side
}

// The whole song goes one way, so a latin line in an arabic song doesn't jump to the other side.
private fun lyricsReadRtl(lines: List<LyricLine>): Boolean {
    var rtl = 0
    var ltr = 0
    for (line in lines) {
        for (ch in line.text) {
            when (Character.getDirectionality(ch)) {
                Character.DIRECTIONALITY_RIGHT_TO_LEFT, Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC,
                Character.DIRECTIONALITY_RIGHT_TO_LEFT_EMBEDDING, Character.DIRECTIONALITY_RIGHT_TO_LEFT_OVERRIDE -> rtl++
                Character.DIRECTIONALITY_LEFT_TO_RIGHT, Character.DIRECTIONALITY_LEFT_TO_RIGHT_EMBEDDING,
                Character.DIRECTIONALITY_LEFT_TO_RIGHT_OVERRIDE -> ltr++
            }
        }
    }
    return rtl > ltr
}

private fun interludeSmoothstep(t: Float): Float {
    val x = t.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/** The three dots that count down an instrumental gap, lit one by one like a sung word. */
@Composable
private fun InterludeDotsRow(
    startMs: Long,
    endMs: Long,
    accent: Color,
    positionProvider: () -> Long,
    visible: Boolean,
    alignment: Int,
    onDotsStart: ((Offset) -> Unit)? = null,
) {
    // The row's own frame, so the first dot can say where it sits inside it.
    val rowCoords = remember { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    val span = (endMs - startMs).coerceAtLeast(1L)
    // Written in a frame callback and read in layers and draws, so the clock never recomposes the row.
    val fills = remember { Array(3) { mutableFloatStateOf(0f) } }
    val glows = remember { Array(3) { mutableFloatStateOf(0f) } }
    val finale = remember { mutableFloatStateOf(0f) }
    val clockMs = remember { mutableLongStateOf(0L) }
    val height = remember { androidx.compose.animation.core.Animatable(if (visible) 1f else 0f) }
    val pops = remember { Array(3) { androidx.compose.animation.core.Animatable(if (visible) 1f else 0f) } }

    LaunchedEffect(visible) {
        if (visible) {
            launch {
                height.animateTo(1f, spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessLow))
            }
            pops.forEachIndexed { index, pop ->
                launch {
                    delay(index * PopStaggerMs)
                    // A touch of bounce, so the dots land instead of just appearing.
                    pop.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
                }
            }
        } else {
            // Same length and curve as the recenter scroll, so the next line slides into the dots' place.
            launch { height.animateTo(0f, tween(InterludeCollapseMs, easing = InterludeCollapseEasing)) }
            pops.forEach { pop -> launch { pop.animateTo(0f, tween(InterludeCollapseMs / 2, easing = InterludeCollapseEasing)) } }
        }
    }

    // Only ticks while the row is grown; a hidden gap row costs nothing per frame.
    LaunchedEffect(startMs, endMs, visible) {
        if (!visible) return@LaunchedEffect
        var lastPos = Long.MIN_VALUE
        while (true) {
            var pos = 0L
            withFrameMillis { frameMs ->
                clockMs.longValue = frameMs
                pos = positionProvider()
                val progress = ((pos - startMs).toFloat() / span).coerceIn(0f, 1f)
                finale.floatValue = interludeSmoothstep((progress - FinaleFraction) / (1f - FinaleFraction))
                for (index in 0 until 3) {
                    val sliceStart = index.toFloat() / 3
                    val fill = interludeSmoothstep((progress - sliceStart) * 3 / DotFadeFraction)
                    fills[index].floatValue = fill
                    // The glow rides the fill up while the dot lights, then eases off once it's lit.
                    val litAt = sliceStart + DotFadeFraction / 3
                    glows[index].floatValue = if (progress < litAt) fill else kotlin.math.exp(-((progress - litAt) * span) / GlowFadeMs)
                }
            }
            // Paused during an interlude: check back gently instead of spinning per-frame.
            if (pos == lastPos) delay(180L)
            lastPos = pos
        }
    }

    Row(
        modifier = Modifier
            .then(if (onDotsStart != null) Modifier.onPlaced { rowCoords[0] = it } else Modifier)
            .fillMaxWidth()
            // The height is real layout, so the lines below truly move to make room and take it back.
            .layout { measurable, constraints ->
                val full = InterludeRowHeight.roundToPx()
                val placeable = measurable.measure(constraints.copy(minHeight = full, maxHeight = full))
                val shown = (full * height.value.coerceIn(0f, 1f)).roundToInt()
                layout(placeable.width, shown) {
                    placeable.place(0, (shown - full) / 2)
                }
            }
            .height(InterludeRowHeight)
            .padding(horizontal = 36.dp)
            .graphicsLayer { alpha = height.value.coerceIn(0f, 1f) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = when (alignment) {
            LineAlignStart -> Arrangement.Start
            LineAlignEnd -> Arrangement.End
            else -> Arrangement.Center
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(3) { index ->
                Spacer(
                    modifier = Modifier
                        .size(DotSize)
                        .then(
                            if (index == 0 && onDotsStart != null) {
                                // Before the dot's own bob, so the point the card flies to holds still.
                                Modifier.onPlaced { dot ->
                                    val row = rowCoords[0]
                                    if (row != null && row.isAttached) {
                                        val at = row.localPositionOf(dot, Offset.Zero)
                                        onDotsStart(Offset(at.x, at.y + dot.size.height / 2f))
                                    }
                                }
                            } else Modifier,
                        )
                        .graphicsLayer {
                            // The dot keeps its size as it lights; only the pop-in on arrival scales it.
                            val pop = pops[index].value
                            scaleX = pop
                            scaleY = pop
                            alpha = (DotRestAlpha + (1f - DotRestAlpha) * fills[index].floatValue) * pop.coerceIn(0f, 1f)
                            val phase = clockMs.longValue / BobPeriodMs * 2f * kotlin.math.PI.toFloat() - index * BobPhaseStep
                            translationY = kotlin.math.sin(phase) * BobHeight.toPx()
                        }
                        // Read in draw so the per-frame fill never recomposes the row.
                        .drawBehind {
                            val fill = fills[index].floatValue
                            val glow = glows[index].floatValue
                            if (glow > 0.01f) {
                                drawCircle(accent.copy(alpha = FakeGlowAlpha * glow), radius = size.maxDimension * 1.6f)
                            }
                            drawCircle(Color.White.copy(alpha = 0.75f + 0.25f * fill), size.minDimension / 2f)
                        },
                )
                if (index < 2) Spacer(modifier = Modifier.size(DotGap))
            }
        }
    }
}

// alpha/scale per line state, distance blur stages, the waiting-drop rise, word-by-word
internal const val LineActive = 0
internal const val LineUpcoming = 1
internal const val LinePast = 2
internal const val LineDefault = 3

private val BlurStageRadii = floatArrayOf(0f, 5f, 12f)
private val LyricsWaitingDrop = 3.dp
private const val ActiveUnsungAlpha = 0.58f
private const val FakeGlowAlpha = 0.16f
private const val BloomCutoff = 0.01f
private const val BloomRadiusPx = 2.6f
private const val BloomStrength = 1.6f
private const val BloomLagChars = 1.6f
private const val BloomSpanChars = 3.5f
private const val WaveHeadStepPx = 0.5f

private fun restingAlphaOf(state: Int): Float {
    // The lighter backdrop keeps unsung lines brighter so they stay readable over the artwork glow.
    val dark = com.orismusic.client.settings.PlayerSettings.lyricsDarkTreatment
    return when (state) {
        LineActive -> 1f
        LineUpcoming -> if (dark) 0.5f else 0.62f
        LinePast -> if (dark) 0.24f else 0.38f
        else -> if (dark) 0.38f else 0.5f
    }
}

private fun restingScaleOf(state: Int): Float = when (state) {
    LineActive -> 1.06f
    LineUpcoming -> 0.98f
    LinePast -> 0.93f
    else -> 0.95f
}

/** Languages the romanizer may handle; matches the dictionaries it can fetch offline. */
private val RomanizeLanguages = setOf(
    "Japanese", "Korean", "Chinese", "Arabic", "Hindi", "Punjabi", "Thai",
    "Russian", "Ukrainian", "Serbian", "Bulgarian", "Belarusian", "Kyrgyz", "Macedonian",
)

/**
 * Romanized view of the document's lines, or null when romanization is off or unavailable.
 * Timing fields pass through untouched, so sync, selection and sharing keep working on the
 * same line objects with only [LyricLine.romanizedText] filled.
 */
@Composable
private fun rememberRomanizedLines(document: LyricsDocument?): List<LyricLine>? {
    val settings = com.orismusic.client.settings.PlayerSettings
    if (!settings.lyricsRomanize) return null
    val context = LocalContext.current
    val lines by produceState<List<LyricLine>?>(initialValue = null, document) {
        val doc = document
        if (doc == null) { value = null; return@produceState }
        val full = doc.lines.joinToString("\n") { it.text }
        if (full.isBlank()) { value = null; return@produceState }
        // Devanagari is read on the phone from a table, so Hindi and Nepali lines need no
        // dictionary, no download and no service. Everything else still goes through the
        // dictionary path, and is only prepared when a line actually needs it.
        val local = doc.lines.map { com.orismusic.client.lyrics.Devanagari.romanize(it.text) }
        val needsDictionary = doc.lines.indices.any { i ->
            local[i] == null && !LyricsRomanizer.isPurelyLatinScript(doc.lines[i].text)
        }
        if (needsDictionary && !LyricsRomanizer.prepare(context, full, RomanizeLanguages)) {
            // The on-phone reading still works with no dictionary; only the rest is skipped.
            if (local.all { it == null }) { value = null; return@produceState }
        }
        value = doc.lines.mapIndexed { i, line ->
            val roman = local[i] ?: LyricsRomanizer.romanize(context, full, line.text, RomanizeLanguages, false)
            if (roman.isNullOrBlank() || roman == line.text) line else line.copy(romanizedText = roman)
        }
    }
    return lines
}

/**
 * Translated view of the lines, or null when translation is off or the song has no translation.
 * Only [LyricLine.translatedText] is filled, so timing, selection and sharing keep working on the
 * same line objects. The translation is youtube's own of the song's caption track, in the phone's
 * language; a line whose translation matches it is left alone.
 */
@Composable
private fun rememberTranslatedLines(id: String?, lines: List<LyricLine>?, timed: Boolean): List<LyricLine>? {
    val settings = com.orismusic.client.settings.PlayerSettings
    if (!settings.lyricsTranslate) return null
    // The chosen language, or the phone's own when none was picked. A translation into the
    // language a song is already sung in comes back identical and is dropped line by line.
    val language = remember(settings.lyricsTranslateLanguage) {
        settings.lyricsTranslateLanguage.ifBlank { java.util.Locale.getDefault().language.ifBlank { "en" } }
    }
    val out by produceState<List<LyricLine>?>(initialValue = null, id, lines) {
        if (id == null || lines.isNullOrEmpty()) { value = null; return@produceState }
        val cues = com.orismusic.client.lyrics.LyricsRepository.translated(id, language)
        if (cues.isNullOrEmpty()) {
            timber.log.Timber.tag("OrisTranslate").i("no translation for " + id + " in " + language)
            value = null
            return@produceState
        }
        timber.log.Timber.tag("OrisTranslate").i("translated " + cues.size + " lines for " + id + " in " + language)
        value = if (timed) {
            lines.map { line ->
                val at = line.timeMs
                if (at == null) line else {
                    val cue = cues.minByOrNull { kotlin.math.abs(it.startMs - at) }
                    if (cue == null || cue.text.isBlank() || cue.text.equals(line.text, ignoreCase = true)) line
                    else line.copy(translatedText = cue.text)
                }
            }
        } else {
            lines.mapIndexed { i, line ->
                val cue = cues.getOrNull(i)
                if (cue == null || cue.text.isBlank() || cue.text.equals(line.text, ignoreCase = true)) line
                else line.copy(translatedText = cue.text)
            }
        }
    }
    return out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LyricRow(
    line: LyricLine,
    accent: Color,
    backdrop: Color = Color.Transparent,
    timed: Boolean,
    lineState: Int,
    blurStage: Int,
    positionProvider: () -> Long,
    embedded: Boolean,
    alignment: Int = LineAlignStart,
    onSeek: (Long) -> Unit,
    selectionActive: Boolean = false,
    rowSelected: Boolean = false,
    /** The line sung just before the active one: it keeps its bloom for a moment and lets it go. */
    previousLine: Boolean = false,
    onToggleSelection: (() -> Unit)? = null,
) {
    val selected = lineState == LineActive
    // The karaoke head reads a frame-ticked copy of the clock; only the sung row ticks.
    val clockPos = remember { mutableLongStateOf(0L) }
    LaunchedEffect(positionProvider, timed, selected) {
        if (!timed || !selected) return@LaunchedEffect
        var last = Long.MIN_VALUE
        while (true) {
            var p = 0L
            withFrameNanos { p = positionProvider() }
            clockPos.longValue = p
            // Paused: check back gently instead of spinning per-frame.
            if (p == last) delay(180L)
            last = p
        }
    }
    val rowAnim = com.orismusic.client.settings.PlayerSettings.lyricsLineAnim
    // The OS "remove animations" switch stills the line's own motion: the sung word still lights
    // as it is sung, but nothing swells, rises, blurs or slides. Every other piece of motion in
    // the app reads that switch, so the words do too.
    val stillLine = com.orismusic.client.ui.components.rememberReducedMotion()
    val lineSpec: androidx.compose.animation.core.AnimationSpec<Float> = if (stillLine) androidx.compose.animation.core.snap<Float>() else OrisMotion.standard()
    val riseSpec: androidx.compose.animation.core.AnimationSpec<Float> = if (stillLine) androidx.compose.animation.core.snap<Float>() else spring(dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy, stiffness = androidx.compose.animation.core.Spring.StiffnessVeryLow)
    val alpha by animateFloatAsState(restingAlphaOf(lineState), lineSpec, label = "line alpha")
    val scale by animateFloatAsState(if (rowAnim == LyricAnim.Glow) restingScaleOf(lineState) else 1f, lineSpec, label = "line scale")
    val wordless = line.words.isNullOrEmpty()
    // A line without word timing sits a little below its place while it waits and rises into
    // place as it becomes active; word-synced lines rise word by word instead.
    val drop by animateFloatAsState(
        if (selected || !timed || !wordless || rowAnim == LyricAnim.Calm) 0f else 1f,
        riseSpec,
        label = "line rise",
    )
    val settings = com.orismusic.client.settings.PlayerSettings
    val lightsAlpha = 1f
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val view = androidx.compose.ui.platform.LocalView.current
    val baseStyle = lyricReadingStyle(embedded)
    val lightsScale = 1f
    val lineStyle = baseStyle.copy(
        textAlign = when (alignment) {
            LineAlignCenter -> TextAlign.Center
            LineAlignEnd -> TextAlign.End
            else -> TextAlign.Start
        },
        fontSize = baseStyle.fontSize * lightsScale,
    )
    val density = androidx.compose.ui.platform.LocalDensity.current
    // The blur eases between stages instead of jumping as lines change distance.
    val blurTarget = if (!timed || rowAnim != LyricAnim.Glow) 0f else BlurStageRadii[blurStage.coerceIn(0, BlurStageRadii.lastIndex)]
    val blurRadius by animateFloatAsState(blurTarget, lineSpec, label = "line blur")
    val blurDp = with(density) { blurRadius.toDp() }
    val lineModifier = Modifier
        .fillMaxWidth()
        .then(if (blurDp > 0.dp) Modifier.blur(blurDp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded) else Modifier)
        .graphicsLayer {
            // The sung line grows from its own anchored edge, or a right-aligned line swings left.
            transformOrigin = TransformOrigin(
                when (alignment) {
                    LineAlignCenter -> 0.5f
                    LineAlignEnd -> 1f
                    else -> 0f
                },
                0.5f,
            )
            scaleX = scale; scaleY = scale
            translationY = drop * LyricsWaitingDrop.toPx()
        }
        .clip(RoundedCornerShape(16.dp))
        .background(if (rowSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
        .combinedClickable(
            onClick = {
                if (selectionActive) onToggleSelection?.invoke()
                else if (settings.lyricsTapSeek) line.timeMs?.let { if (settings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); onSeek(it) }
            },
            onLongClick = {
                if (settings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                if (onToggleSelection != null) onToggleSelection()
                else clipboard.setText(androidx.compose.ui.text.AnnotatedString(line.text))
            },
        )
        // Source line insets: the anchored side lines up with the artwork (36dp); the far side
        // keeps 44dp so the sung line's 1.06 zoom does not grow past the edge.
        .padding(
            start = if (!embedded) 24.dp else if (alignment == LineAlignStart) 36.dp else 44.dp,
            end = if (!embedded) 24.dp else if (alignment == LineAlignEnd) 36.dp else 44.dp,
            top = if (embedded) 16.dp else (8 * 1.3f).dp,
            bottom = if (embedded) 16.dp else (8 * 1.3f).dp,
        )
    val lineWords = line.words
    // Latin-script reading: a dimmer line under the original, or the main text for plain lines
    // when "romanized as main" is on. Word-synced lines always keep their words so sync survives.
    val roman = line.romanizedText?.takeIf { it.isNotBlank() && it != line.text }
    val romanMain = settings.lyricsRomanizeAsMain && roman != null && lineWords.isNullOrEmpty()
    Column(modifier = lineModifier) {
    // The glow outlives the line: a line that has just been sung keeps its bloom while the next
    // one takes over, so the light crosses the line change instead of stopping at the row's edge.
    val residual = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(previousLine) {
        if (previousLine) {
            residual.snapTo(1f)
            residual.animateTo(0f, androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.LinearEasing))
        } else {
            residual.snapTo(0f)
        }
    }
    if ((selected || previousLine) && timed && !lineWords.isNullOrEmpty()) {
        // Karaoke: words rise one by one as they're sung; the sung head carries the bloom
        val rowBounds = remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
        val headBounds = remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
        val shader = remember {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                sharedBloomShader ?: createAgslShader(BloomAgsl).also { sharedBloomShader = it }
            } else null
        }
        val cache = remember { WaveEffectCache() }
        // Which way this line is read, so the trail sits behind the head rather than in front of it.
        val rtlLine = remember(line.text) { lyricsReadRtl(listOf(line)) }
        // The words of the sung line are drawn on the same wash as the line itself, so the
        // accent is measured against that, and falls back to the theme text colour when it
        // cannot be read there.
        val behind = if (backdrop.alpha <= 0f) MaterialTheme.colorScheme.surface else backdrop
        // The sung line eases to white where the surface is dark enough to carry it, so the line
        // change reads as the line lighting up rather than only growing.
        val inkTarget = if (selected && MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.White else PlayerTextButtonColor
        val ink by androidx.compose.animation.animateColorAsState(inkTarget, OrisMotion.standard(), label = "line ink")
        val wordInk = if (settings.lyricsColourMode != com.orismusic.client.settings.LyricsColourMode.Off && selected)
            legibleLyricColour(accent, behind, 1f, PlayerTextButtonColor) else ink
        val currentWord = lineWords.indexOfLast { clockPos.longValue >= it.startMs }
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier
                .onGloballyPositioned { rowBounds.value = it.boundsInRoot() }
                .then(if (shader != null) Modifier.graphicsLayer {
                    val head = headBounds.value
                    val row = rowBounds.value
                    val strength = if (selected) BloomStrength else BloomStrength * residual.value
                    if (head == null || row.width <= 0f || row.height <= 0f || strength <= BloomCutoff) {
                        renderEffect = null
                        return@graphicsLayer
                    }
                    val sc = if (size.width > 0f) row.width / size.width else 1f
                    // On a right-to-left line the sung edge is the word's left side, so the head
                    // the trail hangs from is that edge, not the right one.
                    val headX = ((if (rtlLine) head.left else head.right) - row.left) / sc
                    val lineTop = (head.top - row.top) / sc
                    val lineBottom = (head.bottom - row.top) / sc
                    val charWidth = (lineBottom - lineTop) * 0.5f
                    shader.setAgslUniform("layerSize", size.width, size.height)
                    shader.setAgslUniform("headX", headX)
                    shader.setAgslUniform("lineTop", lineTop)
                    shader.setAgslUniform("lineBottom", lineBottom)
                    shader.setAgslUniform("lineStart", if (rtlLine) size.width else 0f)
                    shader.setAgslUniform("flowDir", if (rtlLine) -1f else 1f)
                    shader.setAgslUniform("bloom", strength)
                    shader.setAgslUniform("bloomR", BloomRadiusPx)
                    shader.setAgslUniform("bloomLag", charWidth * BloomLagChars)
                    shader.setAgslUniform("bloomSpan", charWidth * BloomSpanChars)
                    shader.setAgslUniform("highQuality", 1f)
                    shader.setAgslUniform("hasPrev", 0f)
                    shader.setAgslUniform("prevTop", 0f)
                    shader.setAgslUniform("prevBottom", 0f)
                    shader.setAgslUniform("prevEnd", 0f)
                    // A fading line rebuilds its effect as the strength drops; the sung line does not.
                    renderEffect = cache.effectFor(
                        shader, headX, lineTop, size.width, size.height,
                        if (selected) 0 else (residual.value * 24f).roundToInt(),
                    )
                } else Modifier),
        ) {
            lineWords.forEachIndexed { wi, w ->
                val sung = clockPos.longValue >= w.startMs
                val isCurrent = selected && wi == currentWord
                // A word held under the sweep swells while it is sung and settles when the next
                // word takes over, the way a held note reads in the reference player.
                val held by animateFloatAsState(
                    if (isCurrent && sung) 1f else 0f,
                    if (stillLine) androidx.compose.animation.core.snap<Float>()
                    else androidx.compose.animation.core.spring(dampingRatio = 0.62f, stiffness = 900f),
                    label = "word swell",
                )
                val rise by animateFloatAsState(
                    if (sung) 0f else 1f,
                    riseSpec,
                    label = "word rise",
                )
                Text(
                    w.text,
                    style = lineStyle.copy(fontWeight = if (isCurrent) androidx.compose.ui.text.font.FontWeight.ExtraBold else androidx.compose.ui.text.font.FontWeight.Bold),
                    color = wordInk.copy(alpha = (if (sung) 1f else ActiveUnsungAlpha) * lightsAlpha),
                    modifier = Modifier
                        .graphicsLayer {
                            translationY = rise * LyricsWaitingDrop.toPx()
                            val swell = 1f + 0.06f * held
                            scaleX = swell
                            scaleY = swell
                        }
                        .then(
                            if (isCurrent || (!selected && wi == lineWords.lastIndex)) {
                                Modifier.onGloballyPositioned { headBounds.value = it.boundsInRoot() }
                            } else Modifier,
                        )
                        .then(if (isCurrent && shader == null) Modifier.drawBehind {
                            drawRect(
                                androidx.compose.ui.graphics.Brush.radialGradient(
                                    listOf(accent.copy(alpha = FakeGlowAlpha), androidx.compose.ui.graphics.Color.Transparent),
                                    center = center,
                                    radius = size.maxDimension,
                                ),
                            )
                        } else Modifier),
                )
                if (wi < lineWords.lastIndex) Text(" ", style = lineStyle)
            }
        }
    } else {
        Text(
            roman.takeIf { romanMain } ?: line.text.ifBlank { "♪" },
            style = lineStyle.copy(fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.ExtraBold else androidx.compose.ui.text.font.FontWeight.Bold),
            color = (if (settings.lyricsColourMode != com.orismusic.client.settings.LyricsColourMode.Off && selected)
                legibleLyricColour(accent, if (backdrop.alpha <= 0f) MaterialTheme.colorScheme.surface else backdrop, alpha * lightsAlpha, PlayerTextButtonColor)
            else PlayerTextButtonColor).copy(alpha = alpha * lightsAlpha),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    if (roman != null && !romanMain) {
        Text(
            roman,
            style = lineStyle.copy(fontSize = lineStyle.fontSize * 0.55f, fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
            color = PlayerTextButtonColor.copy(alpha = alpha * 0.6f),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    // The translation sits under everything else the line carries, dimmer than the original and
    // a little smaller than the reading aid, so it reads as an aside rather than a second lyric.
    val translated = line.translatedText?.takeIf { it.isNotBlank() && it != line.text && it != roman }
    if (translated != null) {
        Text(
            translated,
            style = lineStyle.copy(fontSize = lineStyle.fontSize * 0.72f, fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
            color = PlayerTextButtonColor.copy(alpha = alpha * 0.78f),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    }
}

// RenderEffects are immutable snapshots of the shader's uniforms, so a moving head re-creates
private class WaveEffectCache {
    private var lastHead = Int.MIN_VALUE
    private var lastTop = Int.MIN_VALUE
    private var lastWidth = Int.MIN_VALUE
    private var lastHeight = Int.MIN_VALUE
    private var lastStrength = Int.MIN_VALUE
    private var effect: androidx.compose.ui.graphics.RenderEffect? = null

    fun effectFor(
        shader: Any,
        headX: Float,
        lineTop: Float,
        width: Float,
        height: Float,
        strengthStep: Int = 0,
    ): androidx.compose.ui.graphics.RenderEffect? {
        val h = (headX / WaveHeadStepPx).roundToInt()
        val t = (lineTop / WaveHeadStepPx).roundToInt()
        val w = width.roundToInt()
        val ht = height.roundToInt()
        val cached = effect
        if (cached != null && h == lastHead && t == lastTop && w == lastWidth && ht == lastHeight && strengthStep == lastStrength) return cached
        val built = agslRenderEffect(shader, "content").asComposeRenderEffect()
        lastHead = h; lastTop = t; lastWidth = w; lastHeight = ht; lastStrength = strengthStep
        effect = built
        return built
    }
}

// compiled once for every line: each line sets all its uniforms right before it builds its effect
private var sharedBloomShader: Any? = null

/*
 * The direction-aware trail is adapted from Mochy Music (https://github.com/realidkroo/Mochy-Music,
 * GPL-3.0), `ui/player/LyricsGlowLine.kt` at commit bea4090: their bloom only follows the sung
 * head, so on a right-to-left line the glow sits to the right of it and never runs ahead of the
 * voice.
 * Changed 2026-12-11 for Oris: our bell was symmetric, glowing a couple of characters ahead of the
 * head as well as behind, which made the flow direction invisible; the trail is now one-sided and
 * flowDir/lineStart are fed from the line's own direction instead of being fixed at 1 and 0.
 */

private const val BloomAgsl = """
uniform shader content;
uniform float2 layerSize;
uniform float headX;
uniform float lineTop;
uniform float lineBottom;
uniform float lineStart;
uniform float prevTop;
uniform float prevBottom;
uniform float prevEnd;
uniform float hasPrev;
uniform float flowDir;
uniform float bloom;
uniform float bloomR;
uniform float bloomLag;
uniform float bloomSpan;
uniform float highQuality;

// Outside the content, eval() returns its edge pixels stretched out - the hard line that ran off
// the side of the active lyric. Samples outside are transparent instead.
half4 sampleIn(float2 p) {
    if (p.x < 0.0 || p.y < 0.0 || p.x > layerSize.x || p.y > layerSize.y) return half4(0.0);
    return content.eval(p);
}

half4 main(float2 coord) {
    half4 c = sampleIn(coord);

    float onCur  = (coord.y < lineTop || coord.y > lineBottom) ? 0.0 : 1.0;
    float onPrev = (hasPrev < 0.5 || coord.y < prevTop || coord.y > prevBottom) ? 0.0 : 1.0;
    float onLine = max(onCur, onPrev);
    if (onLine <= 0.0) return c;

    // Distance from the head along the reading flow, wrapping onto the previous visual line.
    // flowDir is -1 on a right-to-left line, where the flow runs the other way across the screen.
    float dxCur  = (coord.x - headX) * flowDir;
    float dxPrev = -((prevEnd - coord.x) + (headX - lineStart)) * flowDir;
    float dx = onPrev > 0.5 ? dxPrev : dxCur;

    // One-sided: nothing blooms ahead of the sung head, so the trail always sits behind it and
    // flowDir decides which side that is on screen.
    if (dx > 0.0) return c;
    float bdx = -dx - bloomLag;
    float ba = min(1.0, max(0.0, bdx) / max(bloomSpan, 1.0));
    float bw = 1.0 - ba;
    float bbell = bw * bw * (3.0 - 2.0 * bw);
    if (bbell <= 0.0) return c;

    half4 b = sampleIn(coord + float2(bloomR, bloomR))
            + sampleIn(coord + float2(bloomR, -bloomR))
            + sampleIn(coord + float2(-bloomR, bloomR))
            + sampleIn(coord + float2(-bloomR, -bloomR));
    half weight = 0.25;
    if (highQuality > 0.5) {
        b += sampleIn(coord + float2(bloomR, 0.0))
           + sampleIn(coord - float2(bloomR, 0.0))
           + sampleIn(coord + float2(0.0, bloomR))
           + sampleIn(coord - float2(0.0, bloomR));
        weight = 0.125;
    }
    return c + b * (bloom * bbell * weight);
}
"""

/**
 * LYRICS mode: a compact header (collapse, mini artwork, title, artist), a scrollable
 * lyrics viewport faded at both ends, and a pinned bottom bar with the same seek bar and
 * transport as the player. Lyrics and controls never share a zone, so nothing overlaps.
 */
@Composable
fun LyricsMode(connection: PlayerConnection, onClose: () -> Unit) {
    // --- state: the words, the position, the accent ---
    val metadata by connection.currentMetadata.collectAsState()
    val position by connection.currentPosition.collectAsState()
    val duration by connection.duration.collectAsState()
    val isPlaying by connection.isPlaying.collectAsState()
    val canSkipPrevious by connection.canSkipPrevious.collectAsState()
    val canSkipNext by connection.canSkipNext.collectAsState()
    val durationSeconds = (duration.coerceAtLeast(0) / 1000).toInt()
    val id = connection.player.currentMediaItem?.mediaId.orEmpty()
    val title = metadata?.title?.toString().orEmpty()
    val artist = metadata?.artist?.toString().orEmpty()
    val album = metadata?.albumTitle?.toString().orEmpty()
    val source = "automatic"
    val context = LocalContext.current
    val scrim = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) Color.Black else MaterialTheme.colorScheme.background
    val darkBackdrop = com.orismusic.client.settings.PlayerSettings.lyricsDarkTreatment
    val fadeScrim = if (darkBackdrop) 0.55f else 0.28f
    val options = remember(context) { LyricsPreferences(context).read() }
    var retry by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(false) }
    var document by remember(id, title, artist, album, durationSeconds, options) {
        mutableStateOf(LyricsRepository.cached(id, title, artist, album, durationSeconds, source, options))
    }
    val list = rememberLazyListState()
    val shareSelection = remember(id) { LyricsSelectionState() }
    var shareDialogText by remember(id) { mutableStateOf<String?>(null) }
    com.orismusic.client.ui.components.rememberBackProgress(true) { onClose() }
    BackHandler(enabled = shareSelection.isActive) { shareSelection.clear() }
    LaunchedEffect(id, title, artist, album, durationSeconds, retry, options) {
        if (document != null) return@LaunchedEffect
        if (id.isBlank() || title.isBlank()) return@LaunchedEffect
        loading = true
        try {
            document = LyricsRepository.load(id, title, artist, album, durationSeconds, source, options)
        } catch (cancelled: CancellationException) { throw cancelled }
        finally { loading = false }
    }
    // A plain-text answer that is upgraded to timed lyrics while the panel is open, with no reload.
    LaunchedEffect(id, source, options) {
        com.orismusic.client.lyrics.LyricsRepository.upgrades.collectLatest { (key, upgraded) ->
            if (key == com.orismusic.client.lyrics.LyricsRepository.keyOf(id, source, options)) document = upgraded
        }
    }
    val lyricOffset = com.orismusic.client.settings.LyricTiming.offset(id)
    val active = document?.let { activeLyric(it.lines, position + lyricOffset) } ?: -1
    val romanizedLines = rememberRomanizedLines(document)
    val lyricLines = rememberTranslatedLines(id, romanizedLines ?: document?.lines, document?.timed == true)
        ?: romanizedLines ?: (document?.lines ?: emptyList())
    val rows = remember(lyricLines) { buildLyricRows(lyricLines) }
    val useAgent = remember(lyricLines) { usesAgentAlignment(lyricLines) }
    val mirrored = lyricsReadRtl(lyricLines) != (LocalLayoutDirection.current == LayoutDirection.Rtl)
    val plainActive = if (document?.timed == true) -1 else document?.let { plainAnchorRow(it.lines, position + lyricOffset, duration.coerceAtLeast(0L)) } ?: -1
    val followIndex = if (document?.timed == true) active else plainActive
    val activeRow = rows.indexOfFirst { it is LyricRowItem.Line && it.index == followIndex }
    val posState = rememberUpdatedState(position + lyricOffset)
    // Frame-accurate, so the sung-word sweep and the gap dots glide at the display's rate
    // instead of stepping with the 500ms position poller.
    val positionProvider = remember(id) { PlaybackClock(connection) { com.orismusic.client.settings.LyricTiming.offset(id).toLong() } }
    val activeGap = if (document?.timed != true) Int.MIN_VALUE else activeGapAfterIndex(rows, position + lyricOffset)
    val minPastPx = with(androidx.compose.ui.platform.LocalDensity.current) { 72.dp.toPx() }
    // A finger owns the list while it is on it; a few idle seconds hand it back to the song.
    val modeDragged by list.interactionSource.collectIsDraggedAsState()
    var modeHold by remember { mutableStateOf(false) }
    LaunchedEffect(modeDragged) {
        if (modeDragged) {
            modeHold = true
        } else if (modeHold) {
            delay(3_500L)
            modeHold = false
        }
    }
    LaunchedEffect(followIndex, modeHold) {
        if (activeRow >= 0 && !modeHold && !list.isScrollInProgress) list.animateScrollToItem(activeRow, scrollOffset = -maxOf(list.layoutInfo.viewportSize.height * 0.055f, minPastPx).toInt())
    }
    val artUrl = metadata?.artworkUri?.toString()
    val tint by androidx.compose.animation.animateColorAsState(
        com.orismusic.client.ui.components.rememberArtworkColor(artUrl) ?: Color(0xFFE9E4DC),
        animationSpec = OrisMotion.slow(), label = "lyrics accent")
    val accent = lyricColourAccent(tint, MaterialTheme.colorScheme.surface)

    // --- layout ---
    Column(Modifier.fillMaxSize()) {
        // Compact header: collapse + mini artwork + the song's words.
        Row(Modifier.fillMaxWidth().stableStatusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).background(PlayerTextButtonColor.copy(alpha = 0.10f)).clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(com.orismusic.client.ui.theme.OrisIcons.KeyboardArrowDown, "Back to player", Modifier.size(22.dp), tint = PlayerTextButtonColor.copy(alpha = 0.85f))
            }
            Spacer(Modifier.width(12.dp))
            com.orismusic.client.ui.components.Artwork(artUrl, Modifier.size(44.dp), com.orismusic.client.ui.theme.OrisShapes.Thumb, null, px = 200)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(title.ifBlank { "No song selected" }, style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, maxLines = 1,
                    color = PlayerTextButtonColor, overflow = TextOverflow.Ellipsis)
                Text(artist, style = MaterialTheme.typography.bodyMedium,
                    color = PlayerTextButtonColor.copy(alpha = 0.7f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // The viewport: lyrics scroll between the header and the bottom bar, faded at both ends.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                loading && document == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
                document == null -> Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        if (id.isBlank()) "Choose a song to see its lyrics." else if (com.orismusic.client.lyrics.LyricsRepository.failed(com.orismusic.client.lyrics.LyricsRepository.keyOf(id, source, options))) "Could not reach the lyrics sources. Check the connection and try again." else if (source == "automatic") "No lyrics found for this song." else "Lyrics unavailable from this source. Try Automatic or another source.",
                        color = PlayerTextButtonColor.copy(alpha = 0.75f), textAlign = TextAlign.Center,
                    )
                    if (id.isNotBlank()) TextButton(onClick = { retry++ }) { Text("Try again", color = accent) }
                }
                else -> {
                    val lyrics = document!!
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = list,
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 28.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(rows, key = { _, row -> row.key }) { listIndex, row ->
                            when (row) {
                                is LyricRowItem.Gap -> InterludeDotsRow(
                                    startMs = row.startMs, endMs = row.endMs,
                                    accent = accent,
                                    positionProvider = positionProvider,
                                    visible = activeGap == row.afterIndex,
                                    alignment = lyricAlignment(lyrics.lines.getOrNull(row.afterIndex + 1), useAgent, mirrored, com.orismusic.client.settings.PlayerSettings.lyricsCentered),
                                )
                                is LyricRowItem.Line -> {
                                    val index = row.index
                                    val line = lyrics.lines[index]
                                    Box(Modifier.entrance(listIndex)) {
                                    LyricRow(
                                        line = line, timed = lyrics.timed,
                                        accent = accent,
                                        lineState = when {
                                            !lyrics.timed -> when {
                                                index == plainActive -> LineActive
                                                index < plainActive -> LinePast
                                                index == plainActive + 1 -> LineUpcoming
                                                else -> LineDefault
                                            }
                                            index == active && activeGap == Int.MIN_VALUE -> LineActive
                                            index <= active -> LinePast
                                            index == active + 1 -> LineUpcoming
                                            else -> LineDefault
                                        },
                                        blurStage = when (
                                            if (!lyrics.timed) {
                                                if (plainActive >= 0) kotlin.math.abs(index - plainActive) else 0
                                            } else {
                                                kotlin.math.abs(index - active)
                                            }
                                        ) { 0 -> 0; 1 -> 1; else -> 2 },
                                        positionProvider = positionProvider, embedded = true,
                                        alignment = lyricAlignment(line, useAgent, mirrored, com.orismusic.client.settings.PlayerSettings.lyricsCentered),
                                        onSeek = { ms -> connection.player.seekTo((ms - lyricOffset).coerceAtLeast(0)) },
                                        selectionActive = shareSelection.isActive,
                                        rowSelected = index in shareSelection.selectedIndices,
                                        previousLine = lyrics.timed && index == active - 1,
                                        onToggleSelection = { shareSelection.toggle(index) },
                                    )
                                    }
                                }
                            }
                        }
                    }
                    // The words melt away before they reach the header or the bottom bar.
                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(40.dp)
                        .background(Brush.verticalGradient(listOf(scrim.copy(alpha = fadeScrim), Color.Transparent))))
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(40.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, scrim.copy(alpha = fadeScrim)))))
                    if (shareSelection.isActive) {
                        LyricsSelectionBar(
                            shareSelection,
                            lines = lyrics.lines,
                            onShare = { shareDialogText = selectedLyricsText(lyrics.lines, shareSelection.selectedIndices) },
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 52.dp),
                        )
                    }
                }
            }
        }
        // Pinned controls: the same seek bar and transport as the player, on their own scrim.
        Column(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(scrim.copy(alpha = if (darkBackdrop) 0.35f else 0.18f), scrim.copy(alpha = if (darkBackdrop) 0.62f else 0.4f))))
                .navigationBarsPadding()
                .padding(horizontal = 22.dp),
        ) {
            // The words page seeks through the same band the faces use, so the design, the weight
            // and the thumb the user chose are the ones they get here too, instead of a bar with
            // its own idea of all three.
            com.orismusic.client.ui.player.skin.SeekBand(
                position = { connection.player.currentPosition },
                duration = duration.coerceAtLeast(0L),
                onSeekTo = { connection.seekTo(it) },
                modifier = Modifier.fillMaxWidth(),
                draw = { fraction, thumb, dragging ->
                    drawChosenSeek(
                        com.orismusic.client.settings.PlayerSettings.faceSeekDesign,
                        fraction, accent, accent, thumb, dragging,
                    )
                },
                times = { at, total ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (total > 0) com.orismusic.client.utils.formatTime(at) else "--:--",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (total <= 0) "--:--" else if (com.orismusic.client.settings.PlayerSettings.remaining) {
                                "-" + com.orismusic.client.utils.formatTime((total - at).coerceAtLeast(0L))
                            } else {
                                com.orismusic.client.utils.formatTime(total)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accent.copy(alpha = 0.7f),
                        )
                    }
                },
            )
            Box(Modifier.fillMaxWidth().padding(bottom = 10.dp), contentAlignment = Alignment.Center) {
                NowPlayingTransport(
                    isPlaying = isPlaying, canPrevious = canSkipPrevious, canNext = canSkipNext, accent = accent,
                    onPrevious = { connection.seekToPrevious() },
                    onToggle = { if (isPlaying) connection.pause() else connection.play() },
                    onNext = { connection.seekToNext() },
                )
            }
        }
        shareDialogText?.let { dialogText ->
            LyricsShareDialog(
                text = dialogText,
                songId = id,
                title = title,
                artist = artist,
                artworkUrl = metadata?.artworkUri?.toString(),
                exportLabel = "Share",
                onExport = { image -> shareImage(context, image, "Share lyrics") },
                onShareText = { shareText(context, it, "Share lyrics") },
                onDismiss = { shareDialogText = null },
            )
        }
    }
}

/** Shared by the real lyrics pane and settings preview. */
@Composable
fun lyricReadingStyle(embedded: Boolean = false): androidx.compose.ui.text.TextStyle {
    val settings = com.orismusic.client.settings.PlayerSettings
    if (embedded) {
        // The player page's line: 32sp on a 40sp line height, bold, heavy like the reference.
        // The sung line switches to extra bold where the style is applied.
        return androidx.compose.ui.text.TextStyle(
            fontFamily = com.orismusic.client.ui.theme.faceTextFamily(),
            fontSize = 32.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            lineHeight = 40.sp,
            textAlign = if (settings.lyricsCentered) TextAlign.Center else TextAlign.Start,
        )
    }
    val sizeSp = when(settings.lyricSize) {
        com.orismusic.client.settings.LyricSize.Compact -> 20
        com.orismusic.client.settings.LyricSize.Regular -> 24
        com.orismusic.client.settings.LyricSize.Large -> 28
    }
    return androidx.compose.ui.text.TextStyle(
        fontFamily = com.orismusic.client.ui.theme.faceTextFamily(),
        fontSize = sizeSp.sp,
        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
        lineHeight = (sizeSp * 1.3f).sp,
        letterSpacing = (-0.5).sp,
        textAlign = if (settings.lyricsCentered) TextAlign.Center else TextAlign.Start,
        platformStyle = androidx.compose.ui.text.PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = androidx.compose.ui.text.style.LineHeightStyle(
            alignment = androidx.compose.ui.text.style.LineHeightStyle.Alignment.Center,
            trim = androidx.compose.ui.text.style.LineHeightStyle.Trim.Both,
        ),
    )
}
