package com.orismusic.client.ui.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import com.orismusic.client.settings.MotionSettings
import com.orismusic.client.settings.PlayerFeel

/** The app's one motion scale: pick a named feel instead of inventing a number at the call
 *  site. snap() stays the zero. Two specs stay local on purpose: the dock lens stretch and
 *  the dock hide tuck (both directional finger effects, not shared feels). */
object OrisMotion {
    private val scale get() = MotionSettings.speed.factor
    private fun ms(base: Int) = (base * scale).toInt()
    private fun stiff(base: Float) = base / (scale * scale)

    const val Micro = 140
    const val Quick = 250
    const val Standard = 350
    const val Slow = 650
    const val Entrance = 900

    const val WavePeriod = 1700
    const val ShimmerPeriod = 1300
    const val OrbitPeriod = 6000
    const val BreathPeriod = 4200
    const val Drift = 13000
    const val SlowDrift = 17000

    fun <T> micro(delayMillis: Int = 0, easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(ms(Micro), delayMillis, easing)

    fun <T> quick(delayMillis: Int = 0, easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(ms(Quick), delayMillis, easing)

    fun <T> standard(delayMillis: Int = 0, easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(ms(Standard), delayMillis, easing)

    fun <T> slow(delayMillis: Int = 0, easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(ms(Slow), delayMillis, easing)

    fun <T> entrance(delayMillis: Int = 0, easing: Easing = FastOutSlowInEasing): TweenSpec<T> =
        tween(ms(Entrance), delayMillis, easing)

    /** Playful pop: no overshoot, low stiffness (player open/close). */
    fun <T> pop(): SpringSpec<T> = spring(1f, stiff(195f))

    /** No-overshoot slide. */
    fun <T> smooth(): SpringSpec<T> = spring(1f, stiff(300f))

    /** Default spring for dots, offsets and thumbs. */
    fun <T> settle(): SpringSpec<T> = spring(0.6f, stiff(400f))

    /** Calm settle with a little give. */
    fun <T> soft(): SpringSpec<T> = spring(0.8f, stiff(380f))

    /** Finger-down feedback. */
    fun <T> press(): SpringSpec<T> = spring(0.5f, stiff(500f))

    /** Finger-down squish: fast, no overshoot on the way in. */
    fun <T> pressSquish(): SpringSpec<T> = spring(1f, stiff(1600f))

    /** Let-go bounce: springs back with a little overshoot. */
    fun <T> pressRelease(): SpringSpec<T> = spring(0.38f, stiff(520f))

    /** The player sheet rising from the mini player. This is the spring the player opened with
     *  before the looks work tightened it: the sheet was wound up to settle in two thirds of the
     *  time, which reads as the animation being cut short. It is back to the slow one. */
    fun <T> playerOpen(): SpringSpec<T> =
        spring(if (MotionSettings.playerFeel == PlayerFeel.Springy) 0.84f else 0.96f, stiff(120f))

    /** The player sheet settling back into the mini player: the same spring both ways. */
    fun <T> playerClose(): SpringSpec<T> =
        spring(if (MotionSettings.playerFeel == PlayerFeel.Springy) 0.84f else 0.96f, stiff(120f))
}
