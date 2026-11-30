/*
 * Ported from Mochy Music (GPL-3.0): ui/utils/StableInsets.kt
 * https://github.com/mochyy/mochymusic
 */
package com.orismusic.client.ui.utils

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.Modifier

/**
 * The system bars' insets as they are when shown - what screens should lay out against.
 *
 * The player can hide the status bar (the appearance toggle). Pages laid out against the live
 * insets lose their top clearance the moment the bar goes away and their header slides up into
 * the camera strip. The bars' shown size never changes, so nothing has to.
 */
@OptIn(ExperimentalLayoutApi::class)
val WindowInsets.Companion.stableSystemBars: WindowInsets
    @Composable
    @NonRestartableComposable
    get() = WindowInsets.systemBarsIgnoringVisibility

// the status bar's height as it is when shown
@OptIn(ExperimentalLayoutApi::class)
val WindowInsets.Companion.stableStatusBars: WindowInsets
    @Composable
    @NonRestartableComposable
    get() = WindowInsets.statusBarsIgnoringVisibility

// statusBarsPadding that stays put while the status bar is hidden
@Composable
fun Modifier.stableStatusBarsPadding(): Modifier = windowInsetsPadding(WindowInsets.stableStatusBars)

// the navigation bar's height as it is when shown: phones that hide the gesture bar report zero for the live one, and the mini player dropped to the screen edge
@OptIn(ExperimentalLayoutApi::class)
val WindowInsets.Companion.stableNavigationBars: WindowInsets
    @Composable
    @NonRestartableComposable
    get() = WindowInsets.navigationBarsIgnoringVisibility

// navigationBarsPadding that keeps the mini player and tab bar above the phone's navigation area even when it hides
@Composable
fun Modifier.stableNavigationBarsPadding(): Modifier = windowInsetsPadding(WindowInsets.stableNavigationBars)
