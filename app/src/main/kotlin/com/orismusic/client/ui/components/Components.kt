/*
 * Small reusable pieces of the Oris look: press feedback, shimmer skeletons,
 * artwork with crossfade, entry animations and artwork colour sampling.
 * Written for Oris.
 */
package com.orismusic.client.ui.components

import com.orismusic.client.ui.theme.OrisDimens
import com.orismusic.client.ui.theme.OrisMotion
import com.orismusic.client.ui.theme.OrisShapes
import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.provider.Settings
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.crossfade
import coil3.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Whether the app should hold its own motion back.
 *
 * This used to follow the OS animator duration scale, and that was wrong: the toggle is about
 * window transitions, and reading it here switched off every spring, press and lyric move in the
 * app at once on any phone with animations turned down. The motion is the product, so the app's
 * own motion no longer depends on a system switch. A person who wants less of it has the speed
 * setting, which slows the same motion rather than deleting it.
 */
@Composable
fun rememberReducedMotion(): Boolean = false

/** Squish-and-bounce press scale driven by an interaction source. A quick tap inside a list reports its press and release together, so the release plays the squish first when it never showed. */
@Composable
fun pressSquishScale(source: androidx.compose.foundation.interaction.InteractionSource, pressedScale: Float = 0.96f): androidx.compose.runtime.State<Float> {
    val scale = remember { androidx.compose.animation.core.Animatable(1f) }
    val reduced = rememberReducedMotion()
    androidx.compose.runtime.LaunchedEffect(source, pressedScale, reduced) {
        var pressed = 0
        source.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press -> {
                    pressed++
                    if (!reduced) launch { scale.animateTo(pressedScale, OrisMotion.pressSquish()) }
                }
                is androidx.compose.foundation.interaction.PressInteraction.Release, is androidx.compose.foundation.interaction.PressInteraction.Cancel -> {
                    pressed = (pressed - 1).coerceAtLeast(0)
                    if (pressed == 0) launch {
                        if (reduced) { scale.snapTo(1f); return@launch }
                        if (scale.value > pressedScale + 0.03f) scale.animateTo(pressedScale, androidx.compose.animation.core.tween(70))
                        scale.animateTo(1f, OrisMotion.pressRelease())
                    }
                }
            }
        }
    }
    return scale.asState()
}

/** Springy press feedback: the element squishes under the finger and bounces back. */
fun Modifier.pressClickable(onClick: () -> Unit, pressedScale: Float = 0.96f): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val scale = pressSquishScale(source, pressedScale)
    this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/**
 * The paper look's press: a fast step and an inked control, not a bounce.
 *
 * Springs and overshoot are the other faces' language; on a printed page the honest motion is a
 * snap. So this one barely moves the scale, over about a tenth of a second, and fills the control
 * with ink while the finger is on it, which is what a printed control does when it is pressed.
 */
fun Modifier.paperPressClickable(onClick: () -> Unit): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val ink = remember { androidx.compose.animation.core.Animatable(0f) }
    val reduced = rememberReducedMotion()
    androidx.compose.runtime.LaunchedEffect(source, reduced) {
        source.interactions.collect { interaction ->
            when (interaction) {
                is androidx.compose.foundation.interaction.PressInteraction.Press ->
                    if (reduced) ink.snapTo(1f) else ink.animateTo(1f, androidx.compose.animation.core.tween(100))
                is androidx.compose.foundation.interaction.PressInteraction.Release,
                is androidx.compose.foundation.interaction.PressInteraction.Cancel ->
                    if (reduced) ink.snapTo(0f) else ink.animateTo(0f, androidx.compose.animation.core.tween(120))
            }
        }
    }
    this
        .graphicsLayer {
            val k = 1f - 0.015f * ink.value
            scaleX = k
            scaleY = k
        }
        .drawWithContent {
            drawContent()
            if (ink.value > 0.01f) drawRect(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.16f * ink.value))
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Springy press feedback with a long-press action, for chips that hide their menu. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.pressCombinedClickable(
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    pressedScale: Float = 0.96f,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val scale = pressSquishScale(source, pressedScale)
    this
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .combinedClickable(interactionSource = source, indication = null, onClick = onClick, onLongClick = onLongClick)
}

/**
 * Mochy's pill press: the bar tilts up to [maxTiltDegrees] toward the side the finger landed on
 * and shrinks to [pressedScale], on a no-bounce spring. A press that does nothing reads as flat.
 */
fun Modifier.pressTiltClickable(
    onClick: () -> Unit,
    pressedScale: Float = 0.97f,
    maxTiltDegrees: Float = 6f,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val amount = remember { androidx.compose.animation.core.Animatable(0f) }
    val side = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(pressed) {
        amount.animateTo(
            if (pressed) 1f else 0f,
            androidx.compose.animation.core.spring(
                androidx.compose.animation.core.Spring.DampingRatioNoBouncy, 420f,
            ),
        )
    }
    this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == androidx.compose.ui.input.pointer.PointerEventType.Press) {
                        val x = event.changes.firstOrNull()?.position?.x ?: 0f
                        val w = size.width.coerceAtLeast(1)
                        side.floatValue = ((x / w) * 2f - 1f).coerceIn(-1f, 1f)
                    }
                }
            }
        }
        .graphicsLayer {
            val a = amount.value
            rotationZ = side.floatValue * maxTiltDegrees * a
            val s = 1f - (1f - pressedScale) * a
            scaleX = s
            scaleY = s
        }
        .clickable(interactionSource = source, indication = null, onClick = onClick)
}

/** Moving highlight for loading placeholders. */
fun Modifier.shimmer(): Modifier = composed {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(tween(OrisMotion.ShimmerPeriod, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer x",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val shine = MaterialTheme.colorScheme.surfaceContainerHighest
    this.background(
        Brush.linearGradient(
            colors = listOf(base, shine, base),
            start = androidx.compose.ui.geometry.Offset(x, 0f),
            end = androidx.compose.ui.geometry.Offset(x + 400f, 200f),
        ),
    )
}

/**
 * Which rows already played their entrance, for a screen that is rebuilt when you come back to it.
 * Marks from a stale epoch (a refresh cleared the set meanwhile) are dropped, and a new scope
 * (another account or session) starts empty.
 */
class EntranceSeen {
    private val slots = HashSet<Int>()
    private var scope: Any? = null
    var epoch = 0
        private set

    fun has(slot: Int) = slot in slots
    fun mark(slot: Int, markEpoch: Int) { if (markEpoch == epoch) slots.add(slot) }
    fun clear() { epoch++; slots.clear() }
    fun enter(newScope: Any?) { if (newScope != scope) { scope = newScope; clear() } }
}

/** Null means every row always plays its entrance. */
val LocalEntranceSeen = androidx.compose.runtime.staticCompositionLocalOf<EntranceSeen?> { null }

/** Fades and slides a list item in once, 55ms after the row before it. */
fun Modifier.entrance(index: Int = 0): Modifier = composed {
    val reduced = rememberReducedMotion()
    val seen = LocalEntranceSeen.current
    val slot = androidx.compose.runtime.currentCompositeKeyHash
    val epoch = remember { seen?.epoch ?: 0 }
    val already = remember { seen?.has(slot) == true }
    val progress = remember { Animatable(if (reduced || already) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (reduced || already) return@LaunchedEffect
        delay((index.coerceAtMost(8) * 55).toLong())
        progress.animateTo(1f, OrisMotion.standard())
        seen?.mark(slot, epoch)
    }
    this.graphicsLayer {
        alpha = progress.value
        translationY = (1f - progress.value) * 36f
    }
}

/**
 * Covers that have already drawn once in this process. A card that comes back on screen can then
 * offer its shared-cover key from the first frame, before Coil reports success again.
 */
/** The decoded cover the mini player is showing, so the open flight can draw those same pixels at once. */
object SharedCover {
    private var key by androidx.compose.runtime.mutableStateOf<String?>(null)
    private var painter by androidx.compose.runtime.mutableStateOf<androidx.compose.ui.graphics.painter.Painter?>(null)
    fun put(url: String, p: androidx.compose.ui.graphics.painter.Painter) { key = url; painter = p }
    fun get(url: String?): androidx.compose.ui.graphics.painter.Painter? = if (url != null && url == key) painter else null
}

object LoadedCovers {
    private val urls = LinkedHashSet<String>()
    @Synchronized fun has(url: String?) = url != null && url in urls
    @Synchronized fun add(url: String?) {
        if (url.isNullOrBlank()) return
        urls.remove(url)
        urls.add(url)
        while (urls.size > 400) urls.remove(urls.first())
    }
    @Synchronized fun remove(url: String?) { urls.remove(url) }
    @Synchronized fun clear() = urls.clear()
}

/** Cover art with a soft placeholder and a crossfade when it arrives. */
/**
 * YouTube Music hands out small cover URLs (60 to 226 px). The image hosts serve any size from the
 * same path, so rewrite the request to the size we actually draw: a clean `=w-h` on the base URL
 * with no stale suffix. Video stills ask for the 1280 frame; YouTubeThumbnailFallbackInterceptor
 * retries the next smaller variant when it does not exist for that video.
 */
private val ytimgQuality = Regex("(default|mqdefault|hqdefault|sddefault|maxresdefault|hq720)\\.jpg")
private val bareGoogleHost = Regex("https://lh\\d+\\.googleusercontent\\.com/.*")

// Requested sizes round UP into a few buckets, so nothing fetches smaller than it draws and
/** The smallest still the host publishes that still covers [px] drawn pixels. */
private fun ytimgRung(px: Int): String = when {
    // A square crop only ever gets the still's height, and the smaller stills are letterboxed
    // into a 4:3 frame: asking for mqdefault for a row thumbnail gave a 180px picture that reads
    // as 144p on a phone. The ladder starts one rung higher for anything small.
    px <= 320 -> "hqdefault.jpg"
    px <= 480 -> "sddefault.jpg"
    px <= 640 -> "hq720.jpg"
    else -> "maxresdefault.jpg"
}

private fun coverBucket(px: Int): Int = when {
    px <= 256 -> 256
    px <= 544 -> 544
    px <= 1200 -> 1200
    else -> 2400
}

fun upscaleCover(url: String?, px: Int): String? {
    if (url.isNullOrBlank()) return url
    if (url.contains("i.ytimg.com")) {
        // The host offers these stills and nothing in between: 320, 480, 640 and 1280 wide. Take
        // the smallest one that is at least as big as the space it is drawn in, so a 120dp tile
        // does not pull a 1280px frame and a full width cover does not settle for 480. The
        // fallback ladder in YouTubeThumbnailFallbackInterceptor steps down when a video has no
        // top-resolution still.
        return url.replace(ytimgQuality, ytimgRung(px))
    }
    val size = coverBucket(px)
    if (url.contains("googleusercontent.com") && url.contains("=w")) {
        return "${url.split("=w")[0]}=w$size-h$size-p-l90-rj"
    }
    if (url.contains("ggpht.com")) {
        // Only the size after "=" is swapped; picture ids can themselves contain "-s".
        return "${url.substringBefore("=")}=s$size"
    }
    if (bareGoogleHost.matchEntire(url) != null) {
        return "${url.split("=")[0]}=w$size-h$size-p-l90-rj"
    }
    return url
}

/** Just the host, never the whole url: the diagnostic keeps no picture addresses. */
private fun coverHost(url: String?): String =
    url?.substringAfter("//")?.substringBefore('/')?.takeIf { it.isNotBlank() } ?: "unknown host"

/** The one thing worth recording about a failed cover: which host refused it, and how. */
private fun coverFailure(result: coil3.request.ErrorResult): String {
    val code = (result.throwable as? coil3.network.HttpException)?.response?.code
    return if (code != null) "http $code" else (result.throwable?.javaClass?.simpleName ?: "error")
}

@Composable
fun Artwork(
    url: String?,
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(12.dp),
    contentDescription: String? = null,
    px: Int = 600,
    onLoaded: (() -> Unit)? = null,
    // The size of the picture that was actually decoded, so a caller that has to lay out around
    // the artwork's own shape can use the picture it is given instead of a copy of it.
    onSize: ((Int, Int) -> Unit)? = null,
    fade: Boolean = true,
    share: Boolean = false,
    deletterbox: Boolean = false,
    onResolved: ((String?) -> Unit)? = null,
    onZoom: ((Float) -> Unit)? = null,
    uncropped: Boolean = false,
) {
    val context = LocalContext.current
    // The session advertises a content uri so the system card can fetch the cover from the app.
    // Every image the UI draws still loads the picture url itself, so decoding and the cache
    // keys stay exactly what they were.
    val url = com.orismusic.client.playback.MediaArtworkProvider.httpUrl(url) ?: url
    // The session only ever needs the cover the player is showing, so the large player
    // placements say which one that is and nothing else is copied into session memory.
    if (px >= 900) androidx.compose.runtime.LaunchedEffect(url) {
        com.orismusic.client.playback.SessionArtCache.want(upscaleCover(url, if (px <= 200) 320 else px))
    }
    // Every cover that fails gets one more try on the untouched url before the stand-in: the
    // hosts refuse some rewritten sizes outright, and the original usually exists. The retry is
    // unconditional - a url we did not rewrite is exactly the common case - and it is bounded:
    // one attempt, then the stand-in, because a cover that cannot load must not leave an empty
    // box pulsing forever.
    var rawOnly by remember(url) { androidx.compose.runtime.mutableStateOf(false) }
    // A thumbnail drawn small on a dense screen still needs a real picture: at three times the
    // density a 48dp row cover is 144 pixels, and the host's smallest still is 180 tall before
    // the square crop takes its share. Every small placement therefore asks for the 320 rung
    // rather than its own pixel size, and the decode stays as small as the box.
    val coverPx = if (px <= 200) 320 else px
    val request = remember(url, px, coverPx, fade, rawOnly) {
        ImageRequest.Builder(context).data(if (rawOnly) url else upscaleCover(url, coverPx)).apply {
            // A retry of the same url needs its own cache key, or the loader treats it as the
            // request that just failed and never reports back.
            if (rawOnly) memoryCacheKey(url?.let { "oris-cover-retry:$it" })
            if (px <= 200) {
                size(px)
                precision(coil3.size.Precision.INEXACT)
                // One stable key per song, so bigger placements can reuse this decode as their placeholder.
                memoryCacheKey(url?.let { "oris-cover-thumb:$it" })
            } else {
                // The list thumbnail (same song, small decode) stands in instantly while the
                // full-size frame loads, so opening the player never shows a blank cover.
                placeholderMemoryCacheKey(url?.let { "oris-cover-thumb:$it" })
            }
        // The player's own cover is moved by the face, not faded by the loader: a crossfade on top of
            // a spring reads as a crossfade. Small placements keep it.
            }.crossfade(if (fade && px < 1200) 300 else 0).build()
    }
    var loaded by remember(url) { androidx.compose.runtime.mutableStateOf(LoadedCovers.has(url)) }
    var failed by remember(url) { androidx.compose.runtime.mutableStateOf(false) }
    // The retry is bounded in time as well as in count: if the second attempt never reports
    // back, the stand-in still appears instead of a pulsing box.
    if (rawOnly && !failed) androidx.compose.runtime.LaunchedEffect(url, rawOnly) {
        kotlinx.coroutines.delay(2000)
        if (!loaded) {
            failed = true
            LoadedCovers.remove(url)
            com.orismusic.client.utils.PlaybackDiagnostic.note("cover: retry never answered at " + coverHost(url))
            onResolved?.invoke(url)
        }
    }
    // A soft pulse while the cover loads, so empty boxes read as "loading" and not "broken".
    val base = MaterialTheme.colorScheme.surfaceVariant
    val pulse = if (loaded || failed || url.isNullOrBlank()) base else {
        val t = androidx.compose.animation.core.rememberInfiniteTransition(label = "cover pulse")
        val a by t.animateFloat(0f, 1f, androidx.compose.animation.core.infiniteRepeatable(
            OrisMotion.entrance(easing = androidx.compose.animation.core.LinearEasing),
            androidx.compose.animation.core.RepeatMode.Reverse), label = "cover pulse alpha")
        androidx.compose.ui.graphics.lerp(base, MaterialTheme.colorScheme.surfaceContainerHigh, a)
    }
    // A cover that is missing or fails to load gets a considered stand-in, not a hole:
    // a quiet two-tone wash seeded from the title, with a single note at its centre.
    if (url.isNullOrBlank() || failed) {
        LaunchedEffect(url) { onResolved?.invoke(url) }
        val seed = kotlin.math.abs((contentDescription ?: url ?: "oris").hashCode())
        val hues = listOf(
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
        )
        val hue = hues[seed % hues.size]
        val depth = 0.16f + (seed / 11 % 18) / 100f
        val low = androidx.compose.ui.graphics.lerp(base, hue, depth)
        val high = androidx.compose.ui.graphics.lerp(base, hue, depth + 0.2f)
        Box(
            modifier.clip(shape).background(Brush.linearGradient(listOf(low, high))),
            contentAlignment = Alignment.Center,
        ) {
            androidx.compose.material3.Icon(
                com.orismusic.client.ui.theme.OrisIcons.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                modifier = Modifier.fillMaxSize(0.42f),
            )
        }
        return
    }
    // A 4:3 YouTube still of 16:9 content has black bars baked in; a 4/3 zoom crops exactly the
    // bars away. Only where asked (the player hero); a real 4:3 cover loses a top and bottom band.
    var zoom by remember(url) { androidx.compose.runtime.mutableFloatStateOf(1f) }
    val onCoverLoaded: (coil3.compose.AsyncImagePainter.State.Success) -> Unit = { result ->
        loaded = true; LoadedCovers.add(url); onLoaded?.invoke(); onResolved?.invoke(url)
        val image = result.result.image
        if (image.width > 0 && image.height > 0) onSize?.invoke(image.width, image.height)
        if (deletterbox) {
            val ih = result.result.image.height
            val aspect = if (ih > 0) result.result.image.width.toFloat() / ih else 0f
            if (aspect in 1.28f..1.42f) zoom = 4f / 3f
            onZoom?.invoke(zoom)
        }
        if (share && url != null) SharedCover.put(url, androidx.compose.ui.graphics.painter.BitmapPainter(result.result.image.toBitmap().asImageBitmap()))
    }
    val onCoverFailed: (coil3.compose.AsyncImagePainter.State.Error) -> Unit = { result ->
        if (!rawOnly) {
            com.orismusic.client.utils.PlaybackDiagnostic.note("cover: retry on the original url at " + coverHost(url))
            rawOnly = true
        } else {
            failed = true
            LoadedCovers.remove(url)
            com.orismusic.client.utils.PlaybackDiagnostic.note("cover: failed at " + coverHost(url) + ", " + coverFailure(result.result))
            onResolved?.invoke(url)
        }
    }
    val coverModifier = modifier.graphicsLayer { scaleX = zoom; scaleY = zoom }.clip(shape).background(pulse)
    if (uncropped) {
        // The picture itself is decoded uncropped and at the size it is drawn, so the artwork the
        // face receives is the whole sleeve and its own last row really is its last row. Only this
        // path asks for it: grids and cards want a cheap cropped thumbnail and keep getting one.
        val fitRequest = remember(request, px) {
            request.newBuilder()
                .size(px)
                .scale(coil3.size.Scale.FIT)
                .precision(coil3.size.Precision.INEXACT)
                .build()
        }
        // An uncropped cover sits on its own blurred copy of itself, so the whole picture shows
        // inside whatever frame the caller gives it: no edge lost, and no bare bar behind it.
        Box(coverModifier) {
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize().graphicsLayer { alpha = 0.6f }
                    .then(
                        if (com.orismusic.client.settings.AppearanceSettings.brutalist) Modifier
                        else Modifier.blur(26.dp),
                    ),
            )
            AsyncImage(
                model = fitRequest,
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                onSuccess = onCoverLoaded,
                onError = onCoverFailed,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onSuccess = onCoverLoaded,
            onError = onCoverFailed,
            modifier = coverModifier,
        )
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier.padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp)) {
        // The Oris signature: a small satellite dot ahead of the title.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(6.dp).clip(androidx.compose.foundation.shape.CircleShape)
                .background(MaterialTheme.colorScheme.tertiary))
            Spacer(Modifier.width(9.dp))
            Text(title, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 15.dp))
        }
    }
}

/** One song line used across Library, queue and detail lists. */
@Composable
fun SongRow(
    title: String,
    subtitle: String,
    thumbnail: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    thumbModifier: Modifier = Modifier,
    titleColor: Color? = null,
    subtitleColor: Color? = null,
    /** When set, a long press starts selection instead of doing nothing. Kept before [trailing]
     *  so a trailing lambda at a call site still means the row's content, not this. */
    onLongClick: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    // In the brutalist Look a list is a page of rules: the cover squared, the title in the bold
    // face, the second line in mono, and one hairline closing the row. The row itself is square
    // and unlit, because a rounded highlight is the thing this language refuses.
    val brutalist = com.orismusic.client.settings.AppearanceSettings.brutalist
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = OrisDimens.ListRowHeight)
            .padding(horizontal = if (brutalist) 16.dp else 12.dp)
            .clip(OrisShapes.Row)
            .background(if (highlight && !brutalist) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent)
            .then(
                if (brutalist) {
                    Modifier.drawBehind {
                        val y = size.height - 1.dp.toPx() / 2f
                        drawLine(
                            color = Color(0xFF101010),
                            start = androidx.compose.ui.geometry.Offset(0f, y),
                            end = androidx.compose.ui.geometry.Offset(size.width, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                } else Modifier,
            )
            .then(
                if (onLongClick == null) Modifier.pressClickable(onClick, 0.98f)
                else Modifier.pressCombinedClickable(onClick, onLongClick, 0.98f),
            )
            .padding(horizontal = if (brutalist) 0.dp else 8.dp, vertical = if (brutalist) 14.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The Look's list is type on rules: no cover in the row, the way Home reads.
        if (!brutalist) {
            Artwork(thumbnail, thumbModifier.size(OrisDimens.ListThumb), OrisShapes.RowThumb, px = 300)
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = if (brutalist) MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = FontWeight.Bold,
                ) else MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 14.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.42).sp,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = titleColor ?: if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            )
            if (brutalist) {
                if (subtitle.isNotBlank()) Text(
                    subtitle.uppercase(),
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified,
                    ),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = subtitleColor ?: Color(0xFF565350),
                )
            } else {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.24).sp,
                    ),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = subtitleColor ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
            }
        }
        trailing()
    }
}

/** Placeholder card and row shapes shown while content loads. */
@Composable
fun SkeletonCard(size: androidx.compose.ui.unit.Dp = 140.dp) {
    Column(Modifier.width(size)) {
        Box(Modifier.size(size).clip(OrisShapes.Card).shimmer())
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth(0.8f).height(12.dp).clip(RoundedCornerShape(6.dp)).shimmer())
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth(0.5f).height(10.dp).clip(RoundedCornerShape(5.dp)).shimmer())
    }
}

/**
 * Average colour of the artwork, leaning towards the more saturated pixels, so screens can
 * wear a tint of the song that is playing. Null until the image has loaded.
 */
@Composable
fun rememberArtworkColor(url: String?): Color? {
    val context = LocalContext.current
    val color by produceState<Color?>(null, url) {
        if (url == null) { value = null; return@produceState }
        val request = ImageRequest.Builder(context).data(url).size(48, 48).allowHardware(false).build()
        val result = SingletonImageLoader.get(context).execute(request)
        val bitmap: Bitmap? = (result as? SuccessResult)?.image?.toBitmap()
        // A failed or empty load clears to the caller's fallback instead of keeping the last
        // song's colour, which would otherwise sit on screen for the whole track.
        value = bitmap?.let { sampleColor(it) }
    }
    return color
}

/** The screen wears a tint of the given artwork, dissolving into the page background. */
fun Modifier.artworkTintBackdrop(url: String?, strength: Float = 0.3f): Modifier = composed {
    // The Look has no artwork wash: the page is paper and the ink is the design. A tint here only
    // put a grey band over the top of every list.
    if (com.orismusic.client.settings.AppearanceSettings.brutalist) return@composed this
    val bg = MaterialTheme.colorScheme.background
    val tint by androidx.compose.animation.animateColorAsState(
        targetValue = rememberArtworkColor(url) ?: bg,
        animationSpec = OrisMotion.slow(),
        label = "artwork tint",
    )
    val extent = with(androidx.compose.ui.platform.LocalDensity.current) { 420.dp.toPx() }
    this.background(
        Brush.verticalGradient(listOf(tint.copy(alpha = strength), bg), endY = extent),
    )
}

private fun sampleColor(bitmap: Bitmap): Color {
    var r = 0.0; var g = 0.0; var b = 0.0; var weight = 0.0
    val w = bitmap.width; val h = bitmap.height
    val hsv = FloatArray(3)
    for (y in 0 until h step 2) for (x in 0 until w step 2) {
        val p = bitmap.getPixel(x, y)
        android.graphics.Color.colorToHSV(p, hsv)
        val wt = 0.15 + hsv[1] * hsv[2]
        r += android.graphics.Color.red(p) * wt
        g += android.graphics.Color.green(p) * wt
        b += android.graphics.Color.blue(p) * wt
        weight += wt
    }
    if (weight == 0.0) return Color.DarkGray
    return Color((r / weight).toInt(), (g / weight).toInt(), (b / weight).toInt())
}

@Composable
fun AsyncError(
    title: String,
    modifier: Modifier = Modifier,
    body: String? = null,
    details: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (body != null) Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (onRetry != null) TextButton(onClick = onRetry, modifier = Modifier.padding(top = 8.dp)) { Text("Try again") }
        if (details != null) {
            var show by remember { mutableStateOf(false) }
            Text(
                text = if (show) "Hide details" else "Details",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(12.dp))
                    .clickable { show = !show }.padding(horizontal = 16.dp, vertical = 6.dp),
            )
            if (show) Text(
                text = details,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

/** Name-and-create dialog for the song menus' "New playlist" action: creating from a
 *  song menu adds that song to the fresh list, so the action never dead-ends. */
@Composable
fun CreatePlaylistDialog(onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        // In the brutalist Look a dialog is paper with one hairline around it: square, unlit, and
        // titled in the bold face rather than a tinted container with a rounded corner.
        containerColor = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
            androidx.compose.ui.graphics.Color(0xFFF7F4EE) else androidx.compose.material3.AlertDialogDefaults.containerColor,
        modifier = if (com.orismusic.client.settings.AppearanceSettings.brutalist)
            Modifier.border(1.dp, androidx.compose.ui.graphics.Color(0xFF101010)) else Modifier,
        title = { Text("New playlist") },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text("Name") })
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name.trim()) }, enabled = name.isNotBlank()) { Text("Create") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
