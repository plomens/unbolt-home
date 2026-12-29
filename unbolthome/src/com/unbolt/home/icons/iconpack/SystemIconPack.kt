// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.icons.iconpack

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.drawable.Drawable
import android.os.Process
import com.unbolt.home.icons.ClockMetadata
import com.unbolt.home.icons.picker.IconEntry
import com.unbolt.home.icons.picker.IconPickerCategory
import com.unbolt.home.icons.picker.IconPickerItem
import com.unbolt.home.icons.picker.IconType
import com.unbolt.home.util.requireSystemService
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.pm.UserCache
import com.unbolt.home.launcher.util.ComponentKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn

class SystemIconPack(context: Context, pkg: String) : IconPack(context, pkg) {

    override val label = context.getString(R.string.system_icons)
    private val appMap = run {
        val profiles = UserCache.INSTANCE.get(context).userProfiles
        val launcherApps: LauncherApps = context.requireSystemService()
        profiles
            .flatMap { profile ->
                try {
                    launcherApps.getActivityList(null, profile)
                } catch (_: Throwable) {
                    emptyList()
                }
            }
            .associateBy { ComponentKey(it.componentName, it.user) }
    }

    init {
        startLoad()
    }

    override fun getIcon(componentName: ComponentName): IconEntry {
        val matching = appMap.keys.firstOrNull { it.componentName == componentName }
        val key = matching ?: ComponentKey(componentName, Process.myUserHandle())
        return IconEntry(packPackageName, key.toString(), IconType.Normal)
    }
    override fun getCalendar(componentName: ComponentName): IconEntry? = null
    override fun getClock(entry: IconEntry): ClockMetadata? = null

    override fun getCalendars(): MutableSet<ComponentName> = mutableSetOf()
    override fun getClocks(): MutableSet<ComponentName> = mutableSetOf()

    override fun getIcon(iconEntry: IconEntry, iconDpi: Int): Drawable? {
        val key = ComponentKey.fromString(iconEntry.name)
        val app = appMap[key] ?: return null
        return app.getIcon(iconDpi)
    }

    override fun loadInternal() {
    }

    override fun getAllIcons(): Flow<List<IconPickerCategory>> = flow {
        val items = appMap
            .map { (key, info) ->
                IconPickerItem(
                    packPackageName = packPackageName,
                    drawableName = key.toString(),
                    label = info.label.toString(),
                    IconType.Normal,
                )
            }
        emit(categorize(items))
    }.flowOn(Dispatchers.IO)
}
