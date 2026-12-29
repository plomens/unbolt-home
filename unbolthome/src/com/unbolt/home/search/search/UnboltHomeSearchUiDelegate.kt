// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search

import com.unbolt.home.launcher.allapps.ActivityAllAppsContainerView
import com.unbolt.home.launcher.allapps.search.AllAppsSearchUiDelegate
import com.unbolt.home.launcher.allapps.search.SearchAdapterProvider
import com.unbolt.home.launcher.views.ActivityContext

class UnboltHomeSearchUiDelegate(private val appsView: ActivityAllAppsContainerView<*>) : AllAppsSearchUiDelegate(appsView) {

    override fun createMainAdapterProvider(): SearchAdapterProvider<*> {
        return UnboltHomeSearchAdapterProvider(ActivityContext.lookupContext(appsView.context), appsView)
    }
}
