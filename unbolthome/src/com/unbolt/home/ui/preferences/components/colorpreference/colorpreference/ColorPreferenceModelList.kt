// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.colorpreference

import android.content.Context
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.util.DaggerSingletonObject
import javax.inject.Inject

@LauncherAppSingleton
class ColorPreferenceModelList @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val models = mutableMapOf<String, ColorPreferenceModel>()

    init {
        val prefs = PreferenceManager2.getInstance(context)
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.accentColor,
                labelRes = R.string.accent_color,
                dynamicEntries = dynamicColors,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.strokeColorStyle,
                labelRes = R.string.qsb_hotseat_stroke_color,
                dynamicEntries = dynamicColors,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.hotseatBackgroundColor,
                labelRes = R.string.hotseat_bg_color_label,
                dynamicEntries = dynamicColorsWithDefault,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.appDrawerBackgroundColor,
                labelRes = R.string.app_drawer_bg_color_label,
                dynamicEntries = dynamicColorsWithDefault,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.workProfileTabBackgroundColor,
                labelRes = R.string.work_profile_tab_background_label,
                dynamicEntries = dynamicColors,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.notificationDotColor,
                labelRes = R.string.notification_dots_color,
                dynamicEntries = dynamicColorsWithDefault,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.notificationDotTextColor,
                labelRes = R.string.notification_dots_text_color,
                dynamicEntries = dynamicColorsWithDefault,
            ),
        )
        registerModel(
            ColorPreferenceModel(
                prefObject = prefs.folderColor,
                labelRes = R.string.folder_preview_bg_color_label,
                dynamicEntries = dynamicColorsWithDefault,
            ),
        )
    }

    operator fun get(key: String): ColorPreferenceModel = models.getValue(key)

    private fun registerModel(model: ColorPreferenceModel) {
        models[model.prefObject.key.name] = model
    }

    companion object {
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getColorPreferenceModelList)
    }
}
