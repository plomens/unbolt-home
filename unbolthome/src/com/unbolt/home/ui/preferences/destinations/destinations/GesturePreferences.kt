// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.unbolt.home.gestures.handlers.SleepMode
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.components.GestureHandlerPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.isAdvancedSettingsMode
import com.unbolt.home.launcher.R

@Composable
fun GesturePreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager2()
    val advancedMode = isAdvancedSettingsMode()
    PreferenceLayout(
        label = stringResource(id = R.string.gestures_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        subtitle = stringResource(id = R.string.subtitle_gestures),
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = stringResource(id = R.string.gestures_taps_heading),
            collapsible = true,
            summary = stringResource(id = R.string.gestures_taps_summary),
            stateKey = "gesture_taps",
            initiallyExpanded = false,
        ) {
            GestureHandlerPreference(
                adapter = prefs.doubleTapGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_double_tap),
            )
            GestureHandlerPreference(
                adapter = prefs.homePressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_home_tap),
            )
            GestureHandlerPreference(
                adapter = prefs.backPressGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_back_tap),
            )
        }
        PreferenceGroup(
            heading = stringResource(id = R.string.gestures_swipes_heading),
            collapsible = true,
            summary = stringResource(id = R.string.gestures_swipes_summary),
            stateKey = "gesture_swipes",
            initiallyExpanded = false,
        ) {
            GestureHandlerPreference(
                adapter = prefs.swipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_up),
            )
            GestureHandlerPreference(
                adapter = prefs.swipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_swipe_down),
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeUpGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_up),
            )
            GestureHandlerPreference(
                adapter = prefs.twoFingerSwipeDownGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_two_finger_swipe_down),
            )
        }
        PreferenceGroup(
            heading = stringResource(id = R.string.gestures_pinch_heading),
            collapsible = true,
            summary = stringResource(id = R.string.gestures_pinch_summary),
            stateKey = "gesture_pinch_rotate",
            initiallyExpanded = false,
        ) {
            GestureHandlerPreference(
                adapter = prefs.pinchInGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_pinch_in),
            )
            GestureHandlerPreference(
                adapter = prefs.pinchOutGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_pinch_out),
            )
            GestureHandlerPreference(
                adapter = prefs.rotateClockwiseGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_rotate_clockwise),
            )
            GestureHandlerPreference(
                adapter = prefs.rotateCounterClockwiseGestureHandler.getAdapter(),
                label = stringResource(id = R.string.gesture_rotate_counter_clockwise),
            )
        }
        PreferenceGroup(
            heading = stringResource(id = R.string.gestures_system_heading),
            collapsible = true,
            summary = stringResource(id = R.string.gestures_system_summary),
            stateKey = "gesture_system",
            initiallyExpanded = false,
        ) {
            // Always visible: this is the one control the System group owns, and hiding
            // it behind advanced mode left the section expanding to an empty card.
            ListPreference(
                adapter = prefs.sleepMode.getAdapter(),
                entries = SleepMode.entries(),
                label = stringResource(id = R.string.screen_off_method),
            )
            // Animations has its own dashboard module; the link lives there.
        }
    }
}
