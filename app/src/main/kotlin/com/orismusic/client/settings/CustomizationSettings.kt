package com.orismusic.client.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject

/** Which surface language the app wears. Plain is the fallback for a phone where the blur and
 *  shader paths are not there, so the app still looks deliberate on an old device. */
enum class SurfaceStyle(val label: String) {
    Plain("Plain"),
    LiquidGlass("Liquid Glass"),
    Expressive("Material 3 Expressive");

    companion object {
        /** The styles the app can draw today, in the order the screen offers them. Expressive joins
         *  the list when its bar exists: a style that drew the glass bar would be a lie. */
        val offered: List<SurfaceStyle> get() = listOf(Plain, LiquidGlass)
    }
}

/**
 * The customization's numbers, in one object.
 *
 * The ranges and the defaults are the ones southstar21-patches' glass look uses in its own
 * GlassLook.java, so a value means here what it means there: blur 0-40dp, refraction 0-100, tint
 * strength 0-100, colour boost 50-200, clear edges 0-100, bar height 56-80dp, space at the sides
 * 0-24dp, space below 4-24dp, roundness 10-100, space at the ends 9-24dp, selection shade 0-300,
 * extra width 0-18dp, space above and below 0-10dp, size while pressed 100-150.
 */
data class CustomValues(
    val style: SurfaceStyle = SurfaceStyle.LiquidGlass,
    /** One blur and painted shading, no refraction shaders: the glass for a phone that would
     *  rather not pay for the full effect. On by default, as it is there. */
    val lightweight: Boolean = true,
    val blurDp: Int = 4,
    val refraction: Int = 60,
    val tintStrength: Int = 55,
    val colorBoost: Int = 125,
    val clearEdges: Int = 55,
    val edgeColors: Int = 50,
    /** How bright the light around the surfaces is, in percent. */
    val edgeGlow: Int = 60,
    val shadow: Int = 50,
    val bottomBlur: Boolean = true,
    val edgeOnly: Boolean = false,
    val barHeightDp: Int = 64,
    val sideMarginDp: Int = 8,
    val bottomGapDp: Int = 8,
    val roundness: Int = 100,
    val tabInsetDp: Int = 9,
    val selectionShade: Int = 100,
    val selectionWidthDp: Int = 10,
    val selectionInsetDp: Int = 4,
    /** How big the selected tab's mark grows while a finger is on it, in percent. */
    val dropSize: Int = 130,
    /** The selected tab's mark: a capsule, or the liquid drop that melts from one tab to the next. */
    val liquidDrop: Boolean = true,
    val haptics: Boolean = true,
    /** The mini player's bar: its height and how much of it is its own tint. */
    val songHeightDp: Int = 48,
    val songTint: Int = 55,
    /** 0 red, 1 white, 2 off. */
    val progressRing: Int = 0,
) {
    companion object {
        /** Every value the customization screen shows, with the range it may be set in. */
        val RANGES: Map<String, IntRange> = mapOf(
            "blurDp" to 0..40,
            "refraction" to 0..100,
            "tintStrength" to 0..100,
            "colorBoost" to 50..200,
            "clearEdges" to 0..100,
            "edgeColors" to 0..100,
            "edgeGlow" to 0..100,
            "shadow" to 0..100,
            "barHeightDp" to 56..80,
            "sideMarginDp" to 0..24,
            "bottomGapDp" to 4..24,
            "roundness" to 10..100,
            "tabInsetDp" to 9..24,
            "selectionShade" to 0..300,
            "selectionWidthDp" to 0..18,
            "selectionInsetDp" to 0..10,
            "dropSize" to 100..150,
            "songHeightDp" to 48..64,
            "songTint" to 0..100,
        )
    }
}

/**
 * The customization, kept for the whole app: one state object, read by every surface that wears
 * the style, written by the customization screen. It is a single stored blob rather than a
 * preference per value, so a look is one write and a reset is one write.
 */
object CustomSettings {
    private const val FILE = "oris_customization"
    private const val KEY = "values"

    private var context: Context? = null

    var values by mutableStateOf(CustomValues())
        private set

    /** Reads what was stored. Called once, from the activity, before the first screen is drawn. */
    fun load(ctx: Context) {
        if (context != null) return
        context = ctx.applicationContext
        val raw = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        values = runCatching { decode(JSONObject(raw)) }.getOrElse { CustomValues() }
    }

    fun set(update: (CustomValues) -> CustomValues) {
        val next = update(values)
        if (next == values) return
        values = next
        context?.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            ?.edit()?.putString(KEY, encode(next).toString())?.apply()
    }

    fun reset() = set { CustomValues() }

    internal fun encode(v: CustomValues): JSONObject = JSONObject().apply {
        put("style", v.style.name)
        put("lightweight", v.lightweight)
        put("blurDp", v.blurDp)
        put("refraction", v.refraction)
        put("tintStrength", v.tintStrength)
        put("colorBoost", v.colorBoost)
        put("clearEdges", v.clearEdges)
        put("edgeColors", v.edgeColors)
        put("edgeGlow", v.edgeGlow)
        put("shadow", v.shadow)
        put("bottomBlur", v.bottomBlur)
        put("edgeOnly", v.edgeOnly)
        put("barHeightDp", v.barHeightDp)
        put("sideMarginDp", v.sideMarginDp)
        put("bottomGapDp", v.bottomGapDp)
        put("roundness", v.roundness)
        put("tabInsetDp", v.tabInsetDp)
        put("selectionShade", v.selectionShade)
        put("selectionWidthDp", v.selectionWidthDp)
        put("selectionInsetDp", v.selectionInsetDp)
        put("dropSize", v.dropSize)
        put("liquidDrop", v.liquidDrop)
        put("haptics", v.haptics)
        put("songHeightDp", v.songHeightDp)
        put("songTint", v.songTint)
        put("progressRing", v.progressRing)
    }

    internal fun decode(o: JSONObject): CustomValues {
        val d = CustomValues()
        return CustomValues(
            style = runCatching { SurfaceStyle.valueOf(o.optString("style", d.style.name)) }
                .getOrElse { d.style },
            lightweight = o.optBoolean("lightweight", d.lightweight),
            blurDp = o.optInt("blurDp", d.blurDp),
            refraction = o.optInt("refraction", d.refraction),
            tintStrength = o.optInt("tintStrength", d.tintStrength),
            colorBoost = o.optInt("colorBoost", d.colorBoost),
            clearEdges = o.optInt("clearEdges", d.clearEdges),
            edgeColors = o.optInt("edgeColors", d.edgeColors),
            edgeGlow = o.optInt("edgeGlow", d.edgeGlow),
            shadow = o.optInt("shadow", d.shadow),
            bottomBlur = o.optBoolean("bottomBlur", d.bottomBlur),
            edgeOnly = o.optBoolean("edgeOnly", d.edgeOnly),
            barHeightDp = o.optInt("barHeightDp", d.barHeightDp),
            sideMarginDp = o.optInt("sideMarginDp", d.sideMarginDp),
            bottomGapDp = o.optInt("bottomGapDp", d.bottomGapDp),
            roundness = o.optInt("roundness", d.roundness),
            tabInsetDp = o.optInt("tabInsetDp", d.tabInsetDp),
            selectionShade = o.optInt("selectionShade", d.selectionShade),
            selectionWidthDp = o.optInt("selectionWidthDp", d.selectionWidthDp),
            selectionInsetDp = o.optInt("selectionInsetDp", d.selectionInsetDp),
            dropSize = o.optInt("dropSize", d.dropSize),
            liquidDrop = o.optBoolean("liquidDrop", d.liquidDrop),
            haptics = o.optBoolean("haptics", d.haptics),
            songHeightDp = o.optInt("songHeightDp", d.songHeightDp),
            songTint = o.optInt("songTint", d.songTint),
            progressRing = o.optInt("progressRing", d.progressRing),
        )
    }
}
