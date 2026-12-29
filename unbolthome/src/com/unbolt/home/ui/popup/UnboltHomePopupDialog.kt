// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.popup

import android.content.Context
import android.util.AttributeSet
import android.view.View
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.views.ActivityContext
import com.unbolt.home.launcher.views.OptionsPopupView

class UnboltHomePopupDialog {
    class UnboltHomeOptionsPopUp<T>(context: T, attributeSet: AttributeSet) : OptionsPopupView<T>(context, attributeSet)
        where T : Context, T : ActivityContext {

        override fun isShortcutOrWrapper(view: View): Boolean = view.id == R.id.wallpaper_container || super.isShortcutOrWrapper(view)
    }
}
