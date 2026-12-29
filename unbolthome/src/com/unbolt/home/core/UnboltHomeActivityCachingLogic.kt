// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.os.Build
import android.os.Build.VERSION
import android.os.UserHandle
import android.util.Log
import com.unbolt.home.icons.getCustomAppNameForComponent
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.launcher.Flags.useNewIconForArchivedApps
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.icons.BaseIconFactory.IconOptions
import com.unbolt.home.launcher.icons.BitmapInfo
import com.unbolt.home.launcher.icons.IconProvider
import com.unbolt.home.launcher.icons.cache.BaseIconCache
import com.unbolt.home.launcher.icons.cache.CachingLogic
import com.unbolt.home.launcher.util.ComponentKey
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.SafeCloseable
import javax.inject.Inject

private const val TAG = "UnboltHomeActivityCachingLogic"

@LauncherAppSingleton
class UnboltHomeActivityCachingLogic @Inject constructor(
    @ApplicationContext private val context: Context,
) : SafeCloseable,
    CachingLogic<LauncherActivityInfo> {

    private val prefs = PreferenceManager.getInstance(context)

    override fun getLabel(info: LauncherActivityInfo): CharSequence? {
        val key = ComponentKey(info.componentName, info.user)
        val customLabel = prefs.customAppName[key]
        if (!customLabel.isNullOrEmpty()) {
            return customLabel
        }
        return getCustomAppNameForComponent(context, info)
    }

    override fun getComponent(info: LauncherActivityInfo): ComponentName = info.componentName

    override fun getUser(info: LauncherActivityInfo): UserHandle = info.user

    override fun getApplicationInfo(info: LauncherActivityInfo) = info.applicationInfo

    override fun loadIcon(
        context: Context,
        cache: BaseIconCache,
        info: LauncherActivityInfo,
    ): BitmapInfo {
        // LC-Note: LauncherActivityInfo.getActivityInfo or known as info.getActivityInfo in the code requires Android 12
        val activityInfo = if (VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            info.activityInfo
        } else {
            context.packageManager.getActivityInfo(info.componentName, 0)
        }
        cache.iconFactory.use { li ->
            val iconOptions: IconOptions = IconOptions().setUser(info.user)
            iconOptions
                .setIsArchived(
                    useNewIconForArchivedApps() &&
                        VERSION.SDK_INT >= 35 &&
                        activityInfo.isArchived,
                )
                .setSourceHint(getSourceHint(info, cache))
            val iconDrawable = cache.iconProvider.getIcon(activityInfo, li.fullResIconDpi)
            if (VERSION.SDK_INT >= 30 && context.packageManager.isDefaultApplicationIcon(
                    iconDrawable,
                )
            ) {
                Log.w(
                    TAG,
                    "loadIcon: Default app icon returned from PackageManager." +
                        " component=${info.componentName}, user=${info.user}",
                    Exception(),
                )
                // Make sure this default icon always matches BaseIconCache#getDefaultIcon
                return cache.getDefaultIcon(info.user)
            }
            return li.createBadgedIconBitmap(iconDrawable, iconOptions)
        }
    }

    override fun getFreshnessIdentifier(
        item: LauncherActivityInfo,
        provider: IconProvider,
    ): String? = provider.getStateForApp(getApplicationInfo(item))

    override fun close() {
        // Nothing to release yet.
    }

    companion object {
        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getUnboltHomeActivityCachingLogic)
    }
}
