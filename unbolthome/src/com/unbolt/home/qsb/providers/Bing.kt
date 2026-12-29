// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import android.content.Intent
import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Bing : QsbSearchProvider(
    id = "bing",
    name = R.string.search_provider_bing,
    icon = R.drawable.ic_bing,
    themingMethod = ThemingMethod.TINT,
    packageName = "com.microsoft.bing",
    className = "com.microsoft.clients.bing.autosuggest.AutoSuggestActivity",
    supportVoiceIntent = true,
    website = "https://bing.com/",
) {

    override fun handleCreateVoiceIntent(): Intent = Intent(action)
        .addFlags(INTENT_FLAGS)
        .setClassName(packageName, "com.microsoft.clients.bing.voice.VoiceActivity")
}
