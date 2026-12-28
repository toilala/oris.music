package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// The room lit by the cover's colour is the default, because a hard blurred photograph behind the
// page reads as a smudge on a photographic cover and costs the page its structure. The artwork
// backdrop is still here as its own choice, for flat graphic covers where it does work.
enum class PlayerBackgroundStyle(val label: String) { Gradient("Cover glow"), Solid("Solid black"), Artwork("Cover art") }
enum class TransportSize(val label: String, val k: Float) { Compact("Compact", 0.85f), Regular("Regular", 1f), Large("Large", 1.15f) }
enum class PlayGlyph(val label: String) { Rounded("Rounded"), Sharp("Sharp"), Outlined("Outline") }
enum class SkipGlyph(val label: String) { Double("Double arrows"), Bar("Skip bar") }
enum class ArtworkStyle(val label: String) { Classic("Classic"), Soft("Soft square"), Disc("Record"), Halo("Halo"), Arch("Arch"), Tilt("Offbeat"), Ticket("Ticket"), Float("Floating") }
enum class PlayButtonStyle(val label: String) { Bare("Bare glyph"), Orbit("Orbit ring"), Disc("Plain disc"), Pebble("Soft pebble"), Bloom("Bloom"), Ripple("Quiet ripple") }
/** The seek line's weight. One line, three weights; the picture's own is Thin. */
enum class SeekWeight(val label: String, val weightDp: Float) { Thin("Thin", 2.5f), Medium("Medium", 4f), Thick("Thick", 6f) }
/** Whether the seek carries its thumb at rest, or only while a finger is on it. */
enum class SeekThumb(val label: String) { Always("Always visible"), Drag("Only while dragging") }
/** The seek every face draws: our line, a thick capsule, or the wave. */
enum class FaceSeekDesign(val label: String) {
    Line("Line"), Capsule("Capsule"), Wave("Wave"), Stretch("Stretch"), Thicken("Thicken"),
    Bars("Bars"), Squiggle("Squiggle"), Lens("Lens"), Settle("Settle"), Block("Block"),
}
/** The thumb a line-type seek carries: none, a dot, a standing bar, a pill, or a spinner. */
enum class FaceSeekThumb(val label: String) { Dot("Dot"), Bar("Bar"), Pill("Pill"), Spinner("Spinner"), Hidden("Hidden") }
/** Whose transport a face draws: ours, or the copy's own. */
enum class FaceButtonDesign(val label: String) {
    Ours("Ours"), Copy("The copy's own"), Plate("Plate"), Bare("Bare glyphs"),
    Corner("Corner by play state"), Morph("Morphing glyph"),
}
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

/** The bottom island on the wash face: gone, a faint lift of the page, or the accent. */
enum class FaceIsland(val label: String) { Off("Off"), Faint("Faint"), Accent("Accent") }

/** How far the island and the two circles lift off the page. */
enum class FaceLift(val label: String, val alpha: Float) { Low("Low", 0.05f), Medium("Medium", 0.08f), High("High", 0.12f) }

/** The type pairing the face wears. The frame's own is Bricolage for the title, Figtree for the rest. */
enum class FaceFont(val label: String) { Frame("Bricolage and Figtree"), Inter("Inter"), Figtree("Figtree") }

/** How the transport circles and the utility capsule are drawn. */
enum class FaceButtons(val label: String) { Glass("Glass"), Solid("Solid"), Outline("Hairline") }

/** How round the island is. Round is the approved frame's own full pill. */
enum class FaceRadius(val label: String, val factor: Float) {
    Tight("Tight", 0.18f),
    Regular("Regular", 0.34f),
    Round("Round", 0.5f),
}

/** Where the title sits on its row. */
enum class FaceTitleAlign(val label: String) { Left("Left"), Centre("Centre") }
/** How the transport and the like are drawn. Default is the frame's own circles and pill. */
enum class FaceTransport(val label: String) { Default("Circles and pill"), Expressive("Material expressive") }
/** The seek's own shape. Hairline is the line he sent; Wave is the Material expressive sine. */
// One shape: a straight line. The wave was my own invention and he called it a squiggle on his
// phone, so it is gone rather than tuned.
/** Where the artist line sits. Match the title keeps the two in one column, whatever the title does. */
enum class FaceArtistAlign(val label: String) { Match("Match the title"), Left("Left"), Centre("Centre") }

/** How many lyric lines the face shows at once. */
enum class FaceLyricLines(val label: String) { One("One line"), Two("Two lines") }

/** Which face the open player wears. */
enum class PlayerSkin(val label: String) { Sleeve("Sleeve"), Oris("Oris"), Metrolist("Tape"), LastWave("Hero"), Tiles("Tiles"), Wash("Wash"), Label("Vinyl"), Poster("Book"), Type("Type") }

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
    var skin by mutableStateOf(PlayerSkin.Sleeve)
    var faceSeekDesign by mutableStateOf(FaceSeekDesign.Line)
    var faceSeekThumb by mutableStateOf(FaceSeekThumb.Dot)
    var faceButtonDesign by mutableStateOf(FaceButtonDesign.Ours)
    /** The artwork treatment the player draws: the picker's Layout row sets it. */
    var artworkStyle by mutableStateOf(ArtworkStyle.Classic)
    var playButton by mutableStateOf(PlayButtonStyle.Bare)
    var seekWeight by mutableStateOf(SeekWeight.Thin)
    var seekThumb by mutableStateOf(SeekThumb.Always)
    var faceIsland by mutableStateOf(FaceIsland.Off)
    var faceLift by mutableStateOf(FaceLift.Medium)
    var faceFont by mutableStateOf(FaceFont.Frame)
    var faceLyricLines by mutableStateOf(FaceLyricLines.One)
    var faceButtons by mutableStateOf(FaceButtons.Outline)
    var faceRadius by mutableStateOf(FaceRadius.Round)
    /** The tracked album line at the top of the page. */
    var faceAlbum by mutableStateOf(false)
    /** The artist line above the title. */
    var faceArtist by mutableStateOf(false)
    var faceTitleAlign by mutableStateOf(FaceTitleAlign.Centre)
    var faceArtistAlign by mutableStateOf(FaceArtistAlign.Match)
    var faceTransport by mutableStateOf(FaceTransport.Default)
    /** The optional volume bar on the wash face. Off unless he turns it on. */
    var faceVolumeBar by mutableStateOf(false)
    /**
     * While the artwork's shape is being chosen, the sleeve face draws the cover edge to edge
     * instead of inset. Off means inset, which is the reference's own composition.
     */
    var sleeveBleed by mutableStateOf(false)
    /** Where the volume bar sits, as a fraction of the face's height. Drag its speaker to move it. */
    var faceVolumeY by mutableFloatStateOf(0.945f)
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
    /** Muted video loop behind the artist name on artist pages. Off by default, unmetered networks only. */
    var artistVideo by mutableStateOf(false)
    var lyricsShareStyle by mutableStateOf("")
    var lyricsRomanize by mutableStateOf(false)
    var lyricsRomanizeAsMain by mutableStateOf(false)
    /** A translated line under the original, in the phone's language, from youtube's own translation. */
    var lyricsTranslate by mutableStateOf(false)
    /** The language translated lyrics are shown in; blank means the phone's own language. */
    var lyricsTranslateLanguage by mutableStateOf("")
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
    /** The ceiling on Wi-Fi. Auto asks the host for the best stream it has. */
    var streamQuality by mutableStateOf(StreamQuality.Auto)
    /** The ceiling on mobile data, kept apart from the Wi-Fi one because a metered line is
     *  where a cap actually matters; both default to Auto so nothing is capped unasked. */
    var streamQualityMobile by mutableStateOf(StreamQuality.Auto)
    /** The default tier a download resolves at. Auto follows the streaming ceiling. */
    var downloadQuality by mutableStateOf(StreamQuality.Auto)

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
        // The face this build stands on, forced by name rather than by a flag that says it was
        // already done. A one-shot boolean only ever moves an install once: the next time the
        // default changes, the flag is already there, the move never runs, and the phone sits on a
        // face the build no longer offers. So the key holds the name of the face last forced, and
        // the move runs whenever that name is not this build's default. Picking a face by hand
        // leaves the key alone, so a hand-picked face still sticks until the default itself moves.
        val target = PlayerSkin.Sleeve
        val forced = p.getString("skin_forced_target", null)
        if (forced == target.name) {
            skin = p.enum("skin", target)
        } else {
            skin = target
            p.edit().putString("skin_forced_target", target.name).apply()
        }
        // The wash face took over as the default once, in 3.2.34: an install still wearing the
        // old default moves across a single time, and picking it again afterwards sticks.
        // The four faces I drew myself are gone from the picker, so a saved one reads back as the
        // Oris face until its replacement port lands.
        // Only the faces that are copies of a real player are offered; anything else reads back as
        // the Metrolist copy, which is the default.
        // Hero left the list and Poster took its place; a saved Hero reads back as the default copy.
        // Only the two faces that survived Dec 27 are offered. Anything else, including the
        // cassette and the book he threw out, reads back as the Oris face.
        if (skin != PlayerSkin.Sleeve && skin != PlayerSkin.Oris && skin != PlayerSkin.Label) skin = PlayerSkin.Sleeve
        playButton = PlayButtonStyle.Bare
        seekWeight = p.enum("seek_weight", SeekWeight.Thin)
        // The five old seek designs are gone. An install that had picked one keeps the nearest
        // weight, once; after this the weight is its own setting and nothing reads the old key.
        if (!p.contains("seek_weight")) {
            seekWeight = when (p.getString("seek_bar", "")) {
                "Thick" -> SeekWeight.Thick
                "Glass" -> SeekWeight.Medium
                else -> SeekWeight.Thin
            }
        }
        seekThumb = p.enum("seek_thumb", SeekThumb.Always)
        faceSeekDesign = p.enum("face_seek_design", FaceSeekDesign.Line)
        faceSeekThumb = p.enum("face_seek_thumb", FaceSeekThumb.Dot)
        faceButtonDesign = p.enum("face_button_design", FaceButtonDesign.Ours)
        // The layout row that set this is gone: it changed the picker's own thumbnails and
        // nothing on the player, so a stored choice would have kept a treatment with no way back.
        artworkStyle = ArtworkStyle.Classic
        faceIsland = p.enum("face_island", FaceIsland.Off)
        faceLift = p.enum("face_lift", FaceLift.Medium)
        faceFont = p.enum("face_font", FaceFont.Frame)
        faceLyricLines = p.enum("face_lyric_lines", FaceLyricLines.One)
        faceButtons = p.enum("face_buttons", FaceButtons.Outline)
        faceRadius = p.enum("face_radius", FaceRadius.Round)
        faceAlbum = p.getBoolean("face_album", false)
        faceArtist = p.getBoolean("face_artist", false)
        faceTitleAlign = p.enum("face_title_align", FaceTitleAlign.Centre)
        faceArtistAlign = p.enum("face_artist_align", FaceArtistAlign.Match)
        faceTransport = p.enum("face_transport", FaceTransport.Default)
        // A saved wave reads back as the line: the option no longer exists.
        faceVolumeBar = p.getBoolean("face_volume_bar", false)
        sleeveBleed = p.getBoolean("sleeve_bleed", false)
        faceVolumeY = p.getFloat("face_volume_y", 0.945f)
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
        artistVideo = p.getBoolean("artist_video", false)
        lyricsShareStyle = p.getString("lyrics_share_style", "") ?: ""
        lyricsRomanize = p.getBoolean("lyrics_romanize", false)
        lyricsRomanizeAsMain = p.getBoolean("lyrics_romanize_as_main", false)
        lyricsTranslate = p.getBoolean("lyrics_translate", false)
        lyricsTranslateLanguage = p.getString("lyrics_translate_language", "").orEmpty()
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
        streamQualityMobile = p.enum("stream_quality_mobile", StreamQuality.Auto)
        downloadQuality = p.enum("download_quality", StreamQuality.Auto)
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
            ?.putString("face_seek_design", faceSeekDesign.name)
            ?.putString("face_seek_thumb", faceSeekThumb.name)
            ?.putString("face_button_design", faceButtonDesign.name)
            ?.putString("artwork_style", artworkStyle.name)
                        ?.putString("seek_weight", seekWeight.name)
                        ?.putString("seek_thumb", seekThumb.name)
                        ?.putString("face_island", faceIsland.name)
                        ?.putString("face_lift", faceLift.name)
                        ?.putString("face_font", faceFont.name)
                        ?.putString("face_lyric_lines", faceLyricLines.name)
                        ?.putString("face_buttons", faceButtons.name)
                        ?.putString("face_radius", faceRadius.name)
                        ?.putBoolean("face_album", faceAlbum)
                        ?.putBoolean("face_artist", faceArtist)
                        ?.putString("face_title_align", faceTitleAlign.name)
                        ?.putString("face_artist_align", faceArtistAlign.name)
                        ?.putString("face_transport", faceTransport.name)
                        ?.putBoolean("face_volume_bar", faceVolumeBar)
                        ?.putBoolean("sleeve_bleed", sleeveBleed)
                        ?.putFloat("face_volume_y", faceVolumeY)
            ?.putBoolean("remaining", remaining)
            ?.putString("lyric_size", lyricSize.name)?.putBoolean("lyrics_centered", lyricsCentered)
            ?.putBoolean("lyrics_tap_seek", lyricsTapSeek)?.putBoolean("lyrics_auto_scroll", lyricsAutoScroll)
            ?.putString("swipe_sensitivity", swipeSensitivity.name)
            ?.putBoolean("haptics", haptics)
            ?.putBoolean("meridian_dot", meridianDot)
            ?.putBoolean("canvas", canvas)
            ?.putBoolean("artist_video", artistVideo)
            ?.putString("lyrics_share_style", lyricsShareStyle)
            ?.putBoolean("lyrics_romanize", lyricsRomanize)
            ?.putBoolean("lyrics_romanize_as_main", lyricsRomanizeAsMain)
            ?.putBoolean("lyrics_translate", lyricsTranslate)
            ?.putString("lyrics_translate_language", lyricsTranslateLanguage)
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
            ?.putString("stream_quality_mobile", streamQualityMobile.name)
            ?.putString("download_quality", downloadQuality.name)
            ?.putString("tap_open", tapOpen.name)
            ?.apply()
    }

    fun reset() {
        skipGlyph = SkipGlyph.Double; playGlyph = PlayGlyph.Rounded; transportSize = TransportSize.Regular
        transportButtons = TransportButtons.Three
        backgroundStyle = PlayerBackgroundStyle.Gradient; playButton = PlayButtonStyle.Bare; seekWeight = SeekWeight.Thin; seekThumb = SeekThumb.Always
        faceSeekDesign = FaceSeekDesign.Line; faceSeekThumb = FaceSeekThumb.Dot; faceButtonDesign = FaceButtonDesign.Ours
        artworkStyle = ArtworkStyle.Classic
        remaining = false; lyricSize = LyricSize.Regular; lyricsCentered = false
        lyricsTapSeek = true; lyricsAutoScroll = true; swipeSensitivity = SwipeSensitivity.Regular
        haptics = true; tapOpen = TapOpen.Miniplayer; canvas = false; artistVideo = false; lyricsShareStyle = ""
        lyricsRomanize = false; lyricsRomanizeAsMain = false; lyricsTranslate = false; lyricsTranslateLanguage = ""
        lyricsSourceChip = true; lyricsImmersive = true; deckLyrics = true
        lyricsTinted = false; lyricsColourMode = LyricsColourMode.Off; lyricsLighter = false; lyricsCustomColour = 0xFFFFC857.toInt(); lyricsLineAnim = LyricAnim.Glow; lyricsStrictMatch = false
        showFormatBadge = false; showFormatSampleRate = true; playerStatusBar = true; playerNavBar = true
        transportFade = FadeLength.Short; focusPause = true; songCrossfadeMs = 0
        streamQuality = StreamQuality.Auto; streamQualityMobile = StreamQuality.Auto; downloadQuality = StreamQuality.Auto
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
