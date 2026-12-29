// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.qsb.providers

import com.unbolt.home.qsb.ThemingMethod
import com.unbolt.home.launcher.R

data object Sesame : QsbSearchProvider(
    id = "sesame",
    name = R.string.search_provider_sesame,
    icon = R.drawable.ic_sesame,
    themingMethod = ThemingMethod.TINT,
    packageName = "ninja.sesame.app.edge",
    className = "ninja.sesame.app.edge.omni.OmniActivity",
    website = "https://play.google.com/store/apps/details?id=ninja.sesame.app.edge",
    type = QsbSearchProviderType.APP,
)
