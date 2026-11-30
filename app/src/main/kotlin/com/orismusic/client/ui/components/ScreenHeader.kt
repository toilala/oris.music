package com.orismusic.client.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The title bar every top-level screen shares with Home: 52dp, title at 22dp, actions on the right. */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, leading: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().height(52.dp).padding(start = 22.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        androidx.compose.foundation.layout.Box(
            Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.tertiary),
        )
        androidx.compose.foundation.layout.Spacer(Modifier.width(9.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontFamily = com.orismusic.client.ui.theme.DisplaySerif,
            color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        actions()
    }
}

/** Header for a Settings sub-page: the shared title bar with a back arrow, below the status bar. */
@Composable
fun SettingsPageHeader(title: String, onBack: () -> Unit) {
    ScreenHeader(
        title,
        Modifier.stableStatusBarsPadding(),
        leading = {
            androidx.compose.material3.IconButton(onClick = onBack, modifier = Modifier.padding(end = 4.dp)) {
                androidx.compose.material3.Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
        },
    )
}
