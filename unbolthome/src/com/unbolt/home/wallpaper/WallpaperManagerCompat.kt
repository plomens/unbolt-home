// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.wallpaper

import android.app.WallpaperManager
import android.content.Context
import com.unbolt.home.data.wallpaper.service.WallpaperService
import com.unbolt.home.util.MainThreadInitializedObject
import com.unbolt.home.util.requireSystemService
import com.unbolt.home.wallpaper.WallpaperColorsCompat.Companion.HINT_SUPPORTS_DARK_THEME
import com.unbolt.home.launcher.Utilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

sealed class WallpaperManagerCompat(val context: Context) {

    private val listeners = mutableListOf<OnColorsChangedListener>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val colorHints: Int get() = wallpaperColors?.colorHints ?: 0
    val wallpaperManager: WallpaperManager = context.requireSystemService()
    val service = WallpaperService(context)

    abstract val wallpaperColors: WallpaperColorsCompat?

    val supportsDarkTheme: Boolean get() = (colorHints and HINT_SUPPORTS_DARK_THEME) != 0

    fun addOnChangeListener(listener: OnColorsChangedListener) {
        listeners.add(listener)
    }

    fun removeOnChangeListener(listener: OnColorsChangedListener) {
        listeners.remove(listener)
    }

    protected fun notifyChange() {
        // Querying/saving wallpapers touches Room, so keep it off the main thread
        // (notifyChange is invoked from the WallpaperManager color callback on the main looper).
        scope.launch {
            if (service.getTopWallpapers().isEmpty()) {
                service.saveWallpaper(wallpaperManager)
            }
        }

        listeners.toTypedArray().forEach {
            it.onColorsChanged()
        }
    }

    interface OnColorsChangedListener {
        fun onColorsChanged()
    }

    companion object {

        @JvmField
        val INSTANCE = MainThreadInitializedObject { context ->
            when {
                Utilities.ATLEAST_S -> WallpaperManagerCompatVS(context)
                Utilities.ATLEAST_O_MR1 -> WallpaperManagerCompatVOMR1(context)
                else -> WallpaperManagerCompatVO(context)
            }
        }
    }
}
