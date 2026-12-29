/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.destinations


import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.LocalTutorialController
import com.unbolt.home.ui.preferences.components.AnnouncementPreference
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.UnboltCard
import com.unbolt.home.ui.preferences.components.layout.UnboltSearchField
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.preferences.components.search.SearchProviderId
import com.unbolt.home.ui.preferences.data.liveinfo.SyncLiveInformation
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.preferences.data.liveinfo.liveInformationManager
import com.unbolt.home.ui.preferences.navigation.About
import com.unbolt.home.ui.preferences.navigation.AboutLicenses
import com.unbolt.home.ui.preferences.navigation.AppDrawer
import com.unbolt.home.ui.preferences.navigation.AppDrawerFolder
import com.unbolt.home.ui.preferences.navigation.AppDrawerHiddenApps
import com.unbolt.home.ui.preferences.navigation.BackupAndRestore
import com.unbolt.home.ui.preferences.navigation.CreateBackup
import com.unbolt.home.ui.preferences.navigation.DebugMenu
import com.unbolt.home.ui.preferences.navigation.DismissedPredictionApps
import com.unbolt.home.ui.preferences.navigation.Dock
import com.unbolt.home.ui.preferences.navigation.ExperimentalFeatures
import com.unbolt.home.ui.preferences.navigation.FeatureFlags
import com.unbolt.home.ui.preferences.navigation.Folders
import com.unbolt.home.ui.preferences.navigation.General
import com.unbolt.home.ui.preferences.navigation.GeneralAdvancedIcons
import com.unbolt.home.ui.preferences.navigation.GeneralCustomIconShapeCreator
import com.unbolt.home.ui.preferences.navigation.GeneralFontSelection
import com.unbolt.home.ui.preferences.navigation.GeneralIconPack
import com.unbolt.home.ui.preferences.navigation.GeneralIconShape
import com.unbolt.home.ui.preferences.navigation.GeneralThemedIcons
import com.unbolt.home.ui.preferences.navigation.Gestures
import com.unbolt.home.ui.preferences.navigation.HomeScreen
import com.unbolt.home.ui.preferences.navigation.HomeScreenGrid
import com.unbolt.home.ui.preferences.navigation.HomeScreenPopupEditor
import com.unbolt.home.ui.preferences.navigation.Predictions
import com.unbolt.home.ui.preferences.navigation.PreferenceRoute
import com.unbolt.home.ui.preferences.navigation.Quickstep
import com.unbolt.home.ui.preferences.navigation.Search
import com.unbolt.home.ui.preferences.navigation.SearchProviderPreference
import com.unbolt.home.ui.preferences.navigation.Smartspace
import com.unbolt.home.ui.preferences.navigation.Widgets
import com.unbolt.home.launcher.BuildConfig
import com.unbolt.home.launcher.R
import com.patrykmichalik.opto.core.setBlocking

private data class SettingsSearchEntry(
    val title: String,
    val description: String,
    val section: String,
    val keywords: String,
    val route: PreferenceRoute,
)

@Composable
fun AdvancedPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs2 = preferenceManager2()
    val navController = LocalNavController.current
    val tutorialController = LocalTutorialController.current
    val enableDebug = com.unbolt.home.preferences.preferenceManager().enableDebugMenu.getAdapter().state.value
    val liveInfoManager = liveInformationManager()
    var query by rememberSaveable { mutableStateOf("") }
    SyncLiveInformation()
    val normalizedQuery = query.trim()
    // Only build the search index once something is typed: it is ~40 rows,
    // each doing several string-resource lookups, and the page never shows it
    // while the field is empty.
    val entries = if (normalizedQuery.isEmpty()) emptyList() else settingsSearchEntries()
    val results = remember(normalizedQuery, entries) {
        if (normalizedQuery.isEmpty()) {
            emptyList()
        } else {
            entries.filter { entry ->
                listOf(entry.title, entry.description, entry.section, entry.keywords)
                    .any { it.contains(normalizedQuery, ignoreCase = true) }
            }
        }
    }

    PreferenceLayout(
        // The dock calls this tab "More": it is the page that is not a tweak —
        // about, help, credits and the reply button. Every setting it used to
        // hold now lives in the dashboard module that owns it, so nothing is
        // reachable twice.
        label = stringResource(id = R.string.dashboard_more_label),
        subtitle = "",
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp)) {
            // One haptics card, identical in every app (HapticsCard.kt).
            com.unbolt.home.ui.preferences.components.layout.HapticsCard()
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))
            UnboltSearchField(
                value = query,
                onValueChange = { query = it },
                placeholder = stringResource(id = R.string.settings_search_hint),
                contentDescription = stringResource(id = R.string.settings_search_label),
            )
        }

        if (normalizedQuery.isNotEmpty()) {
            if (results.isEmpty()) {
                PreferenceGroup {
                    Text(
                        text = stringResource(id = R.string.settings_search_no_results, normalizedQuery),
                        style = com.unbolt.home.ui.theme.UnboltTheme.type.body,
                        color = com.unbolt.home.ui.theme.UnboltTheme.colors().dim,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else {
                results.forEach { entry ->
                    UnboltCard(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        onClick = { navController.navigate(entry.route) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        UnboltSectionLabel(text = entry.section, accent = true)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = entry.title,
                            style = com.unbolt.home.ui.theme.UnboltTheme.type.section,
                            color = com.unbolt.home.ui.theme.UnboltTheme.colors().text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = entry.description,
                            style = com.unbolt.home.ui.theme.UnboltTheme.type.small,
                            color = com.unbolt.home.ui.theme.UnboltTheme.colors().dim,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        } else {
            AnnouncementPreference()

            // This phone: the same label/value rows PolyQon's More page uses,
            // so the two apps read as one family.
            com.unbolt.home.ui.preferences.components.layout.PolyqonCard("This phone") {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                InfoRow("Unbolt Home", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                InfoRow("Android", "${android.os.Build.VERSION.RELEASE} · SDK ${android.os.Build.VERSION.SDK_INT}")
                InfoRow("Device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                InfoRow("Firmware", android.os.Build.DISPLAY)
            }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))

            com.unbolt.home.ui.preferences.components.layout.PolyqonCard("About") {
            NavigationActionPreference(
                label = stringResource(id = R.string.dashboard_about_label),
                subtitle = stringResource(id = R.string.about_help),
                destination = About,
            )
            NavigationActionPreference(
                label = "Credits",
                subtitle = "What we built, and the foundations under it.",
                destination = com.unbolt.home.ui.preferences.navigation.Credits,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.licences_label),
                subtitle = stringResource(id = R.string.licences_help),
                destination = AboutLicenses,
            )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))

            com.unbolt.home.ui.preferences.components.layout.PolyqonCard("Help") {
            ClickablePreference(
                label = stringResource(id = R.string.tutorial_replay),
                subtitle = stringResource(id = R.string.tutorial_replay_help),
                onClick = { tutorialController?.show() },
            )
            ClickablePreference(
                label = stringResource(id = R.string.tutorial_reset),
                subtitle = stringResource(id = R.string.tutorial_reset_help),
                onClick = {
                    prefs2.tutorialSeen.setBlocking(false)
                    Toast.makeText(
                        context,
                        R.string.tutorial_reset_done,
                        Toast.LENGTH_SHORT,
                    ).show()
                },
            )
            // The reply button: an email with the build and device already in
            // the subject, so a report arrives usable without a back-and-forth.
            ClickablePreference(
                label = "Reply to the team",
                subtitle = "Opens an email pre-filled with this build and your phone.",
                onClick = {
                    val subject = "Unbolt Home ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
                    val body = "\n\n---\nBuild: ${BuildConfig.VERSION_NAME}\n" +
                        "Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n" +
                        "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})\n" +
                        "Firmware: ${android.os.Build.DISPLAY}"
                    try {
                        val mail = android.content.Intent(android.content.Intent.ACTION_SENDTO).apply {
                            data = android.net.Uri.parse("mailto:dev@getyahrootback.com")
                            putExtra(android.content.Intent.EXTRA_SUBJECT, subject)
                            putExtra(android.content.Intent.EXTRA_TEXT, body)
                        }
                        context.startActivity(mail)
                    } catch (t: Throwable) {
                        Toast.makeText(context, "No email app found.", Toast.LENGTH_SHORT).show()
                    }
                },
            )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))

            com.unbolt.home.ui.preferences.components.layout.PolyqonCard("Updates") {
            NavigationActionPreference(
                label = stringResource(id = R.string.updates_and_messages_label),
                subtitle = stringResource(id = R.string.updates_help),
                destination = About,
            )
            if (BuildConfig.APPLICATION_ID.contains("nightly")) {
                SwitchPreference(
                    adapter = prefs2.autoUpdaterNightly.getAdapter(),
                    label = stringResource(id = R.string.auto_updater_label),
                    description = stringResource(id = R.string.auto_updater_description),
                )
            }
            SwitchPreference(
                adapter = liveInfoManager.enabled.getAdapter(),
                label = stringResource(id = R.string.release_messages_label),
                description = stringResource(id = R.string.release_messages_description),
            )
            }
            androidx.compose.foundation.layout.Spacer(Modifier.height(8.dp))

            if (enableDebug) {
                PreferenceGroup(
                    showActions = false,
                    heading = "DEVELOPER",
                    summary = "Build tools and flags.",
                    stateKey = "more_developer",
                    initiallyExpanded = false,
                ) {
                    NavigationActionPreference(
                        label = stringResource(id = R.string.developer_label),
                        subtitle = stringResource(id = R.string.developer_help),
                        destination = DebugMenu,
                    )
                    NavigationActionPreference(
                        label = stringResource(id = R.string.feature_flags_label),
                        subtitle = stringResource(id = R.string.feature_flags_help),
                        destination = FeatureFlags,
                    )
                }
            }
            // Credits live at the bottom of More, the same as PolyQon's page: what we
            // built leads, the foundations follow with their licences.
            PreferenceGroup(
                showActions = false,
                heading = "CREDITS",
                summary = "What we built, and the foundations it stands on.",
                stateKey = "more_credits",
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    OUR_WORK.forEach { work ->
                        Text(
                            text = work.title,
                            style = UnboltTheme.type.section,
                            color = UnboltTheme.colors().text,
                        )
                        Text(
                            text = work.what,
                            style = UnboltTheme.type.small,
                            color = UnboltTheme.colors().dim,
                            modifier = Modifier.padding(bottom = 12.dp),
                        )
                    }
                    UnboltSectionLabel(text = "BUILT ON")
                    BUILT_ON.forEach { foundation ->
                        Text(
                            text = foundation.name,
                            style = UnboltTheme.type.section,
                            color = UnboltTheme.colors().text,
                            modifier = Modifier.padding(top = 10.dp),
                        )
                        Text(
                            text = foundation.what,
                            style = UnboltTheme.type.small,
                            color = UnboltTheme.colors().dim,
                        )
                        Text(
                            text = foundation.licence,
                            style = UnboltTheme.type.monoMicro,
                            color = UnboltTheme.colors().cyan,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                    Text(
                        text = "Unbolt Home is GPL-3.0-or-later; the launcher core stays " +
                            "Apache-2.0. Full texts under More \u2192 Licences.",
                        style = UnboltTheme.type.small,
                        color = UnboltTheme.colors().dim,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                    Text(
                        text = TM_TRADEMARKS,
                        style = UnboltTheme.type.monoMicro,
                        color = UnboltTheme.colors().gold,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }

            // The NavHost already reserves the floating dock's height; a second
            // 96 dp spacer here pushed the last card half a screen off the R1.
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun settingsSearchEntries(): List<SettingsSearchEntry> {
    val home = stringResource(id = R.string.dashboard_home_label)
    val style = stringResource(id = R.string.dashboard_style_label)
    val apps = stringResource(id = R.string.dashboard_drawer_label)
    val gestures = stringResource(id = R.string.dashboard_gestures_label)
    val advanced = stringResource(id = R.string.advanced_label)
    val debugEnabled = com.unbolt.home.preferences.preferenceManager().enableDebugMenu.getAdapter().state.value
    val entries = mutableListOf(
        SettingsSearchEntry(
            title = stringResource(id = R.string.home_screen_grid),
            description = stringResource(id = R.string.home_screen_grid_help),
            section = home,
            keywords = "columns rows grid layout",
            route = HomeScreenGrid,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.dock_label),
            description = stringResource(id = R.string.dock_help),
            section = home,
            keywords = "hotseat icons bottom bar",
            route = Dock,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.folders_label),
            description = stringResource(id = R.string.folders_help),
            section = home,
            keywords = "folder icons",
            route = Folders,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.smartspace_widget),
            description = stringResource(id = R.string.at_a_glance_help),
            section = home,
            keywords = "at a glance weather calendar date",
            route = Smartspace,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.widgets_label),
            description = stringResource(id = R.string.widgets_help),
            section = home,
            keywords = "widget overlap resize rounded padding",
            route = Widgets,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.quickstep_label),
            description = stringResource(id = R.string.app_switcher_help),
            section = home,
            keywords = "recents app switcher taskbar quickstep",
            route = Quickstep,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.popup_menu),
            description = stringResource(id = R.string.popup_menu_help),
            section = home,
            keywords = "long press menu popup",
            route = HomeScreenPopupEditor,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.dashboard_backup_label),
            description = stringResource(id = R.string.backup_restore_help),
            section = home,
            keywords = "backup restore nova export import",
            route = BackupAndRestore,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.spaces_heading),
            description = stringResource(id = R.string.spaces_help),
            section = home,
            keywords = "layout preset work evening minimal",
            route = HomeScreen,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.app_pair_settings),
            description = stringResource(id = R.string.app_pair_settings_desc),
            section = home,
            keywords = "app pair split screen two apps shortcut",
            route = HomeScreen,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.screens_heading),
            description = stringResource(id = R.string.screens_help),
            section = home,
            keywords = "fold foldable cover inner display grid dock drawer",
            route = HomeScreen,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.theme_label),
            description = stringResource(id = R.string.theme_help),
            section = style,
            keywords = "light dark system wallpaper",
            route = General,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.icon_pack),
            description = stringResource(id = R.string.icon_pack_help),
            section = style,
            keywords = "icons pack adaptive",
            route = GeneralIconPack,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.themed_icon_title),
            description = stringResource(id = R.string.theme_icons_help),
            section = style,
            keywords = "themed icons monochrome drawer",
            route = GeneralThemedIcons,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.icon_shape_label),
            description = stringResource(id = R.string.icon_shape_help),
            section = style,
            keywords = "shape round square squircle",
            route = GeneralIconShape(),
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.advanced_icon_settings_title),
            description = stringResource(id = R.string.icon_troubleshooting_help),
            section = style,
            keywords = "icons reload shadow adaptive troubleshooting",
            route = GeneralAdvancedIcons,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.color_style_label),
            description = stringResource(id = R.string.colour_mapping_help),
            section = style,
            keywords = "colour mapping palette tonal vibrant",
            route = General,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.font_label),
            description = stringResource(id = R.string.fonts_help),
            section = style,
            keywords = "fonts typeface labels headings body",
            route = General,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.font_app_labels),
            description = stringResource(id = R.string.font_app_labels_help),
            section = style,
            keywords = "font app labels",
            route = GeneralFontSelection("pref_workspaceFont"),
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.notification_colours_label),
            description = stringResource(id = R.string.notification_colours_help),
            section = style,
            keywords = "notification dots badges colours",
            route = General,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.dashboard_drawer_label),
            description = stringResource(id = R.string.drawer_layout_help),
            section = apps,
            keywords = "drawer list tabs alphabetical categories",
            route = AppDrawer,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.hidden_apps_label),
            description = stringResource(id = R.string.hidden_apps_help),
            section = apps,
            keywords = "hidden apps hide drawer search",
            route = AppDrawerHiddenApps,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.search_bar_settings),
            description = stringResource(id = R.string.search_bar_help),
            section = apps,
            keywords = "search bar drawer dock bottom",
            route = Search(SearchRoute.DRAWER_SEARCH),
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.suggestion_pref_screen_title),
            description = stringResource(id = R.string.app_suggestions_help),
            section = apps,
            keywords = "suggestions predictions recent apps",
            route = Predictions,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.app_drawer_folder),
            description = stringResource(id = R.string.drawer_folders_help),
            section = apps,
            keywords = "drawer folders tabs",
            route = AppDrawerFolder,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.twoline_label),
            description = stringResource(id = R.string.two_line_names_help),
            section = apps,
            keywords = "two line app names labels",
            route = AppDrawer,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.scroll_options_label),
            description = stringResource(id = R.string.scroll_options_help),
            section = apps,
            keywords = "remember position scrollbar",
            route = AppDrawer,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.work_profile_tab_container_background_label),
            description = stringResource(id = R.string.work_profile_tab_background_help),
            section = apps,
            keywords = "work profile tab background",
            route = AppDrawer,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.gesture_double_tap),
            description = stringResource(id = R.string.double_tap_help),
            section = gestures,
            keywords = "double tap sleep lock",
            route = Gestures,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.gesture_swipe_actions_label),
            description = stringResource(id = R.string.gesture_swipe_actions_help),
            section = gestures,
            keywords = "swipe up down two finger",
            route = Gestures,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.sleep_mode_label),
            description = stringResource(id = R.string.screen_off_method_help),
            section = gestures,
            keywords = "screen off double tap sleep root accessibility",
            route = Gestures,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.quickstep_label),
            description = stringResource(id = R.string.app_switcher_help),
            section = gestures,
            keywords = "recents app switcher taskbar",
            route = Quickstep,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.search_provider),
            description = stringResource(id = R.string.search_provider_help),
            section = apps,
            keywords = "search provider web app search",
            route = SearchProviderPreference(SearchProviderId.entries.first()),
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.dismissed_prediction_apps_label),
            description = stringResource(id = R.string.dismissed_prediction_apps_help),
            section = apps,
            keywords = "dismissed suggestions predictions",
            route = DismissedPredictionApps,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.custom_icon_shape),
            description = stringResource(id = R.string.custom_icon_shape_help),
            section = style,
            keywords = "custom icon shape corners",
            route = GeneralCustomIconShapeCreator(ShapeRoute.APP_SHAPE),
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.create_backup),
            description = stringResource(id = R.string.create_backup_description),
            section = home,
            keywords = "backup export save",
            route = CreateBackup,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.experimental_features_label),
            description = stringResource(id = R.string.experimental_features_help),
            section = advanced,
            keywords = "experimental blur deck font grid",
            route = ExperimentalFeatures,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.dashboard_about_label),
            description = stringResource(id = R.string.about_help),
            section = advanced,
            keywords = "version source update about",
            route = About,
        ),
        SettingsSearchEntry(
            title = stringResource(id = R.string.licences_label),
            description = stringResource(id = R.string.licences_help),
            section = advanced,
            keywords = "licences licenses open source",
            route = AboutLicenses,
        ),
    )
    if (debugEnabled) {
        entries.add(
            SettingsSearchEntry(
                title = stringResource(id = R.string.developer_label),
                description = stringResource(id = R.string.developer_help),
                section = advanced,
                keywords = "debug developer internal",
                route = DebugMenu,
            ),
        )
        entries.add(
            SettingsSearchEntry(
                title = stringResource(id = R.string.feature_flags_label),
                description = stringResource(id = R.string.feature_flags_help),
                section = advanced,
                keywords = "feature flags debug",
                route = FeatureFlags,
            ),
        )
    }
    return entries
}

/** One label/value line, the same shape PolyQon's More page uses. */
@Composable
private fun InfoRow(label: String, value: String) {
    val colors = UnboltTheme.colors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = label, style = UnboltTheme.type.small, color = colors.dim)
        Text(text = value, style = UnboltTheme.type.small, color = colors.text)
    }
}
