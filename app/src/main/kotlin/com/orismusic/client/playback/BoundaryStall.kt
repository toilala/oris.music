package com.orismusic.client.playback

/**
 * Whether a buffering state right after an automatic track change is a gap between two songs.
 *
 * Gapless playback is the player handing one track's audio straight to the next. When it has to
 * stop and buffer just after the change, the boundary stalled and the pair was not seamless.
 * The rule lives here as a plain function so it can be tested without a device, and so the
 * window is one number rather than a literal buried in a listener.
 */
object BoundaryStall {
    /** How soon after the change buffering still counts as the boundary rather than the song. */
    const val WINDOW_MS = 3_000L

    fun followsAutoTransition(lastAutoTransitionAt: Long, nowMs: Long): Boolean =
        lastAutoTransitionAt > 0L && nowMs >= lastAutoTransitionAt && nowMs - lastAutoTransitionAt <= WINDOW_MS
}
