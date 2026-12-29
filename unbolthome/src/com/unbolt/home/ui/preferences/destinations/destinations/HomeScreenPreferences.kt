/*
 * Copyright 2022, Lawnchair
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

import android.content.Context
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.unbolt.home.UnboltHomeApp
import com.unbolt.home.data.iconoverride.IconOverrideRepository
import com.unbolt.home.nexuslauncher.OverlayCallbackImpl
import com.unbolt.home.polyqon.HomeScreenSafetyBackup
import com.unbolt.home.polyqon.OneUiPreset
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.theme.color.ColorMode
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.components.FeedPreference
import com.unbolt.home.ui.preferences.components.HomeLayoutSettings
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.OverlayHandlerPreference
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.SliderPreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.LocalSnackbarHostState
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.isAdvancedSettingsMode
import com.unbolt.home.ui.preferences.navigation.Dock
import com.unbolt.home.ui.preferences.navigation.Folders
import com.unbolt.home.ui.preferences.navigation.HomeScreenGrid
import com.unbolt.home.ui.preferences.navigation.Widgets
import com.unbolt.home.util.collectAsStateBlocking
import com.unbolt.home.util.restartLauncher
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.LauncherSettings
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Utilities
import com.unbolt.home.launcher.celllayout.CellPosMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object HomeScreenRoutes {
    const val GRID = "grid"
    const val POPUP_EDITOR = "popup_editor"
}

@Composable
fun HomeScreenPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = LocalSnackbarHostState.current
    val undoLabel = stringResource(R.string.undo)
    val undoDoneMessage = stringResource(R.string.home_screen_undo_done)
    val undoFailedMessage = stringResource(R.string.home_screen_undo_failed)
    val clearBackupFailedMessage = stringResource(R.string.home_screen_clear_backup_failed)
    val clearedUndoMessage = stringResource(R.string.home_screen_cleared_undo)
    val presetAppliedMessage = stringResource(R.string.one_ui_preset_applied_undo)
    val presetFailedMessage = stringResource(R.string.one_ui_preset_failed)
    val presetUndoneMessage = stringResource(R.string.one_ui_preset_undo_done)
    val presetUndoFailedMessage = stringResource(R.string.one_ui_preset_undo_failed)
    var refresh by remember { mutableIntStateOf(0) }
    val canUndoPreset = remember(refresh) { OneUiPreset.hasUndo(context) }
    val canUndoClear = remember(refresh) { HomeScreenSafetyBackup.hasBackup(context) }
    val advancedMode = isAdvancedSettingsMode()

    fun showUndoMessage(message: String, onUndo: () -> Unit) {
        scope.launch {
            val result = snackbar?.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) onUndo()
        }
    }

    fun restoreClearBackup() {
        scope.launch {
            val restored = HomeScreenSafetyBackup.restore(context)
            refresh++
            if (restored) {
                snackbar?.showSnackbar(undoDoneMessage)
                restartLauncher(context)
            } else {
                snackbar?.showSnackbar(undoFailedMessage)
            }
        }
    }
    PreferenceLayout(
        label = stringResource(id = R.string.home_screen_label),
        subtitle = stringResource(id = R.string.subtitle_home_screen),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        val lockHomeScreenAdapter = prefs2.lockHomeScreen.getAdapter()
        val showDeckLayout = prefs2.showDeckLayout.getAdapter().state.value

        if (advancedMode && showDeckLayout) {
            HomeLayoutSettings()
        }

        /*
         * Simple mode shows four groups only — layout, dock, wallpaper, icons — in that
         * order. Everything else (screens, presets, animation, app pairs, spaces, feed,
         * status bar, popup menu, general) lives behind the Advanced gate.
         */
        val columns by prefs.workspaceColumns.getAdapter()
        val rows by prefs.workspaceRows.getAdapter()
        PreferenceGroup(
            heading = stringResource(id = R.string.layout),
            collapsible = true,
            summary = stringResource(id = R.string.home_layout_help),
            stateKey = "home_layout",
            initiallyExpanded = false,
        ) {
            NavigationActionPreference(
                label = stringResource(id = R.string.home_screen_grid),
                destination = HomeScreenGrid,
                subtitle = stringResource(id = R.string.x_by_y, columns, rows),
            )
            SliderPreference(
                label = stringResource(id = R.string.horizontal_padding_label),
                adapter = prefs2.workspacePaddingHorizontalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
            )
            SliderPreference(
                label = stringResource(id = R.string.vertical_padding_label),
                adapter = prefs2.workspacePaddingVerticalFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0F..2F,
                showAsPercentage = true,
            )
            SwitchPreference(
                adapter = lockHomeScreenAdapter,
                label = stringResource(id = R.string.home_screen_lock),
                description = stringResource(id = R.string.home_screen_lock_description),
            )
        }
        // Dock, Folders, Info strip and Backup have their own module cards on the
        // dashboard, so they are not repeated here. Widgets belong to the home
        // screen and have no module of their own.
        PreferenceGroup(
            heading = "WIDGETS",
            collapsible = true,
            stateKey = "home_widgets",
            initiallyExpanded = false,
        ) {
            NavigationActionPreference(
                label = stringResource(R.string.widgets_label),
                subtitle = stringResource(R.string.widgets_help),
                destination = Widgets,
            )
        }
        PreferenceGroup(
            heading = stringResource(id = R.string.wallpaper),
            collapsible = true,
            summary = stringResource(id = R.string.wallpaper_help),
            stateKey = "wallpaper",
            initiallyExpanded = false,
        ) {
            SwitchPreference(
                prefs.wallpaperScrolling.getAdapter(),
                label = stringResource(id = R.string.wallpaper_scrolling_label),
                description = stringResource(id = R.string.wallpaper_scrolling_help),
            )
            ExpandAndShrink(visible = Utilities.ATLEAST_R) {
                SwitchPreference(
                    prefs2.wallpaperDepthEffect.getAdapter(),
                    label = stringResource(id = R.string.wallpaper_depth_effect_label),
                    description = stringResource(id = R.string.wallpaper_depth_effect_description),
                )
            }
            SliderPreference(
                label = stringResource(id = R.string.wallpaper_dim_label),
                adapter = prefs2.wallpaperDimAmount.getAdapter(),
                step = 0.05F,
                valueRange = 0F..1F,
                showAsPercentage = true,
            )
        }
        val homeScreenLabelsAdapter = prefs2.showIconLabelsOnHomeScreen.getAdapter()
        PreferenceGroup(
            heading = stringResource(id = R.string.icons),
            collapsible = true,
            summary = stringResource(id = R.string.home_icons_help),
            stateKey = "home_icons",
            initiallyExpanded = false,
        ) {
            SliderPreference(
                label = stringResource(id = R.string.icon_sizes),
                adapter = prefs2.homeIconSizeFactor.getAdapter(),
                step = 0.1f,
                valueRange = 0.5F..1.5F,
                showAsPercentage = true,
            )
            SwitchPreference(
                adapter = homeScreenLabelsAdapter,
                label = stringResource(id = R.string.show_labels),
            )
            ExpandAndShrink(visible = homeScreenLabelsAdapter.state.value) {
                SliderPreference(
                    label = stringResource(id = R.string.label_size),
                    adapter = prefs2.homeIconLabelSizeFactor.getAdapter(),
                    step = 0.1f,
                    valueRange = 0.5F..1.5F,
                    showAsPercentage = true,
                )
            }
        }

        if (advancedMode) {
            PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
                val addIconToHomeAdapter = prefs.addIconToHome.getAdapter()
                val isDeckLayoutAdapter = prefs2.deckLayout.getAdapter()
                ExpandAndShrink(visible = !isDeckLayoutAdapter.state.value) {
                    SwitchPreference(
                        checked = (!lockHomeScreenAdapter.state.value && addIconToHomeAdapter.state.value) || isDeckLayoutAdapter.state.value,
                        onCheckedChange = addIconToHomeAdapter::onChange,
                        label = stringResource(id = R.string.auto_add_shortcuts_label),
                        description = if (lockHomeScreenAdapter.state.value) {
                            stringResource(id = R.string.home_screen_locked)
                        } else {
                            stringResource(id = R.string.auto_add_shortcuts_help)
                        },
                        enabled = lockHomeScreenAdapter.state.value.not(),
                    )
                }
                // Double tap is a gesture, and the Gestures module owns it.
                SwitchPreference(
                    prefs.infiniteScrolling.getAdapter(),
                    label = stringResource(id = R.string.infinite_scrolling_label),
                    description = stringResource(id = R.string.infinite_scrolling_description),
                )
            }
            PreferenceGroup(
                heading = stringResource(id = R.string.home_screen_actions),
                collapsible = true,
                summary = stringResource(id = R.string.home_screen_actions_help),
                stateKey = "home_actions",
                initiallyExpanded = false,
            ) {
                ClickablePreference(
                    label = stringResource(id = R.string.remove_all_views_from_home_screen),
                    confirmationText = stringResource(id = R.string.remove_all_views_from_home_screen_desc),
                    onClick = {
                        scope.launch {
                            val backedUp = withContext(Dispatchers.IO) {
                                HomeScreenSafetyBackup.create(context)
                            }
                            if (!backedUp) {
                                snackbar?.showSnackbar(clearBackupFailedMessage)
                                return@launch
                            }
                            refresh++
                            val cleared = clearAllViewsFromHomeScreen(
                                context,
                                LauncherSettings.Favorites.CONTAINER_DESKTOP,
                            )
                            if (cleared) {
                                showUndoMessage(clearedUndoMessage) { restoreClearBackup() }
                            } else {
                                snackbar?.showSnackbar(undoFailedMessage)
                            }
                        }
                    },
                )
                if (canUndoClear) {
                    ClickablePreference(
                        label = stringResource(id = R.string.home_screen_undo),
                        subtitle = stringResource(id = R.string.home_screen_undo_help),
                        confirmationText = stringResource(id = R.string.home_screen_undo_help),
                        onClick = { restoreClearBackup() },
                    )
                }
            }
            val feedAvailable = OverlayCallbackImpl.minusOneAvailable(LocalContext.current)
            val enableFeedAdapter = prefs2.enableFeed.getAdapter()
            PreferenceGroup(
                heading = stringResource(id = R.string.minus_one),
                collapsible = true,
                summary = stringResource(id = R.string.leftmost_feed_help),
                stateKey = "leftmost_feed",
                initiallyExpanded = false,
            ) {
                SwitchPreference(
                    adapter = enableFeedAdapter,
                    label = stringResource(id = R.string.minus_one_enable),
                    description = if (feedAvailable) null else stringResource(id = R.string.minus_one_unavailable),
                    enabled = feedAvailable,
                )
                ExpandAndShrink(visible = feedAvailable && enableFeedAdapter.state.value) {
                    FeedPreference()
                }
            }
            PreferenceGroup(
                heading = stringResource(R.string.style),
                collapsible = true,
                summary = stringResource(R.string.home_style_help),
                stateKey = "home_style",
                initiallyExpanded = false,
            ) {
                HomeScreenTextColorPreference()
                OverlayHandlerPreference(
                    adapter = prefs2.closingAppOverlay.getAdapter(),
                    label = stringResource(id = R.string.app_closing_animation),
                )
            }
            PreferenceGroup(
                heading = stringResource(id = R.string.popup_menu),
                collapsible = true,
                summary = stringResource(id = R.string.popup_menu_help),
                stateKey = "long_press_menu",
                initiallyExpanded = false,
            ) {
                LauncherPopupPreferenceItem()
            }
            val showStatusBarAdapter = prefs2.showStatusBar.getAdapter()
            PreferenceGroup(
                heading = stringResource(id = R.string.status_bar_label),
                collapsible = true,
                summary = stringResource(id = R.string.status_bar_help),
                stateKey = "status_bar",
                initiallyExpanded = false,
            ) {
                SwitchPreference(
                    adapter = showStatusBarAdapter,
                    label = stringResource(id = R.string.show_status_bar),
                )
                ExpandAndShrink(visible = showStatusBarAdapter.state.value) {
                    SwitchPreference(
                        adapter = prefs2.darkStatusBar.getAdapter(),
                        label = stringResource(id = R.string.dark_status_bar_label),
                    )
                }
                ExpandAndShrink(visible = showStatusBarAdapter.state.value && UnboltHomeApp.isRecentsEnabled) {
                    SwitchPreference(
                        adapter = prefs2.statusBarClock.getAdapter(),
                        label = stringResource(id = R.string.status_bar_clock_label),
                        description = stringResource(id = R.string.status_bar_clock_description),
                    )
                }
            }
            val overrideRepo = IconOverrideRepository.INSTANCE.get(LocalContext.current)
            val customIconsCount by remember { overrideRepo.observeCount() }.collectAsStateBlocking()
            if (customIconsCount > 0) {
                PreferenceGroup(
                    heading = "CUSTOM ICONS",
                    collapsible = true,
                    stateKey = "home_custom_icons",
                    initiallyExpanded = false,
                ) {
                    ClickablePreference(
                        label = stringResource(id = R.string.reset_custom_icons),
                        confirmationText = stringResource(id = R.string.reset_custom_icons_confirmation),
                        onClick = { scope.launch { overrideRepo.deleteAll() } },
                    )
                }
            }
            PreferenceGroup(
                heading = "PRESETS",
                collapsible = true,
                stateKey = "home_presets",
                initiallyExpanded = false,
            ) {
                ClickablePreference(
                    label = stringResource(id = R.string.restore_one_ui_preset),
                    subtitle = stringResource(id = R.string.restore_one_ui_preset_description),
                    confirmationText = stringResource(id = R.string.restore_one_ui_preset_confirmation),
                    onClick = {
                        scope.launch {
                            val applied = OneUiPreset.applyNowWithUndo(context)
                            refresh++
                            if (applied) {
                                showUndoMessage(presetAppliedMessage) {
                                    scope.launch {
                                        val undone = OneUiPreset.undo(context)
                                        refresh++
                                        snackbar?.showSnackbar(
                                            if (undone) presetUndoneMessage else presetUndoFailedMessage,
                                        )
                                    }
                                }
                            } else {
                                snackbar?.showSnackbar(presetFailedMessage)
                            }
                        }
                    },
                )
                if (canUndoPreset) {
                    ClickablePreference(
                        label = stringResource(id = R.string.one_ui_preset_undo),
                        subtitle = stringResource(id = R.string.one_ui_preset_undo_help),
                        confirmationText = stringResource(id = R.string.one_ui_preset_undo_help),
                        onClick = {
                            scope.launch {
                                val undone = OneUiPreset.undo(context)
                                refresh++
                                snackbar?.showSnackbar(
                                    if (undone) presetUndoneMessage else presetUndoFailedMessage,
                                )
                            }
                        },
                    )
                }
            }
            ScreensSettingsSection()
            LauncherPresetsSection()
            AnimationPreferencesSection()
            AppPairSettingsSection()
            SpaceSettingsSection()
        }
    }
}

private fun clearAllViewsFromHomeScreen(context: Context, type: Int): Boolean {
    val launcherModel = LauncherAppState.getInstance(context).model
    val modelWriter = launcherModel.getWriter(
        verifyChanges = false,
        cellPosMapper = CellPosMapper.DEFAULT,
        owner = null,
    )
    val isViewsRemoved = modelWriter.clearAllHomeScreenViewsByType(type)
    if (isViewsRemoved) {
        launcherModel.forceReload()
    }
    return isViewsRemoved
}

@Composable
fun HomeScreenTextColorPreference(
    modifier: Modifier = Modifier,
) {
    ListPreference(
        adapter = preferenceManager2().workspaceTextColor.getAdapter(),
        entries = ColorMode.entries(),
        label = stringResource(id = R.string.home_screen_text_color),
        modifier = modifier,
    )
}
