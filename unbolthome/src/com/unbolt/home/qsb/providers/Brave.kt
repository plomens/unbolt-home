// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Brave : QsbSearchProvider(
    id = "brave",
    name = R.string.search_provider_brave,
    icon = R.drawable.ic_brave,
    themedIcon = R.drawable.ic_brave_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "com.brave.browser",
    className = "org.chromium.chrome.browser.searchwidget.SearchWidgetProviderActivity",
    website = "https://search.brave.com/",
)
