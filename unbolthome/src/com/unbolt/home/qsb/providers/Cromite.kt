// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Cromite : QsbSearchProvider(
    id = "cromite",
    name = R.string.search_provider_cromite,
    icon = R.drawable.ic_cromite,
    themedIcon = R.drawable.ic_cromite_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "org.cromite.cromite",
    action = "android.intent.action.WEB_SEARCH",
    className = "org.chromium.chrome.browser.searchwidget.SearchActivity",
    website = "https://github.com/uazo/cromite/releases/latest",
    type = QsbSearchProviderType.APP,
    supportVoiceIntent = false,
)
