package com.orismusic.client.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orismusic.client.lyrics.LyricsDocument
import com.orismusic.client.lyrics.LyricsOptions
import com.orismusic.client.lyrics.LyricsRepository
import com.orismusic.client.ui.theme.OrisShapes
import com.orismusic.client.ui.utils.stableNavigationBarsPadding
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope

private sealed interface Found {
    data object Checking : Found
    data object Missing : Found
    data class Has(val document: LyricsDocument) : Found
}

/** Lets the listener pick which service the lyrics come from, with what each one has for this song. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LyricsSourceSheet(
    songId: String,
    title: String,
    artist: String,
    album: String,
    durationSeconds: Int,
    options: LyricsOptions,
    source: String,
    onPick: (String) -> Unit,
    onProviderSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val found = remember(songId) { mutableStateMapOf<String, Found>() }
    LaunchedEffect(songId, options) {
        val enabled = options.enabled()
        enabled.forEach { found[it.id] = Found.Checking }
        coroutineScope {
            enabled.forEach { provider ->
                launch {
                    val doc = runCatching {
                        LyricsRepository.load(songId, title, artist, album, durationSeconds, provider.id, options)
                    }.getOrNull()
                    found[provider.id] = if (doc != null) Found.Has(doc) else Found.Missing
                }
            }
        }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = OrisShapes.Sheet,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .stableNavigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Lyrics from", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
            SourceRow("Automatic", "Best match, synced first", source == "automatic", true) { onPick("automatic") }
            options.ordered().forEach { provider ->
                val state = found[provider.id]
                val usable = provider.available && provider.id !in options.disabled
                val detail = when {
                    !provider.available -> "Not available"
                    provider.id in options.disabled -> "Off"
                    state is Found.Has -> if (state.document.timed) "Synced lyrics" else "Plain lyrics"
                    state == Found.Missing -> "Nothing for this song"
                    else -> "Checking"
                }
                SourceRow(provider.name, detail, source == provider.id, usable && state !is Found.Missing) { onPick(provider.id) }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable(onClick = onProviderSettings)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text("Order and services", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Icon(Icons.Rounded.Settings, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SourceRow(label: String, detail: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val dim = if (enabled) 1f else 0.5f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface.copy(alpha = dim))
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = dim))
        }
        if (selected) Icon(Icons.Rounded.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}
