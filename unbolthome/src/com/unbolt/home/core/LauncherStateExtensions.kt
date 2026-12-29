// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home

import com.android.app.animation.Interpolators
import com.unbolt.home.launcher.Launcher
import com.unbolt.home.launcher.LauncherState
import com.unbolt.home.launcher.anim.AnimatorListeners.forEndCallback
import com.unbolt.home.launcher.states.StateAnimationConfig
import com.unbolt.home.launcher.touch.AllAppsSwipeController
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

suspend fun Launcher.animateToAllApps() {
    suspendCancellableCoroutine { cont ->
        val duration = LauncherState.ALL_APPS.getTransitionDuration(this, true).toLong()
        val config = StateAnimationConfig()
        AllAppsSwipeController.applyNormalToAllAppsAnimConfig(this, config)
        config.duration = duration

        val animation = stateManager
            .createAnimationToNewWorkspace(LauncherState.ALL_APPS, config)
        val anim = animation.animationPlayer
        anim.setFloatValues(0f, 1f)
        anim.duration = duration
        anim.interpolator = Interpolators.DECELERATE
        anim.addListener(forEndCallback(Runnable { cont.resume(Unit) }))
        animation.dispatchOnStart()
        anim.start()
        cont.invokeOnCancellation { anim.cancel() }
    }
}
