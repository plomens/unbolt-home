// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.unbolt.home.backup.UnboltHomeBackup
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Safety copy taken before "Clear home screen". It uses the launcher's normal
 * full backup format, so the undo restores app positions, widgets and folders
 * as well as settings. It is kept in app-private files, not exported.
 */
object HomeScreenSafetyBackup {
    private const val FILE = "undo/clear_home.unbolthomebackup"

    fun hasBackup(context: Context): Boolean = file(context)
        .takeIf { it.exists() && it.length() > 0L }
        ?.exists()
        ?: false

    fun savedAt(context: Context): Long = file(context)
        .takeIf { it.exists() }
        ?.lastModified()
        ?: 0L

    suspend fun create(context: Context): Boolean = withContext(Dispatchers.IO) {
        val file = file(context)
        file.parentFile?.mkdirs()
        file.delete()
        val screenshot = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        try {
            UnboltHomeBackup.create(
                context = context,
                contents = UnboltHomeBackup.INCLUDE_LAYOUT_AND_SETTINGS,
                screenshotBitmap = screenshot,
                fileUri = Uri.fromFile(file),
            )
            file.exists() && file.length() > 0L
        } catch (t: Throwable) {
            file.delete()
            false
        } finally {
            screenshot.recycle()
        }
    }

    suspend fun restore(context: Context): Boolean = withContext(Dispatchers.IO) {
        val file = file(context)
        if (!file.exists()) return@withContext false
        runCatching {
            UnboltHomeBackup(context, Uri.fromFile(file))
                .restore(UnboltHomeBackup.INCLUDE_LAYOUT_AND_SETTINGS)
            file.delete()
            true
        }.getOrDefault(false)
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    private fun file(context: Context): File = File(context.filesDir, FILE)
}
