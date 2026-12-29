/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.UnboltSearchField
import com.unbolt.home.ui.preferences.navigation.About
import com.unbolt.home.ui.preferences.navigation.AdvancedSettings
import com.unbolt.home.ui.preferences.navigation.AppDrawer
import com.unbolt.home.ui.preferences.navigation.BackupAndRestore
import com.unbolt.home.ui.preferences.navigation.Dock
import com.unbolt.home.ui.preferences.navigation.ExperimentalFeatures
import com.unbolt.home.ui.preferences.navigation.Folders
import com.unbolt.home.ui.preferences.navigation.General
import com.unbolt.home.ui.preferences.navigation.Gestures
import com.unbolt.home.ui.preferences.navigation.HomeScreen
import com.unbolt.home.ui.preferences.navigation.HomeScreenGrid
import com.unbolt.home.ui.preferences.navigation.LockedApps
import com.unbolt.home.ui.preferences.navigation.Predictions
import com.unbolt.home.ui.preferences.navigation.PreferenceRoute
import com.unbolt.home.ui.preferences.navigation.Quickstep
import com.unbolt.home.ui.preferences.navigation.Smartspace
import com.unbolt.home.ui.preferences.navigation.Widgets
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.launcher.R

/**
 * Settings search.
 *
 * One index of everything the launcher lets you change, keyed by the words a
 * person would actually type ("black", "dock", "hidden", "gesture"). Results are
 * the real destination screens, so tapping one lands on the live setting rather
 * than a duplicate control — there is exactly one place each setting lives.
 */
private data class SettingsEntry(
    val labelRes: Int,
    val keywords: String,
    val route: PreferenceRoute,
)

private val SETTINGS_INDEX = listOf(
    SettingsEntry(R.string.dashboard_home_label, "home screen grid icons labels padding wallpaper rows columns popup long press menu style", HomeScreen),
    SettingsEntry(R.string.dashboard_style_label, "style theme colour color accent dark light black amoled midnight graphite sand forest fonts icon pack shape", General),
    SettingsEntry(R.string.dock_label, "dock hotseat icons search bar background radius labels rows pages", Dock),
    SettingsEntry(R.string.dashboard_drawer_label, "app drawer columns search scrollbar folders caddy hidden apps suggestions remember position", AppDrawer),
    SettingsEntry(R.string.dashboard_gestures_label, "gestures double tap swipe pinch rotate two finger home back sleep", Gestures),
    SettingsEntry(R.string.folders_label, "folders shape colour color preview rows columns", Folders),
    SettingsEntry(R.string.quickstep_label, "recents quickstep overview quick actions", Quickstep),
    SettingsEntry(R.string.smartspace_label, "at a glance smartspace weather calendar battery time torch now playing", Smartspace),
    SettingsEntry(R.string.dashboard_backup_label, "backup restore profile export import another launcher", BackupAndRestore),
    SettingsEntry(R.string.dashboard_advanced_label, "advanced experimental debug feature flags max grid wallpaper blur taskbar", AdvancedSettings),
    SettingsEntry(R.string.experimental_features_label, "experimental max grid size wallpaper blur", ExperimentalFeatures),
    SettingsEntry(R.string.dashboard_about_label, "about version licences licenses update", About),
    SettingsEntry(R.string.home_screen_grid, "grid rows columns cells icons per row home screen size", HomeScreenGrid),
    SettingsEntry(R.string.widgets_label, "widgets add widget home screen widget picker", Widgets),
    SettingsEntry(R.string.app_lock_title, "app lock locked apps credential pin password security protect", LockedApps),
    SettingsEntry(R.string.app_predictions_label, "suggestions suggested apps predictions recommendations", Predictions),
)

@Composable
fun SettingsSearchScreen(modifier: Modifier = Modifier) {
    val navController = LocalNavController.current
    val colors = UnboltTheme.colors()
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val labelled = SETTINGS_INDEX.map { it to stringResource(id = it.labelRes) }
    val needle = query.trim().lowercase()
    val results = if (needle.isEmpty()) {
        labelled
    } else {
        labelled.filter { (entry, label) ->
            needle in label.lowercase() || needle in entry.keywords.lowercase()
        }
    }

    PreferenceLayout(
        label = stringResource(id = R.string.settings_search_label),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            UnboltSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(id = R.string.settings_search_hint),
                focusRequester = focusRequester,
            )
            // One tap: opening search puts the cursor in the field.
            LaunchedEffect(Unit) {
                runCatching { focusRequester.requestFocus() }
            }
            if (results.isEmpty()) {
                Text(
                    text = stringResource(id = R.string.settings_search_no_results, query.trim()),
                    color = colors.dim,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            PreferenceGroup {
                results.forEach { (entry, label) ->
                    ClickablePreference(
                        label = label,
                        onClick = { navController.navigate(entry.route) },
                    )
                }
            }
        }
    }
}
