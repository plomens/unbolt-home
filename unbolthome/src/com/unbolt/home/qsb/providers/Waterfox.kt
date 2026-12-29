// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Waterfox : QsbSearchProvider(
    id = "Waterfox",
    name = R.string.search_provider_waterfox,
    icon = R.drawable.ic_waterfox,
    themedIcon = R.drawable.ic_waterfox_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "net.waterfox.android.release",
    action = "org.mozilla.fenix.OPEN_TAB",
    className = "org.mozilla.fenix.IntentReceiverActivity",
    website = "https://github.com/BrowserWorks/Waterfox",
    type = QsbSearchProviderType.APP,
    supportVoiceIntent = false,
)
