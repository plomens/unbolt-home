// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.icons.shape.IconShape
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.patrykmichalik.opto.core.setBlocking

/**
 * Stable, static API for the PolyQon Xposed module.
 *
 * The module must call these methods reflectively and treat any exception as
 * "feature unavailable". Never expose internal launcher types here.
 */
object PolyQonLauncherApi {
    const val VERSION: Int = 1

    @JvmStatic
    fun version(): Int = VERSION

    @JvmStatic
    fun isAvailable(): Boolean = UnboltHomeLauncher.instance != null

    @JvmStatic
    fun refresh(context: Context): Boolean = runCatching {
        PolyQonBridge.refresh(context)
    }.getOrDefault(false)

    @JvmStatic
    fun applyPalette(context: Context, json: String): Boolean = runCatching {
        val palette = PolyQonPalette.fromJson(json) ?: return@runCatching false
        PolyQonBridge.apply(context, palette)
        true
    }.getOrDefault(false)

    @JvmStatic
    fun setIconShape(context: Context, shape: String): Boolean = runCatching {
        val parsed = IconShape.fromString(shape, context) ?: return@runCatching false
        PreferenceManager2.getInstance(context).iconShape.setBlocking(parsed)
        PolyQonBridge.recreateOnMain()
        true
    }.getOrDefault(false)

    @JvmStatic
    fun setGrid(context: Context, columns: Int, rows: Int): Boolean = runCatching {
        val prefs = PreferenceManager.getInstance(context)
        prefs.workspaceColumns.set(columns.coerceIn(3, 20))
        prefs.workspaceRows.set(rows.coerceIn(3, 20))
        PolyQonBridge.recreateOnMain()
        true
    }.getOrDefault(false)

    @JvmStatic
    fun setDockPages(context: Context, pages: Int): Boolean = runCatching {
        val prefs = PreferenceManager.getInstance(context)
        prefs.dockPages.set(pages.coerceIn(1, 5))
        PolyQonBridge.recreateOnMain()
        true
    }.getOrDefault(false)
}
