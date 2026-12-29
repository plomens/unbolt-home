// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import com.unbolt.home.hotseat.DisabledHotseat
import com.unbolt.home.hotseat.HotseatMode
import com.unbolt.home.icons.shape.IconShape
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.ui.preferences.data.liveinfo.LiveInformationManager
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.patrykmichalik.opto.core.firstBlocking
import com.patrykmichalik.opto.core.setBlocking
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * First-run One UI look. This is a starting point, not a lock: every value is
 * a normal preference the user can change later. `applyNow` is the settings
 * action that restores the preset after the user has customised things.
 */
object OneUiPreset {
    private const val PREFS = "unbolthome_preset"
    private const val APPLIED = "one_ui_preset_applied"
    private const val VERSION = "one_ui_preset_version"

    /** Bump when the preset changes in a way existing installs should pick up. */
    private const val CURRENT_VERSION = 4

    fun applyIfNeeded(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val applied = sp.getBoolean(APPLIED, false)
        val version = sp.getInt(VERSION, 0)
        if (applied && version >= CURRENT_VERSION) return
        if (applied) {
            migrate(context, sp)
        } else {
            apply(context, sp)
        }
    }

    /**
     * 0.10 shipped without drawer columns / page indicator. Apply just the
     * grid-related values so an upgrade fixes the clipped drawer without
     * touching the user's other customisations.
     */
    private fun migrate(context: Context, sp: android.content.SharedPreferences) {
        runCatching {
            val prefs2 = PreferenceManager2.getInstance(context)
            val idp = InvariantDeviceProfile.INSTANCE.get(context)
            prefs2.beginPresetBatch()
            try {
                runBlocking {
                    prefs2.drawerColumns.set(4, idp.closestProfile)
                    prefs2.drawerColumnsUnfolded.set(6, idp.closestProfile)
                    prefs2.folderColumns.set(3, idp.closestProfile)
                }
                prefs2.alwaysShowPageIndicator.setBlocking(true)
                prefs2.oneUiPageIndicator.setBlocking(true)
                prefs2.pageIndicatorHeightFactor.setBlocking(0.6f)
            } finally {
                prefs2.endPresetBatch()
            }
            sp.edit().putInt(VERSION, CURRENT_VERSION).apply()
            PolyQonBridge.recreateOnMain()
        }.onFailure {
            android.util.Log.e("OneUiPreset", "preset migration failed", it)
        }
    }

    /** Settings action: force the One UI preset even if it ran before. */
    fun applyNow(context: Context): Boolean {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        sp.edit().putBoolean(APPLIED, true).apply()
        return apply(context, sp)
    }

    fun hasUndo(context: Context): Boolean = undoFile(context).exists()

    fun undoAt(context: Context): Long = undoFile(context)
        .takeIf { it.exists() }
        ?.lastModified()
        ?: 0L

    /** Settings action with a safety snapshot that can be restored by [undo]. */
    suspend fun applyNowWithUndo(context: Context): Boolean {
        // Preference reads and writes stay on the main thread; only the file
        // write and the preset work leave it.
        val snapshot = withContext(Dispatchers.Main) {
            runCatching { snapshot(context) }.getOrNull()
        } ?: return false
        val file = undoFile(context)
        withContext(Dispatchers.IO) {
            file.parentFile?.mkdirs()
            file.writeText(snapshot.toString(2))
        }
        val applied = withContext(Dispatchers.Main) {
            runCatching { applyNow(context) }.getOrDefault(false)
        }
        if (!applied) withContext(Dispatchers.IO) { file.delete() }
        return applied
    }

    suspend fun undo(context: Context): Boolean {
        val file = undoFile(context)
        if (!file.exists()) return false
        val json = withContext(Dispatchers.IO) {
            runCatching { JSONObject(file.readText()) }.getOrNull()
        } ?: return false
        val restored = withContext(Dispatchers.Main) {
            try {
                val prefs = PreferenceManager.getInstance(context)
                val prefs2 = PreferenceManager2.getInstance(context)
                val idp = InvariantDeviceProfile.INSTANCE.get(context)
                prefs2.beginPresetBatch()
                try {
                    prefs.workspaceColumns.set(json.getInt("workspaceColumns"))
                    prefs.workspaceRows.set(json.getInt("workspaceRows"))
                    prefs.hotseatColumns.set(json.getInt("hotseatColumns"))
                    prefs.hotseatRows.set(json.getInt("hotseatRows"))
                    prefs.dockPages.set(json.getInt("dockPages"))
                    prefs.folderRows.set(json.getInt("folderRows"), idp.closestProfile)
                    prefs2.drawerColumns.set(json.getInt("drawerColumns"), idp.closestProfile)
                    prefs2.drawerColumnsUnfolded.set(json.getInt("drawerColumnsUnfolded"), idp.closestProfile)
                    prefs2.folderColumns.set(json.getInt("folderColumns"), idp.closestProfile)
                    IconShape.fromString(json.getString("iconShape"), context)
                        ?.let { prefs2.iconShape.setBlocking(it) }
                    IconShape.fromString(json.getString("folderShape"), context)
                        ?.let { prefs2.folderShape.setBlocking(it) }
                    prefs2.folderPreviewBackgroundOpacity.setBlocking(
                        json.getDouble("folderPreviewBackgroundOpacity").toFloat(),
                    )
                    prefs2.folderBackgroundOpacity.setBlocking(
                        json.getDouble("folderBackgroundOpacity").toFloat(),
                    )
                    prefs2.hotseatMode.setBlocking(HotseatMode.fromString(json.getString("hotseatMode")))
                    prefs2.roundedWidgets.setBlocking(json.getBoolean("roundedWidgets"))
                    prefs2.alwaysShowPageIndicator.setBlocking(json.getBoolean("alwaysShowPageIndicator"))
                    prefs2.oneUiPageIndicator.setBlocking(json.getBoolean("oneUiPageIndicator"))
                    prefs2.pageIndicatorHeightFactor.setBlocking(
                        json.getDouble("pageIndicatorHeightFactor").toFloat(),
                    )
                    prefs2.searchBarAtBottom.setBlocking(json.getBoolean("searchBarAtBottom"))
                    prefs2.enableSmartspace.setBlocking(json.getBoolean("enableSmartspace"))
                    prefs2.smartspaceOnboarding.setBlocking(json.getBoolean("smartspaceOnboarding"))
                    prefs2.showIconLabelsOnHomeScreen.setBlocking(
                        json.getBoolean("showIconLabelsOnHomeScreen"),
                    )
                    prefs2.showIconLabelsInDrawer.setBlocking(json.getBoolean("showIconLabelsInDrawer"))
                    prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(
                        json.getBoolean("showIconLabelsOnHomeScreenFolder"),
                    )
                    prefs2.enableLabelInDock.setBlocking(json.getBoolean("enableLabelInDock"))
                    LiveInformationManager.getInstance(context).enabled
                        .setBlocking(json.getBoolean("liveInformationEnabled"))
                } finally {
                    prefs2.endPresetBatch()
                }
                true
            } catch (t: Throwable) {
                android.util.Log.e("OneUiPreset", "preset undo failed", t)
                false
            }
        }
        if (restored) {
            withContext(Dispatchers.IO) { file.delete() }
            PolyQonBridge.recreateOnMain()
        }
        return restored
    }

    private fun snapshot(context: Context): JSONObject {
        val prefs = PreferenceManager.getInstance(context)
        val prefs2 = PreferenceManager2.getInstance(context)
        val idp = InvariantDeviceProfile.INSTANCE.get(context)
        return JSONObject().apply {
            put("workspaceColumns", prefs.workspaceColumns.get())
            put("workspaceRows", prefs.workspaceRows.get())
            put("hotseatColumns", prefs.hotseatColumns.get())
            put("hotseatRows", prefs.hotseatRows.get())
            put("dockPages", prefs.dockPages.get())
            put("folderRows", prefs.folderRows.get(idp.closestProfile))
            put("drawerColumns", prefs2.drawerColumns.firstCached(idp.closestProfile))
            put("drawerColumnsUnfolded", prefs2.drawerColumnsUnfolded.firstCached(idp.closestProfile))
            put("folderColumns", prefs2.folderColumns.firstCached(idp.closestProfile))
            put("iconShape", prefs2.iconShape.firstCached().toString())
            put("folderShape", prefs2.folderShape.firstCached().toString())
            put("folderPreviewBackgroundOpacity", prefs2.folderPreviewBackgroundOpacity.firstCached())
            put("folderBackgroundOpacity", prefs2.folderBackgroundOpacity.firstCached())
            put("hotseatMode", prefs2.hotseatMode.firstCached().toString())
            put("roundedWidgets", prefs2.roundedWidgets.firstCached())
            put("alwaysShowPageIndicator", prefs2.alwaysShowPageIndicator.firstCached())
            put("oneUiPageIndicator", prefs2.oneUiPageIndicator.firstCached())
            put("pageIndicatorHeightFactor", prefs2.pageIndicatorHeightFactor.firstCached())
            put("searchBarAtBottom", prefs2.searchBarAtBottom.firstCached())
            put("enableSmartspace", prefs2.enableSmartspace.firstCached())
            put("smartspaceOnboarding", prefs2.smartspaceOnboarding.firstCached())
            put("showIconLabelsOnHomeScreen", prefs2.showIconLabelsOnHomeScreen.firstCached())
            put("showIconLabelsInDrawer", prefs2.showIconLabelsInDrawer.firstCached())
            put(
                "showIconLabelsOnHomeScreenFolder",
                prefs2.showIconLabelsOnHomeScreenFolder.firstCached(),
            )
            put("enableLabelInDock", prefs2.enableLabelInDock.firstCached())
            put(
                "liveInformationEnabled",
                LiveInformationManager.getInstance(context).enabled.firstBlocking(),
            )
        }
    }

    private fun undoFile(context: Context): File = File(context.filesDir, "undo/one_ui_preset.json")

    private fun apply(context: Context, sp: android.content.SharedPreferences): Boolean {
        // Commit before touching preferences: a crash or a recreate must never
        // put the launcher into a first-run loop.
        sp.edit().putBoolean(APPLIED, true).apply()

        val applied = runCatching {
            val prefs = PreferenceManager.getInstance(context)
            val prefs2 = PreferenceManager2.getInstance(context)
            val idp = InvariantDeviceProfile.INSTANCE.get(context)

            prefs2.beginPresetBatch()
            try {
                prefs.workspaceColumns.set(4)
                prefs.workspaceRows.set(6)
                prefs.hotseatColumns.set(4)
                prefs.hotseatRows.set(1)
                prefs.dockPages.set(1)
                prefs.folderRows.set(3, idp.closestProfile)
                // One UI drawer is 4 columns on a phone, 6 unfolded; 3x3 folders.
                runBlocking {
                    prefs2.drawerColumns.set(4, idp.closestProfile)
                    prefs2.drawerColumnsUnfolded.set(6, idp.closestProfile)
                    prefs2.folderColumns.set(3, idp.closestProfile)
                }

                prefs2.iconShape.setBlocking(IconShape.Sammy)
                prefs2.folderShape.setBlocking(IconShape.Sammy)
                prefs2.folderPreviewBackgroundOpacity.setBlocking(1f)
                prefs2.folderBackgroundOpacity.setBlocking(1f)
                prefs2.hotseatMode.setBlocking(DisabledHotseat)
                prefs2.roundedWidgets.setBlocking(true)
                prefs2.alwaysShowPageIndicator.setBlocking(true)
                prefs2.oneUiPageIndicator.setBlocking(true)
                prefs2.pageIndicatorHeightFactor.setBlocking(0.6f)
                prefs2.searchBarAtBottom.setBlocking(true)
                prefs2.enableSmartspace.setBlocking(false)
                prefs2.smartspaceOnboarding.setBlocking(false)
                prefs2.showIconLabelsOnHomeScreen.setBlocking(true)
                prefs2.showIconLabelsInDrawer.setBlocking(true)
                prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(true)
                prefs2.enableLabelInDock.setBlocking(false)
                LiveInformationManager.getInstance(context).enabled.setBlocking(false)
            } finally {
                prefs2.endPresetBatch()
            }
        }.onFailure {
            android.util.Log.e("OneUiPreset", "One UI preset failed; will retry", it)
            sp.edit().putBoolean(APPLIED, false).apply()
        }.isSuccess

        if (applied) {
            sp.edit().putInt(VERSION, CURRENT_VERSION).apply()
            PolyQonBridge.recreateOnMain()
        }
        return applied
    }
}
