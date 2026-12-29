// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps

import android.app.usage.UsageStatsManager
import android.content.Context
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.launcher.model.data.ItemInfo

/**
 * Bridge between the DataStore preferences (written by the Compose settings)
 * and the Java core (AppInfoComparator, Folder), following the same pattern
 * as [com.unbolt.home.animations.HomeAnimationPrefs].
 *
 * Usage statistics are queried once per sort refresh instead of per
 * comparison: a drawer with 500 apps would otherwise hit the system service
 * an unreasonable number of times.
 */
object LauncherSorting {

    const val MODE_ALPHABETICAL = "alphabetical"
    const val MODE_MOST_USED = "most_used"
    const val MODE_RECENT_INSTALLED = "recent_installed"

    const val FOLDER_ALPHABETICAL = "alphabetical"
    const val FOLDER_MOST_USED = "most_used"

    /** Drawer sort mode currently stored, never null. */
    @JvmStatic
    fun drawerSortMode(context: Context): String =
        runCatching {
            PreferenceManager2.getInstance(context).drawerSortOrder.firstCached()
        }.getOrDefault(MODE_ALPHABETICAL)

    /** Folder content sort mode currently stored, never null. */
    @JvmStatic
    fun folderSortMode(context: Context): String =
        runCatching {
            PreferenceManager2.getInstance(context).folderSortOrder.firstCached()
        }.getOrDefault(FOLDER_ALPHABETICAL)

    /**
     * Launch counts keyed by package name for the "most used" order.
     * An empty map (no usage access, service missing) degrades gracefully to
     * the alphabetical fallback inside the comparators.
     *
     * This runs on the UI thread from AppInfoComparator, so it is bounded:
     * aggregating from 0 to now walks the whole usage history, while 30 days
     * is both what the platform keeps and what "most used" means. The result
     * is memoised for a minute because the comparator is refreshed on every
     * app-list update and on every folder open.
     */
    @JvmStatic
    fun usageCounts(context: Context): Map<String, Int> {
        val now = System.currentTimeMillis()
        synchronized(cacheLock) {
            if (now - cachedUsageAt < USAGE_CACHE_TTL_MS) return cachedUsage
        }
        val manager = context.getSystemService(UsageStatsManager::class.java)
            ?: return emptyMap()
        val counts = runCatching {
            manager.queryAndAggregateUsageStats(now - USAGE_WINDOW_MS, now)
                .mapValues { (_, stat) -> stat.appLaunchCount.coerceAtLeast(0) }
        }.getOrDefault(emptyMap())
        synchronized(cacheLock) {
            cachedUsage = counts
            cachedUsageAt = now
        }
        return counts
    }

    private val cacheLock = Any()
    private var cachedUsage: Map<String, Int> = emptyMap()
    private var cachedUsageAt = 0L
    private const val USAGE_CACHE_TTL_MS = 60_000L
    private const val USAGE_WINDOW_MS = 30L * 24 * 60 * 60 * 1000

    /**
     * Reorders a folder's contents for display without touching the model:
     * the returned list is a fresh copy. "most_used" falls back to the
     * alphabetical order for ties and when usage data is unavailable.
     */
    @JvmStatic
    fun sortFolderContents(context: Context, items: List<ItemInfo>): List<ItemInfo> {
        val mode = folderSortMode(context)
        if (mode != FOLDER_MOST_USED) {
            return items.sortedWith(compareBy<ItemInfo, String>(String.CASE_INSENSITIVE_ORDER) {
                it.title?.toString() ?: ""
            }.thenBy { it.getTargetPackage() ?: "" })
        }
        val usage = usageCounts(context)
        return items.sortedWith(
            compareByDescending<ItemInfo> { usage.getOrDefault(it.getTargetPackage() ?: "", 0) }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title?.toString() ?: "" }
                .thenBy { it.getTargetPackage() ?: "" },
        )
    }
}
