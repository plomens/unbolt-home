// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.unbolt.home.animations.DeviceCapability
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.ui.preferences.components.controls.SliderPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.launcher.R

@Composable
fun AnimationPreferencesSection(modifier: Modifier = Modifier) {
    val prefs = preferenceManager2()
    val motionPrefs = preferenceManager()
    PreferenceGroup(
        heading = stringResource(R.string.animations_heading),
        description = stringResource(R.string.animations_help),
    ) {
        ListPreference(
            adapter = prefs.motionProfile.getAdapter(),
            entries = listOf(
                ListPreferenceEntry("auto") { stringResource(R.string.motion_profile_auto) },
                ListPreferenceEntry("full") { stringResource(R.string.motion_profile_full) },
                ListPreferenceEntry("balanced") { stringResource(R.string.motion_profile_balanced) },
                ListPreferenceEntry("reduced") { stringResource(R.string.motion_profile_reduced) },
            ),
            label = stringResource(R.string.motion_profile_label),
            description = stringResource(R.string.motion_profile_desc),
        )
        ListPreference(
            adapter = prefs.pageTransitionStyle.getAdapter(),
            entries = listOf(
                ListPreferenceEntry("auto") { stringResource(R.string.motion_auto) },
                ListPreferenceEntry("none") { stringResource(R.string.motion_none) },
                ListPreferenceEntry("fade") { stringResource(R.string.motion_fade) },
                ListPreferenceEntry("stack") { stringResource(R.string.motion_stack) },
                ListPreferenceEntry("zoom") { stringResource(R.string.motion_zoom) },
                ListPreferenceEntry("cube") { stringResource(R.string.motion_cube) },
                ListPreferenceEntry("flip") { stringResource(R.string.motion_flip) },
                ListPreferenceEntry("accordion") { stringResource(R.string.motion_accordion) },
                ListPreferenceEntry("depth") { stringResource(R.string.motion_depth) },
                ListPreferenceEntry("cardstack") { stringResource(R.string.motion_cardstack) },
            ),
            label = stringResource(R.string.page_transition_label),
            description = stringResource(R.string.page_transition_desc),
        )
        ListPreference(
            adapter = prefs.appOpenAnimation.getAdapter(),
            entries = listOf(
                ListPreferenceEntry("auto") { stringResource(R.string.motion_auto) },
                ListPreferenceEntry("system") { stringResource(R.string.motion_system) },
                ListPreferenceEntry("fade") { stringResource(R.string.motion_fade) },
                ListPreferenceEntry("zoom") { stringResource(R.string.motion_zoom) },
                ListPreferenceEntry("slide") { stringResource(R.string.motion_slide) },
                ListPreferenceEntry("none") { stringResource(R.string.motion_none) },
            ),
            label = stringResource(R.string.app_open_animation_label),
            description = stringResource(R.string.app_open_animation_desc),
        )
        ListPreference(
            adapter = prefs.appCloseAnimation.getAdapter(),
            entries = listOf(
                ListPreferenceEntry("auto") { stringResource(R.string.motion_auto) },
                ListPreferenceEntry("system") { stringResource(R.string.motion_system) },
                ListPreferenceEntry("fade") { stringResource(R.string.motion_fade) },
                ListPreferenceEntry("zoom") { stringResource(R.string.motion_zoom) },
                ListPreferenceEntry("slide") { stringResource(R.string.motion_slide) },
                ListPreferenceEntry("none") { stringResource(R.string.motion_none) },
            ),
            label = stringResource(R.string.app_close_animation_label),
            description = stringResource(R.string.app_close_animation_desc),
        )
    }

    // Launcher-side slice of the refresh-rate lock: the home surface can be
    // capped here, while the system-wide lock (min/max/peak and per-app) lives
    // in Unbolt Settings. Only rates the panel actually reports are offered.
    val context = LocalContext.current
    PreferenceGroup(
        heading = stringResource(R.string.refresh_rate_heading),
        description = stringResource(R.string.refresh_rate_desc),
    ) {
        ListPreference(
            adapter = prefs.homeRefreshRateCap.getAdapter(),
            entries = listOf(
                ListPreferenceEntry(0) { stringResource(R.string.refresh_rate_auto) },
            ) + DeviceCapability.supportedRefreshRates(context).map { rate ->
                ListPreferenceEntry(rate) { stringResource(R.string.refresh_rate_hz, rate) }
            },
            label = stringResource(R.string.refresh_rate_label),
        )
    }

    // The two springs that decide how a gesture lands: the app window's rect on
    // the way home (RectFSpringAnim) and the dock/workspace settle
    // (StaggeredWorkspaceAnim). Both are percentages of the platform's own
    // constants so 100% is the stock feel on any device.
    PreferenceGroup(
        heading = stringResource(R.string.gesture_spring_label),
        description = stringResource(R.string.gesture_spring_desc),
    ) {
        SliderPreference(
            label = stringResource(R.string.gesture_spring_stiffness_label),
            adapter = motionPrefs.gestureSpringStiffness.getAdapter(),
            step = 5,
            valueRange = 25..300,
            showUnit = "%",
        )
        SliderPreference(
            label = stringResource(R.string.gesture_spring_damping_label),
            adapter = motionPrefs.gestureSpringDamping.getAdapter(),
            step = 5,
            valueRange = 50..200,
            showUnit = "%",
        )
        ClickablePreference(
            label = stringResource(R.string.motion_tuning_reset_label),
            subtitle = stringResource(R.string.motion_tuning_reset_desc),
            onClick = {
                motionPrefs.gestureSpringStiffness.set(
                    motionPrefs.gestureSpringStiffness.defaultValue,
                )
                motionPrefs.gestureSpringDamping.set(
                    motionPrefs.gestureSpringDamping.defaultValue,
                )
            },
        )
    }
}
