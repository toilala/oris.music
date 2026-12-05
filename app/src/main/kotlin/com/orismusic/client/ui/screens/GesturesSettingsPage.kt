package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.SwipeSensitivity
import com.orismusic.client.settings.TapOpen

/** Swipes, taps and vibration. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GesturesSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Gestures & buttons", onBack) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ChoiceRow("Artwork swipe sensitivity", SwipeSensitivity.entries, PlayerSettings.swipeSensitivity, { it.label }) { PlayerSettings.swipeSensitivity = it; PlayerSettings.save() }
            ChoiceRow("Tapping a song", TapOpen.entries, PlayerSettings.tapOpen, { it.label }) { PlayerSettings.tapOpen = it; PlayerSettings.save() }
            ToggleRow("Vibration", "A short tick on controls.", PlayerSettings.haptics) { PlayerSettings.haptics = it; PlayerSettings.save() }
            Spacer(Modifier.height(24.dp))
        }
    }
}
