// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme

import android.content.Context
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.Themes
import dev.kdrag0n.monet.theme.ColorScheme

interface ResourceToken<T> {
    fun resolve(context: Context): T = resolve(context, UiColorMode(Themes.getAttrInteger(context, R.attr.uiColorMode)))
    fun resolve(context: Context, uiColorMode: UiColorMode): T {
        val themeProvider = ThemeProvider.INSTANCE.get(context)
        return resolve(context, themeProvider.colorScheme, uiColorMode)
    }
    fun resolve(context: Context, scheme: ColorScheme, uiColorMode: UiColorMode): T
}
