package com.orismusic.client.ui.components

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sqrt

/**
 * The springs and the melt the glass moves on.
 *
 * Ported from southstar21-patches (GPL-3.0, the same licence this app carries): its Spring.java,
 * Melt.java, TabTrail.java and the numbers in JellyFeel.java. The numbers are kept exactly - a
 * settle at damping 0.62, the melt at stiffness 520 and damping 0.85, a neck whose waist is 14dp
 * and parts at 0.8, pieces starting at 0.9 of their size, and a tab drop that holds 0.1s, swells
 * to 1.2, stretches 0.11 with speed, nudges the bar at 30 and squashes 0.6 - so the motion here
 * feels like the motion there rather than like something tuned by eye.
 */
internal class GlassSpring(
    stiffness: Float = MeltFeel.STIFFNESS,
    damping: Float = MeltFeel.DAMPING,
    private val threshold: Float = 0.001f,
) {
    var value = 0f
    var velocity = 0f
    var target = 0f

    private var k = stiffness
    private var c = 2f * sqrt(stiffness) * damping

    fun tune(stiffness: Float, damping: Float) {
        k = stiffness
        c = 2f * sqrt(stiffness) * damping
    }

    fun snap(at: Float) {
        value = at
        velocity = 0f
        target = at
    }

    /** Substepped at 240Hz, so a long frame cannot make a spring jump or ring. */
    fun step(dt: Float) {
        var left = dt
        while (left > 0f) {
            val h = minOf(left, 1f / 240f)
            val a = -k * (value - target) - c * velocity
            velocity += a * h
            value += velocity * h
            left -= h
        }
        if (abs(value - target) < threshold && abs(velocity) < threshold) {
            value = target
            velocity = 0f
        }
    }
}

/** Every number of the feel, in one place, from JellyFeel.java. Sizes in px unless named dp. */
internal object MeltFeel {
    /** The spring a part settles on. */
    const val DAMPING = 0.62f

    /** Glass coming out of other glass, and going back. */
    const val JOINED = 0.2f
    const val STIFFNESS = 520f
    const val MELT_DAMPING = 0.85f
    const val WAIST = 14f
    const val WIDE_WAIST = 26f
    const val FLOW = 16f
    const val STARTS_AT = 0.9f

    /** A tab bar's drop on its way to another tab. */
    const val HOLD = 0.1f
    const val SWELL = 1.2f
    const val STRETCH = 0.11f
    const val NUDGE = 30f
    const val SQUASH = 0.6f
    /** Jumps longer than this many tabs leave nothing trailing. */
    const val FAR = 1.5f
    /** Below this the piece left behind is not worth drawing. */
    const val TRAIL_MIN_DP = 12f

    fun clamp(v: Float, lo: Float, hi: Float): Float = if (v < lo) lo else if (v > hi) hi else v

    fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    /** 0 to 1 with soft ends. */
    fun smooth(t: Float): Float {
        val x = clamp(t, 0f, 1f)
        return x * x * (3f - 2f * x)
    }
}

/**
 * Two pieces of glass melting apart or into one, as one number: 0 one drop, 1 apart. While they
 * hold together it moves at a steady pace; at [MeltFeel.LET] they let go and the spring does the
 * rest. [thin] is how much of a neck is left between them on the way.
 */
internal class Melt(private val joined: Float = MeltFeel.JOINED) {
    companion object {
        const val LET = 0.8f
        const val PARTED = 0.3f
        /** A neck thinner than this has parted: two stubs drawing back into their own pieces. */
        private const val FADE = 0.985f
    }

    private val spring = GlassSpring(MeltFeel.STIFFNESS, MeltFeel.MELT_DAMPING, 0.001f)
    private val pace = LET / joined

    val value: Float get() = spring.value

    fun start() {
        spring.snap(0f)
    }

    fun target(to: Float) {
        spring.target = to
    }

    fun step(dt: Float) {
        var left = dt
        while (left > 0f) {
            val h = minOf(left, 1f / 240f)
            spring.step(h)
            if (spring.value < LET) {
                spring.velocity = MeltFeel.clamp(spring.velocity, -pace, pace)
            }
            left -= h
        }
    }

    /** How thick the neck is on the way from joined (p 0) to apart (p 1): 1 thick, 0 none. */
    fun thin(p: Float, from: Float = 0f): Float =
        if (p < LET) MeltFeel.lerp(1f, PARTED, MeltFeel.smooth((p - from) / (LET - from)))
        else PARTED * (1f - MeltFeel.clamp((p - LET) / (FADE - LET), 0f, 1f))

    /** How much of its way a piece has made: [gone] of it once it lets go, the rest after. */
    fun way(p: Float, gone: Float): Float = when {
        p < LET -> gone * (maxOf(0f, p) / LET).pow(0.85f)
        p == 1f -> 1f
        else -> MeltFeel.lerp(gone, 1f, (p - LET) / (1f - LET))
    }

    /**
     * Adds the neck between two pieces to [goo]: one shape while it holds, then two stubs.
     *
     * @param e1      the first piece's edge facing the other (the smaller coordinate), px
     * @param e2      the second piece's edge
     * @param mid     the neck's middle on the other axis
     * @param q       how thick, see [thin]
     * @param thick   its height when thickest, px
     * @param thinnest its height when about to part
     * @param over    how far it reaches into each piece
     * @param reach   how far it flows into them
     * @param bias    where it parts, from the first piece (0) to the second (1)
     * @param upright the pieces lie above each other rather than side by side
     */
    fun neck(
        goo: Goo,
        e1: Float,
        e2: Float,
        mid: Float,
        q: Float,
        thick: Float,
        thinnest: Float,
        over: Float,
        reach: Float,
        bias: Float,
        upright: Boolean,
        fill: Float,
    ) {
        if (q <= 0.01f) return
        val k = reach * MeltFeel.clamp(q / 0.16f, 0f, 1f)
        if (q >= PARTED) {
            val h = MeltFeel.lerp(
                thinnest, thick,
                MeltFeel.clamp((q - PARTED) / (1f - PARTED), 0f, 1f).pow(1.15f),
            )
            put(goo, e1 - over, maxOf(e1, e2) + over, mid, h, k, upright, fill)
            return
        }
        val s = q / PARTED
        val gap = maxOf(0f, e2 - e1)
        val h = thinnest * MeltFeel.lerp(0.75f, 1f, s)
        put(goo, e1 - over, e1 + gap * bias * s, mid, h, k, upright, fill)
        put(goo, e2 - gap * (1f - bias) * s, e2 + over, mid, h, k, upright, fill)
    }

    private fun put(
        goo: Goo, a: Float, b: Float, mid: Float, h: Float, k: Float,
        upright: Boolean, fill: Float,
    ) {
        if (b - a < 2f || h < 1f) return
        val c = (a + b) / 2f
        val along = (b - a) / 2f
        if (upright) goo.add(mid, c, h / 2f, along, reach = k, fill = fill)
        else goo.add(c, mid, along, h / 2f, reach = k, fill = fill)
    }
}

/**
 * What a tab bar's drop leaves behind when it moves to another tab: a piece of itself on the old
 * tab, tied to it by a neck, that then snaps over. On a far jump the piece stays where it is and
 * sinks into the bar, so nothing trails across it. Also the drop's own stretch with speed and the
 * bar's nudge as it lands. Places are px along the bar.
 */
internal class TabTrail(private val dp: Float) {
    /** Where the piece left behind is. */
    private val at = GlassSpring(330f, 0.95f, 0.05f * dp)
    /** How much of it there is, 0..1. */
    private val mass = GlassSpring(500f, 1f, 0.004f)
    /** The drop's stretch along the bar. */
    val stretch = GlassSpring(420f, MeltFeel.DAMPING, 0.001f)
    /** The bar's nudge, px. */
    val nudge = GlassSpring(320f, MeltFeel.DAMPING, 0.03f * dp)

    private var on = false
    private var far = false
    private var arrived = true
    private var wait = 0f

    val trailAt: Float get() = at.value
    val trailMass: Float get() = mass.value

    /**
     * The drop sets off from [from] to [to].
     *
     * @param hold whether the piece lingers on the old tab first (a tap), rather than following at
     *             once (a drag)
     */
    fun start(from: Float, to: Float, tab: Float, hold: Boolean) {
        val alive = on && mass.value > 0.05f
        if (!alive) {
            at.snap(from)
            mass.snap(if (abs(to - from) > MeltFeel.TRAIL_MIN_DP * dp) 1f else 0f)
        }
        wait = if (hold && !alive) MeltFeel.HOLD else 0f
        far = abs(to - at.value) > tab * MeltFeel.FAR
        arrived = false
        on = true
    }

    /** Nothing left behind, nothing moving. */
    fun reset() {
        on = false
        far = false
        arrived = true
        mass.snap(0f)
        stretch.snap(0f)
        nudge.snap(0f)
    }

    /**
     * @param x        where the drop is, [velocity] how fast it goes, [target] where to
     * @param dragging a finger holds it: it cannot land yet
     */
    fun step(dt: Float, x: Float, velocity: Float, target: Float, tab: Float, dragging: Boolean) {
        if (!on) return
        stretch.target = MeltFeel.STRETCH * minOf(1f, abs(velocity) / (1300f * dp))
        val away = abs(x - at.value)
        if (far) {
            mass.target = 0f
            mass.tune(170f, 1f)
            at.target = at.value
            if (mass.value < 0.05f) {
                far = false
                at.snap(x)
            }
        } else {
            wait = maxOf(0f, wait - dt)
            if (wait <= 0f) at.target = x
            mass.target = if (away > MeltFeel.TRAIL_MIN_DP * dp) 1f else 0f
            mass.tune(500f, 1f)
            at.tune(if (away > tab * 1.05f) 700f else 330f, 0.95f)
        }
        if (!arrived && !dragging && abs(x - target) < tab * 0.2f && abs(velocity) > 40f * dp) {
            arrived = true
            // Set, not added: one landing right after another pushes no harder.
            nudge.velocity = sign(velocity) * MeltFeel.NUDGE * dp
            stretch.velocity = maxOf(stretch.velocity - MeltFeel.SQUASH, -2f * MeltFeel.SQUASH)
        }
        at.step(dt)
        mass.step(dt)
        stretch.step(dt)
        nudge.step(dt)
    }
}
