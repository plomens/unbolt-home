// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import android.content.Intent
import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Presearch : QsbSearchProvider(
    id = "presearch",
    name = R.string.search_provider_presearch,
    icon = R.drawable.ic_presearch,
    themedIcon = R.drawable.ic_presearch_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "com.presearch",
    className = "org.chromium.chrome.browser.TextSearchActivity",
    supportVoiceIntent = true,
    website = "https://presearch.com/",
) {

    override fun handleCreateVoiceIntent(): Intent = Intent(action)
        .addFlags(INTENT_FLAGS)
        .setClassName(packageName, "org.chromium.chrome.browser.VoiceSearchActivity")
}
