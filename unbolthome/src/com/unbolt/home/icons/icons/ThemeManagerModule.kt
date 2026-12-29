// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.icons

import android.content.Context
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.launcher.LauncherPrefs
import com.unbolt.home.launcher.concurrent.annotations.Ui
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.graphics.ThemeManager
import com.unbolt.home.launcher.util.DaggerSingletonTracker
import com.unbolt.home.launcher.util.LooperExecutor
import dagger.Module
import dagger.Provides

@Module
class ThemeManagerModule {

    @Provides
    @LauncherAppSingleton
    fun provideThemeManager(
        @ApplicationContext context: Context,
        @Ui uiExecutor: LooperExecutor,
        prefs: LauncherPrefs,
        lifecycle: DaggerSingletonTracker,
        iconControllerFactory: ThemeManager.IconControllerFactory,
        prefs2: PreferenceManager2,
        prefs1: PreferenceManager,
    ): ThemeManager {
        return UnboltHomeThemeManager(
            context = context,
            uiExecutor = uiExecutor,
            prefs = prefs,
            lifecycle = lifecycle,
            iconControllerFactory = iconControllerFactory,
            prefs2 = prefs2,
            prefs1 = prefs1,
        )
    }
}
