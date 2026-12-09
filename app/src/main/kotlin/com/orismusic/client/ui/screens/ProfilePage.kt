package com.orismusic.client.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orismusic.client.library.LibraryStore
import com.orismusic.client.library.ListeningStats
import com.orismusic.client.library.PlaylistStore
import com.orismusic.client.library.listeningStats
import com.orismusic.client.playback.OfflineAudio
import com.orismusic.client.settings.AccountSettings
import com.orismusic.client.settings.ProfileSettings
import com.orismusic.client.ui.components.Artwork
import com.orismusic.client.ui.components.ScreenHeader
import com.orismusic.client.ui.utils.stableStatusBarsPadding
import java.util.Calendar
import kotlin.math.abs

/** Set by the Home avatar so the settings screen opens straight on the profile. */
object ProfileLaunch {
    var pending by mutableStateOf(false)
}

/** A short title earned from what the phone has recorded, not picked from a menu. */
fun listenerTitle(stats: ListeningStats, artistCount: Int): String {
    val total = stats.totalStarts
    if (total < 5) return "New in orbit"
    val topArtist = stats.topArtists.firstOrNull()?.starts ?: 0
    val topSong = stats.topSongs.firstOrNull()?.starts ?: 0
    return when {
        topSong * 4 >= total && topSong >= 5 -> "On repeat"
        topArtist * 5 >= total * 2 -> "The loyalist"
        artistCount >= 15 -> "The wanderer"
        total >= 200 -> "Deep in the groove"
        else -> "The regular"
    }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 5..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    in 17..21 -> "Good evening"
    else -> "Still up"
}

/**
 * A small record that is drawn from the name: the same name always gets the same colours,
 * grooves and label, and it turns slowly while the profile is open.
 */
@Composable
fun ProfileDisc(name: String, size: androidx.compose.ui.unit.Dp, modifier: Modifier = Modifier, spinning: Boolean = false) {
    val seed = name.ifBlank { "Listener" }.fold(7) { acc, c -> acc * 31 + c.code }
    val hue = (abs(seed) % 360).toFloat()
    val body = Color.hsv(hue, 0.55f, 0.28f)
    val label = Color.hsv((hue + 40f) % 360f, 0.6f, 0.9f)
    val spin = rememberInfiniteTransition(label = "profile disc")
    val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart), label = "angle")
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).graphicsLayer { rotationZ = if (spinning) angle else 0f }) {
            val r = this.size.minDimension / 2f
            drawCircle(body, r)
            var g = r * 0.42f
            var i = 0
            while (g < r * 0.97f) {
                drawCircle(Color.White.copy(alpha = if (i % 3 == 0) 0.10f else 0.05f), g, style = Stroke(1.dp.toPx()))
                g += r * 0.055f; i++
            }
            // a bright sweep across the grooves, so it reads as vinyl and not a flat circle
            rotate(32f) {
                drawArc(Color.White.copy(alpha = 0.10f), -20f, 40f, true, Offset(0f, 0f), this.size)
                drawArc(Color.White.copy(alpha = 0.10f), 160f, 40f, true, Offset(0f, 0f), this.size)
            }
            drawCircle(label, r * 0.36f)
            drawCircle(Color.Black.copy(alpha = 0.55f), r * 0.05f)
        }
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "",
            fontSize = (size.value * 0.2f).sp, fontWeight = FontWeight.Bold,
            color = Color.Black.copy(alpha = 0.75f),
            modifier = Modifier.offset(y = -(size.value * 0.01f).dp),
        )
    }
}

/** The two colours a name seeds: the deep body and the bright accent. */
private fun discColors(name: String): Pair<Color, Color> {
    val seed = name.ifBlank { "Listener" }.fold(7) { acc, c -> acc * 31 + c.code }
    val hue = (abs(seed) % 360).toFloat()
    return Color.hsv(hue, 0.55f, 0.28f) to Color.hsv((hue + 40f) % 360f, 0.6f, 0.9f)
}

/** Concentric rings in the name's colours. */
@Composable
private fun RingsDisc(name: String, size: Dp, modifier: Modifier = Modifier) {
    val (body, bright) = discColors(name)
    Canvas(modifier.size(size).clip(CircleShape).background(body)) {
        val r = this.size.minDimension / 2f
        var g = r * 0.92f
        var i = 0
        while (g > r * 0.2f) {
            drawCircle(
                if (i % 2 == 0) bright.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.14f),
                g, style = Stroke(this.size.minDimension * 0.06f),
            )
            g -= r * 0.2f; i++
        }
        drawCircle(bright, r * 0.14f)
    }
}

/** A soft fade between the name's two colours, with its first letter. */
@Composable
private fun GradientDisc(name: String, size: Dp, modifier: Modifier = Modifier) {
    val (body, bright) = discColors(name)
    Box(
        modifier.size(size).clip(CircleShape)
            .background(Brush.linearGradient(listOf(bright, body))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "",
            fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Bold,
            color = Color.White.copy(alpha = 0.92f),
        )
    }
}

/** Plain: one letter on a quiet background. */
@Composable
private fun InitialDisc(name: String, size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            name.trim().firstOrNull()?.uppercase() ?: "",
            fontSize = (size.value * 0.38f).sp, fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The listener's badge, wherever Oris shows who they are: their photo when they
 * picked one, else the drawn disc style they chose, with the ring they chose
 * around it.
 */
@Composable
fun ProfileBadge(name: String, size: Dp, modifier: Modifier = Modifier, spinning: Boolean = false) {
    val context = LocalContext.current
    val ringBrush = when (ProfileSettings.ringStyle) {
        "accent" -> Brush.linearGradient(
            listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary),
        )
        "gradient" -> Brush.linearGradient(
            listOf(Color(0xFFE58E6D), Color(0xFFD0607E), Color(0xFF8E6DC8)),
        )
        else -> null
    }
    Box(
        modifier.size(size)
            .then(if (ringBrush != null) Modifier.border(2.dp, ringBrush, CircleShape).padding(3.dp) else Modifier)
            .clip(CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (ProfileSettings.hasPhoto) {
            coil3.compose.AsyncImage(
                model = coil3.request.ImageRequest.Builder(context)
                    .data(ProfileSettings.photoFile(context))
                    .memoryCacheKey("profile#${ProfileSettings.photoStamp}")
                    .diskCacheKey("profile#${ProfileSettings.photoStamp}")
                    .build(),
                contentDescription = name,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else when (ProfileSettings.discStyle) {
            "account" -> {
                val avatar = com.orismusic.client.settings.AccountSettings.avatarUrl
                if (com.orismusic.client.settings.AccountSettings.signedIn && avatar.isNotBlank()) {
                    Artwork(avatar, Modifier.fillMaxSize(), CircleShape, name, px = 150)
                } else {
                    InitialDisc(name, size, Modifier.fillMaxSize())
                }
            }
            "rings" -> RingsDisc(name, size, Modifier.fillMaxSize())
            "gradient" -> GradientDisc(name, size, Modifier.fillMaxSize())
            "initial" -> InitialDisc(name, size, Modifier.fillMaxSize())
            else -> ProfileDisc(name, size, Modifier.fillMaxSize(), spinning = spinning && ProfileSettings.spin)
        }
    }
}

/** Your Orbit: the name, a title earned from listening, and the listening numbers. */
@Composable
fun ProfilePage(onBack: () -> Unit, accountSection: @Composable () -> Unit = {}) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val store = LibraryStore.get(context)
    remember { OfflineAudio.load(context) }
    val liked by store.liked.collectAsState()
    val history by store.history.collectAsState()
    val saved by OfflineAudio.downloaded.collectAsState()
    val playCounts by store.playCounts.collectAsState()
    val playlists by PlaylistStore.get(context).playlists.collectAsState()
    val stats = listeningStats(playCounts, history + liked + saved + playlists.flatMap { it.songs }, top = 50)
    val artistCount = stats.topArtists.size
    var renaming by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val name = ProfileSettings.name

    Column(Modifier.fillMaxWidth().stableStatusBarsPadding()) {
        ScreenHeader(
            "Your orbit",
            leading = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } },
        )
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.clip(CircleShape).clickable { picking = true }) {
                    ProfileBadge(ProfileSettings.display, 92.dp, spinning = true)
                }
                Spacer(Modifier.width(18.dp))
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).clickable { renaming = true }) {
                    Text(greeting(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        ProfileSettings.display, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            listenerTitle(stats, artistCount),
                            Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                    if (name.isBlank()) Text(
                        "Tap to add your name", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }

            accountSection()

            if (stats.totalStarts == 0) {
                Text(
                    "Play a few songs and your numbers will show up here.",
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (ProfileSettings.showStats) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Plays", stats.totalStarts.toString(), Modifier.weight(1f))
                    StatTile("Songs", stats.countedSongs.toString(), Modifier.weight(1f))
                    StatTile("Artists", artistCount.toString(), Modifier.weight(1f))
                }
                val topSongs = stats.topSongs.take(8)
                if (topSongs.isNotEmpty()) {
                    Text("Most played", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                    val best = topSongs.first().starts.coerceAtLeast(1)
                    topSongs.forEachIndexed { i, sp ->
                        BarRow("${i + 1}", sp.song.title, sp.song.artist, sp.starts, best)
                    }
                }
                val topArtists = stats.topArtists.take(6)
                if (topArtists.isNotEmpty()) {
                    Text("Artists you keep coming back to", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
                    val best = topArtists.first().starts.coerceAtLeast(1)
                    topArtists.forEachIndexed { i, ap -> BarRow("${i + 1}", ap.artist, null, ap.starts, best) }
                }
                Text(
                    "Counted on this phone since counting began; clearing the history resets it.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            Text("Make it yours", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp))
            ProfileToggle("Spin the disc", "The badge turns slowly while this page is open", ProfileSettings.spin) { ProfileSettings.updateSpin(it) }
            ProfileToggle("Listening numbers", "Plays, top songs and artists on this page", ProfileSettings.showStats) { ProfileSettings.updateShowStats(it) }
            ProfileToggle("Show on Home", "Your badge in the Home top bar", ProfileSettings.homeDisc) { ProfileSettings.updateHomeDisc(it) }
        }
    }
    if (picking) {
        PictureDialog(name = ProfileSettings.display, onClose = { picking = false })
    }
    if (renaming) {
        var draft by remember { mutableStateOf(name) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text("What should Oris call you?") },
            text = {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it.take(24) }, singleLine = true,
                    placeholder = { Text("Your name") },
                )
            },
            confirmButton = { TextButton(onClick = { ProfileSettings.rename(draft); renaming = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { renaming = false }) { Text("Cancel") } },
        )
    }
}

/** The optional YouTube Music account card on the orbit page. */
@Composable
fun AccountCard(onSignIn: () -> Unit) {
    var confirmOut by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (AccountSettings.signedIn) {
            if (AccountSettings.avatarUrl.isNotBlank()) {
                Artwork(AccountSettings.avatarUrl, Modifier.size(52.dp).clip(CircleShape), CircleShape, px = 150)
            } else {
                ProfileDisc(AccountSettings.name, 52.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(AccountSettings.name.ifBlank { "Signed in" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    AccountSettings.email.ifBlank { "Your home feed and library follow this account." },
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = { confirmOut = true }) { Text("Sign out") }
        } else {
            Column(Modifier.weight(1f)) {
                Text("YouTube Music account", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Optional. Sign in for a home feed and recommendations that know you.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onSignIn) { Text("Sign in") }
        }
    }
    if (confirmOut) {
        AlertDialog(
            onDismissRequest = { confirmOut = false },
            title = { Text("Sign out of YouTube Music?") },
            text = { Text("Your home feed goes back to guest picks. Your plays, likes and stats on this phone stay.") },
            confirmButton = { TextButton(onClick = { AccountSettings.signOut(); confirmOut = false }) { Text("Sign out") } },
            dismissButton = { TextButton(onClick = { confirmOut = false }) { Text("Keep it") } },
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** One ranked line with a bar behind it sized against the leader. */
@Composable
private fun BarRow(rank: String, title: String, subtitle: String?, value: Int, best: Int) {
    val fill = (value.toFloat() / best).coerceIn(0.04f, 1f)
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            Modifier.fillMaxWidth(fill).height(56.dp)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
        )
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(rank, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(24.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(
                    subtitle, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(value.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}


/** A labelled switch row on the profile page. */
@Composable
private fun ProfileToggle(title: String, subtitle: String, on: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = set)
    }
}

/** Pick a photo or a drawn disc, and the ring around it. */
@Composable
private fun PictureDialog(name: String, onClose: () -> Unit) {
    val context = LocalContext.current
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && !ProfileSettings.savePhoto(context, uri)) {
            Toast.makeText(context, "Couldn't use that picture", Toast.LENGTH_SHORT).show()
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Your picture") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    DiscChoice("account", "Account") {
                        val avatar = com.orismusic.client.settings.AccountSettings.avatarUrl
                        if (com.orismusic.client.settings.AccountSettings.signedIn && avatar.isNotBlank()) {
                            Artwork(avatar, Modifier.size(46.dp).clip(CircleShape), CircleShape, name, px = 150)
                        } else {
                            InitialDisc(name, 46.dp)
                        }
                    }
                    DiscChoice("vinyl", "Vinyl") { ProfileDisc(name, 46.dp) }
                    DiscChoice("rings", "Rings") { RingsDisc(name, 46.dp) }
                    DiscChoice("gradient", "Fade") { GradientDisc(name, 46.dp) }
                    DiscChoice("initial", "Plain") { InitialDisc(name, 46.dp) }
                }
                if (ProfileSettings.hasPhoto) {
                    Text(
                        "Your photo shows while it is set; remove it to use a disc.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text("Frame", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf("none" to "None", "accent" to "Theme accent", "gradient" to "Warm gradient").forEach { (id, label) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .clickable { ProfileSettings.pickRingStyle(id) }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = ProfileSettings.ringStyle == id, onClick = { ProfileSettings.pickRingStyle(id) })
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Row {
                    TextButton(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (ProfileSettings.hasPhoto) "Change photo" else "Add a photo")
                    }
                    if (ProfileSettings.hasPhoto) {
                        TextButton(onClick = { ProfileSettings.clearPhoto(context) }) { Text("Remove photo") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Done") } },
    )
}

/** One drawn-disc option in the picture dialog, ringed when chosen. */
@Composable
private fun DiscChoice(id: String, label: String, disc: @Composable () -> Unit) {
    val on = ProfileSettings.discStyle == id
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(54.dp)
                .then(if (on) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape) else Modifier)
                .padding(4.dp)
                .clip(CircleShape)
                .clickable { ProfileSettings.pickDiscStyle(id) },
        ) { disc() }
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
