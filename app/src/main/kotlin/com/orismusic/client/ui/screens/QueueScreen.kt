package com.orismusic.client.ui.screens

import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import com.orismusic.client.library.toSavedSong
import com.orismusic.client.ui.player.applyPageRowEnter
import com.orismusic.client.ui.player.applyCardFlight
import com.orismusic.client.ui.player.CardMorphState
import com.orismusic.client.ui.player.CardToPageArtScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material3.TopAppBar
import com.orismusic.client.ui.glass.glassRoot
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.orismusic.client.ui.components.artworkTintBackdrop
import com.orismusic.client.ui.components.entrance
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.orismusic.client.playback.PlayerConnection

// Queue row artwork anchor: SongRow's thumbnail sits 8dp below the row's top.
private val QueueArtAnchorY = 8.dp

/** What a removal took and where each song sat, so undo puts it back in its own place. */
private data class QueueUndo(val items: List<Pair<Int, androidx.media3.common.MediaItem>>)

/**
 * Up-next queue: every loaded queue item, current one highlighted, tap any
 * row to jump to it. Genuine Oris code.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    connection: PlayerConnection?,
    modifier: Modifier = Modifier,
    onBack: () -> Unit = {},
    onOpenPlayer: () -> Unit = {},
    inSheet: Boolean = false,
    onImmersiveChange: (Boolean) -> Unit = {},
    pageProgress: () -> Float = { 1f },
    morph: CardMorphState? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var saving by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    var saveName by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    var saved by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
    // "Saved" belongs to the queue that was saved. Left as a bare flag it stayed on screen after he
    // added or cleared songs, and a button that still says Saved reads as already done.
    var savedCount by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(-1) }
    // Queues he put aside, and a counter that re-reads the list after one is kept or removed.
    var keptTick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
    val keptQueues = androidx.compose.runtime.remember(keptTick) { connection?.keptQueues().orEmpty() }
    if (saving) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { saving = false },
            title = { Text("Save queue as playlist") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = saveName, onValueChange = { saveName = it }, singleLine = true,
                    label = { Text("Name") },
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    enabled = saveName.isNotBlank(),
                    onClick = {
                        val store = com.orismusic.client.library.PlaylistStore.get(context)
                        val id = store.create(saveName)
                        val p = connection?.player
                        val n = try { p?.mediaItemCount ?: 0 } catch (e: Exception) { 0 }
                        for (i in 0 until n) {
                            val song = try { p?.getMediaItemAt(i)?.toSavedSong() } catch (e: Exception) { null }
                            if (song != null) store.add(id, song)
                        }
                        saving = false; saveName = ""
                        saved = true
                        savedCount = runCatching { connection?.player?.mediaItemCount ?: 0 }.getOrDefault(0)
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { saving = false }) { Text("Cancel") }
            },
        )
    }
    val player = connection?.player
    var version by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    // Selection: a long press starts it, a tap adds or drops a row, the bar above the first row
    // removes them together, and every removal can be taken back.
    var selection by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Set<String>>(emptySet()) }
    var undoBatch by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<QueueUndo?>(null) }
    val automix by androidx.compose.runtime.remember(connection) {
        connection?.service?.automixItems ?: kotlinx.coroutines.flow.flowOf(emptyList<androidx.media3.common.MediaItem>())
    }.collectAsState(initial = emptyList())
    val count = try { version.let { player?.mediaItemCount ?: 0 } } catch (e: Exception) { 0 }
    Scaffold(
        modifier = modifier,
        containerColor = if (inSheet) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.background,
        topBar = {
            if (inSheet) {
                // On the player page the header is plain text on the ambient, like the source
                // queue: no filled app-bar band.
                val queueLook = com.orismusic.client.settings.AppearanceSettings.brutalist
                val ink = if (queueLook) androidx.compose.ui.graphics.Color(0xFF101010) else androidx.compose.ui.graphics.Color.White
                val soft = if (queueLook) androidx.compose.ui.graphics.Color(0xFF565350) else androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
                Row(
                    Modifier.fillMaxWidth().padding(start = 26.dp, end = 26.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (queueLook) "UP NEXT" else "Up next",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                        fontFamily = if (queueLook) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                    androidx.compose.material3.TextButton(
                        onClick = { saving = true },
                        enabled = count > 0,
                    ) { Text(if (saved && savedCount == count) "Saved" else "Save", color = soft) }
                    androidx.compose.material3.TextButton(
                        onClick = {
                            try { connection?.clearQueue() } catch (e: Exception) { }
                            version++
                        },
                        enabled = count > 0,
                    ) { Text("Clear", color = soft) }
                }
            }
        },
    ) { innerPadding ->
        if (connection == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
            ) {
                Text(
                    text = "Player is starting up",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }
        if (player == null) return@Scaffold

        val queueTitle = connection.queueTitle.collectAsState().value
        val currentIndex = connection.currentWindowIndex.collectAsState().value
        fun removeSelected() {
            val p = player ?: return
            val taken = mutableListOf<Pair<Int, androidx.media3.common.MediaItem>>()
            for (i in 0 until runCatching { p.mediaItemCount }.getOrDefault(0)) {
                val item = runCatching { p.getMediaItemAt(i) }.getOrNull() ?: continue
                // The song playing stays: removing the row under the needle would stop the music.
                if (item.mediaId in selection && i != currentIndex) taken.add(i to item)
            }
            if (taken.isEmpty()) {
                selection = emptySet()
                return
            }
            for ((i, _) in taken.sortedByDescending { it.first }) runCatching { p.removeMediaItem(i) }
            undoBatch = QueueUndo(taken)
            selection = emptySet()
            version++
        }
        androidx.compose.runtime.LaunchedEffect(undoBatch) {
            if (undoBatch != null) {
                kotlinx.coroutines.delay(6000)
                undoBatch = null
            }
        }
        val view = androidx.compose.ui.platform.LocalView.current
        // The song the card shows as "Next song": its row is what the card grows into.
        val queueDensity = androidx.compose.ui.platform.LocalDensity.current
        val hasNext = currentIndex + 1 < count
        // SongRow's thumbnail: 20dp in from the row's edge (plus the sheet's inset), 8dp down.
        val queueArtX = (if (inSheet) 30 else 20).dp
        if (morph != null) {
            LaunchedEffect(hasNext) {
                if (!hasNext) morph.pageArtAnchor = androidx.compose.ui.geometry.Offset.Unspecified
            }
        }

        val nowArt = try { version.let { player.getMediaItemAt(currentIndex).mediaMetadata.artworkUri?.toString() } } catch (e: Exception) { null }
        val listState = androidx.compose.foundation.lazy.rememberLazyListState()
        val queueGlass = androidx.compose.runtime.remember { com.orismusic.client.ui.glass.GlassState() }
        val barFade by androidx.compose.runtime.remember {
            androidx.compose.runtime.derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val titleShown by androidx.compose.runtime.remember { androidx.compose.runtime.derivedStateOf { barFade > 0.5f } }
        Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (inSheet) Modifier else Modifier.artworkTintBackdrop(nowArt))
                .padding(innerPadding)
                .then(if (inSheet) Modifier else Modifier.glassRoot(queueGlass, isActive = { barFade > 0.01f })),
        ) {
            if (count == 0) {
                Text(
                    text = "Nothing queued yet. Pick a song on Home.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp).padding(top = if (inSheet) 0.dp else EchoDims.AppBar),
                )
            } else {
                androidx.compose.runtime.LaunchedEffect(currentIndex) {
                    // Land on the "Now playing" section header itself (it carries its own top
                    // padding), so the current song sits fully below the bar and nothing clips.
                    val titleShift = if (!queueTitle.isNullOrBlank()) 1 else 0
                    val header = titleShift + if (currentIndex > 0) 1 + currentIndex else 0
                    listState.scrollToItem(header)
                }
                // scrolling back up restores them. Read off the list's nested scroll, which
                // programmatic scrolls don't go through.
                var immersive by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                androidx.compose.runtime.DisposableEffect(Unit) { onDispose { onImmersiveChange(false) } }
                androidx.compose.runtime.LaunchedEffect(immersive) { onImmersiveChange(immersive) }
                val scrollWatcher = androidx.compose.runtime.remember {
                    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                        private var travel = 0f

                        override fun onPostScroll(
                            consumed: androidx.compose.ui.geometry.Offset,
                            available: androidx.compose.ui.geometry.Offset,
                            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                        ): androidx.compose.ui.geometry.Offset {
                            val dy = consumed.y
                            if (dy == 0f) return androidx.compose.ui.geometry.Offset.Zero
                            // Accumulated in one direction, so a jittery finger doesn't flip it back and forth.
                            travel = if ((travel < 0f) == (dy < 0f)) travel + dy else dy
                            if (travel < -24f) immersive = true
                            if (travel > 24f || !listState.canScrollBackward) immersive = false
                            return androidx.compose.ui.geometry.Offset.Zero
                        }
                    }
                }
                @androidx.compose.runtime.Composable
                fun Header(text: String) {
                    // Outside the player sheet a queue section is the app's section line, at the
                    // queue's own 20dp row inset rather than the shelf's 36dp.
                    if (!inSheet && !com.orismusic.client.settings.AppearanceSettings.brutalist) {
                        EchoTitle(title = text, pageInset = 8.dp)
                        return
                    }
                    Text(
                        if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) text.uppercase() else text,
                        style = if (inSheet) MaterialTheme.typography.titleSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) else MaterialTheme.typography.titleSmall,
                        color = if (inSheet) androidx.compose.ui.graphics.Color.White
                            else if (com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.graphics.Color(0xFFC6321B)
                            else MaterialTheme.colorScheme.primary,
                        fontFamily = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                        fontWeight = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        fontSize = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) 10.5.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                        letterSpacing = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) 2.sp else androidx.compose.ui.unit.TextUnit.Unspecified,
                        modifier = Modifier.padding(start = if (inSheet) 26.dp else 16.dp, end = 16.dp, top = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) 20.dp else 14.dp, bottom = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) 8.dp else 4.dp),
                    )
                }
                // Where every draggable row sits, so a drop lands on the row under the finger
                // instead of on a count of rows travelled. Shared by both sections below.
                val rowTops = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateMapOf<String, Float>() }
                fun dropTarget(key: String, landedTop: Float): String? =
                    rowTops.entries.filter { it.key != key }
                        .minByOrNull { kotlin.math.abs(it.value - landedTop) }?.key

                @androidx.compose.runtime.Composable
                fun QueueRow(index: Int, dim: Boolean) {
                    val item = try { player.getMediaItemAt(index) } catch (e: Exception) { null } ?: return
                    val isNow = index == currentIndex
                    androidx.compose.runtime.key(version, index) {
                        val dismiss = androidx.compose.material3.rememberSwipeToDismissBoxState(
                            confirmValueChange = { v ->
                                if (v == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart && !isNow) {
                                    if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK)
                                    try { player.removeMediaItem(index) } catch (e: Exception) { }
                                    // Kept with its place, so the undo puts it back where it was rather
                                    // than at the end of the queue.
                                    undoBatch = QueueUndo(listOf(index to item))
                                    version++
                                    true
                                } else false
                            },
                        )
                        androidx.compose.material3.SwipeToDismissBox(
                            state = dismiss,
                            enableDismissFromStartToEnd = false,
                            enableDismissFromEndToStart = !isNow,
                            backgroundContent = {
                                if (dismiss.dismissDirection == androidx.compose.material3.SwipeToDismissBoxValue.EndToStart) {
                                    Box(Modifier.fillMaxSize().background(if (inSheet) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.background).padding(horizontal = 24.dp), contentAlignment = Alignment.CenterEnd) {
                                        Text("Remove", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            },
                        ) {
                            var dragY by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                            Box(
                                Modifier
                                    .graphicsLayer { translationY = dragY }
                                    .then(
                                        if (inSheet) Modifier
                                            .padding(horizontal = 10.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isNow) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.07f) else androidx.compose.ui.graphics.Color.Transparent)
                                        else Modifier,
                                    )
                                    .alpha(if (dim) 0.55f else 1f),
                            ) {
                                com.orismusic.client.ui.components.SongRow(
                                    title = item.mediaMetadata.title?.toString().orEmpty(),
                                    subtitle = item.mediaMetadata.artist?.toString().orEmpty(),
                                    thumbnail = item.mediaMetadata.artworkUri?.toString(),
                                    onClick = {
                                        if (selection.isEmpty()) connection.seekToIndex(index)
                                        else selection = if (item.mediaId in selection) selection - item.mediaId else selection + item.mediaId
                                    },
                                    // A long press starts selection, the way every list does it.
                                    onLongClick = {
                                        if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                        selection = if (item.mediaId in selection) selection - item.mediaId else selection + item.mediaId
                                    },
                                    highlight = isNow && !inSheet,
                                    // In the player sheet the backdrop is the artwork wash, never the app
                                    // theme: the rows wear the player's white like every other player page.
                                    titleColor = if (inSheet) androidx.compose.ui.graphics.Color.White else null,
                                    subtitleColor = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f) else null,
                                    trailing = {
                                        if (item.mediaId in selection) {
                                            Icon(
                                                com.orismusic.client.ui.theme.OrisIcons.Check, "Selected",
                                                tint = if (inSheet) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        // Drag the handle to move an upcoming song; it lands where the finger lets go.
                                        if (index > currentIndex) Box(
                                            Modifier.size(44.dp).pointerInput(index, count, automix.size) {
                                                var startTop = 0f
                                                detectDragGestures(
                                                    onDragStart = {
                                                        startTop = rowTops["q$index"] ?: 0f
                                                        if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                                    },
                                                    onDragEnd = {
                                                        val landed = startTop + dragY
                                                        dragY = 0f
                                                        val target = dropTarget("q$index", landed)
                                                        if (target != null && target.startsWith("q")) {
                                                            val to = target.substring(1).toIntOrNull()
                                                            if (to != null && to > currentIndex && to != index) {
                                                                try { player.moveMediaItem(index, to) } catch (e: Exception) { }
                                                                version++
                                                            }
                                                        } else if (target != null) {
                                                            // Dropped among the picks: it stops being his, the list covers it.
                                                            val pick = target.substring(1).toIntOrNull()
                                                            if (pick != null) {
                                                                connection.service.demoteQueueItem(index, pick)
                                                                version++
                                                            }
                                                        }
                                                    },
                                                    onDragCancel = { dragY = 0f },
                                                ) { change, amount -> change.consume(); dragY += amount.y }
                                            },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(androidx.compose.material.icons.Icons.Rounded.DragHandle, "Move", tint = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f) else if (com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.graphics.Color(0xFF101010) else MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
                // The Look's queue ends above the two bands, so no row is cut by the mini player.
                val queueLook = !inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist
                LazyColumn(state = listState, modifier = Modifier.fillMaxSize().padding(bottom = if (queueLook) 248.dp else 0.dp).nestedScroll(scrollWatcher), contentPadding = androidx.compose.foundation.layout.PaddingValues(top = if (inSheet) 0.dp else if (queueLook) 136.dp else EchoDims.AppBar, bottom = if (queueLook) 16.dp else com.orismusic.client.ui.bottomInsetPadding().calculateBottomPadding())) {
                    if (selection.isNotEmpty()) {
                        // Above the first row, never at the bottom: the bar is about the list under
                        // it, and a bar at the foot of the screen reads as another control.
                        item(key = "select-bar") {
                            Row(
                                Modifier.fillMaxWidth()
                                    .padding(horizontal = if (inSheet) 20.dp else 12.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (selection.size == 1) "1 song selected" else "${selection.size} songs selected",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (inSheet) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f),
                                )
                                androidx.compose.material3.TextButton(onClick = { selection = emptySet() }) {
                                    Text("Done", color = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurface)
                                }
                                androidx.compose.material3.TextButton(onClick = { removeSelected() }) {
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    if (!queueTitle.isNullOrBlank()) {
                        item(key = "h-title") {
                            Text(
                                text = queueTitle,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f)
                                    else if (com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.graphics.Color(0xFF565350)
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontFamily = if (!inSheet && com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.text.font.FontFamily.Monospace else null,
                                modifier = Modifier.padding(start = if (inSheet) 26.dp else 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
                            )
                        }
                    }
                    if (keptQueues.isNotEmpty()) {
                        item(key = "h-kept") { Header("Put aside") }
                        items(keptQueues, key = { "k" + it.key }) { entry ->
                            KeptQueueRow(
                                entry = entry,
                                inSheet = inSheet,
                                onOpen = { connection?.playKeptQueue(entry.key) },
                                onRemove = {
                                    connection?.removeKeptQueue(entry.key)
                                    keptTick++
                                },
                            )
                        }
                    }
                    if (currentIndex > 0) {
                        item(key = "h-prev") { Header("Previously played") }
                        items(count = currentIndex, key = { "p$it" }) { Box(Modifier.animateItem().entrance(it).graphicsLayer { applyPageRowEnter(pageProgress(), it) }) { QueueRow(it, dim = true) } }
                    }
                    if (currentIndex in 0 until count) {
                        item(key = "h-now") { Header("Now playing") }
                        item(key = "now") { Box(Modifier.graphicsLayer { applyPageRowEnter(pageProgress(), currentIndex) }) { QueueRow(currentIndex, dim = false) } }
                    }
                    if (currentIndex + 1 < count) {
                        item(key = "h-next") { Header("Next in queue") }
                        items(count = count - currentIndex - 1, key = { "n$it" }) {
                            val songIndex = currentIndex + 1 + it
                            val growsFromCard = morph != null && it == 0
                            Box(
                                Modifier
                                    .animateItem()
                                    .entrance(it)
                                    .onGloballyPositioned { rowTops["q$songIndex"] = it.positionInRoot().y }
                                    .then(
                                        if (growsFromCard) {
                                            Modifier.onGloballyPositioned { coords ->
                                                // Before the row's own layer, so its flight doesn't move the point it flies to.
                                                val origin = coords.positionInRoot()
                                                with(queueDensity) {
                                                    morph!!.pageArtAnchor = androidx.compose.ui.geometry.Offset(
                                                        origin.x + queueArtX.toPx(),
                                                        origin.y + QueueArtAnchorY.toPx(),
                                                    )
                                                }
                                            }
                                        } else Modifier,
                                    )
                                    .graphicsLayer {
                                        val e = pageProgress()
                                        val flew = growsFromCard && applyCardFlight(
                                            e = e,
                                            cardAnchor = morph!!.cardArtAnchor,
                                            pageAnchor = morph.pageArtAnchor,
                                            localAnchor = androidx.compose.ui.geometry.Offset(queueArtX.toPx(), QueueArtAnchorY.toPx()),
                                            cardToPage = CardToPageArtScale,
                                        )
                                        if (!flew) applyPageRowEnter(e, songIndex)
                                    },
                            ) { QueueRow(songIndex, dim = false) }
                        }
                    }
                    if (automix.isNotEmpty()) {
                        item(key = "h-automix") { Header("Autoplay picks") }
                        items(count = automix.size, key = { "a$it" }) { i ->
                            val item = automix[i]
                            var pickDragY by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
                            Box(
                                Modifier.animateItem().entrance(i)
                                    .onGloballyPositioned { rowTops["a$i"] = it.positionInRoot().y }
                                    .graphicsLayer { applyPageRowEnter(pageProgress(), count + i) },
                            ) {
                                Box(Modifier.graphicsLayer { translationY = pickDragY }) {
                                    com.orismusic.client.ui.components.SongRow(
                                        title = item.mediaMetadata.title?.toString().orEmpty(),
                                        subtitle = item.mediaMetadata.artist?.toString().orEmpty(),
                                        thumbnail = item.mediaMetadata.artworkUri?.toString(),
                                        onClick = { connection.service.playAutomixItem(item) },
                                        titleColor = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f) else null,
                                        subtitleColor = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.55f) else null,
                                        trailing = {
                                            // Dragging a pick up past the queue boundary puts it in the queue.
                                            Box(
                                                Modifier.size(44.dp).pointerInput(i, count, automix.size) {
                                                    var startTop = 0f
                                                    detectDragGestures(
                                                        onDragStart = {
                                                            startTop = rowTops["a$i"] ?: 0f
                                                            if (com.orismusic.client.settings.PlayerSettings.haptics) view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                                                        },
                                                        onDragEnd = {
                                                            val landed = startTop + pickDragY
                                                            pickDragY = 0f
                                                            val target = dropTarget("a$i", landed)
                                                            if (target != null && target.startsWith("q")) {
                                                                val to = target.substring(1).toIntOrNull()
                                                                if (to != null) {
                                                                    connection.service.promoteAutomixItem(item, to)
                                                                    version++
                                                                }
                                                            } else if (target != null) {
                                                                val to = target.substring(1).toIntOrNull()
                                                                if (to != null) connection.service.moveAutomixItem(i, to)
                                                            }
                                                        },
                                                        onDragCancel = { pickDragY = 0f },
                                                    ) { change, amount -> change.consume(); pickDragY += amount.y }
                                                },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(androidx.compose.material.icons.Icons.Rounded.DragHandle, "Move", tint = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.6f) else if (com.orismusic.client.settings.AppearanceSettings.brutalist) androidx.compose.ui.graphics.Color(0xFF101010) else MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        undoBatch?.let { batch ->
            androidx.compose.material3.Surface(
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 20.dp).padding(bottom = 28.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
            ) {
                Row(Modifier.padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (batch.items.size == 1) "1 song removed" else "${batch.items.size} songs removed",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    androidx.compose.material3.TextButton(onClick = {
                        val p = player
                        if (p != null) {
                            for ((i, item) in batch.items.sortedBy { it.first }) runCatching { p.addMediaItem(i, item) }
                        }
                        undoBatch = null
                        version++
                    }) { Text("Undo") }
                }
            }
        }
        if (!inSheet) {
            val pageLook = com.orismusic.client.settings.AppearanceSettings.brutalist
            // The pinned bar frosts only what the list recorded; it never records itself. In the
            // Look there is no frost: the bar is paper with rules, and it carries its own height.
            Box(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                if (barFade > 0.01f && !pageLook)
                    EchoGlassBackdrop(queueGlass, { barFade }, MaterialTheme.colorScheme.background, Modifier.matchParentSize())
                if (pageLook) {
                    val ink = androidx.compose.ui.graphics.Color(0xFF101010)
                    Column(
                        Modifier.fillMaxWidth()
                            .background(androidx.compose.ui.graphics.Color(0xFFF7F4EE)),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().height(52.dp).padding(start = 6.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back from queue", tint = ink)
                            }
                            Text(
                                "ORIS",
                                color = ink,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                fontSize = 13.sp,
                                letterSpacing = 4.sp,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                if (saved && savedCount == count) "SAVED" else "SAVE",
                                color = ink,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp,
                                modifier = Modifier
                                    .clickable(enabled = count > 0) { saving = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                            Text(
                                "PUT ASIDE",
                                color = ink,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp,
                                modifier = Modifier
                                    .clickable(enabled = count > 0) {
                                        connection?.keepCurrentQueue()
                                        keptTick++
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                            Text(
                                "OPEN",
                                color = ink,
                                fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                fontSize = 11.sp,
                                letterSpacing = 2.sp,
                                modifier = Modifier
                                    .clickable(enabled = count > 0) { onOpenPlayer() }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                            )
                        }
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
                        Text(
                            "QUEUE",
                            color = ink,
                            fontWeight = androidx.compose.ui.text.font.FontWeight.Black,
                            fontSize = 40.sp,
                            lineHeight = 42.sp,
                            letterSpacing = (-1).sp,
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
                        )
                        Box(Modifier.fillMaxWidth().height(1.dp).background(ink))
                    }
                } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back from queue")
                    }
                    EchoTitleBar("Queue", titleShown, modifier = Modifier.weight(1f), restLabel = "Queue", trailing = {
                        androidx.compose.material3.TextButton(
                            onClick = { saving = true },
                            enabled = count > 0,
                        ) { Text(if (saved && savedCount == count) "Saved" else "Save") }
                        androidx.compose.material3.TextButton(
                            onClick = {
                                connection?.keepCurrentQueue()
                                keptTick++
                            },
                            enabled = count > 0,
                        ) { Text("Put aside") }
                        IconButton(onClick = onOpenPlayer, enabled = count > 0) {
                            Icon(Icons.Filled.ExpandLess, "Open player")
                        }
                    })
                }
                }
            }
        }
    }
}
}

/** One queue he put aside: what it was called, the song it stopped on, and how long ago. */
@androidx.compose.runtime.Composable
private fun KeptQueueRow(
    entry: com.orismusic.client.playback.KeptQueueStore.Entry,
    inSheet: Boolean,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    val stoppedOn = entry.items.getOrNull(entry.index)?.title
    val ink = if (inSheet) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurface
    val faint = if (inSheet) androidx.compose.ui.graphics.Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(start = if (inSheet) 26.dp else 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, color = ink)
            Text(
                (stoppedOn ?: "") + "  " + keptAgo(entry.savedAt),
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = faint,
            )
        }
        androidx.compose.material3.TextButton(onClick = onRemove) {
            Text("Remove", color = faint, style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** How long ago a queue was put aside, in the fewest words that still say it. */
private fun keptAgo(savedAt: Long): String {
    val minutes = ((System.currentTimeMillis() - savedAt) / 60_000L).coerceAtLeast(0L)
    return when {
        minutes < 1L -> "just now"
        minutes < 60L -> "$minutes min ago"
        minutes < 60L * 24L -> "${minutes / 60L} h ago"
        else -> "${minutes / (60L * 24L)} d ago"
    }
}
