// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps.views

import android.content.Context
import android.util.AttributeSet
import com.unbolt.home.search.UnboltHomeSearchUiDelegate
import com.unbolt.home.launcher.allapps.LauncherAllAppsContainerView

class SearchContainerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LauncherAllAppsContainerView(context, attrs, defStyleAttr) {

    override fun createSearchUiDelegate() = UnboltHomeSearchUiDelegate(this)
}
