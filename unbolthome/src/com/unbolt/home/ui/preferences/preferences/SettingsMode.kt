/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2

/**
 * True when the user selected Advanced in settings. Simple hides deep controls
 * from destination pages but never deletes them; Advanced reveals every route.
 */
@Composable
fun isAdvancedSettingsMode(): Boolean {
    val advanced by preferenceManager2().settingsAdvancedMode.asState()
    return advanced
}
