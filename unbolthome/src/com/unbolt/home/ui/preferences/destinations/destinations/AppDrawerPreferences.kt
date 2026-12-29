/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.components.AppDrawerHapticFeedbackPreference
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreference
import com.unbolt.home.ui.preferences.components.controls.SliderPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreferenceWithPreview
import com.unbolt.home.ui.preferences.components.controls.WarningPreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.isAdvancedSettingsMode
import com.unbolt.home.ui.preferences.navigation.AppDrawerHiddenApps
import com.unbolt.home.ui.preferences.navigation.LockedApps
import com.unbolt.home.ui.preferences.navigation.Predictions
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.R

object AppDrawerRoutes {
    const val HIDDEN_APPS = "hiddenApps"
}

@Composable
fun AppDrawerPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val context = LocalContext.current
    val resources = context.resources
    val advancedMode = isAdvancedSettingsMode()
    val isFoldable = InvariantDeviceProfile.deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY

    PreferenceLayout(
        label = stringResource(id = R.string.dashboard_drawer_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        subtitle = stringResource(id = R.string.subtitle_app_drawer),
        modifier = modifier,
    ) {
        val drawerListAdapter = prefs.drawerList.getAdapter()

        // Primary action: choose the drawer layout. It stays visible; every
        // other setting lives in one of the three collapsed sections below.
        DrawerLayoutPreference(
            drawerListAdapter = drawerListAdapter,
            description = stringResource(id = R.string.drawer_layout_help),
        )

        val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
        PreferenceGroup(
            heading = stringResource(id = R.string.general_label),
            collapsible = true,
            summary = stringResource(id = R.string.drawer_general_help),
            stateKey = "drawer_general",
            initiallyExpanded = false,
        ) {
            SwitchPreference(
                adapter = prefs.drawerTabs.getAdapter(),
                label = stringResource(id = R.string.drawer_tabs_label),
                description = stringResource(id = R.string.drawer_tabs_help),
            )
            ExpandAndShrink(visible = drawerListAdapter.state.value) {
                AppDrawerFolderPreferenceItem()
            }
            NavigationActionPreference(
                label = stringResource(id = R.string.hidden_apps_label),
                destination = AppDrawerHiddenApps,
                subtitle = stringResource(id = R.string.hidden_apps_help) + " " +
                    resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size),
            )
            SearchBarPreference(SearchRoute.DRAWER_SEARCH, showLabel = false)
            SwitchPreference(
                adapter = prefs2.searchBarAtBottom.getAdapter(),
                label = stringResource(R.string.search_bar_at_bottom),
                description = stringResource(R.string.search_bar_bottom_help),
            )
            NavigationActionPreference(
                label = stringResource(R.string.suggestion_pref_screen_title),
                subtitle = stringResource(R.string.app_suggestions_help),
                destination = Predictions,
            )
            // App lock is about which apps the drawer shows and guards, so it now
            // lives in the Apps module instead of the More page.
            NavigationActionPreference(
                label = stringResource(R.string.app_lock_title),
                subtitle = stringResource(R.string.app_lock_summary),
                destination = LockedApps,
            )
            AppDrawerHapticFeedbackPreference()
        }

        PreferenceGroup(
            heading = stringResource(R.string.style),
            collapsible = true,
            summary = stringResource(R.string.drawer_style_help),
            stateKey = "drawer_style",
            initiallyExpanded = false,
        ) {
            ColorPreference(preference = prefs2.appDrawerBackgroundColor)
            SliderPreference(
                label = stringResource(id = R.string.background_opacity),
                adapter = prefs.drawerOpacity.getAdapter(),
                step = 0.1f,
                valueRange = 0F..1F,
                showAsPercentage = true,
            )
            if (advancedMode) {
                ColorPreference(preference = prefs2.workProfileTabBackgroundColor)
                SwitchPreference(
                    label = stringResource(id = R.string.work_profile_tab_container_background_label),
                    description = stringResource(id = R.string.work_profile_tab_background_help),
                    adapter = prefs2.workProfileTabContainerBackground.getAdapter(),
                )
            }
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_search_bar_background),
                adapter = prefs2.appDrawerSearchBarBackground.getAdapter(),
            )
        }

        PreferenceGroup(
            heading = stringResource(id = R.string.drawer_grid_icons_heading),
            collapsible = true,
            summary = stringResource(id = R.string.drawer_grid_icons_help),
            stateKey = "drawer_grid_icons",
            initiallyExpanded = false,
        ) {
            val drawerColumnsAdapter = prefs2.drawerColumns.getAdapter()
            val drawerColumnsUnfoldedAdapter = prefs2.drawerColumnsUnfolded.getAdapter()
            if (isFoldable) {
                SliderPreference(
                    label = stringResource(id = R.string.state_folded, stringResource(id = R.string.app_drawer_columns)),
                    adapter = drawerColumnsAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
                SliderPreference(
                    label = stringResource(id = R.string.state_unfolded, stringResource(id = R.string.app_drawer_columns)),
                    adapter = drawerColumnsUnfoldedAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
                ExpandAndShrink(
                    visible = drawerColumnsAdapter.state.value > drawerColumnsUnfoldedAdapter.state.value,
                ) {
                    WarningPreference(
                        text = stringResource(id = R.string.foldable_columns_error),
                    )
                }
            } else {
                SliderPreference(
                    label = stringResource(id = R.string.app_drawer_columns),
                    adapter = drawerColumnsAdapter,
                    step = 1,
                    valueRange = 3..10,
                )
            }
            SliderPreference(
                adapter = prefs2.drawerCellHeightFactor.getAdapter(),
                label = stringResource(id = R.string.row_height_label),
                valueRange = 0.3F..1.5F,
                step = 0.1F,
                showAsPercentage = true,
            )
            SliderPreference(
                adapter = prefs2.drawerLeftRightMarginFactor.getAdapter(),
                label = stringResource(id = R.string.app_drawer_indent_label),
                valueRange = 0.0F..1.5F,
                step = 0.05F,
                showAsPercentage = true,
            )
            SliderPreference(
                adapter = prefs2.drawerPaddingTopFactor.getAdapter(),
                label = stringResource(id = R.string.top_padding_label),
                valueRange = 1.0F..2.0F,
                step = 0.05F,
                showAsPercentage = true,
            )
            if (advancedMode) {
                ListPreference(
                    adapter = prefs2.drawerLayoutStyle.getAdapter(),
                    entries = listOf(
                        ListPreferenceEntry("vertical") { stringResource(R.string.drawer_layout_vertical) },
                        ListPreferenceEntry("horizontal") { stringResource(R.string.drawer_layout_horizontal) },
                    ),
                    label = stringResource(R.string.drawer_layout_style_label),
                    description = stringResource(R.string.drawer_layout_style_help),
                )
                ListPreference(
                    adapter = prefs2.drawerSortOrder.getAdapter(),
                    entries = listOf(
                        ListPreferenceEntry("alphabetical") { stringResource(R.string.drawer_sort_alphabetical) },
                        ListPreferenceEntry("most_used") { stringResource(R.string.drawer_sort_most_used) },
                        ListPreferenceEntry("recent_installed") { stringResource(R.string.drawer_sort_recent) },
                    ),
                    label = stringResource(R.string.drawer_sort_label),
                    description = stringResource(R.string.drawer_sort_help),
                )
            }

            val showDrawerLabels = prefs2.showIconLabelsInDrawer.getAdapter()
            SliderPreference(
                label = stringResource(id = R.string.icon_sizes),
                adapter = prefs2.drawerIconSizeFactor.getAdapter(),
                step = 0.1f,
                valueRange = 0.5F..1.5F,
                showAsPercentage = true,
            )
            SwitchPreference(
                adapter = showDrawerLabels,
                label = stringResource(id = R.string.show_labels),
            )
            ExpandAndShrink(visible = showDrawerLabels.state.value) {
                SliderPreference(
                    label = stringResource(id = R.string.label_size),
                    adapter = prefs2.drawerIconLabelSizeFactor.getAdapter(),
                    step = 0.1F,
                    valueRange = 0.5F..1.5F,
                    showAsPercentage = true,
                )
            }
            ExpandAndShrink(visible = showDrawerLabels.state.value) {
                SwitchPreference(
                    adapter = prefs2.twoLineAllApps.getAdapter(),
                    label = stringResource(R.string.twoline_label),
                    description = stringResource(R.string.two_line_names_help),
                )
            }
            if (advancedMode) {
                SwitchPreference(
                    label = stringResource(id = R.string.pref_all_apps_remember_position_title),
                    description = stringResource(id = R.string.scroll_memory_help),
                    adapter = prefs2.rememberPosition.getAdapter(),
                )
                SwitchPreference(
                    label = stringResource(id = R.string.pref_all_apps_show_scrollbar_title),
                    description = stringResource(id = R.string.scrollbar_help),
                    adapter = prefs2.showScrollbar.getAdapter(),
                )
            }
        }
    }
}

@Composable
private fun DrawerLayoutPreference(
    drawerListAdapter: PreferenceAdapter<Boolean>,
    description: String?,
) {
    SwitchPreferenceWithPreview(
        label = stringResource(id = R.string.layout),
        description = description,
        checked = !drawerListAdapter.state.value,
        onCheckedChange = { drawerListAdapter.onChange(!it) },
        disabledLabel = stringResource(id = R.string.feed_default),
        disabledContent = {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .fillMaxWidth(0.8f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(16.dp),
                    ),
            )

            Column(modifier = Modifier, horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    modifier = Modifier,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    CircleShape,
                                ),
                        )
                    }
                }
            }
        },
        enabledLabel = stringResource(id = R.string.caddy),
        enabledContent = {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .fillMaxWidth(0.8f)
                    .background(
                        MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(16.dp),
                    ),
            )
            Row(modifier = Modifier, horizontalArrangement = Arrangement.SpaceBetween) {
                repeat(2) {
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier) {
                        repeat(2) {
                            Row(
                                modifier = Modifier,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                repeat(2) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                CircleShape,
                                            ),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
            }
        },
    )
}
