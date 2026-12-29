// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.backup

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Process
import android.util.Log
import com.unbolt.home.DeviceProfileOverrides
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.launcher.GridType
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.LauncherSettings.Favorites
import com.unbolt.home.launcher.model.DatabaseHelper
import com.unbolt.home.launcher.model.DeviceGridState
import com.unbolt.home.launcher.model.ModelDbController
import com.unbolt.home.launcher.pm.UserCache
import com.unbolt.home.launcher.provider.RestoreDbTask
import com.unbolt.home.launcher.shortcuts.ShortcutKey
import com.unbolt.home.launcher.shortcuts.ShortcutRequest
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URISyntaxException
import java.util.UUID
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.unbolt.home.launcher.BuildConfig

class NovaBackupConverter(
    private val context: Context,
    private val uri: Uri,
) {

    companion object {
        private const val TAG = "NovaBackupConverter"
        private const val NOVA_XML = "nova.xml"
        private const val NOVA_DB = "nova.db"
        private const val NOVA_CONTAINER_DESKTOP = -100
        private const val NOVA_CONTAINER_HOTSEAT = -101
        private const val FOLDER_PAGE_RANK_OFFSET = 1_000
        private const val FOLDER_ROW_RANK_OFFSET = 100
        private const val NOVA_TEMP_DIR_PREFIX = "nova_"
        private const val NOVA_WORKSPACE_DB = "nova_workspace.db"
        private const val NOVA_TABLE_FAVORITES = "favorites"
        private const val NOVA_XML_TAG_STRING = "string"
        private const val NOVA_XML_TAG_INT = "int"
        private const val NOVA_XML_ATTR_NAME = "name"
        private const val NOVA_XML_ATTR_VALUE = "value"
        private const val NOVA_XML_KEY_DESKTOP_GRID = "desktop_grid"
        private const val NOVA_XML_KEY_ICON_PACK = "theme_icon_pack"
        private const val NOVA_XML_KEY_DOCK_COLS = "dock_grid_cols"
        private const val NOVA_ICON_PACK_MIN_PARTS = 3
        private const val NOVA_ICON_PACK_PACKAGE_INDEX = 2
        private const val NOVA_COL_ID = "_id"
        private const val NOVA_COL_CONTAINER = "container"
        private const val NOVA_COL_ITEM_TYPE = "itemType"
        private const val NOVA_COL_TITLE = "title"
        private const val NOVA_COL_INTENT = "intent"
        private const val NOVA_COL_CELL_X = "cellX"
        private const val NOVA_COL_CELL_Y = "cellY"
        private const val NOVA_COL_SCREEN = "screen"
        private const val NOVA_COL_SPAN_X = "spanX"
        private const val NOVA_COL_SPAN_Y = "spanY"
        private const val NOVA_COL_ICON = "icon"
        private const val NOVA_COL_APP_WIDGET_PROVIDER = "appWidgetProvider"
        private const val NOVA_SMART_FOLDER_MARKER = "FOLDER%3A-"

        /*
         * Nova keeps the members of a drawer group in a separate table instead of in
         * `favorites` rows, so a drawer-group folder imported straight from `favorites`
         * comes back empty. The exact schema differs between Nova versions, so the table
         * and the relevant columns are discovered at runtime instead of being hardcoded.
         */
        private const val NOVA_TABLE_APP_GROUPS = "appgroups"
        private const val NOVA_TABLE_DRAWER_GROUP = "drawer_group"
        private val NOVA_GROUP_COLUMN_CANDIDATES = listOf(
            "appgroup_id",
            "app_group_id",
            "drawer_group_id",
            "group_id",
            "category_id",
            "category",
            "appgroup",
            "app_group",
        )
        private val NOVA_PACKAGE_COLUMN_CANDIDATES = listOf(
            "package",
            "package_name",
            "packageName",
            "component",
            "component_name",
            "componentName",
            "intent",
        )
        private const val NOVA_FOLDER_GRID_COLUMNS = 4
    }

    private val novaGridRegex = Regex("(\\d+)x(\\d+)")

    data class NovaBackupInfo(
        val columns: Int?,
        val rows: Int?,
        val hotseatCount: Int?,
        val appCount: Int,
        val widgetCount: Int,
        val folderCount: Int,
        val shortcutCount: Int,
        val iconPackPackage: String?,
        val iconPackLabel: String?,
    )

    /**
     * Result of a completed import, shown on the restore result screen so the user can see
     * exactly what came across from Nova and what was left behind.
     */
    data class NovaImportSummary(
        val importedApps: Int = 0,
        val importedWidgets: Int = 0,
        val importedFolders: Int = 0,
        val importedShortcuts: Int = 0,
        /** Items placed inside folders, including drawer-group folder contents. */
        val importedFolderItems: Int = 0,
        /** Nova items that have no Unbolt Home equivalent (e.g. unmatched drawer groups). */
        val skippedItems: Int = 0,
        /** Folders whose contents had to be rebuilt from Nova's drawer-group table. */
        val drawerGroupFoldersRestored: Int = 0,
    ) {
        val totalImported: Int
            get() = importedApps + importedWidgets + importedFolders + importedShortcuts +
                importedFolderItems
    }

    private class ImportCounts {
        var apps = 0
        var widgets = 0
        var folders = 0
        var shortcuts = 0
        var folderItems = 0
        var skipped = 0
        var drawerGroupFoldersRestored = 0

        fun toSummary() = NovaImportSummary(
            importedApps = apps,
            importedWidgets = widgets,
            importedFolders = folders,
            importedShortcuts = shortcuts,
            importedFolderItems = folderItems,
            skippedItems = skipped,
            drawerGroupFoldersRestored = drawerGroupFoldersRestored,
        )
    }

    private data class CreatedRestoredDb(
        val summary: NovaImportSummary,
        val importedDeepShortcuts: Map<String, Set<String>>,
    )

    private data class NovaConfig(
        val columns: Int?,
        val rows: Int?,
        val dockCols: Int?,
        val iconPackPackage: String?,
    )

    private data class ItemCounts(
        val apps: Int,
        val widgets: Int,
        val folders: Int,
        val shortcuts: Int,
    )

    private data class ImportedDeepShortcut(
        val packageName: String,
        val shortcutId: String,
    ) {
        fun toLauncherIntentUri(): String = ShortcutKey.makeIntent(shortcutId, packageName).toUri(0)
    }

    suspend fun parseInfo(): NovaBackupInfo = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "$NOVA_TEMP_DIR_PREFIX${UUID.randomUUID()}")
        tempDir.mkdirs()

        try {
            extractFromZip(uri, tempDir, setOf(NOVA_XML, NOVA_DB))

            val xmlFile = File(tempDir, NOVA_XML)
            val dbFile = File(tempDir, NOVA_DB)
            require(xmlFile.exists() && dbFile.exists()) { "Missing $NOVA_XML or $NOVA_DB" }

            val novaConfig = parseNovaConfig(xmlFile)
            val (apps, widgets, folders, shortcuts) = countItems(dbFile)

            NovaBackupInfo(
                columns = novaConfig.columns,
                rows = novaConfig.rows,
                hotseatCount = novaConfig.dockCols,
                appCount = apps,
                widgetCount = widgets,
                folderCount = folders,
                shortcutCount = shortcuts,
                iconPackPackage = novaConfig.iconPackPackage,
                iconPackLabel = novaConfig.iconPackPackage?.let { packageName ->
                    resolveIconPackLabel(packageName)
                },
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    suspend fun convertAndRestore(info: NovaBackupInfo): NovaImportSummary = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "$NOVA_TEMP_DIR_PREFIX${UUID.randomUUID()}")
        tempDir.mkdirs()

        try {
            extractFromZip(uri, tempDir, setOf(NOVA_DB))

            val novaDbFile = File(tempDir, NOVA_DB)
            require(novaDbFile.exists()) { "Missing $NOVA_DB" }

            val stagedDbFile = File(tempDir, NOVA_WORKSPACE_DB)
            val created = createRestoredDb(novaDbFile, stagedDbFile)
            val importedDeepShortcuts = created.importedDeepShortcuts

            val columns = info.columns
            val rows = info.rows
            val hotseatCount = info.hotseatCount
            if (columns != null && rows != null && hotseatCount != null) {
                val gridInfo = DeviceProfileOverrides.DBGridInfo(
                    numHotseatColumns = hotseatCount,
                    numRows = rows,
                    numColumns = columns,
                )
                val gridState = DeviceGridState(
                    columns,
                    rows,
                    hotseatCount,
                    InvariantDeviceProfile.TYPE_PHONE,
                    gridInfo.dbFile,
                    GridType.GRID_TYPE_ANY,
                )
                gridState.writeToPrefs(context, true)
                gridState.writeToPrefs(context)
                InvariantDeviceProfile.INSTANCE.get(context).dbFile = gridInfo.dbFile
            }
            writeGridToUnboltHomePrefs(info)

            val restoredDbFile = context.getDatabasePath(UnboltHomeBackup.RESTORED_DB_FILE_NAME)
            restoredDbFile.parentFile?.mkdirs()
            stagedDbFile.copyTo(restoredDbFile, overwrite = true)

            val dbController = ModelDbController(context)
            RestoreDbTask.performRestore(context, dbController)

            pinImportedDeepShortcuts(importedDeepShortcuts)
            created.summary
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun resolveIconPackLabel(packageName: String): String = try {
        val pm = context.packageManager
        pm.getApplicationInfo(packageName, 0).loadLabel(pm).toString()
    } catch (_: PackageManager.NameNotFoundException) {
        packageName
    }

    private fun writeGridToUnboltHomePrefs(info: NovaBackupInfo) {
        val prefs = PreferenceManager.getInstance(context)
        prefs.sp.edit().apply {
            info.columns?.let { putInt(prefs.workspaceColumns.key, it) }
            info.rows?.let { putInt(prefs.workspaceRows.key, it) }
            info.hotseatCount?.let { putInt(prefs.hotseatColumns.key, it) }
            info.iconPackPackage?.let { putString(prefs.iconPackPackage.key, it) }
        }.commit()
    }

    private fun parseNovaConfig(xmlFile: File): NovaConfig {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(xmlFile)
        val root = doc.documentElement
        var columns: Int? = null
        var rows: Int? = null
        var dockCols: Int? = null
        var iconPackPackage: String? = null

        val stringNodes = root.getElementsByTagName(NOVA_XML_TAG_STRING)
        for (i in 0 until stringNodes.length) {
            val node = stringNodes.item(i)
            val name = node.attributes.getNamedItem(NOVA_XML_ATTR_NAME)?.nodeValue ?: continue
            val text = node.textContent ?: continue
            when (name) {
                NOVA_XML_KEY_DESKTOP_GRID -> {
                    val match = novaGridRegex.find(text) ?: continue
                    rows = match.groupValues[1].toIntOrNull() ?: continue
                    columns = match.groupValues[2].toIntOrNull() ?: continue
                }

                NOVA_XML_KEY_ICON_PACK -> {
                    val parts = text.split(":")
                    if (parts.size >= NOVA_ICON_PACK_MIN_PARTS) iconPackPackage = parts[NOVA_ICON_PACK_PACKAGE_INDEX]
                }
            }
        }

        val intNodes = root.getElementsByTagName(NOVA_XML_TAG_INT)
        for (i in 0 until intNodes.length) {
            val node = intNodes.item(i)
            val name = node.attributes.getNamedItem(NOVA_XML_ATTR_NAME)?.nodeValue ?: continue
            val value = node.attributes.getNamedItem(NOVA_XML_ATTR_VALUE)?.nodeValue?.toIntOrNull() ?: continue
            if (name == NOVA_XML_KEY_DOCK_COLS) dockCols = value
        }

        return NovaConfig(columns, rows, dockCols, iconPackPackage)
    }

    private fun countItems(dbFile: File): ItemCounts {
        val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        return db.use {
            it.rawQuery(
                """SELECT $NOVA_COL_ITEM_TYPE, COUNT(*) FROM $NOVA_TABLE_FAVORITES
                    WHERE $NOVA_COL_ITEM_TYPE != -1
                    AND ($NOVA_COL_CONTAINER = $NOVA_CONTAINER_DESKTOP
                        OR $NOVA_COL_CONTAINER = $NOVA_CONTAINER_HOTSEAT
                        OR $NOVA_COL_CONTAINER >= 0
                        OR $NOVA_COL_CONTAINER <= -200)
                    GROUP BY $NOVA_COL_ITEM_TYPE""",
                null,
            ).use { cursor ->
                var apps = 0
                var widgets = 0
                var folders = 0
                var shortcuts = 0
                while (cursor.moveToNext()) {
                    val type = cursor.getInt(0)
                    val count = cursor.getInt(1)
                    when (type) {
                        Favorites.ITEM_TYPE_APPLICATION -> apps += count
                        Favorites.ITEM_TYPE_APPWIDGET, Favorites.ITEM_TYPE_CUSTOM_APPWIDGET -> widgets += count
                        Favorites.ITEM_TYPE_FOLDER -> folders += count
                        Favorites.ITEM_TYPE_SHORTCUT, Favorites.ITEM_TYPE_DEEP_SHORTCUT -> shortcuts += count
                    }
                }
                ItemCounts(apps, widgets, folders, shortcuts)
            }
        }
    }

    private fun createRestoredDb(
        novaDbFile: File,
        targetDbFile: File,
    ): CreatedRestoredDb {
        val profileId = UserCache.INSTANCE.get(context)
            .getSerialNumberForUser(Process.myUserHandle())
        val importedDeepShortcuts = mutableMapOf<String, MutableSet<String>>()
        val counts = ImportCounts()

        val targetDb = SQLiteDatabase.openOrCreateDatabase(targetDbFile, null)
        targetDb.use { db ->
            db.version = DatabaseHelper.SCHEMA_VERSION
            Favorites.addTableToDb(db, profileId, false)

            val novaDb = SQLiteDatabase.openDatabase(
                novaDbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            novaDb.use { src ->
                db.beginTransaction()
                try {
                    insertNovaItems(src, db, profileId, importedDeepShortcuts, counts)
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
        }
        return CreatedRestoredDb(
            summary = counts.toSummary(),
            importedDeepShortcuts = importedDeepShortcuts
                .mapValues { (_, shortcutIds) -> shortcutIds.toSet() },
        )
    }

    private fun insertNovaItems(
        src: SQLiteDatabase,
        db: SQLiteDatabase,
        profileId: Long,
        importedDeepShortcuts: MutableMap<String, MutableSet<String>>,
        counts: ImportCounts,
    ) {
        val smartFolderMap = buildSmartFolderMap(src)
        // Folder ids that already received a child from the favourites table. Any smart
        // folder missing here has its contents stored in Nova's drawer-group tables only.
        val foldersWithContents = mutableSetOf<Int>()

        src.rawQuery(
            "SELECT * FROM $NOVA_TABLE_FAVORITES WHERE $NOVA_COL_ITEM_TYPE != -1",
            null,
        ).use { cursor ->
            val now = System.currentTimeMillis()

            while (cursor.moveToNext()) {
                val novaId = cursor.getInt(cursor.getColumnIndexOrThrow(NOVA_COL_ID))
                val novaContainer = cursor.getInt(cursor.getColumnIndexOrThrow(NOVA_COL_CONTAINER))
                val itemType = cursor.getInt(cursor.getColumnIndexOrThrow(NOVA_COL_ITEM_TYPE))

                val isDesktop = novaContainer == NOVA_CONTAINER_DESKTOP
                val isHotseat = novaContainer == NOVA_CONTAINER_HOTSEAT
                val isFolderChild = novaContainer >= 0
                val isSmartFolderChild = novaContainer in smartFolderMap

                if (!isDesktop && !isHotseat && !isFolderChild && !isSmartFolderChild) {
                    // Drawer-group members referenced by an unknown group have nowhere to go.
                    if (novaContainer < NOVA_CONTAINER_HOTSEAT) counts.skipped++
                    continue
                }

                val container = when {
                    isDesktop -> Favorites.CONTAINER_DESKTOP
                    isHotseat -> Favorites.CONTAINER_HOTSEAT
                    isSmartFolderChild -> smartFolderMap.getValue(novaContainer)
                    else -> novaContainer
                }

                val title = getStringOrNull(cursor, NOVA_COL_TITLE)
                val rawIntent = getStringOrNull(cursor, NOVA_COL_INTENT)
                val importedDeepShortcut = if (itemType == Favorites.ITEM_TYPE_DEEP_SHORTCUT) {
                    parseNovaDeepShortcut(rawIntent)?.also { shortcut ->
                        importedDeepShortcuts.getOrPut(shortcut.packageName) { mutableSetOf() }
                            .add(shortcut.shortcutId)
                    }
                } else {
                    null
                }
                val intent = importedDeepShortcut?.toLauncherIntentUri() ?: rawIntent
                val cellX = cursor.getDouble(cursor.getColumnIndexOrThrow(NOVA_COL_CELL_X)).toInt()
                val cellY = cursor.getDouble(cursor.getColumnIndexOrThrow(NOVA_COL_CELL_Y)).toInt()
                val screen = if (isHotseat) cellX else cursor.getInt(cursor.getColumnIndexOrThrow(NOVA_COL_SCREEN))
                val spanX = cursor.getDouble(cursor.getColumnIndexOrThrow(NOVA_COL_SPAN_X)).toInt().coerceAtLeast(1)
                val spanY = cursor.getDouble(cursor.getColumnIndexOrThrow(NOVA_COL_SPAN_Y)).toInt().coerceAtLeast(1)
                val icon = getBlobOrNull(cursor, NOVA_COL_ICON)
                val appWidgetProvider = getStringOrNull(cursor, NOVA_COL_APP_WIDGET_PROVIDER)
                val rank = when {
                    isFolderChild || isSmartFolderChild -> calculateFolderRank(screen, cellX, cellY)
                    isHotseat -> screen
                    else -> 0
                }

                db.execSQL(
                    """INSERT INTO favorites (
                        _id, title, intent, container, screen, cellX, cellY,
                        spanX, spanY, itemType, appWidgetId, icon,
                        appWidgetProvider, modified, restored, profileId,
                        rank, options, appWidgetSource
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, -1, ?, ?, ?, 0, ?, ?, 0, -1)""",
                    arrayOf(
                        novaId,
                        title,
                        intent,
                        container,
                        screen,
                        cellX,
                        if (isHotseat) 0 else cellY,
                        spanX,
                        spanY,
                        itemType,
                        icon,
                        appWidgetProvider,
                        now,
                        profileId,
                        rank,
                    ),
                )

                when (itemType) {
                    Favorites.ITEM_TYPE_APPLICATION -> counts.apps++
                    Favorites.ITEM_TYPE_APPWIDGET,
                    Favorites.ITEM_TYPE_CUSTOM_APPWIDGET -> counts.widgets++
                    Favorites.ITEM_TYPE_FOLDER -> counts.folders++
                    Favorites.ITEM_TYPE_SHORTCUT,
                    Favorites.ITEM_TYPE_DEEP_SHORTCUT -> counts.shortcuts++
                }
                if (isFolderChild || isSmartFolderChild) {
                    counts.folderItems++
                    foldersWithContents.add(container)
                }
            }

            importDrawerGroupFolderContents(
                src = src,
                db = db,
                profileId = profileId,
                now = now,
                smartFolderMap = smartFolderMap,
                foldersWithContents = foldersWithContents,
                counts = counts,
            )
        }
    }

    /**
     * Nova stores the members of a drawer group in its own table, so a workspace folder that
     * points at a drawer group (`FOLDER:-20X`) arrives empty when only `favorites` is read.
     * For every such folder that received no children above, rebuild its contents from the
     * drawer-group table. Folders that already had contents are left untouched.
     */
    private fun importDrawerGroupFolderContents(
        src: SQLiteDatabase,
        db: SQLiteDatabase,
        profileId: Long,
        now: Long,
        smartFolderMap: Map<Int, Int>,
        foldersWithContents: Set<Int>,
        counts: ImportCounts,
    ) {
        if (smartFolderMap.isEmpty()) return

        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
        val user = Process.myUserHandle()

        for ((categoryId, folderId) in smartFolderMap) {
            if (folderId in foldersWithContents) continue

            val packages = queryDrawerGroupPackages(src, categoryId)
            if (packages.isEmpty()) {
                if (BuildConfig.DEBUG) Log.d(TAG, "No drawer-group members found for category $categoryId")
                continue
            }

            var rank = 0
            var insertedAny = false
            for (packageName in packages) {
                val activities = try {
                    launcherApps.getActivityList(packageName, user)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to resolve $packageName for drawer group $categoryId", e)
                    continue
                }
                val activity = activities.firstOrNull() ?: continue
                val intentUri = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .setComponent(activity.componentName)
                    .toUri(0)

                db.execSQL(
                    """INSERT INTO favorites (
                        title, intent, container, screen, cellX, cellY,
                        spanX, spanY, itemType, appWidgetId, icon,
                        appWidgetProvider, modified, restored, profileId,
                        rank, options, appWidgetSource
                    ) VALUES (?, ?, ?, 0, ?, ?, 1, 1, ?, -1, NULL, NULL, ?, 0, ?, ?, 0, -1)""",
                    arrayOf<Any?>(
                        activity.label?.toString(),
                        intentUri,
                        folderId,
                        rank % NOVA_FOLDER_GRID_COLUMNS,
                        rank / NOVA_FOLDER_GRID_COLUMNS,
                        Favorites.ITEM_TYPE_APPLICATION,
                        now,
                        profileId,
                        rank,
                    ),
                )
                rank++
                counts.folderItems++
                insertedAny = true
            }
            if (insertedAny) {
                counts.drawerGroupFoldersRestored++
            } else {
                if (BuildConfig.DEBUG) Log.d(TAG, "Drawer group $categoryId resolved no launchable activities")
            }
        }
    }

    /**
     * Reads the members of a Nova drawer group. The table name and its column names vary
     * between Nova versions, so both are discovered at runtime and any lookup failure just
     * yields an empty list (the import then behaves exactly as before).
     */
    private fun queryDrawerGroupPackages(src: SQLiteDatabase, categoryId: Int): List<String> {
        val columns = tableColumns(src, NOVA_TABLE_APP_GROUPS) ?: return emptyList()
        val groupColumns = NOVA_GROUP_COLUMN_CANDIDATES.filter { it in columns }
        val packageColumns = NOVA_PACKAGE_COLUMN_CANDIDATES.filter { it in columns }
        if (groupColumns.isEmpty() || packageColumns.isEmpty()) return emptyList()

        val groupNames = drawerGroupNames(src, categoryId)

        for (groupColumn in groupColumns) {
            for (packageColumn in packageColumns) {
                val packages = queryPackages(src, NOVA_TABLE_APP_GROUPS, groupColumn, packageColumn, categoryId)
                if (packages.isNotEmpty()) return packages

                for (groupName in groupNames) {
                    val byName = queryPackages(
                        src,
                        NOVA_TABLE_APP_GROUPS,
                        groupColumn,
                        packageColumn,
                        groupName,
                    )
                    if (byName.isNotEmpty()) return byName
                }
            }
        }
        return emptyList()
    }

    private fun queryPackages(
        src: SQLiteDatabase,
        table: String,
        groupColumn: String,
        packageColumn: String,
        groupValue: Any,
    ): List<String> {
        val packages = linkedSetOf<String>()
        try {
            src.rawQuery(
                "SELECT $packageColumn FROM $table WHERE $groupColumn = ?",
                arrayOf(groupValue.toString()),
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    extractPackageName(cursor.getString(0))?.let { packages.add(it) }
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "drawer group query failed ($table.$groupColumn/$packageColumn)", e)
            return emptyList()
        }
        return packages.toList()
    }

    /**
     * Drawer-group members are normally stored as bare package names, but some Nova versions
     * store a flattened component or an intent URI instead. Reduce all of them to a package.
     */
    private fun extractPackageName(rawValue: String?): String? {
        val value = rawValue?.trim().orEmpty()
        if (value.isEmpty()) return null
        if (value.startsWith("#Intent;") || value.startsWith("intent:")) {
            return try {
                Intent.parseUri(value, 0).`package`
                    ?: Intent.parseUri(value, 0).component?.packageName
            } catch (_: URISyntaxException) {
                null
            }
        }
        if (value.contains('/')) return value.substringBefore('/')
        return value
    }

    private fun drawerGroupNames(src: SQLiteDatabase, categoryId: Int): List<String> {
        val columns = tableColumns(src, NOVA_TABLE_DRAWER_GROUP) ?: return emptyList()
        val nameColumn = listOf("name", "title", "label").firstOrNull { it in columns }
            ?: return emptyList()
        val idColumn = listOf("_id", "id", "group_id", "appgroup_id").firstOrNull { it in columns }
            ?: return emptyList()
        return try {
            src.rawQuery(
                "SELECT $nameColumn FROM $NOVA_TABLE_DRAWER_GROUP WHERE $idColumn = ?",
                arrayOf(categoryId.toString()),
            ).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) {
                        cursor.getString(0)?.takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "drawer group name lookup failed", e)
            emptyList()
        }
    }

    /** Returns the column names of [table], or null when the table does not exist. */
    private fun tableColumns(src: SQLiteDatabase, table: String): Set<String>? {
        val exists = try {
            src.rawQuery(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?",
                arrayOf(table),
            ).use { it.moveToFirst() }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "sqlite_master lookup failed for $table", e)
            false
        }
        if (!exists) return null

        return try {
            src.rawQuery("PRAGMA table_info($table)", null).use { cursor ->
                buildSet {
                    while (cursor.moveToNext()) {
                        cursor.getString(cursor.getColumnIndexOrThrow("name"))?.let { add(it) }
                    }
                }
            }
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.d(TAG, "PRAGMA table_info failed for $table", e)
            null
        }
    }

    private fun pinImportedDeepShortcuts(importedDeepShortcuts: Map<String, Set<String>>) {
        if (importedDeepShortcuts.isEmpty()) return

        val launcherApps = context.getSystemService(LauncherApps::class.java) ?: return
        val user = Process.myUserHandle()

        importedDeepShortcuts.forEach { (packageName, shortcutIds) ->
            val pinnedShortcutIds = linkedSetOf<String>()
            val currentPinnedShortcuts = ShortcutRequest(context, user)
                .forPackage(packageName)
                .query(ShortcutRequest.PINNED or LauncherApps.ShortcutQuery.FLAG_GET_KEY_FIELDS_ONLY)
            if (currentPinnedShortcuts.wasSuccess()) {
                currentPinnedShortcuts.mapTo(pinnedShortcutIds) { it.id }
            }
            pinnedShortcutIds.addAll(shortcutIds)

            try {
                launcherApps.pinShortcuts(packageName, pinnedShortcutIds.toList(), user)
            } catch (e: SecurityException) {
                Log.w(TAG, "Failed to pin imported deep shortcuts for $packageName", e)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "Failed to pin imported deep shortcuts for $packageName", e)
            }
        }
    }

    private fun getStringOrNull(cursor: android.database.Cursor, column: String): String? {
        val idx = cursor.getColumnIndex(column)
        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getString(idx) else null
    }

    private fun getBlobOrNull(cursor: android.database.Cursor, column: String): ByteArray? {
        val idx = cursor.getColumnIndex(column)
        return if (idx >= 0 && !cursor.isNull(idx)) cursor.getBlob(idx) else null
    }

    private fun extractFromZip(uri: Uri, destDir: File, fileNames: Set<String>) {
        val pfd = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalStateException("Unable to open backup URI")
        val destCanonical = destDir.canonicalPath
        pfd.use {
            FileInputStream(it.fileDescriptor).use { fis ->
                ZipInputStream(fis).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory && entry.name in fileNames) {
                            val outFile = File(destDir, entry.name)
                            require(outFile.canonicalPath.startsWith(destCanonical + File.separator)) {
                                "Zip entry outside target dir: ${entry.name}"
                            }
                            outFile.parentFile?.mkdirs()
                            FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                        }
                        entry = zis.nextEntry
                    }
                }
            }
        }
    }

    private fun calculateFolderRank(screen: Int, cellX: Int, cellY: Int): Int {
        return (screen * FOLDER_PAGE_RANK_OFFSET) + (cellY * FOLDER_ROW_RANK_OFFSET) + cellX
    }

    /**
     * Get smart folder header rows from favorites table and builds a mapping from the smart folder
     * container ID (-20X) to the folder row's _id.
     *
     * X being category ID that are defined in drawer_group table
     */
    private fun buildSmartFolderMap(src: SQLiteDatabase): Map<Int, Int> {
        val map = mutableMapOf<Int, Int>()
        src.rawQuery(
            """SELECT $NOVA_COL_ID, $NOVA_COL_INTENT FROM $NOVA_TABLE_FAVORITES
                WHERE $NOVA_COL_ITEM_TYPE = ${Favorites.ITEM_TYPE_FOLDER}
                AND $NOVA_COL_CONTAINER = $NOVA_CONTAINER_DESKTOP
                AND $NOVA_COL_INTENT LIKE '%$NOVA_SMART_FOLDER_MARKER%'""",
            null,
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val folderId = cursor.getInt(0)
                val intentUri = cursor.getString(1) ?: continue
                val smartContainerId = extractSmartFolderContainerId(intentUri)
                if (smartContainerId != null) {
                    map[smartContainerId] = folderId
                }
            }
        }
        return map
    }

    /**
     * Get smart folder container ID from a Nova folder intent URI.
     * `#Intent;component=com.teslacoilsw.launcher/FOLDER%3A-208;end` -> -208
     */
    private fun extractSmartFolderContainerId(intentUri: String): Int? {
        val marker = "FOLDER%3A"
        val idx = intentUri.indexOf(marker)
        if (idx < 0) return null
        val afterMarker = intentUri.substring(idx + marker.length)
        val numStr = afterMarker.takeWhile { it == '-' || it.isDigit() }
        return numStr.toIntOrNull()
    }

    private fun parseNovaDeepShortcut(intentUri: String?): ImportedDeepShortcut? {
        if (intentUri.isNullOrEmpty()) return null

        val intent = try {
            Intent.parseUri(intentUri, 0)
        } catch (_: URISyntaxException) {
            return null
        }

        val packageName = intent.`package` ?: intent.component?.packageName ?: return null
        val shortcutId = intent.getStringExtra(ShortcutKey.EXTRA_SHORTCUT_ID) ?: return null
        return ImportedDeepShortcut(packageName, shortcutId)
    }

    /*
     * Glossary: drawer_group
     *
     * The drawer_group table define app drawer tabs (groups) in Nova.
     * This table is the following category from category_id in drawer_group table:
     * 1. null (known as: "Apps", for items that belong to main profile)
     * 2. null (known as: "Work", for items that belong to work profile)
     * 3. ENTERTAINMENT
     * 4. FINANCE
     * 5. FOOD
     * 6. GAMES
     * 7. SHOPPING
     * 8. SOCIAL
     * 9. TRAVEL
     *
     * Note: This table is related to the appgroups table which is a table that already assigns apps
     *       to these categories.
     *
     * Note: Nova assigns items to these categories by crowdsourcing,
     *       unlike our Flowerpot (v1) Azalea system that needs to be constantly updated manually.
     */
}
