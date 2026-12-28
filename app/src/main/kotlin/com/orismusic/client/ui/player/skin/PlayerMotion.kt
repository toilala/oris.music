package com.orismusic.client.ui.player.skin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * The player's motion, taken from the open-source players he pointed at instead of invented.
 *
 * The values are Mochy's: its own motion tokens and the springs written at each use site in its
 * player (page transition, controls, progress slider, like burst, cover, sheet). Each number here
 * was read out of that source and is written down with its origin in docs/motion.md.
 */
object PlayerMotion {
    /** Pressing a control: one spring down and back, no separate release curve. */
    val Press = spring<Float>(dampingRatio = 0.54f, stiffness = 720f)

    /** The scale a pressed control takes, and how dim an unavailable one reads. */
    const val PressScale = 0.86f
    const val DisabledAlpha = 0.36f

    /** The player opening and closing: a touch of bounce in, none on the way out. */
    val PageOpen = spring<Float>(dampingRatio = 0.84f, stiffness = 290f, visibilityThreshold = 0.0005f)
    val PageClose = spring<Float>(dampingRatio = 0.96f, stiffness = 340f, visibilityThreshold = 0.0005f)

    /** Moving from one page to another. */
    val PageSwitch = spring<Float>(dampingRatio = 0.88f, stiffness = 300f, visibilityThreshold = 0.0005f)

    /** Chrome and menus appearing and going: the same family, a little quicker. */
    val Chrome = spring<Float>(dampingRatio = 0.92f, stiffness = 340f, visibilityThreshold = 0.0005f)

    /**
     * The paper look's motion. A printed page does not bounce: a control, a marker or a word
     * lands in about a tenth of a second with no overshoot, and what changes is the ink, not
     * the size. These are the same steps the paper press uses, so one look moves one way.
     */
    val PaperStep = tween<Float>(durationMillis = 110, easing = LinearOutSlowInEasing)
    val PaperPage = tween<Float>(durationMillis = 160, easing = FastOutSlowInEasing)

    /** A hold that repeats while the finger stays down. */
    val Hold = spring<Float>(dampingRatio = 0.6f, stiffness = 520f)

    /** The artwork magnifies a little while the song plays and settles back when it stops. */
    const val CoverPlaying = 1.05f
    const val CoverPaused = 1f
    const val CoverMs = 400
    val CoverSpec = tween<Float>(durationMillis = CoverMs, easing = FastOutSlowInEasing)

    /** The sheet pulled down: the page shrinks as it is dragged away. */
    const val PullShrink = 0.08f

    /** A grabbed seek bar stretches and thins, and springs back on release. */
    val SeekStretch = spring<Float>(dampingRatio = 0.45f, stiffness = 420f)
    const val SeekGrabThin = 0.18f

    /** The like: a quick pop, a settle on a loose spring, and the burst's own timings. */
    val LikeSettle = spring<Float>(dampingRatio = 0.3f, stiffness = 360f)
    val LikeLanding = spring<Float>(dampingRatio = 0.35f, stiffness = 520f)
    const val LikePopMs = 110
    const val LikeBurstMs = 620
    const val LikeFadeMs = 520
    const val LikePopScale = 1.32f
    const val LikeLandingScale = 1.3f

    /** A lyric line's rest size by its state: being sung, still to come, already gone. */
    const val LyricActive = 1.06f
    const val LyricUpcoming = 0.98f
    const val LyricPast = 0.93f
    const val LyricDefault = 0.95f
    val LyricLine = spring<Float>(dampingRatio = 0.88f, stiffness = 300f)
    const val LyricFadeMs = 350
}
