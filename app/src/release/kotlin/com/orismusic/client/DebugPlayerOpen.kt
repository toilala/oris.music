package com.orismusic.client

import android.content.Intent

/**
 * Release builds carry no way to open the player by intent. The debug source set holds the only
 * implementation that reads an extra, so this path is not in the shipped APK at all.
 */
@Suppress("UNUSED_PARAMETER")
internal fun debugWantsPlayerOpen(intent: Intent?): Boolean = false
