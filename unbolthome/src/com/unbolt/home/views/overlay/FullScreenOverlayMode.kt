// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.views.overlay

import android.annotation.StringRes
import com.unbolt.home.launcher.R

enum class FullScreenOverlayMode(val value: String, @StringRes val labelRes: Int) {
    NONE("none", R.string.overlay_none),
    FADE_IN("fade_in", R.string.overlay_fade_in),
    SUCK_IN("suck_in", R.string.overlay_suck_in),
    ;

    companion object {
        fun fromValue(value: String): FullScreenOverlayMode {
            return entries.find { it.value == value } ?: FADE_IN
        }
    }
}
