// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search.algorithms.engine.provider

import android.content.Context
import android.content.pm.ShortcutInfo
import com.unbolt.home.launcher
import com.unbolt.home.search.algorithms.engine.SearchResult
import com.unbolt.home.util.isDefaultLauncher
import com.unbolt.home.launcher.model.data.AppInfo
import com.unbolt.home.launcher.popup.PopupPopulator
import com.unbolt.home.launcher.shortcuts.ShortcutRequest

object ShortcutSearchProvider {
    fun search(context: Context, appResults: List<SearchResult.App>): List<SearchResult.Shortcut> {
        if (appResults.size == 1 && context.isDefaultLauncher()) {
            val singleApp = appResults.first().data
            val shortcuts = getShortcuts(singleApp, context)
            return shortcuts.map { SearchResult.Shortcut(data = it) }
        }
        return emptyList()
    }

    private fun getShortcuts(app: AppInfo, context: Context): List<ShortcutInfo> {
        val shortcuts = ShortcutRequest(context.launcher, app.user)
            .withContainer(app.targetComponent)
            .query(ShortcutRequest.PUBLISHED)
        return PopupPopulator.sortAndFilterShortcuts(shortcuts)
    }
}
