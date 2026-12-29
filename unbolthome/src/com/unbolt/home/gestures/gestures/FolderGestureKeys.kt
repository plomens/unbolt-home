// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.gestures

import android.content.ComponentName
import android.content.Context
import android.os.Process
import com.unbolt.home.launcher.model.data.ItemInfo
import com.unbolt.home.launcher.util.ComponentKey

/**
 * Builds the [ComponentKey] that stores per-icon swipe gestures for a folder icon.
 *
 * Folder icons reuse the same preference map as app icons
 * (`PreferenceManager2.getGestureForAppCached`), so they need a stable pseudo component.
 * The container is part of the key because drawer folders and workspace folders live in
 * different databases and their numeric ids are allowed to collide.
 */
object FolderGestureKeys {

    private const val KEY_PACKAGE = "com.unbolt.home.gestures.folder"
    private const val KIND_WORKSPACE = "workspace"
    private const val KIND_DRAWER = "drawer"

    /** Key for a folder whose [ItemInfo.container] is known (workspace or hotseat folder). */
    fun forFolderInfo(context: Context, info: ItemInfo?): ComponentKey? {
        if (info == null) return null
        return forFolderId(context, info.id, info.container == ItemInfo.NO_ID)
    }

    /**
     * Key for a folder id.
     *
     * @param isDrawerFolder true for app-drawer folders (they are stored outside the favourites
     *   table, so their ids must not be mixed with workspace folder ids).
     */
    fun forFolderId(context: Context, folderId: Int, isDrawerFolder: Boolean): ComponentKey? {
        if (folderId == ItemInfo.NO_ID) return null
        return ComponentKey(
            ComponentName(context.packageName, "$KEY_PACKAGE.${kind(isDrawerFolder)}.$folderId"),
            Process.myUserHandle(),
        )
    }

    private fun kind(isDrawerFolder: Boolean) = if (isDrawerFolder) KIND_DRAWER else KIND_WORKSPACE
}
