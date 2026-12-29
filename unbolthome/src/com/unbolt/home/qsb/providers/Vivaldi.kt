// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Vivaldi : QsbSearchProvider(
    id = "vivaldi",
    name = R.string.search_provider_vivaldi,
    icon = R.drawable.ic_vivaldi,
    themedIcon = R.drawable.ic_vivaldi_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "com.vivaldi.browser",
    className = "org.chromium.chrome.browser.searchwidget.SearchWidgetProviderActivity",
    website = "https://vivaldi.com/",
)
