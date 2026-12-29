// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.UnboltHomeApp
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.observeAsState
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.QuickActionsPreferences
import com.unbolt.home.ui.preferences.components.RecentsQuickAction
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.controls.SliderPreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.controls.WarningPreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.util.preview.PreviewUnboltHome
import com.unbolt.home.util.isOnePlusStock
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Utilities

@Composable
fun QuickstepPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val context = LocalContext.current
    val lensAvailable = remember {
        context.packageManager.getLaunchIntentForPackage("com.google.ar.lens") != null
    }

    val recentActionsPreferences: List<RecentsQuickAction> = listOfNotNull(
        RecentsQuickAction(
            id = 0,
            adapter = prefs.recentsActionScreenshot.getAdapter(),
            label = stringResource(id = R.string.action_screenshot),
        ).takeIf { !isOnePlusStock },
        RecentsQuickAction(
            id = 1,
            adapter = prefs.recentsActionShare.getAdapter(),
            label = stringResource(id = R.string.action_share),
        ),
        RecentsQuickAction(
            id = 2,
            adapter = prefs.recentsActionLens.getAdapter(),
            label = stringResource(id = R.string.action_lens),
        ).takeIf { lensAvailable },
        RecentsQuickAction(
            id = 3,
            adapter = prefs.recentsActionLocked.getAdapter(),
            label = stringResource(id = R.string.recents_lock_unlock),
            description = stringResource(id = R.string.recents_lock_unlock_description),
        ),
        RecentsQuickAction(
            id = 4,
            adapter = prefs.recentsActionClearAll.getAdapter(),
            label = stringResource(id = R.string.recents_clear_all),
        ),
    )

    PreferenceLayout(
        label = stringResource(id = R.string.quickstep_label),
        subtitle = stringResource(id = R.string.subtitle_quickstep),
        modifier = modifier,
    ) {
        if (!UnboltHomeApp.isRecentsEnabled) QuickSwitchIgnoredWarning()
        val recentsTranslucentBackground by prefs.recentsTranslucentBackground.observeAsState()
        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            SwitchPreference(
                adapter = prefs.recentsTranslucentBackground.getAdapter(),
                label = stringResource(id = R.string.translucent_background),
            )
            SwitchPreference(
                adapter = prefs.recentsGridLayout.getAdapter(),
                label = stringResource(id = R.string.grid_task_changer),
                description = stringResource(id = R.string.grid_task_changer_description),
            )
            ExpandAndShrink(visible = recentsTranslucentBackground) {
                SliderPreference(
                    adapter = prefs.recentsTranslucentBackgroundAlpha.getAdapter(),
                    label = stringResource(id = R.string.translucent_background_alpha),
                    step = 0.05f,
                    valueRange = 0f..0.95f,
                    showAsPercentage = true,
                )
            }
        }

        // The two metrics RecentsView/TaskView actually measure with: card size
        // comes from BaseContainerInterface.calculateTaskSize, the gap from
        // PagedView's page spacing. Percentages keep 100% equal to stock on the
        // cover and the inner display alike.
        PreferenceGroup(
            heading = stringResource(id = R.string.recents_metrics_label),
            description = stringResource(id = R.string.recents_metrics_desc),
        ) {
            SliderPreference(
                label = stringResource(id = R.string.recents_card_scale_label),
                adapter = prefs.recentsCardScale.getAdapter(),
                step = 5,
                valueRange = 70..130,
                showUnit = "%",
            )
            SliderPreference(
                label = stringResource(id = R.string.recents_page_spacing_label),
                adapter = prefs.recentsPageSpacingScale.getAdapter(),
                step = 5,
                valueRange = 50..200,
                showUnit = "%",
            )
            ClickablePreference(
                label = stringResource(id = R.string.motion_tuning_reset_label),
                subtitle = stringResource(id = R.string.motion_tuning_reset_desc),
                onClick = {
                    prefs.recentsCardScale.set(prefs.recentsCardScale.defaultValue)
                    prefs.recentsPageSpacingScale.set(prefs.recentsPageSpacingScale.defaultValue)
                },
            )
        }

        QuickActionsPreferences(
            items = recentActionsPreferences,
            adapter = prefs.recentActionOrder.getAdapter(),
        )

        val overrideWindowCornerRadius by prefs.overrideWindowCornerRadius.observeAsState()
        PreferenceGroup(
            heading = stringResource(id = R.string.window_corner_radius_label),
            description = stringResource(id = (R.string.window_corner_radius_description)),
            showDescription = overrideWindowCornerRadius,
        ) {
            SwitchPreference(
                adapter = prefs.overrideWindowCornerRadius.getAdapter(),
                label = stringResource(id = R.string.override_window_corner_radius_label),
            )
            ExpandAndShrink(visible = overrideWindowCornerRadius) {
                SliderPreference(
                    label = stringResource(id = R.string.window_corner_radius_label),
                    adapter = prefs.windowCornerRadius.getAdapter(),
                    step = 0,
                    valueRange = 70..150,
                )
            }
        }

        if (Utilities.ATLEAST_S_V2) {
            PreferenceGroup(
                heading = stringResource(id = R.string.taskbar_label),
            ) {
                SwitchPreference(
                    adapter = prefs2.enableTaskbarOnPhone.getAdapter(),
                    label = stringResource(id = R.string.enable_taskbar_experimental),
                )
            }
        }
    }
}

@PreviewUnboltHome
@Composable
private fun QuickSwitchIgnoredWarning(
    modifier: Modifier = Modifier,
) {
    UnboltHomeTheme {
        WarningPreference(
            text = stringResource(id = R.string.quickswitch_ignored_warning),
            modifier = modifier.padding(horizontal = 16.dp),
            standalone = true,
            colors = ListItemDefaults.segmentedColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
        )
    }
}
