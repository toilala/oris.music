package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class VinylSize(val label: String, val k: Float) { Small("Small", 0.74f), Regular("Regular", 0.90f), Large("Large", 1.0f), Huge("Extra large", 1.14f) }
enum class VinylSide(val label: String) { Left("Left"), Right("Right") }
enum class VinylShift(val label: String, val x: Float) { Cropped("Cropped at the left", 0.30f), Left("Left", 0.42f), Centre("Centre", 0.50f), Right("Right", 0.58f) }
enum class VinylHeight(val label: String, val y: Float) { Half("Half cut off at the top", 0.0f), Part("Partly cut off at the top", 0.16f), High("Higher", 0.30f), Regular("Regular", 0.36f), Low("Lower", 0.44f) }
/** Ready-made arrangements of the record. Each one just sets the rows below. */
enum class VinylLayout(val label: String) { Centred("Centred record"), Turntable("Turntable, record cropped at the left") }
enum class VinylSpeed(val label: String, val dps: Float) { Slow("Slow", 50f), Regular("Regular", 80f), Fast("Fast", 130f) }
enum class VinylArmLength(val label: String, val k: Float) { Short("Short", 0.58f), Regular("Regular", 0.68f), Long("Long", 0.80f) }
enum class VinylLabel(val label: String, val k: Float) { Small("Small", 0.42f), Regular("Regular", 0.50f), Large("Large", 0.60f) }
enum class VinylRing(val label: String, val dp: Float) { Thin("Thin", 1.5f), Regular("Regular", 2.5f), Thick("Thick", 4f) }
enum class VinylLyricsPos(val label: String) { Low("Lower"), Regular("Regular"), High("Higher") }
enum class VinylGlow(val label: String, val k: Float) { Off("Off", 0f), Soft("Soft", 0.6f), Regular("Regular", 1f), Strong("Strong", 1.5f) }
enum class VinylGroove(val label: String, val alpha: Float) { Soft("Soft", 0.09f), Regular("Regular", 0.17f), Strong("Strong", 0.28f) }

/** Record player options for the Label face. Defaults match the face as shipped. */
object VinylSettings {
    private var store: android.content.SharedPreferences? = null

    var size by mutableStateOf(VinylSize.Regular)
    var shift by mutableStateOf(VinylShift.Centre)
    var height by mutableStateOf(VinylHeight.Regular)
    var spins by mutableStateOf(true)
    var speed by mutableStateOf(VinylSpeed.Regular)
    var arm by mutableStateOf(true)
    var armSide by mutableStateOf(VinylSide.Right)
    var armLength by mutableStateOf(VinylArmLength.Regular)
    var label by mutableStateOf(VinylLabel.Regular)
    var ring by mutableStateOf(true)
    var ringWidth by mutableStateOf(VinylRing.Regular)
    var lyrics by mutableStateOf(true)
    var lyricsPos by mutableStateOf(VinylLyricsPos.Regular)
    var controlsSide by mutableStateOf(VinylSide.Right)
    var sheen by mutableStateOf(VinylGlow.Regular)
    var grooves by mutableStateOf(VinylGroove.Regular)
    /** Whether a tap on the record plays or pauses. Taps anywhere else do nothing. */
    var tapToPause by mutableStateOf(true)

    private inline fun <reified E : Enum<E>> android.content.SharedPreferences.enum(key: String, default: E): E =
        enumValues<E>().firstOrNull { it.name == getString(key, "") } ?: default

    fun init(context: Context) {
        if (store != null) return
        val p = context.applicationContext.getSharedPreferences("vinyl_look", Context.MODE_PRIVATE)
        store = p
        size = p.enum("size", VinylSize.Regular)
        shift = p.enum("shift", VinylShift.Centre)
        height = p.enum("height", VinylHeight.Regular)
        spins = p.getBoolean("spins", true)
        speed = p.enum("speed", VinylSpeed.Regular)
        arm = p.getBoolean("arm", true)
        armSide = p.enum("arm_side", VinylSide.Right)
        armLength = p.enum("arm_length", VinylArmLength.Regular)
        label = p.enum("label", VinylLabel.Regular)
        ring = p.getBoolean("ring", true)
        ringWidth = p.enum("ring_width", VinylRing.Regular)
        lyrics = p.getBoolean("lyrics", true)
        lyricsPos = p.enum("lyrics_pos", VinylLyricsPos.Regular)
        controlsSide = p.enum("controls_side", VinylSide.Right)
        sheen = p.enum("sheen", VinylGlow.Regular)
        grooves = p.enum("grooves", VinylGroove.Regular)
        tapToPause = p.getBoolean("tap_to_pause", true)
    }

    val layout: VinylLayout
        get() = if (size == VinylSize.Huge && shift == VinylShift.Cropped) VinylLayout.Turntable else VinylLayout.Centred

    fun applyLayout(next: VinylLayout) {
        when (next) {
            VinylLayout.Turntable -> {
                size = VinylSize.Huge; shift = VinylShift.Cropped; height = VinylHeight.Part
                arm = true; armSide = VinylSide.Right; controlsSide = VinylSide.Right
            }
            VinylLayout.Centred -> {
                size = VinylSize.Regular; shift = VinylShift.Centre; height = VinylHeight.Regular
            }
        }
        save()
    }

    fun save() {
        store?.edit()
            ?.putString("size", size.name)?.putString("shift", shift.name)?.putString("height", height.name)
            ?.putBoolean("spins", spins)?.putString("speed", speed.name)
            ?.putBoolean("arm", arm)?.putString("arm_side", armSide.name)?.putString("arm_length", armLength.name)
            ?.putString("label", label.name)
            ?.putBoolean("ring", ring)?.putString("ring_width", ringWidth.name)
            ?.putBoolean("lyrics", lyrics)?.putString("lyrics_pos", lyricsPos.name)
            ?.putString("controls_side", controlsSide.name)
            ?.putString("sheen", sheen.name)?.putString("grooves", grooves.name)
            ?.putBoolean("tap_to_pause", tapToPause)
            ?.apply()
    }

    fun reset() {
        size = VinylSize.Regular; shift = VinylShift.Centre; height = VinylHeight.Regular
        spins = true; speed = VinylSpeed.Regular
        arm = true; armSide = VinylSide.Right; armLength = VinylArmLength.Regular
        label = VinylLabel.Regular; ring = true; ringWidth = VinylRing.Regular
        lyrics = true; lyricsPos = VinylLyricsPos.Regular; controlsSide = VinylSide.Right
        sheen = VinylGlow.Regular; grooves = VinylGroove.Regular; tapToPause = true
        save()
    }
}
