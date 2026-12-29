/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.launcher.dagger

import com.unbolt.home.launcher.backuprestore.LauncherRestoreEventLogger
import com.unbolt.home.launcher.icons.LauncherIconProvider
import com.unbolt.home.launcher.icons.LauncherIconProviderImpl
import com.unbolt.home.launcher.logging.StatsLogManager.StatsLogManagerFactory
import com.unbolt.home.launcher.uioverrides.QuickstepWidgetHolder.QuickstepWidgetHolderFactory
import com.unbolt.home.launcher.uioverrides.SystemApiWrapper
import com.unbolt.home.launcher.uioverrides.plugins.PluginManagerWrapperImpl
import com.unbolt.home.launcher.util.ApiWrapper
import com.unbolt.home.launcher.util.InstantAppResolver
import com.unbolt.home.launcher.util.PluginManagerWrapper
import com.unbolt.home.launcher.util.window.RefreshRateTracker
import com.unbolt.home.launcher.util.window.WindowManagerProxy
import com.unbolt.home.launcher.widget.LauncherWidgetHolder.WidgetHolderFactory
import com.android.quickstep.InstantAppResolverImpl
import com.android.quickstep.LauncherRestoreEventLoggerImpl
import com.android.quickstep.logging.StatsLogCompatManager.StatsLogCompatManagerFactory
import com.android.quickstep.util.ChoreographerFrameRateTracker
import com.android.quickstep.util.GestureExclusionManager
import com.android.systemui.shared.system.ActivityManagerWrapper
import dagger.Binds
import dagger.Module
import dagger.Provides

import com.unbolt.home.factory.UnboltHomeWidgetHolder
import com.unbolt.home.util.UnboltHomeWindowManagerProxy

private object Modules {}

@Module
abstract class WindowManagerProxyModule {
    @Binds abstract fun bindWindowManagerProxy(proxy: UnboltHomeWindowManagerProxy): WindowManagerProxy
}

@Module
abstract class ApiWrapperModule {
    @Binds
    abstract fun bindStatsLogManagerFactory(
        impl: StatsLogCompatManagerFactory
    ): StatsLogManagerFactory

    @Binds abstract fun bindApiWrapper(systemApiWrapper: SystemApiWrapper): ApiWrapper

    @Binds
    abstract fun bindIconProvider(iconProviderImpl: LauncherIconProviderImpl): LauncherIconProvider

    @Binds abstract fun bindInstantAppResolver(impl: InstantAppResolverImpl): InstantAppResolver

    @Binds
    abstract fun bindRestoreEventLogger(
        impl: LauncherRestoreEventLoggerImpl
    ): LauncherRestoreEventLogger
}

@Module
abstract class WidgetModule {

    @Binds
    abstract fun bindWidgetHolderFactory(factor: UnboltHomeWidgetHolder.Factory): WidgetHolderFactory
}

@Module
abstract class PluginManagerWrapperModule {
    @Binds
    abstract fun bindPluginManagerWrapper(impl: PluginManagerWrapperImpl): PluginManagerWrapper
}

@Module
object StaticObjectModule {

    @Provides
    @JvmStatic
    fun provideGestureExclusionManager(): GestureExclusionManager = GestureExclusionManager.INSTANCE

    @Provides
    @JvmStatic
    fun provideRefreshRateTracker(): RefreshRateTracker = ChoreographerFrameRateTracker

    @Provides
    @JvmStatic
    fun provideActivityManagerWrapper(): ActivityManagerWrapper =
        ActivityManagerWrapper.getInstance()
}
