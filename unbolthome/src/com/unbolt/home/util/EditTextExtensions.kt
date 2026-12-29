// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.util

import android.graphics.BlendMode
import android.graphics.BlendModeColorFilter
import android.widget.EditText
import androidx.annotation.ColorInt
import com.unbolt.home.launcher.Utilities

object EditTextExtensions {
    @JvmStatic
    fun EditText.setCursorColor(@ColorInt color: Int) {
        if (Utilities.ATLEAST_Q) {
            textCursorDrawable?.colorFilter = BlendModeColorFilter(color, BlendMode.SRC)
        }
    }

    @JvmStatic
    fun EditText.setTextSelectHandleColor(@ColorInt color: Int) {
        if (Utilities.ATLEAST_Q) {
            listOf(textSelectHandle, textSelectHandleLeft, textSelectHandleRight).forEach {
                it?.colorFilter = BlendModeColorFilter(color, BlendMode.SRC_IN)
            }
        }
    }
}
