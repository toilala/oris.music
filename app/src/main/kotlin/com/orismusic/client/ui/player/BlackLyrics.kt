package com.orismusic.client.ui.player

import android.text.format.DateFormat
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.orismusic.client.lyrics.LyricLine
import com.orismusic.client.lyrics.activeLyric
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

/**
 * The lights-out lyrics view for an OLED screen in the dark: pure black, system bars
 * hidden so no static icons stay lit, only the sung line and its neighbours lit in dim
 * grey, and the whole block (clock included) wandering slowly across much of the screen
 * so no pixels stay lit in place, the screen dimmed, and a sleep timer that lets the
 * display turn off on its own. A tap or back exits.
 */
@Composable
fun BlackLyrics(
    lines: List<LyricLine>,
    positionProvider: () -> Long,
    sleepMinutes: Int,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val view = LocalView.current
        var asleep by remember { mutableStateOf(false) }
        // Dim the window and hide the status and nav bars while the mode is on; hand the
        // brightness and the bars back when it ends.
        DisposableEffect(Unit) {
            val window = (view.parent as? DialogWindowProvider)?.window
            val previous = window?.attributes?.screenBrightness
            val insets = window?.let { WindowCompat.getInsetsController(it, view) }
            window?.let {
                val params = it.attributes
                params.screenBrightness = 0.08f
                it.attributes = params
                it.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            insets?.let {
                it.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                it.hide(WindowInsetsCompat.Type.systemBars())
            }
            onDispose {
                window?.let {
                    val params = it.attributes
                    params.screenBrightness = previous ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    it.attributes = params
                    it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                insets?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        // The sleep timer: after the chosen minutes, stop keeping the screen on so
        // the phone can doze as it normally would.
        LaunchedEffect(sleepMinutes) {
            if (sleepMinutes <= 0) return@LaunchedEffect
            delay(sleepMinutes * 60_000L)
            asleep = true
            (view.parent as? DialogWindowProvider)?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        BackHandler { onClose() }
        // A slow smooth wander across a wide area: two out-of-phase waves, so the lit
        // text keeps gliding and never sits on the same pixels for long. The motion is
        // a few pixels a second - visible over a minute, not distracting line to line.
        var tick by remember { mutableLongStateOf(0L) }
        LaunchedEffect(Unit) {
            while (true) {
                tick = System.currentTimeMillis()
                delay(50L)
            }
        }
        val t = tick / 1000f
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onClose() },
        ) {
            val maxW = constraints.maxWidth.toFloat()
            val maxH = constraints.maxHeight.toFloat()
            val dx = maxW * 0.13f * sin(t / 30f)
            val dy = maxH * 0.22f * cos(t / 43f)
            val clockDx = -maxW * 0.20f * cos(t / 37f)
            val clockDy = maxH * 0.05f * sin(t / 29f)
            Text(
                DateFormat.format("HH:mm", System.currentTimeMillis()).toString(),
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .offset { IntOffset(clockDx.toInt(), clockDy.toInt()) },
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.22f),
            )
            val active = activeLyric(lines, playbackNow(positionProvider))
            val current = if (active >= 0) active else 0
            Column(
                Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(dx.toInt(), dy.toInt()) }
                    .padding(horizontal = 56.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val dim = Color.White.copy(alpha = 0.16f)
                val lit = Color.White.copy(alpha = 0.62f)
                lines.getOrNull(current - 1)?.let {
                    Text(it.text, style = MaterialTheme.typography.bodyLarge, color = dim, textAlign = TextAlign.Center)
                }
                lines.getOrNull(current)?.let {
                    Text(
                        it.text,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        color = lit,
                        textAlign = TextAlign.Center,
                    )
                }
                lines.getOrNull(current + 1)?.let {
                    Text(it.text, style = MaterialTheme.typography.bodyLarge, color = dim, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Poll the playback clock a few times a second; enough to keep the sung line current. */
@Composable
private fun playbackNow(positionProvider: () -> Long): Long {
    var now by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            now = positionProvider()
            delay(200L)
        }
    }
    return now
}
