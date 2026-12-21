package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// Two looks, because there are two: the room lit by the cover's colour, or plain black. The old
// "blurred artwork" went when the default face stopped being a photograph of the cover, and it
// sat here doing exactly what "artwork gradient" did, which is a choice that is not a choice.
enum class PlayerBackgroundStyle(val label: String) { Gradient("Cover glow"), Solid("Solid black") }
enum class TransportSize(val label: String, val k: Float) { Compact("Compact", 0.85f), Regular("Regular", 1f), Large("Large", 1.15f) }
enum class PlayGlyph(val label: String) { Rounded("Rounded"), Sharp("Sharp"), Outlined("Outline") }
enum class SkipGlyph(val label: String) { Double("Double arrows"), Bar("Skip bar") }
enum class ArtworkStyle(val label: String) { Classic("Classic"), Soft("Soft square"), Disc("Record"), Halo("Halo"), Arch("Arch"), Tilt("Offbeat"), Ticket("Ticket"), Float("Floating") }
enum class PlayButtonStyle(val label: String) { Bare("Bare glyph"), Orbit("Orbit ring"), Disc("Plain disc"), Pebble("Soft pebble"), Bloom("Bloom"), Ripple("Quiet ripple") }
enum class PlayerSeekBar(val label: String) { Slim("Slim line"), Thick("Thick line"), Wave("Wave") }
enum class LyricSize(val label: String) { Compact("Small"), Regular("Regular"), Large("Large") }
enum class LyricAnim(val label: String) { Glow("Glow"), Rise("Rise"), Calm("Calm") }

/** Where the sung lyric line takes its colour. Custom never blends into the backdrop: the pane nudges it readable. */
enum class LyricsColourMode(val label: String) { Off("Off"), FromTheCover("From the cover"), Custom("Custom") }
enum class FadeLength(val label: String, val ms: Long) { Off("Off", 0), Short("Short", 400), Medium("Medium", 1200), Long("Long", 2500) }

/** How big a stream a song may resolve at. Auto watches the measured connection speed and
 * recent failures; Data saver stays on the smallest stream no matter the network. */
enum class StreamQuality(val label: String) { Auto("Auto"), High("High"), Low("Low"), DataSaver("Data saver") }


enum class SwipeSensitivity(val label: String) { Low("Low"), Regular("Regular"), High("High") }

/** Which buttons sit in the flagship transport row. */
enum class TransportButtons(val label: String) { Three("Three buttons"), TenSeconds("Skip 10 seconds"), QueueRepeat("Queue and repeat") }

/** Which face the open player wears. */
enum class PlayerSkin(val label: String) { Oris("Oris"), Wash("Wash"), Label("Label"), Poster("Poster"), Type("Type") }

/** How high the wash face's bottom bar sits above the navigation inset. */
enum class WashBar(val label: String, val liftDp: Float) {
    Reference("Reference", 0f),
    Higher("Higher", 12f),
    Highest("Highest", 24f),
}

/** The wash face's play pill size, the reference being the frame's own. */
enum class WashPillSize(val label: String, val scale: Float) {
    Reference("Reference", 1f),
    Larger("Larger", 1.12f),
    Largest("Largest", 1.24f),
}

/** How much of the screen the wash face's cover takes. */
enum class WashCoverHeight(val label: String, val scale: Float) {
    Reference("Reference", 1f),
    Taller("Taller", 1.05f),
    Tallest("Tallest", 1.10f),
}

/** Where a tapped song starts playing. */
enum class TapOpen(val label: String) { Fullscreen("Full player"), Miniplayer("Miniplayer") }

/**
 * Player options. Compose state, saved in their own preferences file. To add an option:
 * add a field here, read and write it below, then add a row on the Player settings page.
 */
object PlayerSettings {
    private var store: android.content.SharedPreferences? = null

    var skipGlyph by mutableStateOf(SkipGlyph.Double)
    var playGlyph by mutableStateOf(PlayGlyph.Rounded)
    var transportSize by mutableStateOf(TransportSize.Regular)
    var transportButtons by mutableStateOf(TransportButtons.Three)
    var backgroundStyle by mutableStateOf(PlayerBackgroundStyle.Gradient)
    var skin by mutableStateOf(PlayerSkin.Wash)
    var playButton by mutableStateOf(PlayButtonStyle.Bare)
    var seekBar by mutableStateOf(PlayerSeekBar.Slim)
    var remaining by mutableStateOf(false)
    var lyricSize by mutableStateOf(LyricSize.Regular)
    var lyricsCentered by mutableStateOf(false)
    var lyricsTapSeek by mutableStateOf(true)
    var lyricsAutoScroll by mutableStateOf(true)
    var swipeSensitivity by mutableStateOf(SwipeSensitivity.Regular)
    var haptics by mutableStateOf(true)
    var meridianDot by mutableStateOf(true)
    var tapOpen by mutableStateOf(TapOpen.Miniplayer)
    var canvas by mutableStateOf(false)
    // The wash face's own options. Every default is the reference frame's geometry, so a fresh
    // install looks exactly like the frame until the user moves something.
    var washBar by mutableStateOf(WashBar.Reference)
    var washPill by mutableStateOf(WashPillSize.Reference)
    var washCover by mutableStateOf(WashCoverHeight.Reference)
    var washLyric by mutableStateOf(true)
    /** Muted video loop behind the artist name on artist pages. Off by default, unmetered networks only. */
    var artistVideo by mutableStateOf(false)
    var lyricsShareStyle by mutableStateOf("")
    var lyricsRomanize by mutableStateOf(false)
    var lyricsRomanizeAsMain by mutableStateOf(false)
    var lyricsTinted by mutableStateOf(false)
    var lyricsColourMode by mutableStateOf(LyricsColourMode.Off)
    /** Lift a cover-derived lyric colour toward white when the artwork reads too dark. Off by default. */
    var lyricsLighter by mutableStateOf(false)
    var lyricsDarkTreatment by mutableStateOf(false)
    var lyricsFont by mutableStateOf("default")
    var likeAnimation by mutableStateOf("burst")
    var lyricsCustomColour by mutableStateOf(0xFFFFC857.toInt())
    var lyricsSourceChip by mutableStateOf(true)
    var lyricsImmersive by mutableStateOf(true)
    /** The live lyric line on the player card under the song, without opening the lyrics. */
    var deckLyrics by mutableStateOf(true)
    var lyricsLineAnim by mutableStateOf(LyricAnim.Glow)
    var lyricsStrictMatch by mutableStateOf(false)
    var showFormatBadge by mutableStateOf(false)
    var showFormatSampleRate by mutableStateOf(false)
    var playerStatusBar by mutableStateOf(true)
    var playerNavBar by mutableStateOf(true)
    var transportFade by mutableStateOf(FadeLength.Short)
    /** Milliseconds one song blends into the next when one follows it; 0 is off. */
    var songCrossfadeMs by mutableIntStateOf(0)
    /** Pause when another app takes the sound, and resume when it lets go. */
    var focusPause by mutableStateOf(true)
    var streamQuality by mutableStateOf(StreamQuality.Auto)

    private inline fun <reified E : Enum<E>> android.content.SharedPreferences.enum(key: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == getString(key, "") } ?: default

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("player_look", Context.MODE_PRIVATE)
        store = p
        skipGlyph = p.enum("skip_glyph", SkipGlyph.Double)
        playGlyph = p.enum("play_glyph", PlayGlyph.Rounded)
        transportSize = p.enum("transport_size", TransportSize.Regular)
        transportButtons = p.enum("transport_buttons", TransportButtons.Three)
        backgroundStyle = p.enum("background_style", PlayerBackgroundStyle.Gradient)
        skin = p.enum("skin", PlayerSkin.Wash)
        // The wash face took over as the default once, in 3.2.34: an install still wearing the
        // old default moves across a single time, and picking it again afterwards sticks.
        if (!p.getBoolean("skin_wash_default", false)) {
            if (skin == PlayerSkin.Oris) skin = PlayerSkin.Wash
            p.edit().putBoolean("skin_wash_default", true).apply()
        }
        playButton = PlayButtonStyle.Bare
        seekBar = p.enum("seek_bar", PlayerSeekBar.Slim)
        remaining = p.getBoolean("remaining", false)
        lyricSize = p.enum("lyric_size", LyricSize.Regular)
        lyricsCentered = p.getBoolean("lyrics_centered", false)
        lyricsTapSeek = p.getBoolean("lyrics_tap_seek", true)
        lyricsAutoScroll = p.getBoolean("lyrics_auto_scroll", true)
        swipeSensitivity = p.enum("swipe_sensitivity", SwipeSensitivity.Regular)
        haptics = p.getBoolean("haptics", true)
        meridianDot = p.getBoolean("meridian_dot", true)
        tapOpen = p.enum("tap_open", TapOpen.Miniplayer)
        canvas = p.getBoolean("canvas", false)
        washBar = p.enum("wash_bar", WashBar.Reference)
        washPill = p.enum("wash_pill", WashPillSize.Reference)
        washCover = p.enum("wash_cover", WashCoverHeight.Reference)
        washLyric = p.getBoolean("wash_lyric", true)
        artistVideo = p.getBoolean("artist_video", false)
        lyricsShareStyle = p.getString("lyrics_share_style", "") ?: ""
        lyricsRomanize = p.getBoolean("lyrics_romanize", false)
        lyricsRomanizeAsMain = p.getBoolean("lyrics_romanize_as_main", false)
        lyricsTinted = p.getBoolean("lyrics_tinted", false)
        // lyrics default to plain white; artwork tint is opt-in in Lyrics settings
        lyricsColourMode = p.enum("lyrics_colour_mode", LyricsColourMode.Off)
        lyricsLighter = p.getBoolean("lyrics_lighter", false)
        lyricsDarkTreatment = p.getBoolean("lyrics_dark_treatment", false)
        lyricsFont = p.getString("lyrics_font", "default").orEmpty().ifBlank { "default" }
        likeAnimation = p.getString("like_animation", "burst").orEmpty().ifBlank { "burst" }
        lyricsCustomColour = p.getInt("lyrics_custom_colour", 0xFFFFC857.toInt())
        lyricsSourceChip = p.getBoolean("lyrics_source_chip", true)
        lyricsImmersive = p.getBoolean("lyrics_immersive", true)
        deckLyrics = p.getBoolean("deck_lyrics", true)
        lyricsLineAnim = p.enum("lyrics_line_anim", LyricAnim.Glow)
        lyricsStrictMatch = p.getBoolean("lyrics_strict_match", false)
        showFormatBadge = p.getBoolean("format_badge_on", false)
        showFormatSampleRate = p.getBoolean("show_format_rate", false)
        playerStatusBar = p.getBoolean("player_status_bar", true)
        playerNavBar = p.getBoolean("player_nav_bar", true)
        transportFade = p.enum("transport_fade", FadeLength.Short)
        songCrossfadeMs =
            if (p.contains("song_crossfade_ms")) p.getInt("song_crossfade_ms", 0)
            else p.enum("song_crossfade", FadeLength.Off).ms.toInt()
        focusPause = p.getBoolean("focus_pause", true)
        streamQuality = p.enum("stream_quality", StreamQuality.Auto)
        LyricTiming.init(context)
    }

    /** Drops the cached handle and reads the saved values again, after a Look rewrote them. */
    fun reload(context: Context) {
        store = null
        init(context)
    }

    fun save() {
        store?.edit()
            ?.putString("skip_glyph", skipGlyph.name)
            ?.putString("play_glyph", playGlyph.name)
            ?.putString("transport_size", transportSize.name)
            ?.putString("transport_buttons", transportButtons.name)
            ?.putString("background_style", backgroundStyle.name)
            ?.putString("skin", skin.name)
                        ?.putString("seek_bar", seekBar.name)
            ?.putBoolean("remaining", remaining)
            ?.putString("lyric_size", lyricSize.name)?.putBoolean("lyrics_centered", lyricsCentered)
            ?.putBoolean("lyrics_tap_seek", lyricsTapSeek)?.putBoolean("lyrics_auto_scroll", lyricsAutoScroll)
            ?.putString("swipe_sensitivity", swipeSensitivity.name)
            ?.putBoolean("haptics", haptics)
            ?.putBoolean("meridian_dot", meridianDot)
            ?.putBoolean("canvas", canvas)
            ?.putString("wash_bar", washBar.name)
            ?.putString("wash_pill", washPill.name)
            ?.putString("wash_cover", washCover.name)
            ?.putBoolean("wash_lyric", washLyric)
            ?.putBoolean("artist_video", artistVideo)
            ?.putString("lyrics_share_style", lyricsShareStyle)
            ?.putBoolean("lyrics_romanize", lyricsRomanize)
            ?.putBoolean("lyrics_romanize_as_main", lyricsRomanizeAsMain)
            ?.putBoolean("lyrics_tinted", lyricsTinted)
            ?.putString("lyrics_colour_mode", lyricsColourMode.name)
            ?.putBoolean("lyrics_lighter", lyricsLighter)
            ?.putBoolean("lyrics_dark_treatment", lyricsDarkTreatment)
            ?.putString("lyrics_font", lyricsFont)
            ?.putString("like_animation", likeAnimation)
            ?.putInt("lyrics_custom_colour", lyricsCustomColour)
            ?.putBoolean("lyrics_source_chip", lyricsSourceChip)
            ?.putBoolean("lyrics_immersive", lyricsImmersive)
            ?.putBoolean("deck_lyrics", deckLyrics)
            ?.putString("lyrics_line_anim", lyricsLineAnim.name)
            ?.putBoolean("lyrics_strict_match", lyricsStrictMatch)
            ?.putBoolean("format_badge_on", showFormatBadge)
            ?.putBoolean("show_format_rate", showFormatSampleRate)
            ?.putBoolean("player_status_bar", playerStatusBar)
            ?.putBoolean("player_nav_bar", playerNavBar)
            ?.putString("transport_fade", transportFade.name)
            ?.putInt("song_crossfade_ms", songCrossfadeMs)
            ?.putBoolean("focus_pause", focusPause)
            ?.putString("stream_quality", streamQuality.name)
            ?.putString("tap_open", tapOpen.name)
            ?.apply()
    }

    fun reset() {
        skipGlyph = SkipGlyph.Double; playGlyph = PlayGlyph.Rounded; transportSize = TransportSize.Regular
        transportButtons = TransportButtons.Three
        backgroundStyle = PlayerBackgroundStyle.Gradient; playButton = PlayButtonStyle.Bare; seekBar = PlayerSeekBar.Slim
        remaining = false; lyricSize = LyricSize.Regular; lyricsCentered = false
        lyricsTapSeek = true; lyricsAutoScroll = true; swipeSensitivity = SwipeSensitivity.Regular
        haptics = true; tapOpen = TapOpen.Miniplayer; canvas = false; artistVideo = false; lyricsShareStyle = ""
        lyricsRomanize = false; lyricsRomanizeAsMain = false
        lyricsSourceChip = true; lyricsImmersive = true; deckLyrics = true
        lyricsTinted = false; lyricsColourMode = LyricsColourMode.Off; lyricsLighter = false; lyricsCustomColour = 0xFFFFC857.toInt(); lyricsLineAnim = LyricAnim.Glow; lyricsStrictMatch = false
        showFormatBadge = false; showFormatSampleRate = true; playerStatusBar = true; playerNavBar = true
        transportFade = FadeLength.Short; focusPause = true; streamQuality = StreamQuality.Auto; songCrossfadeMs = 0
        save()
    }
}

/**
 * Per-song lyrics timing nudges, in milliseconds. A positive value hears the words earlier.
 * Kept in its own preferences file, one entry per song id.
 */
object LyricTiming {
    private var store: android.content.SharedPreferences? = null
    private val offsets = mutableStateMapOf<String, Int>()

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("lyrics_timing", Context.MODE_PRIVATE)
        store = p
        offsets.clear()
        p.all.forEach { (k, v) -> (v as? Int)?.let { offsets[k] = it } }
    }

    fun offset(songId: String): Int = offsets[songId] ?: 0

    fun set(songId: String, ms: Int) {
        if (ms == 0) offsets.remove(songId) else offsets[songId] = ms
        val e = store?.edit() ?: return
        if (ms == 0) e.remove(songId) else e.putInt(songId, ms)
        e.apply()
    }
}
