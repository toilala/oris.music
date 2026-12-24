package com.orismusic.client.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.utils.formatTime

private val PAPER = Color(0xFFF7F4EE)
private val INK = Color(0xFF101010)
private val INK_SOFT = Color(0xFF565350)
private val LOUD = Color(0xFFE8452B)

/**
 * The player in the brutalist language.
 *
 * No artwork, no wash, no glass. The song is set as a page: its title at the largest size the
 * app has, the artist under it in small caps, the position and the length as big monospaced
 * numerals either side of a hairline seek, and the controls as words rather than glyphs.
 */
@Composable
fun BrutalistPlayer(
    title: String,
    artist: String,
    position: Long,
    duration: Long,
    playing: Boolean,
    onSeekTo: (Long) -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val span = duration.coerceAtLeast(1L)
    Column(modifier.fillMaxSize().background(PAPER)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 56.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "NOW PLAYING", color = INK, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 11.sp, letterSpacing = 3.sp,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "CLOSE", color = INK, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                letterSpacing = 2.sp, modifier = Modifier.clickable { onCollapse() },
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(INK))
        Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), verticalArrangement = Arrangement.Center) {
            Text(
                title, color = INK, fontWeight = FontWeight.Black, fontSize = 44.sp,
                lineHeight = 48.sp,
                letterSpacing = (-1.5).sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                artist.uppercase(), color = LOUD, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
                fontSize = 12.sp, letterSpacing = 2.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        // The seek is a hairline with the numbers at each end, and the numbers are the biggest
        // thing on the row because in this language the numbers do the work.
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Box(Modifier.fillMaxWidth().height(24.dp)) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(1.dp).background(INK))
                Box(
                    Modifier.align(Alignment.CenterStart)
                        .fillMaxWidth((position.toFloat() / span).coerceIn(0f, 1f))
                        .height(3.dp).background(LOUD),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    formatTime(position), color = INK, fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold, fontSize = 20.sp,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    formatTime(duration), color = INK_SOFT, fontFamily = FontFamily.Monospace, fontSize = 20.sp,
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 18.dp, bottom = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Control("PREV", INK) { onPrevious() }
            Control(if (playing) "PAUSE" else "PLAY", LOUD) { onPlayPause() }
            Control("NEXT", INK) { onNext() }
        }
    }
}

@Composable
private fun Control(label: String, colour: Color, onClick: () -> Unit) {
    Box(Modifier.clickable { onClick() }.padding(horizontal = 10.dp, vertical = 10.dp)) {
        Text(
            label, color = colour, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
            fontSize = 16.sp, letterSpacing = 2.sp,
        )
    }
}
