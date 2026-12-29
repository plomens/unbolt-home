// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.colorpreference

import android.graphics.Color.HSVToColor
import android.graphics.Color.colorToHSV
import android.graphics.Color.parseColor

fun intColorToHsvColorArray(color: Int): FloatArray = FloatArray(size = 3).apply { colorToHSV(color, this) }

fun hsvValuesToIntColor(hue: Float, saturation: Float, brightness: Float): Int = HSVToColor(floatArrayOf(hue, saturation, brightness))

fun intColorToColorString(color: Int): String = String.format("#%06X", 0xFFFFFF and color).removePrefix("#")

fun colorStringToIntColor(colorString: String): Int? = try {
    parseColor("#${colorString.removePrefix("#")}")
} catch (_: IllegalArgumentException) {
    null
}
