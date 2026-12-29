// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.animations

import android.app.ActivityManager
import android.content.Context
import android.view.WindowManager

/** Coarse hardware tiers used to keep motion smooth on every phone. */
object DeviceCapability {
    /**
     * The tier costs an ActivityManager IPC plus a core count, and it is read on
     * every animation decision, so it is resolved once per process.
     */
    @Volatile private var cachedTier: String? = null

    @JvmStatic
    fun tier(context: Context): String {
        cachedTier?.let { return it }
        val am = context.getSystemService(ActivityManager::class.java)
        val tier = if (am?.isLowRamDevice == true) {
            "low"
        } else {
            val info = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(info)
            val ramGb = info.totalMem / 1_073_741_824.0
            val cores = Runtime.getRuntime().availableProcessors()
            when {
                ramGb >= 7.0 && cores >= 8 -> "high"
                ramGb >= 5.0 && cores >= 6 -> "mid"
                else -> "low"
            }
        }
        cachedTier = tier
        return tier
    }

    /**
     * True on constrained hardware (Rabbit R1: 4 GB / MT6765). The check is
     * memory-based on purpose: the R1 does not necessarily advertise
     * `ro.config.low_ram`, so [ActivityManager.isLowRamDevice] alone would let
     * blur and heavy draw paths through on a device that cannot afford them.
     */
    @JvmStatic
    fun isConstrained(context: Context): Boolean = tier(context) == "low"

    @JvmStatic
    fun highRefresh(context: Context): Boolean = runCatching {
        val display = context.getSystemService(WindowManager::class.java).defaultDisplay
        display.supportedModes.maxOf { it.refreshRate } >= 90f
    }.getOrDefault(false)

    @JvmStatic
    fun peakRefreshRate(context: Context): Float = runCatching {
        context.getSystemService(WindowManager::class.java)
            .defaultDisplay.supportedModes.maxOf { it.refreshRate }
    }.getOrDefault(0f)

    /** Distinct refresh rates the panel supports, in Hz, ascending. */
    @JvmStatic
    fun supportedRefreshRates(context: Context): List<Int> = runCatching {
        context.getSystemService(WindowManager::class.java)
            .defaultDisplay.supportedModes
            .map { Math.round(it.refreshRate) }
            .distinct()
            .sorted()
    }.getOrDefault(emptyList())
}
