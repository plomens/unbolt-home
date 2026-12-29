// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.android.quickstep.util

import android.content.Context
import com.unbolt.home.animations.DeviceCapability

/**
 * Hardware-aware switches for the Quickstep UI (Recents, task views, gesture navigation).
 *
 * Upstream Launcher3 decides between its cheap and expensive paths with
 * `ActivityManager.isLowRamDevice()`. The Rabbit R1 has 4 GB of RAM, so `ro.config.low_ram` is not
 * set and `isLowRamDevice()` is false even though the device is a low-end MT6765. [DeviceCapability]
 * already tiers devices by RAM and core count (and checks `isLowRamDevice` first), so the R1 lands
 * in the "low" tier there. Quickstep code that should take the cheap path on the R1 asks this
 * object instead of reading the system property directly.
 */
object QuickstepPerformance {

    /**
     * True for low hardware tiers (4 GB RAM or less, or `ro.config.low_ram`), including the
     * Rabbit R1. Delegates to [DeviceCapability.isConstrained] so there is one tier definition for
     * the whole app.
     */
    @JvmStatic
    fun isLowEnd(context: Context): Boolean = DeviceCapability.isConstrained(context)

    /**
     * True for very small displays (Rabbit R1: 480x640 px at 320 dpi = 240x320 dp). Used to
     * tighten the overview geometry so the card, its header chip and the action buttons all fit.
     */
    @JvmStatic
    fun isCompactScreen(context: Context): Boolean {
        val metrics = context.resources.displayMetrics
        val density = metrics.densityDpi.toFloat()
        val widthDp = metrics.widthPixels * 160f / density
        val heightDp = metrics.heightPixels * 160f / density
        return Math.min(widthDp, heightDp) <= COMPACT_SCREEN_MAX_DP
    }

    private const val COMPACT_SCREEN_MAX_DP = 320f
}
