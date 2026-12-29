// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.wallpaper

import android.content.Context

internal class WallpaperManagerCompatVO(context: Context) : WallpaperManagerCompat(context) {

    override val wallpaperColors: WallpaperColorsCompat? = null
}
