package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/** Sign-in and connected services. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsSettingsPage(onBack: () -> Unit, onSignIn: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Accounts & sharing", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AccountCard(onSignIn = onSignIn)
            Spacer(Modifier.height(8.dp))
            Text("ListenBrainz", style = MaterialTheme.typography.titleMedium)
            val scrobbleSettings = com.orismusic.client.scrobble.ScrobbleSettings
            ToggleRow("Scrobble to ListenBrainz", "Send what you play to ListenBrainz.", scrobbleSettings.enabled) {
                scrobbleSettings.enabled = it
                scrobbleSettings.save()
                com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
            }
            var tokenInput by remember { mutableStateOf(scrobbleSettings.token) }
            var tokenBusy by remember { mutableStateOf(false) }
            var tokenError by remember { mutableStateOf<String?>(null) }
            val tokenScope = rememberCoroutineScope()
            Column {
                Text("ListenBrainz token", style = MaterialTheme.typography.bodyLarge)
                Text("From listenbrainz.org, your profile's settings page.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    singleLine = true,
                    enabled = !tokenBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = !tokenBusy && tokenInput.isNotBlank(),
                        onClick = {
                            tokenScope.launch {
                                tokenBusy = true
                                tokenError = null
                                val root = com.orismusic.client.scrobble.ListenBrainz.normalizeApiRoot(scrobbleSettings.apiRoot)
                                    ?: com.orismusic.client.scrobble.ListenBrainz.DEFAULT_API_ROOT
                                val result = com.orismusic.client.scrobble.ListenBrainz.validateToken(tokenInput.trim(), root)
                                tokenBusy = false
                                result.onSuccess { user ->
                                    scrobbleSettings.token = tokenInput.trim()
                                    scrobbleSettings.username = user.username
                                    scrobbleSettings.save()
                                    com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
                                }.onFailure { tokenError = it.message ?: "Could not check the token" }
                            }
                        },
                    ) { Text(if (tokenBusy) "Checking..." else "Save and check") }
                    if (scrobbleSettings.username.isNotBlank()) {
                        Text("Signed in as ${'$'}{scrobbleSettings.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                tokenError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            ToggleRow("Now playing", "Show the song you are playing on your ListenBrainz profile.", scrobbleSettings.useNowPlaying) {
                scrobbleSettings.useNowPlaying = it
                scrobbleSettings.save()
                com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
