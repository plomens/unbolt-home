// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.pageindicators

import android.content.Context
import com.unbolt.home.preferences2.PreferenceManager2
import com.patrykmichalik.opto.core.firstBlocking
import com.unbolt.home.preferences2.firstCached

/**
 * Small Java-friendly bridge for AOSP's PageIndicatorDots.
 */
object PageIndicatorPreferences {
    @JvmStatic
    fun shouldAutoHide(context: Context): Boolean = runCatching {
        !PreferenceManager2.getInstance(context).alwaysShowPageIndicator.firstBlocking()
    }.getOrDefault(true)

    /** One UI-style dots: equal size, no active pill. */
    @JvmStatic
    fun oneUiStyle(context: Context): Boolean = runCatching {
        PreferenceManager2.getInstance(context).oneUiPageIndicator.firstBlocking()
    }.getOrDefault(false)

    /**
     * Cached read for draw paths. Never call [oneUiStyle] from onDraw: that
     * performs a blocking DataStore read on the main thread every frame.
     */
    @JvmStatic
    fun oneUiStyleCached(context: Context): Boolean = runCatching {
        PreferenceManager2.getInstance(context).oneUiPageIndicator.firstCached()
    }.getOrDefault(false)

    /** Dot-size multiplier, clamped to a sane visible range. */
    @JvmStatic
    fun heightFactor(context: Context): Float = runCatching {
        PreferenceManager2.getInstance(context).pageIndicatorHeightFactor.firstCached()
    }.getOrDefault(1f).coerceIn(0.4f, 1.5f)
}
