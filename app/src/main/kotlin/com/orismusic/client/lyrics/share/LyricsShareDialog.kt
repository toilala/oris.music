/*
 * Ported from the Metrolist project (GPL-3.0).
 * Origin: shared/src/commonMain/kotlin/com/metrolist/shared/ui/components/lyrics/LyricsShareDialog.kt
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.orismusic.client.lyrics.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.toBitmap
import com.orismusic.client.settings.PlayerSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun LyricsShareDialog(
    text: String,
    songId: String,
    title: String,
    artist: String,
    artworkUrl: String?,
    exportLabel: String,
    storyMode: Boolean = false,
    isLocal: Boolean = false,
    onExport: suspend (ImageBitmap) -> Boolean,
    onShareText: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var useStoryLayout by remember(songId) { mutableStateOf(storyMode) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val shareUrl = "https://music.youtube.com/watch?v=$songId".takeUnless { isLocal }
    val shareText = "$text\n\n$title - $artist\n${shareUrl.orEmpty()}".trimEnd()
    var style by remember {
        mutableStateOf(
            decodeLyricsImageStyle(
                PlayerSettings.lyricsShareStyle,
                alignment = if (PlayerSettings.lyricsCentered) TextAlign.Center else TextAlign.Start,
            ),
        )
    }
    val latestStyle by rememberUpdatedState(style)
    DisposableEffect(Unit) {
        onDispose {
            PlayerSettings.lyricsShareStyle = latestStyle.encodeForStorage()
            PlayerSettings.save()
        }
    }
    val context = LocalContext.current
    var artwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var blurredArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    var palette by remember { mutableStateOf(emptyList<Color>()) }
    var loadingArtwork by remember { mutableStateOf(artworkUrl != null) }
    var artworkFailed by remember { mutableStateOf(false) }
    LaunchedEffect(artworkUrl) {
        try {
            if (artworkUrl != null) {
                val result =
                    SingletonImageLoader.get(context).execute(
                        ImageRequest
                            .Builder(context)
                            .data(artworkUrl)
                            .size(1024)
                            .build(),
                    )
                val image = result.image?.toBitmap()?.asImageBitmap()
                if (image != null) {
                    val prepared = withContext(Dispatchers.Default) { prepareLyricsArtwork(image) }
                    artwork = image
                    palette = prepared.first
                    blurredArtwork = prepared.second
                } else {
                    artworkFailed = true
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            artworkFailed = true
        } finally {
            loadingArtwork = false
        }
    }
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val renderMutex = remember { Mutex() }
    val appName = "Oris"
    val direction = LocalLayoutDirection.current
    val storyBackgroundColor = MaterialTheme.colorScheme.surface
    val storyCardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val storyTextColor = MaterialTheme.colorScheme.onSurface
    val storySecondaryColor = MaterialTheme.colorScheme.onSurfaceVariant
    var bitmap by remember(
        text,
        style,
        artwork,
        useStoryLayout,
        storyBackgroundColor,
        storyCardColor,
    ) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(
        text,
        title,
        artist,
        style,
        artwork,
        blurredArtwork,
        palette,
        loadingArtwork,
        direction,
        useStoryLayout,
        storyBackgroundColor,
        storyCardColor,
        storyTextColor,
        storySecondaryColor,
        shareUrl,
    ) {
        if (!loadingArtwork) {
            delay(80)
            failed = false
            try {
                bitmap =
                    withContext(Dispatchers.Default) {
                        renderMutex.withLock {
                            renderLyricsImage(
                                text,
                                title,
                                artist,
                                appName,
                                artwork,
                                blurredArtwork,
                                palette,
                                style,
                                measurer,
                                null,
                                direction,
                                sizePx = 540,
                                story = useStoryLayout,
                                storyBackgroundColor = storyBackgroundColor,
                                storyCardColor = storyCardColor,
                                storyTextColor = storyTextColor,
                                storySecondaryColor = storySecondaryColor,
                                shareUrl = shareUrl,
                            )
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            }
        }
    }
    val scrollState = rememberLazyListState()
    Dialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
    ) {
        Surface(
            modifier =
                Modifier
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .widthIn(max = 560.dp)
                    .fillMaxWidth()
                    .heightIn(max = 880.dp)
                    .fillMaxHeight(0.9f),
            shape = RoundedCornerShape(24.dp),
            color = if (useStoryLayout) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface,
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (useStoryLayout) "Story style" else "Customize colors",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text("Scroll for more options", style = MaterialTheme.typography.bodySmall)
                Box(Modifier.weight(1f)) {
                    LazyColumn(
                        state = scrollState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize().padding(end = 16.dp),
                    ) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !useStoryLayout,
                                    enabled = !busy,
                                    onClick = { useStoryLayout = false },
                                    label = { Text("Square image") },
                                )
                                FilterChip(
                                    selected = useStoryLayout,
                                    enabled = !busy,
                                    onClick = { useStoryLayout = true },
                                    label = { Text("Story image") },
                                )
                            }
                        }
                        item {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.widthIn(max = 420.dp).fillMaxWidth().aspectRatio(if (useStoryLayout) 9f / 16f else 1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    bitmap?.let { Image(it, "Preview", Modifier.fillMaxWidth()) }
                                    if (bitmap == null && !failed) CircularProgressIndicator()
                                }
                            }
                        }
                        if (artworkFailed) item { Text("Artwork failed to load") }
                        item {
                            Text("Text size: ${(style.textScale * 100).roundToInt()}%")
                            Slider(
                                value = style.textScale,
                                onValueChange = { style = style.copy(textScale = it) },
                                valueRange = 0.5f..2f,
                                enabled = !busy,
                            )
                            Text("Content scale: ${(style.contentScale * 100).roundToInt()}%")
                            Slider(
                                value = style.contentScale,
                                onValueChange = { style = style.copy(contentScale = it) },
                                valueRange = 0.6f..1.35f,
                                enabled = !busy,
                            )
                            TextButton(
                                enabled = !busy,
                                onClick = { style = style.copy(textScale = 1f, contentScale = 1f) },
                            ) {
                                Text("Auto fit")
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                Text("Background style")
                                val backgroundScrollState = rememberScrollState()
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(backgroundScrollState),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    LyricsImageBackground.entries.forEach { background ->
                                        FilterChip(
                                            selected = style.background == background,
                                            enabled = !busy && (background == LyricsImageBackground.SOLID || artwork != null),
                                            onClick = { style = style.copy(background = background) },
                                            label = {
                                                Text(
                                                    when (background) {
                                                        LyricsImageBackground.SOLID -> "Solid"
                                                        LyricsImageBackground.BLUR -> "Blurred artwork"
                                                        LyricsImageBackground.GRADIENT -> "Gradient"
                                                    },
                                                    maxLines = 1,
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                LyricsColorSwatches(
                                    "Background color",
                                    (
                                        palette +
                                            listOf(
                                                Color(0xFF242424),
                                                Color(0xFF121212),
                                                Color.White,
                                                Color.Black,
                                                Color(0xFFF5F5F5),
                                            )
                                    ).distinct(),
                                    style.backgroundColor,
                                    !busy,
                                ) { style = style.copy(backgroundColor = it) }
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                LyricsColorSwatches(
                                    "Text color",
                                    (palette + listOf(Color.White, Color.Black, Color(0xFF1DB954))).distinct(),
                                    style.textColor,
                                    !busy,
                                ) { style = style.copy(textColor = it) }
                            }
                        }
                        if (!useStoryLayout) {
                            item {
                                LyricsColorSwatches(
                                    "Secondary text color",
                                    (
                                        palette.map { it.copy(alpha = 0.7f) } +
                                            listOf(Color.White.copy(alpha = 0.7f), Color.Black.copy(alpha = 0.7f), Color(0xFF1DB954))
                                    ).distinct(),
                                    style.secondaryColor,
                                    !busy,
                                ) { style = style.copy(secondaryColor = it) }
                            }
                        }
                    }
                }
                if (failed) Text("Couldn't create the image", color = MaterialTheme.colorScheme.error)
                if (busy) CircularProgressIndicator(Modifier.size(24.dp))
                FlowRow(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        enabled = !busy,
                        onClick = onDismiss,
                    ) { Text("Cancel") }
                    Button(
                        enabled = !busy,
                        onClick = {
                            onShareText(shareText)
                            onDismiss()
                        },
                    ) { Text("Share as text") }
                    Button(
                        enabled = bitmap != null && !busy,
                        onClick = {
                            busy = true
                            failed = false
                            scope.launch {
                                try {
                                    val image =
                                        withContext(Dispatchers.Default) {
                                            renderMutex.withLock {
                                                renderLyricsImage(
                                                    text,
                                                    title,
                                                    artist,
                                                    appName,
                                                    artwork,
                                                    blurredArtwork,
                                                    palette,
                                                    style,
                                                    measurer,
                                                    null,
                                                    direction,
                                                    story = useStoryLayout,
                                                    storyBackgroundColor = storyBackgroundColor,
                                                    storyCardColor = storyCardColor,
                                                    storyTextColor = storyTextColor,
                                                    storySecondaryColor = storySecondaryColor,
                                                    shareUrl = shareUrl,
                                                )
                                            }
                                        }
                                    if (onExport(image)) onDismiss()
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    failed = true
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text(exportLabel) }
                }
            }
        }
    }
}

@Composable
private fun LyricsColorSwatches(
    label: String,
    colors: List<Color>,
    selected: Color,
    enabled: Boolean,
    onSelect: (Color) -> Unit,
) {
    Text(label, style = MaterialTheme.typography.titleSmall)
    val scrollState = rememberScrollState()
    Row(Modifier.fillMaxWidth().horizontalScroll(scrollState)) {
        colors.forEach { color ->
            val description = "$label #${color.toArgb().toUInt().toString(16)}"
            Box(
                Modifier
                    .size(56.dp)
                    .semantics { contentDescription = description }
                    .selectable(selected = color == selected, enabled = enabled, role = Role.RadioButton, onClick = { onSelect(color) })
                    .padding(3.dp)
                    .background(color, RoundedCornerShape(8.dp))
                    .border(
                        2.dp,
                        if (color == selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        },
                        RoundedCornerShape(8.dp),
                    ),
            )
        }
    }
}
