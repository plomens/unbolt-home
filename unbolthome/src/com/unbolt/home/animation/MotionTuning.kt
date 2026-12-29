/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.animation

import android.content.Context
import com.unbolt.home.preferences.PreferenceManager

/**
 * The user tuning that is applied to the platform's own motion constants.
 *
 * <p>The gesture/dock springs and the recents metrics are read from resource
 * dimensions (`swipe_up_rect_xy_stiffness`, `overview_page_spacing`, …) that
 * differ per device and per overlay. Storing an absolute value as the
 * preference default would therefore change the animation on every device that
 * does not ship the AOSP constant, which is exactly what "no behaviour change
 * at default" forbids. These helpers instead take the value the platform just
 * resolved and scale it by the user's percentage, returning it untouched when
 * that percentage is the stock 100.
 *
 * <p>Every function is allocation-free after the first call — the preference
 * manager is an app singleton and each preference caches its own value.
 */

/** Percentage that means "leave the platform constant alone". */
const val STOCK_PERCENT = 100

/** Safety bounds for a stored percentage; the UI uses a much narrower range. */
private const val MIN_PERCENT = 1
private const val MAX_PERCENT = 500

private object Tuning {
    @Volatile
    private var manager: PreferenceManager? = null

    /**
     * The preference manager for this process, or null if the launcher's
     * dependency graph is not up yet (e.g. a non-launcher process).
     */
    fun of(context: Context): PreferenceManager? {
        manager?.let { return it }
        return try {
            PreferenceManager.getInstance(context).also { manager = it }
        } catch (_: Throwable) {
            null
        }
    }
}

private fun percent(context: Context, read: (PreferenceManager) -> Int): Int {
    val manager = Tuning.of(context) ?: return STOCK_PERCENT
    return read(manager).coerceIn(MIN_PERCENT, MAX_PERCENT)
}

private fun scaled(stock: Float, percent: Int): Float =
    if (percent == STOCK_PERCENT) stock else stock * percent / 100f

/** Stiffness for the swipe-up window and dock settle springs. */
fun gestureSpringStiffness(context: Context, stock: Float): Float =
    scaled(stock, percent(context) { it.gestureSpringStiffness.get() })

/** Damping ratio for the swipe-up window and dock settle springs. */
fun gestureSpringDamping(context: Context, stock: Float): Float =
    scaled(stock, percent(context) { it.gestureSpringDamping.get() })

/** Recents card size, as a fraction of the size the platform computed. */
fun recentsCardScale(context: Context): Float =
    percent(context) { it.recentsCardScale.get() } / 100f

/** Gap between recents pages, in px, scaled from the platform's own value. */
fun recentsPageSpacing(context: Context, stockPx: Int): Int =
    Math.round(stockPx * scaled(1f, percent(context) { it.recentsPageSpacingScale.get() }))
