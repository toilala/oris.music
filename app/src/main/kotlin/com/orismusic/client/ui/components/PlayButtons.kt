package com.orismusic.client.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.orismusic.client.ui.theme.OrisIcons

private val PillPadding = PaddingValues(horizontal = 22.dp)

/** The one Play button every list header uses: a filled pill. */
@Composable
fun PlayPill(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.height(44.dp), contentPadding = PillPadding) {
        Icon(OrisIcons.PlayArrow, null)
        Spacer(Modifier.width(8.dp))
        Text("Play", fontWeight = FontWeight.SemiBold)
    }
}

/** The matching Shuffle button: the same pill in the tonal colour. */
@Composable
fun ShufflePill(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FilledTonalButton(onClick = onClick, enabled = enabled, modifier = modifier.height(44.dp), contentPadding = PillPadding) {
        Icon(OrisIcons.Shuffle, null)
        Spacer(Modifier.width(8.dp))
        Text("Shuffle", fontWeight = FontWeight.SemiBold)
    }
}
