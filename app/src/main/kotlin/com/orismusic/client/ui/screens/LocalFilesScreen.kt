package com.orismusic.client.ui.screens

import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import com.orismusic.client.ui.components.entrance
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.library.SavedSong
import com.orismusic.client.library.toPlayableItem
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.playback.queues.ListQueue
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.EmptyState
import com.orismusic.client.ui.components.ScreenHeader
import com.orismusic.client.ui.theme.LibraryIcons
import com.orismusic.client.ui.utils.stableStatusBarsPadding

/** One audio file and the folder it sits in. The folder is the parent directory as the
 *  media store reports it, so files copied into Music/Albums/X group as X. */
private data class LocalFile(val song: SavedSong, val folder: String)

/** Audio files found on this device, via MediaStore. Ids are content URIs, which the
 *  player passes straight through. */
private fun queryLocalAudio(context: Context): List<LocalFile> {
    val collection = if (Build.VERSION.SDK_INT >= 29) {
        MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
    } else {
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    }
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.ALBUM_ID,
        if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA,
    )
    val out = mutableListOf<LocalFile>()
    val cursor = context.contentResolver.query(
        collection, projection, "${MediaStore.Audio.Media.IS_MUSIC} != 0", null,
        "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE",
    ) ?: return emptyList()
    cursor.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
        val albumIdCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val folderCol = c.getColumnIndexOrThrow(
            if (Build.VERSION.SDK_INT >= 29) MediaStore.Audio.Media.RELATIVE_PATH else MediaStore.Audio.Media.DATA
        )
        while (c.moveToNext()) {
            val id = c.getLong(idCol)
            val albumId = c.getLong(albumIdCol)
            // Relative path reads "Music/Albums/X/"; the older DATA column is the whole file
            // path, so drop the file name and keep the directory.
            val raw = c.getString(folderCol).orEmpty()
            val dir = if (Build.VERSION.SDK_INT >= 29) raw.trim('/') else raw.substringBeforeLast('/', "").trim('/')
            val folder = dir.substringAfterLast('/').ifBlank { "This device" }
            out += LocalFile(
                song = SavedSong(
                    id = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id).toString(),
                    title = c.getString(titleCol) ?: "Unknown title",
                    artist = c.getString(artistCol)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown artist",
                    thumbnail = if (albumId > 0) "content://media/external/audio/albumart/$albumId" else null,
                    durationSec = (c.getLong(durCol) / 1000L).toInt(),
                    album = c.getString(albumCol) ?: "",
                ),
                folder = folder,
            )
        }
    }
    return out
}

/** The Local files page: every audio file on this device, grouped by the folder it lives
 *  in, after the media permission. A folder opens to its own files; "All files" keeps the
 *  old single list. */
@Composable
fun LocalFilesScreen(
    connection: PlayerConnection?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) android.Manifest.permission.READ_MEDIA_AUDIO
        else android.Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val files = remember(granted) { if (granted) queryLocalAudio(context) else emptyList() }
    var query by rememberSaveable { mutableStateOf("") }
    // null folder means the folder list; "" means every file, the way the page used to open.
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    val inFolder = folder

    BackHandler {
        if (inFolder != null) folder = null else onBack()
    }

    val folders = remember(files) {
        files.groupingBy { it.folder }.eachCount().entries
            .sortedWith(compareBy({ it.key.lowercase() }))
            .map { it.key to it.value }
    }
    val scope = remember(files, inFolder) {
        when (inFolder) {
            null -> emptyList()
            "" -> files
            else -> files.filter { it.folder == inFolder }
        }
    }
    val shown = remember(scope, query) {
        val q = query.trim()
        if (q.isBlank()) scope.map { it.song }
        else scope.map { it.song }.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }
    }
    val shownFolders = remember(folders, query) {
        val q = query.trim()
        if (q.isBlank()) folders else folders.filter { it.first.contains(q, ignoreCase = true) }
    }

    fun play(list: List<SavedSong>, start: Int, shuffle: Boolean = false) {
        val c = connection ?: return
        val ordered = if (shuffle) list.shuffled() else list
        val title = when {
            shuffle -> "Local files shuffled"
            inFolder == null || inFolder == "" -> "Local files"
            else -> inFolder
        }
        c.playQueue(ListQueue(title = title, items = ordered.map { it.toPlayableItem() },
            startIndex = if (shuffle) 0 else start))
        com.orismusic.client.ui.navigation.PlayerLaunch.maybeOpen()
    }

    Column(modifier.fillMaxSize().stableStatusBarsPadding()) {
        ScreenHeader(
            when {
                inFolder == null -> "Local files"
                inFolder == "" -> "All files"
                else -> inFolder
            },
            leading = {
                IconButton(onClick = { if (inFolder != null) folder = null else onBack() }) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                if (granted && shown.isNotEmpty()) {
                    TextButton(onClick = { play(shown, 0) }) { Text("Play") }
                    TextButton(onClick = { play(shown, 0, shuffle = true) }) { Text("Shuffle") }
                }
            },
        )
        when {
            !granted -> Column(Modifier.fillMaxWidth().padding(24.dp)) {
                Text(
                    "Oris needs access to audio files on this device to list and play them here.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                // A filled control, not a line of grey text. The page's only way forward looked
                // like a caption, so it read as an instruction with nothing behind it.
                Row(
                    Modifier.padding(top = 14.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurface)
                        .clickable { ask.launch(permission) }
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(
                        "Allow access",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.background,
                    )
                }
            }
            files.isEmpty() -> EmptyState(LibraryIcons.Phone, "No local files", "Audio files saved on this device show up here.")
            else -> {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text(if (inFolder == null) "Search folders" else "Search local files") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 8.dp),
                )
                LazyColumn(contentPadding = PaddingValues(bottom = com.orismusic.client.ui.bottomInsetPadding().calculateBottomPadding() + 96.dp)) {
                    if (inFolder == null) {
                        itemsIndexed(shownFolders, key = { _, f -> f.first }) { i, f ->
                            Row(
                                Modifier.fillMaxWidth().animateItem().entrance(i).clickable { folder = f.first }
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(f.first, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (f.second == 1) "1 file" else "${f.second} files",
                                        style = MaterialTheme.typography.bodySmall, maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        item {
                            Row(
                                Modifier.fillMaxWidth().clickable { folder = "" }.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
                                    Icon(LibraryIcons.Phone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("All files", style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                    Text(
                                        if (files.size == 1) "1 file" else "${files.size} files",
                                        style = MaterialTheme.typography.bodySmall, maxLines = 1,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    } else {
                        itemsIndexed(shown, key = { _, s -> s.id }) { i, s ->
                            Row(
                                Modifier.fillMaxWidth().animateItem().entrance(i).clickable { play(shown, i) }.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Artwork(s.thumbnail, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), px = 120)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (s.album.isNotBlank()) "${s.artist} · ${s.album}" else s.artist,
                                        style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (s.durationSec > 0) Text(
                                    "${s.durationSec / 60}:${"%02d".format(s.durationSec % 60)}",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
