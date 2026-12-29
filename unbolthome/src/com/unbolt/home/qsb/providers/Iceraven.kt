// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import android.content.Intent
import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Iceraven : QsbSearchProvider(
    id = "Iceraven",
    name = R.string.search_provider_iceraven,
    icon = R.drawable.ic_iceraven,
    themedIcon = R.drawable.ic_iceraven_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "io.github.forkmaintainers.iceraven",
    action = "org.mozilla.fenix.OPEN_TAB",
    className = "org.mozilla.fenix.IntentReceiverActivity",
    website = "https://github.com/fork-maintainers/iceraven-browser/releases/latest",
    type = QsbSearchProviderType.APP,
    supportVoiceIntent = true,
) {

    override fun handleCreateVoiceIntent(): Intent = Intent(action)
        .addFlags(INTENT_FLAGS)
        .setClassName(packageName, "org.chromium.chrome.browser.VoiceSearchActivity")
}
