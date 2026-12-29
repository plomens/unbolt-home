// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import com.unbolt.home.icons.shape.IconShape
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.patrykmichalik.opto.core.setBlocking
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * Small, reversible layout presets. They only touch grid, dock, drawer,
 * labels, icon shape and page-indicator settings; app positions, widgets,
 * folders and Spaces are left alone.
 */
object LauncherPresets {
    data class Preview(
        val columns: Int,
        val rows: Int,
        val dockIcons: Int,
        val coverDrawer: Int,
        val innerDrawer: Int,
        val labels: Boolean,
        val searchBar: Boolean,
        val pageDots: Boolean,
    )

    fun preview(id: String): Preview = when (id) {
        "clean" -> Preview(4, 6, 4, 4, 6, false, false, false)
        "dense" -> Preview(5, 6, 5, 5, 6, true, true, true)
        "fold" -> Preview(5, 6, 4, 4, 6, true, true, true)
        else -> Preview(4, 6, 4, 4, 6, true, true, true)
    }

    val ids = listOf("clean", "dense", "fold")

    fun canUndo(context: Context): Boolean = undoFile(context).exists()

    // Preference reads and writes stay on the caller's thread; only the undo
    // snapshot and its read-back go to Dispatchers.IO, so the settings list never
    // does file IO inside a click handler.
    suspend fun apply(context: Context, id: String): Boolean {
        val snapshot = runCatching { snapshot(context) }.getOrNull() ?: return false
        val ok = runCatching { applyValues(context, id) }.getOrDefault(false)
        if (!ok) return false
        val wrote = withContext(Dispatchers.IO) {
            runCatching {
                val file = undoFile(context)
                file.parentFile?.mkdirs()
                file.writeText(snapshot.toString(2))
            }.isSuccess
        }
        if (!wrote) return false
        PolyQonBridge.recreateOnMain()
        return true
    }

    suspend fun undo(context: Context): Boolean {
        val file = undoFile(context)
        val json = withContext(Dispatchers.IO) {
            if (!file.exists()) null else runCatching { JSONObject(file.readText()) }.getOrNull()
        } ?: return false
        val ok = runCatching { restore(context, json) }.getOrDefault(false)
        if (ok) {
            withContext(Dispatchers.IO) { file.delete() }
            PolyQonBridge.recreateOnMain()
        }
        return ok
    }

    private fun applyValues(context: Context, id: String): Boolean {
        val prefs = PreferenceManager.getInstance(context)
        val prefs2 = PreferenceManager2.getInstance(context)
        val idp = InvariantDeviceProfile.INSTANCE.get(context)
        prefs2.beginPresetBatch()
        try {
            when (id) {
                "clean" -> {
                    prefs.workspaceColumns.set(4)
                    prefs.workspaceRows.set(6)
                    prefs.hotseatColumns.set(4)
                    prefs.hotseatRows.set(1)
                    prefs.dockPages.set(1)
                    prefs.folderRows.set(3, idp.closestProfile)
                    runBlocking {
                        prefs2.drawerColumns.set(4, idp.closestProfile)
                        prefs2.drawerColumnsUnfolded.set(6, idp.closestProfile)
                        prefs2.folderColumns.set(3, idp.closestProfile)
                    }
                    prefs2.iconShape.setBlocking(IconShape.Circle)
                    prefs2.folderShape.setBlocking(IconShape.Circle)
                    prefs2.roundedWidgets.setBlocking(true)
                    prefs2.alwaysShowPageIndicator.setBlocking(false)
                    prefs2.searchBarAtBottom.setBlocking(false)
                    prefs2.showIconLabelsOnHomeScreen.setBlocking(false)
                    prefs2.showIconLabelsInDrawer.setBlocking(false)
                    prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(false)
                    prefs2.enableLabelInDock.setBlocking(false)
                }
                "dense" -> {
                    prefs.workspaceColumns.set(5)
                    prefs.workspaceRows.set(6)
                    prefs.hotseatColumns.set(5)
                    prefs.hotseatRows.set(1)
                    prefs.dockPages.set(2)
                    prefs.folderRows.set(3, idp.closestProfile)
                    runBlocking {
                        prefs2.drawerColumns.set(5, idp.closestProfile)
                        prefs2.drawerColumnsUnfolded.set(6, idp.closestProfile)
                        prefs2.folderColumns.set(3, idp.closestProfile)
                    }
                    prefs2.iconShape.setBlocking(IconShape.Circle)
                    prefs2.folderShape.setBlocking(IconShape.Circle)
                    prefs2.roundedWidgets.setBlocking(true)
                    prefs2.alwaysShowPageIndicator.setBlocking(true)
                    prefs2.searchBarAtBottom.setBlocking(true)
                    prefs2.showIconLabelsOnHomeScreen.setBlocking(true)
                    prefs2.showIconLabelsInDrawer.setBlocking(true)
                    prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(true)
                    prefs2.enableLabelInDock.setBlocking(false)
                }
                "fold" -> {
                    prefs.workspaceColumns.set(5)
                    prefs.workspaceRows.set(6)
                    prefs.hotseatColumns.set(4)
                    prefs.hotseatRows.set(1)
                    prefs.dockPages.set(1)
                    prefs.folderRows.set(3, idp.closestProfile)
                    runBlocking {
                        prefs2.drawerColumns.set(4, idp.closestProfile)
                        prefs2.drawerColumnsUnfolded.set(6, idp.closestProfile)
                        prefs2.folderColumns.set(3, idp.closestProfile)
                    }
                    prefs2.iconShape.setBlocking(IconShape.Circle)
                    prefs2.folderShape.setBlocking(IconShape.Circle)
                    prefs2.roundedWidgets.setBlocking(true)
                    prefs2.alwaysShowPageIndicator.setBlocking(true)
                    prefs2.searchBarAtBottom.setBlocking(true)
                    prefs2.showIconLabelsOnHomeScreen.setBlocking(true)
                    prefs2.showIconLabelsInDrawer.setBlocking(true)
                    prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(true)
                    prefs2.enableLabelInDock.setBlocking(false)
                }
                else -> return false
            }
            return true
        } finally {
            prefs2.endPresetBatch()
        }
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
            put("roundedWidgets", prefs2.roundedWidgets.firstCached())
            put("alwaysShowPageIndicator", prefs2.alwaysShowPageIndicator.firstCached())
            put("searchBarAtBottom", prefs2.searchBarAtBottom.firstCached())
            put("showIconLabelsOnHomeScreen", prefs2.showIconLabelsOnHomeScreen.firstCached())
            put("showIconLabelsInDrawer", prefs2.showIconLabelsInDrawer.firstCached())
            put("showIconLabelsOnHomeScreenFolder", prefs2.showIconLabelsOnHomeScreenFolder.firstCached())
            put("enableLabelInDock", prefs2.enableLabelInDock.firstCached())
        }
    }

    private fun restore(context: Context, json: JSONObject): Boolean {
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
            runBlocking {
                prefs2.drawerColumns.set(json.getInt("drawerColumns"), idp.closestProfile)
                prefs2.drawerColumnsUnfolded.set(json.getInt("drawerColumnsUnfolded"), idp.closestProfile)
                prefs2.folderColumns.set(json.getInt("folderColumns"), idp.closestProfile)
            }
            IconShape.fromString(json.getString("iconShape"), context)
                ?.let { prefs2.iconShape.setBlocking(it) }
            IconShape.fromString(json.getString("folderShape"), context)
                ?.let { prefs2.folderShape.setBlocking(it) }
            prefs2.roundedWidgets.setBlocking(json.getBoolean("roundedWidgets"))
            prefs2.alwaysShowPageIndicator.setBlocking(json.getBoolean("alwaysShowPageIndicator"))
            prefs2.searchBarAtBottom.setBlocking(json.getBoolean("searchBarAtBottom"))
            prefs2.showIconLabelsOnHomeScreen.setBlocking(json.getBoolean("showIconLabelsOnHomeScreen"))
            prefs2.showIconLabelsInDrawer.setBlocking(json.getBoolean("showIconLabelsInDrawer"))
            prefs2.showIconLabelsOnHomeScreenFolder.setBlocking(json.getBoolean("showIconLabelsOnHomeScreenFolder"))
            prefs2.enableLabelInDock.setBlocking(json.getBoolean("enableLabelInDock"))
            return true
        } catch (t: Throwable) {
            return false
        } finally {
            prefs2.endPresetBatch()
        }
    }

    private fun undoFile(context: Context): File = File(context.filesDir, "undo/launcher_preset.json")
}
