// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.launcher.R

data object Ecosia : QsbSearchProvider(
    id = "ecosia",
    name = R.string.search_provider_ecosia,
    icon = R.drawable.ic_ecosia,
    packageName = "com.ecosia.android",
    website = "https://www.ecosia.org/",
    type = QsbSearchProviderType.APP_AND_WEBSITE,
)
