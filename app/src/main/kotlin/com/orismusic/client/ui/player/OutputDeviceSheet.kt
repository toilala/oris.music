package com.orismusic.client.ui.player

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.orismusic.client.playback.PlayerConnection
import com.orismusic.client.ui.theme.OrisShapes
import com.orismusic.client.ui.utils.stableNavigationBarsPadding

private data class OutputDevice(val id: Int, val label: String, val detail: String)

/** The outputs this phone can play through right now, with the system's choice first. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OutputDeviceSheet(connection: PlayerConnection, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    var devices by remember { mutableStateOf(listOf<OutputDevice>()) }
    val chosen by connection.service.preferredOutput.collectAsState()

    DisposableEffect(Unit) {
        fun read() {
            devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).mapNotNull { d ->
                val name = d.productName?.toString().orEmpty()
                when (d.type) {
                    AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> OutputDevice(d.id, "This phone", "Speaker")
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET ->
                        OutputDevice(d.id, name.ifBlank { "Wired headphones" }, "Headphone jack")
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
                        OutputDevice(d.id, name.ifBlank { "Bluetooth device" }, "Bluetooth")
                    AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET ->
                        OutputDevice(d.id, name.ifBlank { "USB audio" }, "USB audio")
                    AudioDeviceInfo.TYPE_HDMI -> OutputDevice(d.id, name.ifBlank { "HDMI" }, "HDMI")
                    else -> null
                }
            }.distinctBy { it.id }
        }
        read()
        val callback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = read()
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = read()
        }
        audioManager.registerAudioDeviceCallback(callback, null)
        onDispose { audioManager.unregisterAudioDeviceCallback(callback) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = OrisShapes.Sheet,
    ) {
        Column(
            Modifier.fillMaxWidth().stableNavigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Play on", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
            OutputRow("Automatic", "Follow the system output", chosen == null) {
                connection.service.setPreferredAudioDevice(null)
                onDismiss()
            }
            devices.forEach { d ->
                OutputRow(d.label, d.detail, chosen == d.id) {
                    connection.service.setPreferredAudioDevice(d.id)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
private fun OutputRow(label: String, detail: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp).clip(CircleShape),
            )
        }
    }
}
