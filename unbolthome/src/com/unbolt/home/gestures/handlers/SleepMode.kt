// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.gestures.handlers

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.launcher.R

enum class SleepMode(
    @StringRes val labelResourceId: Int,
) {
    AUTO(
        labelResourceId = R.string.sleep_mode_auto,
    ),
    ROOT(
        labelResourceId = R.string.sleep_mode_root,
    ),
    ACCESSIBILITY(
        labelResourceId = R.string.sleep_mode_accessibility,
    ),
    DEVICE_ADMIN(
        labelResourceId = R.string.sleep_mode_device_admin,
    ),
    ;

    companion object {
        fun values() = enumValues<SleepMode>().toList()

        fun fromString(string: String) = values().firstOrNull { it.toString() == string }

        fun entries(): List<ListPreferenceEntry<SleepMode>> = values().map {
            ListPreferenceEntry(value = it) { stringResource(id = it.labelResourceId) }
        }
    }
}
