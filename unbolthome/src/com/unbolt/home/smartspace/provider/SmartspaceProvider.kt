// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.provider

import android.app.Activity
import android.content.Context
import com.unbolt.home.smartspace.model.SmartspaceAction
import com.unbolt.home.smartspace.model.SmartspaceTarget
import com.unbolt.home.ui.preferences.PreferenceActivity
import com.unbolt.home.ui.preferences.navigation.Smartspace
import com.unbolt.home.util.dropWhileBusy
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.SafeCloseable
import javax.inject.Inject
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn

@LauncherAppSingleton
class SmartspaceProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : SafeCloseable {

    val dataSources = listOf(
        SmartspaceWidgetReader(context),
        BatteryStatusProvider(context),
        TorchProvider(context),
        NowPlayingProvider(context),
        NowBarProvider(context),
        DotMatrixClockProvider(context),
        OnboardingProvider(context),
        // Optional, off by default. Without this entry the "Weather" switch in
        // At a Glance settings had no provider to enable.
        WeatherProvider(context),
        // Third-party plugin cards; off by default (see SmartspacePluginContract).
        SmartspacePluginProvider(context),
    )

    private val state = dataSources
        .map { it.targets }
        .reduce { acc, flow -> flow.combine(acc) { a, b -> a + b } }
        .shareIn(
            MainScope(),
            SharingStarted.WhileSubscribed(),
            replay = 1,
        )
    val targets = state
        .map {
            if (it.requiresSetup.isNotEmpty()) {
                listOf(setupTarget) + it.targets
            } else {
                it.targets
            }
        }
    val previewTargets = state
        .map { it.targets }

    private val setupTarget = SmartspaceTarget(
        id = "smartspaceSetup",
        headerAction = SmartspaceAction(
            id = "smartspaceSetupAction",
            title = context.getString(R.string.smartspace_requires_setup),
            intent = PreferenceActivity.createIntent(context, Smartspace),
        ),
        score = 999f,
        featureType = SmartspaceTarget.FeatureType.FEATURE_TIPS,
    )

    suspend fun startSetup(activity: Activity) {
        state
            .map { it.requiresSetup }
            .dropWhileBusy()
            .collect { sources ->
                sources.forEach {
                    it.startSetup(activity)
                    it.onSetupDone()
                }
            }
    }

    override fun close() {
        // Nothing to release yet.
    }

    companion object {
        @JvmField val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getSmartspaceProvider)
    }
}
