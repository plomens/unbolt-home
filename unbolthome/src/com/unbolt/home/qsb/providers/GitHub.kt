// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.launcher.R

data object GitHub : QsbSearchProvider(
    id = "github",
    name = R.string.search_provider_github,
    icon = R.drawable.ic_github,
    // todo: Add packageName & className back after https://github.com/orgs/community/discussions/39678 is resolved.
    packageName = "",
    website = "https://github.com/search",
    type = QsbSearchProviderType.WEBSITE,
)
