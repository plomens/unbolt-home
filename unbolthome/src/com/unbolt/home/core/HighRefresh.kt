/*
 * Copyright 2026, Unbolt Inc.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.unbolt.home.core

import android.view.Window
import com.unbolt.home.animations.HomeAnimationPrefs

/** Ask the window for a refresh mode: the panel's fastest one by default, or
 *  the fastest mode at or below the user's cap when one is set. The mode is
 *  only requested - frame cost decides whether it is actually held. */
object HighRefresh {
    fun apply(window: Window) {
        try {
            @Suppress("DEPRECATION")
            val display = window.windowManager?.defaultDisplay ?: return
            val rates = display.supportedModes.map { it.refreshRate }.filter { it > 0f }
            if (rates.isEmpty()) return
            val cap = HomeAnimationPrefs.refreshRateCap(window.context)
            val target = if (cap > 0) {
                // Clamp to the panel: never ask for more than the cap, and fall
                // back to the slowest mode when the cap is below every mode.
                rates.filter { it <= cap + 0.5f }.maxOrNull() ?: rates.min()
            } else {
                rates.max()
            }
            @Suppress("DEPRECATION")
            val lp = window.attributes
            lp.preferredRefreshRate = target
            window.attributes = lp
        } catch (t: Throwable) {
        }
    }
}
