// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.gestures.handlers

import android.content.Context
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.animateToAllApps

class OpenAppDrawerGestureHandler(context: Context) : GestureHandler(context) {

    override suspend fun onTrigger(launcher: UnboltHomeLauncher) {
        launcher.animateToAllApps()
    }
}
