// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences

import android.app.Activity
import android.content.Context
import android.content.Intent
import com.patrykmichalik.opto.core.setBlocking
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached

/**
 * Entry point for the launcher's first-run check. Settings opens the same sheet
 * from [Preferences]; the launcher needs the check on its own first launch, so it
 * goes through here instead of duplicating the flag read.
 *
 * Completion is one boolean in [PreferenceManager2] (`tutorial_seen`): cheap to
 * read, cheap to write, and the only way to see the tour again is Replay / Reset
 * in Settings > Advanced.
 */
object TutorialLauncher {

    /** True until the tour has been closed once (skip, done, swipe or back). */
    @JvmStatic
    fun shouldShow(context: Context): Boolean =
        !PreferenceManager2.getInstance(context).tutorialSeen.firstCached()

    /** Records that the tour was closed. */
    @JvmStatic
    fun markSeen(context: Context) {
        PreferenceManager2.getInstance(context).tutorialSeen.setBlocking(true)
    }

    /** Shows the shared tutorial sheet over whatever is on screen. */
    @JvmStatic
    fun show(context: Context) {
        val intent = Intent(context, TutorialActivity::class.java)
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
