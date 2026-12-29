// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.util

import android.content.Context
import com.unbolt.home.launcher.R
import com.unbolt.home.flowerpot.Flowerpot
import com.unbolt.home.launcher.model.data.AppInfo
import com.unbolt.home.launcher.util.ApplicationInfoWrapper

/**
 * Categorizes apps into System Apps, Google Apps, and Flowerpot categories.
 *
 * @param apps List of apps to categorize
 * @param context Context for checking system apps and accessing Flowerpot
 * @return Map of category names to lists of apps in that category
 */
fun categorizeAppsWithSystemAndGoogle(
    apps: List<AppInfo>,
    context: Context,
): Map<String, List<AppInfo>> {
    val systemApps = mutableListOf<AppInfo>()
    val googleApps = mutableListOf<AppInfo>()
    val otherApps = mutableListOf<AppInfo>()

    apps.forEach { app ->
        val packageName = app.targetPackage ?: return@forEach
        val intent = app.intent

        // Check if it's a Google app first (Google apps can also be system apps)
        when {
            packageName.startsWith("com.google.") -> googleApps.add(app)
            intent != null && ApplicationInfoWrapper(context, intent).isSystem() -> systemApps.add(app)
            else -> otherApps.add(app)
        }
    }

    // Use flowerpot to categorize other apps (non-system, non-Google)
    val potsManager = Flowerpot.Manager.getInstance(context)
    val categorizedApps = potsManager.categorizeApps(otherApps)

    // Build final categorized apps map
    val finalCategorizedApps = mutableMapOf<String, List<AppInfo>>()

    if (systemApps.isNotEmpty()) {
        finalCategorizedApps[context.getString(R.string.deck_category_system)] = systemApps
    }

    if (googleApps.isNotEmpty()) {
        finalCategorizedApps[context.getString(R.string.deck_category_google)] = googleApps
    }

    // Add flowerpot categorized apps
    finalCategorizedApps.putAll(categorizedApps)

    return finalCategorizedApps
}
