package com.orismusic.client

import android.content.Intent

/**
 * Debug builds only. A runtime check has no finger and the mini player is not reliably reachable on
 * an emulator, so a check asks for the player with an intent extra instead of by tapping.
 */
internal fun debugWantsPlayerOpen(intent: Intent?): Boolean {
    if (intent == null || !intent.getBooleanExtra(EXTRA, false)) return false
    intent.removeExtra(EXTRA)
    return true
}

private const val EXTRA = "open_player"
