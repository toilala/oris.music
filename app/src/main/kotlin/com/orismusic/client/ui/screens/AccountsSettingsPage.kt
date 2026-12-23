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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Waves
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
            val scrobbleSettings = com.orismusic.client.scrobble.ScrobbleSettings
            SettingsGroup("ListenBrainz") {
            ToggleRow("Scrobble to ListenBrainz", "Send what you play to ListenBrainz.", scrobbleSettings.enabled,
                icon = Icons.Rounded.Waves, tint = MaterialTheme.colorScheme.secondary) {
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
                        Text("Signed in as ${scrobbleSettings.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                tokenError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            ToggleRow("Now playing", "Show the song you are playing on your ListenBrainz profile.", scrobbleSettings.useNowPlaying,
                icon = Icons.Rounded.Radio, tint = MaterialTheme.colorScheme.tertiary) {
                scrobbleSettings.useNowPlaying = it
                scrobbleSettings.save()
                com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
            }
            }
            SettingsGroup("Last.fm") {
            val lastFmConnected = scrobbleSettings.lastFmSessionKey.isNotBlank() && scrobbleSettings.lastFmUsername.isNotBlank()
            Text(
                "Oris has no Last.fm key of its own. Register an application at last.fm/api/account/create, which is free, then paste its key and secret here. They stay on this phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var lastFmKey by remember { mutableStateOf(scrobbleSettings.lastFmApiKey) }
            var lastFmSecret by remember { mutableStateOf(scrobbleSettings.lastFmApiSecret) }
            var lastFmBusy by remember { mutableStateOf(false) }
            var lastFmNote by remember { mutableStateOf<String?>(null) }
            val lastFmScope = rememberCoroutineScope()
            val lastFmContext = androidx.compose.ui.platform.LocalContext.current
            Column {
                Text("Your application's API key", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = lastFmKey,
                    onValueChange = { lastFmKey = it },
                    singleLine = true,
                    enabled = !lastFmBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text("Shared secret", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = lastFmSecret,
                    onValueChange = { lastFmSecret = it },
                    singleLine = true,
                    enabled = !lastFmBusy,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = !lastFmBusy && lastFmKey.isNotBlank() && lastFmSecret.isNotBlank(),
                        onClick = {
                            lastFmScope.launch {
                                lastFmBusy = true
                                lastFmNote = null
                                scrobbleSettings.lastFmApiKey = lastFmKey.trim()
                                scrobbleSettings.lastFmApiSecret = lastFmSecret.trim()
                                scrobbleSettings.save()
                                val result = com.orismusic.client.scrobble.LastFm.requestToken(lastFmKey.trim(), lastFmSecret.trim())
                                lastFmBusy = false
                                result.onSuccess { token ->
                                    scrobbleSettings.lastFmToken = token
                                    scrobbleSettings.save()
                                    runCatching {
                                        lastFmContext.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(com.orismusic.client.scrobble.LastFm.authUrl(lastFmKey.trim(), token)),
                                            ),
                                        )
                                    }
                                    lastFmNote = "Approve Oris on the Last.fm page that just opened, then tap Finish connecting."
                                }.onFailure { lastFmNote = it.message ?: "Last.fm did not give a token." }
                            }
                        },
                    ) { Text(if (lastFmBusy) "Working..." else "Connect Last.fm") }
                    TextButton(
                        enabled = !lastFmBusy && scrobbleSettings.lastFmToken.isNotBlank(),
                        onClick = {
                            lastFmScope.launch {
                                lastFmBusy = true
                                lastFmNote = null
                                val result = com.orismusic.client.scrobble.LastFm.createSession(
                                    scrobbleSettings.lastFmApiKey,
                                    scrobbleSettings.lastFmApiSecret,
                                    scrobbleSettings.lastFmToken,
                                )
                                lastFmBusy = false
                                result.onSuccess { session ->
                                    scrobbleSettings.lastFmUsername = session.username
                                    scrobbleSettings.lastFmSessionKey = session.key
                                    scrobbleSettings.lastFmEnabled = true
                                    scrobbleSettings.lastFmToken = ""
                                    scrobbleSettings.save()
                                    com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
                                    lastFmNote = "Connected as ${session.username}."
                                }.onFailure { lastFmNote = it.message ?: "Last.fm has not seen the approval yet." }
                            }
                        },
                    ) { Text("Finish connecting") }
                }
                if (lastFmConnected) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Connected as ${scrobbleSettings.lastFmUsername}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = {
                            scrobbleSettings.lastFmEnabled = false
                            scrobbleSettings.lastFmSessionKey = ""
                            scrobbleSettings.lastFmUsername = ""
                            scrobbleSettings.save()
                            com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
                        }) { Text("Disconnect") }
                    }
                }
                lastFmNote?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (lastFmConnected) {
                ToggleRow("Scrobble to Last.fm", "Send what you play to your Last.fm profile.", scrobbleSettings.lastFmEnabled,
                    icon = Icons.Rounded.Waves, tint = MaterialTheme.colorScheme.secondary) {
                    scrobbleSettings.lastFmEnabled = it
                    scrobbleSettings.save()
                    com.orismusic.client.scrobble.ScrobbleReporter.manager?.onSettingsChanged()
                }
            }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
