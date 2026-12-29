// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Utilities

object ThemeChoice {
    const val LIGHT = "light"
    const val DARK = "dark"
    const val BLACK = "black"
    const val MIDNIGHT = "midnight"
    const val GRAPHITE = "graphite"
    const val SAND = "sand"
    const val FOREST = "forest"
    const val SYSTEM = "system"
}

val themeEntries = sequenceOf(
    ListPreferenceEntry(ThemeChoice.LIGHT) { stringResource(id = R.string.theme_light) },
    ListPreferenceEntry(ThemeChoice.DARK) { stringResource(id = R.string.theme_dark) },
    ListPreferenceEntry(ThemeChoice.BLACK) { stringResource(id = R.string.theme_black) },
    ListPreferenceEntry(ThemeChoice.MIDNIGHT) { stringResource(id = R.string.theme_midnight) },
    ListPreferenceEntry(ThemeChoice.GRAPHITE) { stringResource(id = R.string.theme_graphite) },
    ListPreferenceEntry(ThemeChoice.SAND) { stringResource(id = R.string.theme_sand) },
    ListPreferenceEntry(ThemeChoice.FOREST) { stringResource(id = R.string.theme_forest) },
    ListPreferenceEntry(ThemeChoice.SYSTEM) {
        stringResource(id = if (Utilities.ATLEAST_P) R.string.theme_system_default else R.string.theme_follow_wallpaper)
    },
)
    .filter {
        when (it.value) {
            ThemeChoice.SYSTEM -> Utilities.ATLEAST_O_MR1
            else -> true
        }
    }.toList()

@Composable
fun ThemePreference(description: String? = null) {
    ListPreference(
        adapter = preferenceManager().launcherTheme.getAdapter(),
        entries = themeEntries,
        label = stringResource(id = R.string.theme_label),
        description = description,
    )
}
