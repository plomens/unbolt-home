// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.animations

import java.util.concurrent.atomic.AtomicBoolean

/**
 * Explicit hand-over between the Android 12+ system splash and the in-app bolt intro.
 *
 * The platform splash window dismisses itself when the activity first draws. Both windows
 * paint the same veil colour (`@color/unbolt_launch_veil` / `BoltSplashView.BG`), so the only
 * way to get a flash or a double veil is to let the two overlap or to dismiss the splash
 * before the intro has geometry.
 *
 * `installSplashScreen().setKeepOnScreenCondition { !firstFrameReady }` blocks the activity's
 * first pre-draw until [markFirstFrameReady] is called. [BoltSplashView] calls it from
 * `onSizeChanged`, i.e. *after* its geometry is built and *before* that same frame is drawn.
 * The frame handed to the user is therefore already the veil with the intro at t = 0 — the
 * system splash leaves and the intro appears in the same frame.
 *
 * Once per process: the intro plays on a cold start only, so the flag is only ever reset by a
 * process start. Warm starts (and every config change) find it already true, which is exactly
 * what keeps the splash out of the way.
 */
object LaunchHandover {

    private val ready = AtomicBoolean(false)

    /** True once the launcher has a frame it can paint (intro geometry built, or no intro). */
    val firstFrameReady: Boolean
        get() = ready.get()

    fun markFirstFrameReady() {
        ready.set(true)
    }

    /** Watchdog hook: release the splash if the first frame never arrives. */
    fun markFirstFrameReadyIfPending() {
        ready.compareAndSet(false, true)
    }
}
