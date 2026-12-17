package com.orismusic.client.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import android.app.NotificationManager
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.orismusic.client.utils.PlaybackDiagnostic
import com.orismusic.client.utils.diagnosticSummary

@Composable
fun DiagnosticFailureBanner(currentMediaId: String?, onRetry: (() -> Unit)? = null) {
    val activeFailure by PlaybackDiagnostic.activeFailure.collectAsState()
    val failureFor by PlaybackDiagnostic.activeFailureFor.collectAsState()
    val failure = activeFailure ?: return
    if (failureFor != null && failureFor != currentMediaId) return
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 2.dp),
    ) {
        // One compact strip: an error-tinted icon carries the severity, the surface stays
        // calm, and the artwork keeps its room. The full log lives in Settings, never on the
        // player: this strip is one line and one action, nothing that reads like a console.
        Row(
            Modifier.padding(start = 14.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                diagnosticSummary(failure),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onRetry != null) {
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}

@Composable
fun DiagnosticHistoryDialog(onDismiss: () -> Unit) {
    val history by PlaybackDiagnostic.history.collectAsState()
    // A full-screen page, not a dialog box: this is the developer log, so it belongs in
    // Settings where it is findable and out of the way of playback.
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Playback diagnostic",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onDismiss) { Text("Close") }
                }
                Spacer(Modifier.height(8.dp))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                // Notification status first: on phones that hide quiet channels (vivo and friends)
                // this block is the fastest way to see why no player card shows.
                val context = LocalContext.current
                val notifStatus = remember {
                    buildList {
                        val enabled = androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()
                        add(if (enabled) "Notifications: allowed" else "Notifications: blocked in system settings")
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val nm = context.getSystemService(NotificationManager::class.java)
                            fun channelLine(id: String, what: String) {
                                val ch = nm?.getNotificationChannel(id) ?: return
                                val state = when (ch.importance) {
                                    NotificationManager.IMPORTANCE_NONE -> "blocked"
                                    NotificationManager.IMPORTANCE_MIN -> "hidden by the system (minimum)"
                                    NotificationManager.IMPORTANCE_LOW -> "quiet"
                                    else -> "shown"
                                }
                                add("$what: $state")
                            }
                            channelLine(com.orismusic.client.playback.OrisMediaService.CHANNEL_ID, "Player channel")
                            channelLine(com.orismusic.client.playback.OrisMediaService.CHANNEL_ID_MIN, "Quiet player channel")
                        }
                    }
                }
                notifStatus.forEach {
                    Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 4.dp))
                }
                Text("", modifier = Modifier.padding(bottom = 4.dp))
                if (history.isEmpty()) Text("Tap a song to test anonymous playback.")
                // Retry loops flood the log with repeats; show each distinct event once,
                // newest first, with its count so the evidence is preserved.
                val order = mutableListOf<String>()
                val counts = mutableMapOf<String, Int>()
                for (entry in history.asReversed()) {
                    if (entry !in counts) order += entry
                    counts[entry] = (counts[entry] ?: 0) + 1
                }
                order.forEach { entry ->
                    val count = counts.getValue(entry)
                    Text(
                        if (count > 1) "$entry (x$count)" else entry,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
            }
            }
        }
    }
}
