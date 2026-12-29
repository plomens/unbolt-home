// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import android.content.Intent
import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object IronFox : QsbSearchProvider(
    id = "IronFox",
    name = R.string.search_provider_ironfox,
    icon = R.drawable.ic_ironfox,
    themedIcon = R.drawable.ic_ironfox_tinted,
    themingMethod = ThemingMethod.TINT,
    packageName = "org.ironfoxoss.ironfox",
    action = "org.mozilla.fenix.OPEN_TAB",
    className = "org.mozilla.fenix.IntentReceiverActivity",
    website = "https://gitlab.com/ironfox-oss/IronFox",
    type = QsbSearchProviderType.APP,
    supportVoiceIntent = true,
) {

    override fun handleCreateVoiceIntent(): Intent = Intent(action)
        .addFlags(INTENT_FLAGS)
        .setClassName(packageName, "org.chromium.chrome.browser.VoiceSearchActivity")
}
