package com.orismusic.client.ui.player.skin

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.orismusic.client.settings.PlayerSettings
import com.orismusic.client.settings.PlayerSkin
import com.orismusic.client.ui.components.pressClickable
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

// Solid, not a scrim: the page behind the studio must not read through and collide with the
// face name and tagline.
private val StudioBackdrop = Color(0xFF0B0B0D)
private val Ink = Color(0xFFF2EFE9)
private val Warm = Color(0xFFE8B4A0)

/**
 * The skins the chooser shows: the ones with a face, in menu order. Type is a draft he has
 * rejected for now, so it stays in the code but is not offered: unlisted, not deleted.
 */
private fun availableSkins(): List<PlayerSkin> =
    // Four faces, each a different arrangement rather than a restyle of another: Oris is the app's
    // own full-bleed page, Cover floats a card on the artwork, Hero zooms the artwork and puts the
    // controls in a band, Vinyl is the record. Tiles came out on his word that most of the list was
    // the same thing with nothing to tell them apart: it was Cover without the card.
    listOf(PlayerSkin.Oris, PlayerSkin.Label, PlayerSkin.Metrolist, PlayerSkin.LastWave)

/**
 * The player style studio: swipe through the faces, live, and Set the one you want. Edit opens
 * that face's own options. Modelled on the pick-a-look mechanics he knows: preview, Set, Edit.
 */
@Composable
fun SkinChooser(
    onDismiss: () -> Unit,
    onEdit: (PlayerSkin) -> Unit,
    modifier: Modifier = Modifier,
    connection: com.orismusic.client.playback.PlayerConnection? = null,
) {
    // Inside a Look that is a whole language, the style list is that Look's own player: one face,
    // with its seek, button and size rows under it, rather than the vanilla list of faces.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) {
        BrutalistPlayerStudio(connection, onDismiss)
        return
    }
    val skins = remember { availableSkins() }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pager = rememberPagerState(
        initialPage = skins.indexOf(PlayerSettings.skin).coerceAtLeast(0),
        pageCount = { skins.size },
    )
    // A screen about looks is judged on real artwork, so the card previews the song he is
    // playing. With nothing playing the sample stays, because an empty card judges nothing.
    val nowMeta = connection?.currentMetadata?.collectAsState()?.value
    val nowTitle = nowMeta?.title?.toString().orEmpty().ifBlank { "Your next favourite" }
    val nowArtist = nowMeta?.artist?.toString().orEmpty().ifBlank { "Artwork preview" }
    val nowArt = nowMeta?.artworkUri?.toString()
    val nowPlaying = connection?.isPlaying?.collectAsState()?.value ?: false
    val nowProgress = runCatching {
        val p = connection?.player
        val dur = p?.duration ?: 0L
        if (dur > 0L && p != null) (p.currentPosition.toFloat() / dur).coerceIn(0f, 1f) else 0.38f
    }.getOrDefault(0.38f)

    Box(modifier.fillMaxSize().background(StudioBackdrop)) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).pressClickable(onDismiss, 0.9f), Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Close", tint = Ink.copy(alpha = 0.8f), modifier = Modifier.size(26.dp))
                }
                Spacer(Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Player design", style = MaterialTheme.typography.titleMedium, color = Ink)
                    Text(
                        "Previewing \u201c" + nowTitle + "\u201d",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ink.copy(alpha = 0.55f),
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(44.dp))
            }

            HorizontalPager(
                state = pager,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                pageSpacing = 10.dp,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 58.dp),
            ) { page ->
                val skin = skins[page]
                val pageOffset = ((pager.currentPage - page) + pager.currentPageOffsetFraction).absoluteValue
                Column(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val k = lerp(0.86f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                            scaleX = k; scaleY = k
                            alpha = lerp(0.45f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(30.dp))
                            .border(1.dp, Ink.copy(alpha = 0.14f), RoundedCornerShape(30.dp)),
                    ) {
                        // Each card wears the ink its own cover needs, so a pale card is judged
                        // with the ink it will really wear rather than the playing song's.
                        val cardPreview = if (skin == PlayerSkin.Oris) null else previewFaceState(page, connection).previewArt
                        val cardTint = if (skin == PlayerSkin.Oris) {
                            com.orismusic.client.ui.components.rememberArtworkColor(nowArt)
                        } else null
                        val cardDark = remember(cardTint, cardPreview, skin, page) {
                            val lum = cardTint?.let { 0.2126f * it.red + 0.7152f * it.green + 0.0722f * it.blue }
                                ?: cardPreview?.let { coverLuma(it) }
                                ?: 0f
                            val wash = (0.45f + (lum - 0.5f).coerceIn(0f, 0.4f)).coerceIn(0f, 0.85f)
                            lum * (1f - wash) > 0.55f
                        }
                        androidx.compose.runtime.CompositionLocalProvider(
                            com.orismusic.client.ui.player.LocalPlayerInkDark provides cardDark,
                        ) {
                        if (skin == PlayerSkin.Oris) com.orismusic.client.ui.screens.PlayerLookPreview(
                            title = nowTitle,
                            artist = nowArtist,
                            artUrl = nowArt,
                            playingNow = nowPlaying,
                            progressAt = nowProgress,
                        )
                        else faceOrNull(skin)?.invoke(previewFaceState(page, connection), Modifier.fillMaxSize())
                        // The card is the control: a tap on the card in front uses that face, a
                        // tap on a card to the side brings it forward first. Nothing else to press.
                        Box(
                            Modifier.fillMaxSize().skinPreviewShield {
                                if (page == pager.currentPage) {
                                    if (PlayerSettings.skin != skin) {
                                        PlayerSettings.skin = skin
                                        PlayerSettings.save()
                                    }
                                } else {
                                    scope.launch { pager.animateScrollToPage(page) }
                                }
                            },
                        )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(skin.label, style = MaterialTheme.typography.titleLarge, color = Ink, maxLines = 1)
                            Text(
                                skinTagline(skin),
                                style = MaterialTheme.typography.bodySmall,
                                color = Ink.copy(alpha = 0.55f),
                                maxLines = 1,
                            )
                        }
                        if (PlayerSettings.skin != skin) {
                            Box(
                                Modifier.height(40.dp).clip(RoundedCornerShape(20.dp))
                                    .background(Warm)
                                    .pressClickable({
                                        PlayerSettings.skin = skin
                                        PlayerSettings.save()
                                    }, 0.95f)
                                    .padding(horizontal = 22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("Use", style = MaterialTheme.typography.labelLarge, color = Color(0xFF0B0B0D))
                            }
                        } else {
                            Text("In use", style = MaterialTheme.typography.labelLarge, color = Ink.copy(alpha = 0.55f))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }

            // Layout: the artwork treatments, each drawn on the song being previewed.
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Layout", style = MaterialTheme.typography.labelLarge, color = Ink.copy(alpha = 0.75f))
                Spacer(Modifier.weight(1f))
                Text(
                    PlayerSettings.artworkStyle.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = Ink.copy(alpha = 0.55f),
                )
            }
            Spacer(Modifier.height(6.dp))
            androidx.compose.foundation.lazy.LazyRow(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val styles = com.orismusic.client.settings.ArtworkStyle.entries
                items(styles.size) { index ->
                    val style = styles[index]
                    val picked = PlayerSettings.artworkStyle == style
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(64.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Ink.copy(alpha = 0.06f))
                                .then(
                                    if (picked) Modifier.border(2.dp, Warm, RoundedCornerShape(16.dp)) else Modifier,
                                )
                                .pressClickable({
                                    PlayerSettings.artworkStyle = style
                                    PlayerSettings.save()
                                }, 0.95f),
                        ) {
                            com.orismusic.client.ui.player.StyledArtwork(
                                url = nowArt,
                                title = nowTitle,
                                modifier = Modifier.fillMaxSize(),
                                style = style,
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            style.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (picked) Ink else Ink.copy(alpha = 0.5f),
                            maxLines = 1,
                        )
                    }
                }
            }

            val focused = skins[pager.currentPage]
            val inUse = PlayerSettings.skin == focused
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 28.dp).padding(bottom = 26.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (faceHasOptions(focused)) {
                    ChooserButton("Edit", filled = false, enabled = true, modifier = Modifier.weight(1f)) {
                        onEdit(focused)
                    }
                }
                Box(Modifier.weight(1f).height(50.dp), Alignment.Center) {
                    Text(
                        if (inUse) "In use" else "Tap the player to use it",
                        style = MaterialTheme.typography.labelLarge,
                        color = Ink.copy(alpha = if (inUse) 0.9f else 0.55f),
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChooserButton(
    label: String,
    filled: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(50.dp)
            .clip(RoundedCornerShape(25.dp))
            .background(if (filled) Warm else Ink.copy(alpha = 0.10f))
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .pressClickable({ if (enabled) onClick() }, 0.96f),
        Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge,
            color = if (filled) Color(0xFF0B0B0D) else Ink)
    }
}

/** The chooser's own face state: a fixed song, a painted cover, nobody touching anything. */
@Composable
private fun previewFaceState(
    page: Int,
    connection: com.orismusic.client.playback.PlayerConnection? = null,
): PlayerFaceState {
    val meta = connection?.currentMetadata?.collectAsState()?.value
    val title = meta?.title?.toString().orEmpty().ifBlank { "Slow Orbit" }
    val artist = meta?.artist?.toString().orEmpty().ifBlank { "Fields of June" }
    val art = meta?.artworkUri?.toString()
    return remember(page, title, artist, art) {
    PlayerFaceState(
        title = title,
        artist = artist,
        artUrl = art,
        duration = meta?.durationMs?.takeIf { it > 0L } ?: 214_000L,
        playing = connection?.isPlaying?.value ?: true,
        liked = page % 2 == 0,
        nextTitle = "Window Seat",
        nextArtUrl = null,
        position = { runCatching { connection?.player?.currentPosition ?: 68_000L }.getOrDefault(68_000L) },
        onPlayPause = {}, onNext = {}, onPrevious = {}, onSeekTo = {}, onToggleLike = {},
        onCollapse = {}, onOpenQueue = {}, onOpenLyrics = {}, onOpenTray = {}, onOpenChooser = {},
        previewArt = PreviewCovers.all()[page % PreviewCovers.all().size],
        previewArtNext = PreviewCovers.all()[(page + 1) % PreviewCovers.all().size],
    )
    }
}

/** Average brightness of a preview cover, sampled sparsely: only used to pick the ink. */
private fun coverLuma(image: androidx.compose.ui.graphics.ImageBitmap): Float = runCatching {
    val bmp = image.asAndroidBitmap()
    var sum = 0.0
    var n = 0
    for (y in 0 until bmp.height step 8) for (x in 0 until bmp.width step 8) {
        val p = bmp.getPixel(x, y)
        sum += (0.2126 * android.graphics.Color.red(p) + 0.7152 * android.graphics.Color.green(p) + 0.0722 * android.graphics.Color.blue(p)) / 255.0
        n++
    }
    (sum / n.coerceAtLeast(1)).toFloat()
}.getOrDefault(0f)

/** Taps die here (the preview's buttons are look, not touch); drags pass through to the pager. */
private fun Modifier.skinPreviewShield(onTap: () -> Unit): Modifier =
    this.pointerInput(Unit) { detectTapGestures { onTap() } }

/**
 * The brutalist Look's own player design screen: the player as it is, live on the song that is
 * playing, with the rows that belong to it underneath. No face list, because this Look has one
 * face, and nothing to press Apply for.
 */
@Composable
private fun BrutalistPlayerStudio(
    connection: com.orismusic.client.playback.PlayerConnection?,
    onDismiss: () -> Unit,
) {
    val meta = connection?.currentMetadata?.collectAsState()?.value
    val playing = connection?.isPlaying?.collectAsState()?.value ?: false
    val position = connection?.currentPosition?.collectAsState()?.value ?: 0L
    val duration = connection?.duration?.collectAsState()?.value ?: 0L
    val title = meta?.title?.toString().orEmpty().ifBlank { "Nothing playing" }
    val artist = meta?.artist?.toString().orEmpty().ifBlank { "Oris" }
    Column(Modifier.fillMaxSize().background(Color(0xFFF7F4EE))) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "CLOSE",
                color = Color(0xFF101010), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontSize = 11.sp, letterSpacing = 2.sp,
                modifier = Modifier.pressClickable(onDismiss, 0.9f),
            )
            Spacer(Modifier.weight(1f))
            Text(
                "THE PLAYER",
                color = Color(0xFFE8452B), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, fontSize = 11.sp, letterSpacing = 2.sp,
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF101010)))
        Box(Modifier.fillMaxWidth().weight(1f)) {
            com.orismusic.client.ui.player.BrutalistPlayer(
                title = title,
                artist = artist,
                position = position,
                duration = duration.coerceAtLeast(1L),
                playing = playing,
                onSeekTo = { connection?.seekTo(it) },
                onPlayPause = { connection?.togglePlayPause() },
                onNext = { connection?.seekToNext() },
                onPrevious = { connection?.seekToPrevious() },
                onCollapse = { onDismiss() },
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF101010)))
        Column(
            Modifier.fillMaxWidth().heightIn(max = 260.dp)
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            com.orismusic.client.ui.player.skin.FaceCustomRows()
        }
    }
}
