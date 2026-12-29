// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.colorpreference

import android.content.Context
import androidx.compose.runtime.Composable
import com.unbolt.home.ui.theme.lightenColor

class ColorPreferenceEntry<T>(
    val value: T,
    val label: @Composable () -> String,
    val lightColor: (Context) -> Int,
    val darkColor: (Context) -> Int = { context -> lightenColor(lightColor(context)) },
)
