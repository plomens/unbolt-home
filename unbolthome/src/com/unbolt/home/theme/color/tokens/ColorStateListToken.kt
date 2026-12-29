// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme.color.tokens

import android.content.Context
import android.content.res.ColorStateList
import com.unbolt.home.theme.ResourceToken
import com.unbolt.home.theme.UiColorMode
import dev.kdrag0n.monet.theme.ColorScheme

sealed interface ColorStateListToken : ResourceToken<ColorStateList>

data class NewColorStateList(
    private val factory: (context: Context, scheme: ColorScheme, uiColorMode: UiColorMode) -> ColorStateList,
) : ColorStateListToken {

    override fun resolve(context: Context, scheme: ColorScheme, uiColorMode: UiColorMode): ColorStateList {
        return factory(context, scheme, uiColorMode)
    }
}

class DayNightColorStateList(
    private val lightToken: ColorStateListToken,
    private val darkToken: ColorStateListToken,
) : ColorStateListToken {

    override fun resolve(context: Context, scheme: ColorScheme, uiColorMode: UiColorMode): ColorStateList {
        return if (uiColorMode.isDarkTheme) {
            darkToken.resolve(context, scheme, uiColorMode)
        } else {
            lightToken.resolve(context, scheme, uiColorMode)
        }
    }
}
