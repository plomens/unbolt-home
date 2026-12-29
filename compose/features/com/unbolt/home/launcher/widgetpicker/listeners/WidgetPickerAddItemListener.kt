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

package com.unbolt.home.launcher.widgetpicker.listeners

import android.view.View
import com.unbolt.home.launcher.Launcher
import com.unbolt.home.launcher.LauncherSettings.Favorites.CONTAINER_WIDGETS_TRAY
import com.unbolt.home.launcher.PendingAddItemInfo
import com.unbolt.home.launcher.logging.StatsLogManager.LauncherEvent
import com.unbolt.home.launcher.pm.ShortcutConfigActivityInfo.ShortcutConfigActivityInfoVO
import com.unbolt.home.launcher.util.ContextTracker.SchedulerCallback
import com.unbolt.home.launcher.widget.LauncherAppWidgetProviderInfo
import com.unbolt.home.launcher.widget.PendingAddShortcutInfo
import com.unbolt.home.launcher.widget.PendingAddWidgetInfo
import com.unbolt.home.launcher.widgetpicker.shared.model.WidgetInfo

/**
 * A callback listener (for tap-to-add flow) that handles adding a widget from a separate widget
 * picker activity. Invoked once widget picker is closed and home screen is showing / ready.
 *
 * Also logs to stats logger once widget is added.
 */
class WidgetPickerAddItemListener(private val widgetInfo: WidgetInfo) :
    SchedulerCallback<Launcher> {
    override fun init(launcher: Launcher?, isHomeStarted: Boolean): Boolean {
        checkNotNull(launcher)

        val pendingAddItemInfo: PendingAddItemInfo =
            when (widgetInfo) {
                is WidgetInfo.AppWidgetInfo -> {
                    val launcherProviderInfo =
                        LauncherAppWidgetProviderInfo.fromProviderInfo(
                            launcher,
                            widgetInfo.appWidgetProviderInfo,
                        )
                    PendingAddWidgetInfo(launcherProviderInfo, CONTAINER_WIDGETS_TRAY)
                }

                is WidgetInfo.ShortcutInfo ->
                    PendingAddShortcutInfo(
                        ShortcutConfigActivityInfoVO(widgetInfo.launcherActivityInfo)
                    )
            }

        val view = View(launcher)
        view.tag = pendingAddItemInfo

        launcher.accessibilityDelegate?.addToWorkspace(
            /*item=*/ pendingAddItemInfo,
            /*accessibility=*/ false,
        ) {
            launcher.statsLogManager
                .logger()
                .withItemInfo(pendingAddItemInfo)
                .log(LauncherEvent.LAUNCHER_WIDGET_ADD_BUTTON_TAP)
        }
        return false // don't receive any more callbacks as we got launcher and handled it
    }
}
