/*
 * Copyright 2026, Unbolt Inc.
 * Licensed under the Apache License, Version 2.0.
 */
package com.unbolt.home.backup

import android.content.Context
import com.unbolt.home.launcher.LauncherFiles
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Saved looks — the PolyQon "saved theme" idea for the launcher.
 *
 * A look is the launcher's own settings files (prefs, prefs DB and its
 * DataStore) zipped into app storage. Applying one copies those files back and
 * restarts the launcher, which is the same mechanism the backup/restore screen
 * uses. The home layout database is deliberately NOT included: it is live while
 * the launcher runs and copying it underneath the process corrupts it.
 */
object LookPresets {
    private const val DIR = "look-presets"
    private const val EXT = ".unboltlook"

    // Same keys the backup uses; they are private there, so they are named here.
    private val files = listOf(
        "${LauncherFiles.SHARED_PREFERENCES_KEY}.xml",
        "preferences",
        "preferences.preferences_pb",
    )

    fun dir(context: Context): File =
        File(context.filesDir, DIR).apply { mkdirs() }

    fun list(context: Context): List<File> =
        dir(context).listFiles { f -> f.isFile && f.name.endsWith(EXT) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()

    suspend fun save(context: Context, name: String): File = withContext(Dispatchers.IO) {
        val safe = name.trim().ifEmpty { "Look" }.replace(Regex("[^A-Za-z0-9 _-]"), "").take(40)
        val out = File(dir(context), safe + EXT)
        val source = UnboltHomeBackup.getFiles(context, forRestore = false)
        ZipOutputStream(FileOutputStream(out).buffered()).use { zip ->
            files.forEach { key ->
                val f = source[key] ?: return@forEach
                if (!f.exists()) return@forEach
                zip.putNextEntry(ZipEntry(key))
                FileInputStream(f).use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        out
    }

    suspend fun apply(context: Context, preset: File): Boolean = withContext(Dispatchers.IO) {
        if (!preset.exists()) return@withContext false
        val dest = UnboltHomeBackup.getFiles(context, forRestore = false)
        ZipInputStream(FileInputStream(preset).buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val target = dest[entry.name] ?: continue
                target.parentFile?.mkdirs()
                FileOutputStream(target).use { zip.copyTo(it) }
                zip.closeEntry()
            }
        }
        true
    }

    fun delete(preset: File): Boolean = preset.delete()
}
