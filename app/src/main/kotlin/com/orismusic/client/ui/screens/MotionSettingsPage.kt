package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.orismusic.client.settings.MotionSettings
import com.orismusic.client.settings.MotionSpeed
import com.orismusic.client.settings.PlayerFeel
import com.orismusic.client.ui.theme.OrisMotion

/** Motion options with a live card: tap it to open and close a player the way the app does. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotionSettingsPage(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    Scaffold(topBar = { com.orismusic.client.ui.components.SettingsPageHeader("Motion", onBack) }) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MotionPreview()
            Text("Tap the card to open and close it. It uses the same motion as the real player.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChoiceRow("Animation speed", MotionSpeed.entries, MotionSettings.speed, { it.label }) { MotionSettings.speed = it; MotionSettings.save() }
            ChoiceRow("Player animation", PlayerFeel.entries, MotionSettings.playerFeel, { it.label }) { MotionSettings.playerFeel = it; MotionSettings.save() }
            ToggleRow("Mini player swipes", "Swipe the mini player sideways to skip, up to open it, down to stop.", MotionSettings.miniGestures) {
                MotionSettings.miniGestures = it; MotionSettings.save()
            }
            TextButton(onClick = { MotionSettings.reset() }) { Text("Reset motion") }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MotionPreview() {
    val progress = remember { Animatable(0f) }
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(open, MotionSettings.speed, MotionSettings.playerFeel) {
        progress.animateTo(if (open) 1f else 0f, if (open) OrisMotion.playerOpen() else OrisMotion.playerClose())
    }
    val t = progress.value
    val k = t.coerceIn(0f, 1f)
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().height(280.dp).clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerLow)
            .clickable { open = !open },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier.padding(12.dp).fillMaxWidth().height(lerp(60.dp, 256.dp, t.coerceIn(0f, 1.08f)))
                .clip(RoundedCornerShape(lerp(30.dp, 22.dp, k)))
                .background(scheme.surfaceContainerHigh),
        ) {
            val cover = lerp(44.dp, 104.dp, t.coerceIn(0f, 1.08f))
            Box(
                Modifier.align(Alignment.TopStart).padding(lerp(8.dp, 76.dp, k), lerp(8.dp, 18.dp, k))
                    .size(cover).clip(RoundedCornerShape(lerp(22.dp, 18.dp, k)))
                    .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))),
            )
            Column(
                Modifier.align(Alignment.TopStart).padding(start = 64.dp, top = 15.dp).graphicsLayer { alpha = 1f - k * 3f }
            ) {
                Box(Modifier.height(10.dp).fillMaxWidth(0.34f).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.7f)))
                Spacer(Modifier.height(7.dp))
                Box(Modifier.height(8.dp).fillMaxWidth(0.22f).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.3f)))
            }
            Box(
                Modifier.align(Alignment.TopEnd).padding(end = lerp(14.dp, 14.dp, k), top = 10.dp).size(40.dp)
                    .graphicsLayer { alpha = 1f - k * 3f }.clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.16f)),
            )
            Column(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 24.dp, vertical = 22.dp).graphicsLayer { alpha = ((k - 0.4f) * 2f).coerceIn(0f, 1f) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.height(12.dp).fillMaxWidth(0.5f).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.7f)))
                Spacer(Modifier.height(10.dp))
                Box(Modifier.height(4.dp).fillMaxWidth().clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.18f)))
                Spacer(Modifier.height(16.dp))
                Box(Modifier.size(52.dp).clip(CircleShape).background(scheme.primary))
            }
        }
    }
}
