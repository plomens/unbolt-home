// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.navigation.AppDrawer
import com.unbolt.home.ui.preferences.navigation.HomeScreenGrid
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.R

/**
 * Summary of the profiles the launcher actually keeps per display. On a
 * foldable that is the cover/inner grid, dock column and drawer column pair;
 * on a single-screen phone the same values apply everywhere. Wallpaper and
 * colours are always shared, never faked per display.
 */
@Composable
fun ScreensSettingsSection() {
    val context = LocalContext.current
    val idp = InvariantDeviceProfile.INSTANCE.get(context)
    val isFoldable = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY

    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val columns = prefs.workspaceColumns.getAdapter().state.value
    val rows = prefs.workspaceRows.getAdapter().state.value
    val dockColumns = prefs.hotseatColumns.getAdapter().state.value
    val dockUnfolded = prefs.hotseatColumnsUnfolded.getAdapter().state.value
    val drawerColumns = prefs2.drawerColumns.firstCached(idp.closestProfile)
    val drawerUnfolded = prefs2.drawerColumnsUnfolded.firstCached(idp.closestProfile)

    PreferenceGroup(
        heading = stringResource(R.string.screens_heading),
        description = stringResource(
            if (isFoldable) R.string.screens_help else R.string.screens_single_help,
        ),
        summary = stringResource(
            if (isFoldable) R.string.screens_help else R.string.screens_single_help,
        ),
        collapsible = true,
        stateKey = "screens",
        initiallyExpanded = false,
    ) {
        if (isFoldable) {
            NavigationActionPreference(
                label = stringResource(R.string.screens_cover),
                subtitle = stringResource(
                    R.string.screens_summary,
                    columns,
                    rows,
                    dockColumns,
                    drawerColumns,
                ),
                destination = HomeScreenGrid,
            )
            NavigationActionPreference(
                label = stringResource(R.string.screens_inner),
                subtitle = stringResource(
                    R.string.screens_summary,
                    columns * 2,
                    rows,
                    dockUnfolded,
                    drawerUnfolded,
                ),
                destination = HomeScreenGrid,
            )
            NavigationActionPreference(
                label = stringResource(R.string.screens_drawer),
                subtitle = stringResource(R.string.screens_drawer_summary, drawerColumns, drawerUnfolded),
                destination = AppDrawer,
            )
        } else {
            NavigationActionPreference(
                label = stringResource(R.string.screens_grid_dock),
                subtitle = stringResource(
                    R.string.screens_summary,
                    columns,
                    rows,
                    dockColumns,
                    drawerColumns,
                ),
                destination = HomeScreenGrid,
            )
            NavigationActionPreference(
                label = stringResource(R.string.screens_drawer),
                subtitle = stringResource(R.string.screens_single_drawer_summary, drawerColumns),
                destination = AppDrawer,
            )
        }
    }
}
