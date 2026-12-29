// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.launcher.R

data object Wikipedia : QsbSearchProvider(
    id = "wikipedia",
    name = R.string.search_provider_wikipedia,
    icon = R.drawable.ic_wikipedia,
    packageName = "org.wikipedia",
    className = "org.wikipedia.search.SearchActivity",
    website = "https://wikipedia.com/",
)
