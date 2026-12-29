// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace

import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import com.unbolt.home.launcher.BuildConfig

class SmartspaceAppWidgetProvider : AppWidgetProvider() {

    companion object {
        @JvmField val componentName = ComponentName(BuildConfig.APPLICATION_ID, SmartspaceAppWidgetProvider::class.java.name)
    }
}
