package com.orismusic.client.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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

/** The title bar every top-level screen shares with Home: 52dp, title at 16dp, actions on the right. */
@Composable
fun ScreenHeader(title: String, modifier: Modifier = Modifier, leading: @Composable () -> Unit = {}, actions: @Composable RowScope.() -> Unit = {}) {
    // In the brutalist Look the bar is type over a rule: no coloured dot, no serif, and a hairline
    // closing the bar so the page below it starts at a line rather than at a shadow.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        Row(
            modifier.fillMaxWidth().height(52.dp).padding(start = 4.dp, end = 16.dp)
                .drawBehind {
                    val y = size.height - 1.dp.toPx() / 2f
                    drawLine(
                        color = androidx.compose.ui.graphics.Color(0xFF101010),
                        start = androidx.compose.ui.geometry.Offset(0f, y),
                        end = androidx.compose.ui.geometry.Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                    )
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leading()
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color(0xFF101010),
                modifier = Modifier.weight(1f).padding(start = 12.dp),
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            actions()
        }
        return
    }
    Row(
        modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        // The app's own mark, the same drawing the Home and Library bars carry. A bare 6dp dot
        // here read as a bullet point, and the pages that use this bar (Local files, settings,
        // a detail page) looked like they belonged to a different app from the two that do not.
        com.orismusic.client.ui.screens.OrisLogo(Modifier.size(22.dp))
        androidx.compose.foundation.layout.Spacer(Modifier.width(10.dp))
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
