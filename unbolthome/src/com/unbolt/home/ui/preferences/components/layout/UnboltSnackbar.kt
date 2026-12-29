/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Snackbar host for preference screens. Null outside a PreferenceScaffold so
 * previews and non-settings callers can skip Undo prompts safely.
 */
val LocalSnackbarHostState = staticCompositionLocalOf<SnackbarHostState?> { null }
