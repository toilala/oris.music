package com.orismusic.client.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.ui.theme.OrisIcons

/**
 * The one Play control every list header uses. A bare mark on the page, never a pill: the player's
 * own 32dp glyph and a 17sp bold word, so play is the loud one of the pair.
 */
@Composable
fun PlayPill(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.38f)
    Row(
        modifier = modifier
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OrisIcons.PlayArrow, contentDescription = null, tint = ink, modifier = Modifier.size(32.dp))
        Spacer(Modifier.width(8.dp))
        Text("Play", color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)
    }
}

/** The matching Shuffle control: the same kind of mark, held quiet so play stays the loud one. */
@Composable
fun ShufflePill(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 0.7f else 0.3f)
    Row(
        modifier = modifier
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(OrisIcons.Shuffle, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp))
        Spacer(Modifier.width(7.dp))
        Text("Shuffle", color = ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}
