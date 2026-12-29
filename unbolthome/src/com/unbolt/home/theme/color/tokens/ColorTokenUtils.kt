// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme.color.tokens

import android.content.Context
import com.unbolt.home.preferences.PreferenceManager

fun ColorToken.setAlpha(alpha: Float) = SetAlphaColorToken(this, alpha)
fun ColorToken.setLStar(lStar: Double) = SetLStarColorToken(this, lStar)
fun ColorToken.withContext(transform: ColorToken.(Context) -> ColorToken) = WithContextColorToken(this, transform)
inline fun ColorToken.withPreferences(
    crossinline transform: ColorToken.(PreferenceManager) -> ColorToken,
) = withContext { context ->
    val prefs = PreferenceManager.getInstance(context)
    transform(this, prefs)
}
