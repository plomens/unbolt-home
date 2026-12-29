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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Switch
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.theme.color.ColorStyle
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.LocalPreferenceInteractor
import com.unbolt.home.ui.preferences.components.FontPreference
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.NotificationDotsPreference
import com.unbolt.home.ui.preferences.components.BadgeStylePreference
import com.unbolt.home.ui.preferences.components.ThemePreference
import com.unbolt.home.ui.preferences.components.colorpreference.ColorContrastWarning
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.controls.WarningPreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.notificationDotsEnabled
import com.unbolt.home.ui.preferences.components.notificationServiceEnabled
import com.unbolt.home.ui.preferences.destinations.icons.ThemedIconsState
import com.unbolt.home.ui.preferences.isAdvancedSettingsMode
import com.unbolt.home.ui.preferences.navigation.GeneralAdvancedIcons
import com.unbolt.home.ui.preferences.navigation.GeneralIconPack
import com.unbolt.home.ui.preferences.navigation.GeneralIconShape
import com.unbolt.home.ui.preferences.navigation.GeneralThemedIcons
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Utilities

@Composable
fun GeneralPreferences(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val iconPacks by LocalPreferenceInteractor.current.iconPacks.collectAsStateWithLifecycle()
    val advancedMode = isAdvancedSettingsMode()
    val themedIconsAdapter = prefs.themedIcons.getAdapter()
    val drawerThemedIconsAdapter = prefs.drawerThemedIcons.getAdapter()
    val iconShapeAdapter = prefs2.iconShape.getAdapter()

    val currentIconPackName = iconPacks
        .find { it.packageName == preferenceManager().iconPackPackage.get() }
        ?.name
    val themedIconsState = ThemedIconsState.getForSettings(
        themedIcons = themedIconsAdapter.state.value,
        drawerThemedIcons = drawerThemedIconsAdapter.state.value,
    )
    val themedIconsSubtitle = stringResource(id = themedIconsState.labelResourceId)
    val iconShapeSubtitle = iconShapeEntries(context)
        .firstOrNull { it.value == iconShapeAdapter.state.value }
        ?.label?.invoke()
        ?: stringResource(id = R.string.custom)

    PreferenceLayout(
        backArrowVisible = !LocalIsExpandedScreen.current,
        label = stringResource(id = R.string.dashboard_style_label),
        subtitle = stringResource(id = R.string.subtitle_general),
        modifier = modifier,
    ) {
        PreferenceGroup(
            modifier = Modifier,
            heading = stringResource(id = R.string.icons),
            collapsible = true,
            summary = stringResource(id = R.string.style_icons_help),
            stateKey = "style_icons",
            initiallyExpanded = false,
        ) {
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_pack),
                destination = GeneralIconPack,
                subtitle = currentIconPackName ?: stringResource(id = R.string.icon_pack_help),
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.themed_icon_title),
                destination = GeneralThemedIcons,
                subtitle = themedIconsSubtitle,
            )
            NavigationActionPreference(
                label = stringResource(id = R.string.icon_shape_label),
                destination = GeneralIconShape(ShapeRoute.APP_SHAPE),
                subtitle = iconShapeSubtitle,
                endWidget = {
                    IconShapePreview(iconShape = iconShapeAdapter.state.value)
                },
            )
            if (advancedMode) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.advanced_icon_settings_title),
                    subtitle = stringResource(id = R.string.icon_troubleshooting_help),
                    destination = GeneralAdvancedIcons,
                )
            }
        }

        val accentColorAdapter = prefs2.accentColor.getAdapter()
        val showColorStyle = !(Utilities.ATLEAST_S && accentColorAdapter.state.value == ColorOption.SystemAccent) ||
            !Utilities.ATLEAST_S

        PreferenceGroup(
            heading = stringResource(id = R.string.colors),
            description = stringResource(id = R.string.colour_help),
            collapsible = true,
            summary = stringResource(id = R.string.colour_help),
            stateKey = "style_colours",
            initiallyExpanded = false,
        ) {
            ThemePreference(description = stringResource(id = R.string.theme_help))
            // The app's own look — preset, radius, accent, motion, density — lives
            // on the Appearance tab now. Keeping a second copy here was the
            // double-settings complaint.
            ColorPreference(preference = prefs2.accentColor)
            if (advancedMode) {
                ExpandAndShrink(visible = showColorStyle) {
                    ColorStylePreference(prefs2.colorStyle.getAdapter())
                }
                // Fonts used to be a fifth section; folding them in keeps the
                // Style screen at four sections and one disclosure level.
                if (prefs2.enableFontSelection.asState().value) {
                    FontPreference(
                        fontPref = prefs.fontWorkspace,
                        label = stringResource(R.string.fontWorkspace),
                    )
                    FontPreference(
                        fontPref = prefs.fontHeading,
                        label = stringResource(R.string.fontHeading),
                    )
                    FontPreference(
                        fontPref = prefs.fontHeadingMedium,
                        label = stringResource(R.string.fontHeadingMedium),
                    )
                    FontPreference(
                        fontPref = prefs.fontBody,
                        label = stringResource(R.string.fontBody),
                    )
                    FontPreference(
                        fontPref = prefs.fontBodyMedium,
                        label = stringResource(R.string.fontBodyMedium),
                    )
                }
            }
        }

        val notificationEnabled by remember { notificationDotsEnabled(context) }.collectAsStateWithLifecycle(initialValue = false)
        val serviceEnabled = notificationServiceEnabled()
        val badgeAppearanceAdapter = prefs2.badgeAppearance.getAdapter()
        // "both" and "count" draw the number, "dot" only draws the dot.
        val showNotificationCount = badgeAppearanceAdapter.state.value != "dot"
        val dotColor = prefs2.notificationDotColor.asState().value
        val dotTextColor = prefs2.notificationDotTextColor.asState().value

        PreferenceGroup(
            heading = stringResource(id = R.string.notification_dots),
            description = stringResource(id = R.string.notification_dots_help),
            collapsible = true,
            summary = stringResource(id = R.string.notification_dots_help),
            stateKey = "notification_dots",
            initiallyExpanded = false,
        ) {
            NotificationDotsPreference(enabled = notificationEnabled, serviceEnabled = serviceEnabled)
            val canDisplayNotificationDot = notificationEnabled && serviceEnabled
            if (advancedMode) {
                ExpandAndShrink(visible = canDisplayNotificationDot) {
                    ColorPreference(preference = prefs2.notificationDotColor)
                }
            }
            ExpandAndShrink(visible = canDisplayNotificationDot) {
                BadgeStylePreference()
            }
            ExpandAndShrink(visible = advancedMode && canDisplayNotificationDot && showNotificationCount) {
                ColorPreference(preference = prefs2.notificationDotTextColor)
            }
            ExpandAndShrink(visible = advancedMode && canDisplayNotificationDot && showNotificationCount) {
                NotificationDotColorContrastWarnings(
                    dotColor = dotColor,
                    dotTextColor = dotTextColor,
                )
            }
        }
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // One haptics card, identical in every app (HapticsCard.kt).
            com.unbolt.home.ui.preferences.components.layout.HapticsCard()
        }
    // Only the suite apps that are actually installed are listed. Printing
    // "Hub —" for a missing one read as "install this to use it":
    // a launcher must never nag about companion apps.
    val suiteLine = remember {
        listOf(
            "Home" to "com.unbolt.home",
            "Hub" to "com.unbolt.hub",
            "PolyQon" to "com.polyqon.app",
            "Manager" to "com.unbolt.manager",
        ).mapNotNull { (label, pkg) ->
            val version = runCatching { context.packageManager.getPackageInfo(pkg, 0).versionName }.getOrNull()
            if (version == null) null else "$label $version"
        }
    }
    if (suiteLine.isNotEmpty()) {
        Text(
            "Installed suite: " + suiteLine.joinToString(" · "),
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
    }
    PreferenceGroup(
            heading = stringResource(id = R.string.home_screen_label),
            collapsible = true,
            summary = stringResource(id = R.string.home_screen_rotation_description),
            stateKey = "style_rotation",
            initiallyExpanded = false,
        ) {
            SwitchPreference(
                adapter = prefs.allowRotation.getAdapter(),
                label = stringResource(id = R.string.home_screen_rotation_label),
                description = stringResource(id = R.string.home_screen_rotation_description),
            )
        }
    }
}

@Composable
private fun ColorStylePreference(
    adapter: PreferenceAdapter<ColorStyle>,
    modifier: Modifier = Modifier,
) {
    val entries = remember {
        ColorStyle.values().map { mode ->
            ListPreferenceEntry(
                value = mode,
                label = { stringResource(id = mode.nameResourceId) },
            )
        }
    }

    ListPreference(
        adapter = adapter,
        entries = entries,
        label = stringResource(id = R.string.color_style_label),
        modifier = modifier,
    )
}

@Composable
private fun NotificationDotColorContrastWarnings(
    dotColor: ColorOption,
    dotTextColor: ColorOption,
    modifier: Modifier = Modifier,
) {
    val dotColorIsDynamic = when (dotColor) {
        is ColorOption.SystemAccent,
        is ColorOption.WallpaperPrimary,
        is ColorOption.Default,
        -> true

        else -> false
    }

    if (dotColorIsDynamic && dotTextColor !is ColorOption.Default) {
        WarningPreference(
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_sometimes),
            modifier = modifier,
        )
    } else {
        ColorContrastWarning(
            foregroundColor = dotTextColor,
            backgroundColor = dotColor,
            text = stringResource(id = R.string.notification_dots_color_contrast_warning_always),
            modifier = modifier,
        )
    }
}
