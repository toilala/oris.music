package com.orismusic.client.ui.player.skin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.ui.player.LocalPlayerContentColor
import com.orismusic.client.ui.player.LocalPlayerOnContentColor
import com.orismusic.client.ui.components.pressClickable
import com.orismusic.client.utils.formatTime
import kotlinx.coroutines.delay

private val Paper = Color(0xFFF4F1EA)
private val InkL = Color(0xFF14140F)
private val Rule = Color(0x3314140F)

/**
 * Ledger: a page from a printed programme. Paper, ink, hairline rules, times set as a ledger.
 * The artwork is a small stamp you can tap to inspect. Controls are words, not icons.
 */
@Composable
fun LedgerFace(state: PlayerFaceState, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current

    val secondTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(state.playing) {
        while (state.playing) { delay(1000); secondTick.longValue++ }
    }

    var plateOpen by remember { mutableStateOf(false) }
    var scrub by remember { mutableStateOf<Float?>(null) }

    Box(modifier.fillMaxSize().background(Paper)) {

        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp)) {

            // Masthead: the fold-away key, the section name, the artwork stamp.
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(state.onCollapse, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.KeyboardArrowDown, "Collapse player", tint = InkL.copy(alpha = 0.7f), modifier = Modifier.size(28.dp))
                }
                Spacer(Modifier.weight(1f))
                LedgerLabel("Now playing")
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(44.dp).pressClickable(state.onOpenTray, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.MoreVert, "More", tint = InkL.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
                }
            }

            Spacer(Modifier.height(26.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    LedgerLabel("Side A")
                    Spacer(Modifier.height(8.dp))
                    Crossfade(state.title, label = "ledger title") { t ->
                        Text(
                            t,
                            style = if (t.length > 34) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = InkL,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = if (t.length > 34) 32.sp else 40.sp,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Crossfade(state.artist, label = "ledger artist") { a ->
                        Text(a, style = MaterialTheme.typography.titleMedium, color = InkL.copy(alpha = 0.62f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.width(18.dp))
                // The stamp: tap to pull the plate.
                Box(Modifier.padding(top = 6.dp)) {
                    FaceArtwork(state, RoundedCornerShape(6.dp),
                        Modifier.size(58.dp).pressClickable({ plateOpen = true }, 0.94f), px = 400)
                }
            }

            Spacer(Modifier.height(30.dp))
            LedgerRule()
            Spacer(Modifier.height(14.dp))

            // The ledger: elapsed, remaining, total on their own columns.
            secondTick.longValue
            Row(Modifier.fillMaxWidth()) {
                LedgerTime("Elapsed", formatTime(scrub?.let { (it * state.duration).toLong() } ?: state.position()))
                Spacer(Modifier.weight(1f))
                LedgerTime("Left", "-" + formatTime((state.duration - (scrub?.let { (it * state.duration).toLong() } ?: state.position())).coerceAtLeast(0L)), Alignment.CenterHorizontally)
                Spacer(Modifier.weight(1f))
                LedgerTime("Total", formatTime(state.duration), Alignment.End)
            }

            Spacer(Modifier.height(14.dp))
            LedgerRule()

            Spacer(Modifier.weight(0.5f))

            // The middle of the page: what the programme plays next.
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).height(1.dp).background(Rule))
                    Spacer(Modifier.width(14.dp))
                    LedgerLabel("Next on the programme")
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.weight(1f).height(1.dp).background(Rule))
                }
                Spacer(Modifier.height(14.dp))
                Crossfade(state.nextTitle, label = "ledger next") { n ->
                    Text(n ?: "The needle lifts", style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold, color = InkL,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(4.dp))
                Text("after this side", style = MaterialTheme.typography.bodySmall, color = InkL.copy(alpha = 0.5f))
            }

            Spacer(Modifier.weight(0.6f))

            // The seek, in the house style, set in ink.
            secondTick.longValue
            CompositionLocalProvider(LocalPlayerContentColor provides InkL, LocalPlayerOnContentColor provides Paper) {
                SkinSeekRow(state, Modifier.fillMaxWidth())
            }

            Spacer(Modifier.height(20.dp))

            // The transport, in the house style, set in ink.
            CompositionLocalProvider(LocalPlayerContentColor provides InkL, LocalPlayerOnContentColor provides Paper) {
                SkinTransportRow(state, Modifier.fillMaxWidth())
            }

            Spacer(Modifier.height(8.dp))
            LedgerRule()
            Spacer(Modifier.height(4.dp))

            // The quiet row, in the house style.
            Box(Modifier.fillMaxWidth().padding(bottom = 22.dp)) {
                CompositionLocalProvider(LocalPlayerContentColor provides InkL, LocalPlayerOnContentColor provides Paper) {
                    SkinExtrasRow(state, Modifier.fillMaxWidth())
                }
            }
        }

        // The pulled plate: the stamp enlarged on a shaded sheet.
        AnimatedVisibility(
            visible = plateOpen,
            enter = fadeIn() + scaleIn(initialScale = 0.82f),
            exit = fadeOut() + scaleOut(targetScale = 0.9f),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xE614140F))
                    .pointerInput(Unit) { detectTapGestures { plateOpen = false } },
                Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FaceArtwork(state, RoundedCornerShape(10.dp), Modifier.fillMaxWidth(0.82f).clip(RoundedCornerShape(10.dp)), px = 1200)
                    Spacer(Modifier.height(14.dp))
                    Text(state.title, style = MaterialTheme.typography.titleMedium, color = Paper)
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Close, null, tint = Paper.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tap anywhere to put it back", style = MaterialTheme.typography.labelMedium, color = Paper.copy(alpha = 0.6f))
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerLabel(text: String) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = InkL.copy(alpha = 0.5f),
        letterSpacing = 2.4.sp,
    )
}

@Composable
private fun LedgerTime(label: String, value: String, align: Alignment.Horizontal = Alignment.Start) {
    Column(horizontalAlignment = align) {
        LedgerLabel(label)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = InkL)
    }
}

@Composable
private fun LedgerRule() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Rule))
}

@Composable
private fun LedgerWord(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.pressClickable(onClick, 0.94f).padding(vertical = 14.dp), Alignment.Center) {
        Text(
            text.uppercase(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = InkL,
            letterSpacing = 3.sp,
        )
    }
}
