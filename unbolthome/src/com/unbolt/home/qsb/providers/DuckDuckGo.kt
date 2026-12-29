// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object DuckDuckGo : QsbSearchProvider(
    id = "duckduckgo",
    name = R.string.search_provider_duckduckgo,
    icon = R.drawable.ic_duckduckgo,
    themedIcon = R.drawable.ic_duckduckgo_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "com.duckduckgo.mobile.android",
    action = "com.duckduckgo.mobile.android.NEW_SEARCH",
    website = "https://duckduckgo.com/",
)
