// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.deck

import android.content.Context
import android.util.Log
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.flowerpot.Flowerpot
import com.unbolt.home.launcher
import com.unbolt.home.launcherNullable
import com.unbolt.home.util.categorizeAppsWithSystemAndGoogle
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.model.ItemInstallQueue
import com.unbolt.home.launcher.model.ModelDbController
import com.unbolt.home.launcher.model.data.AppInfo
import com.unbolt.home.launcher.model.data.FolderInfo
import com.unbolt.home.launcher.provider.RestoreDbTask
import com.unbolt.home.launcher.util.ApplicationInfoWrapper
import com.unbolt.home.launcher.R
import java.io.File
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LawndeckManager(private val context: Context) {

    private val launcher = context.launcherNullable ?: UnboltHomeLauncher.instance?.launcher

    suspend fun enableLawndeck(
        onProgress: ((Int) -> Unit)? = null,
    ) = withContext(Dispatchers.IO) {
        val completionDeferred = CompletableDeferred<Unit>()

        if (!backupExists("bk")) createBackup("bk")
        if (backupExists("lawndeck")) {
            onProgress?.invoke(R.string.deck_progress_restoring)
            restoreBackup("lawndeck")
            completionDeferred.complete(Unit)
        } else {
            onProgress?.invoke(R.string.deck_progress_categorizing)
            addAllAppsToWorkspace(onProgress) {
                completionDeferred.complete(Unit)
            }
        }

        completionDeferred.await()
    }

    suspend fun disableLawndeck() = withContext(Dispatchers.IO) {
        if (backupExists("bk")) {
            createBackup("lawndeck")
            restoreBackup("bk")
        }
    }

    private fun createBackup(suffix: String) = runCatching {
        getDatabaseFiles(suffix).apply {
            db.copyTo(backupDb, overwrite = true)
            if (journal.exists()) journal.copyTo(backupJournal, overwrite = true)
        }
    }.onFailure { Log.e("LawndeckManager", "Failed to create backup: $suffix", it) }

    private fun restoreBackup(suffix: String) = runCatching {
        getDatabaseFiles(suffix).apply {
            backupDb.copyTo(db, overwrite = true)
            if (backupJournal.exists()) backupJournal.copyTo(journal, overwrite = true)
        }
        postRestoreActions()
    }.onFailure { Log.e("LawndeckManager", "Failed to restore backup: $suffix", it) }

    private fun getDatabaseFiles(suffix: String): DatabaseFiles {
        val idp = InvariantDeviceProfile.INSTANCE.get(context)
        val dbFile = context.getDatabasePath(idp.dbFile)
        return DatabaseFiles(
            db = dbFile,
            backupDb = File(dbFile.parent, "${suffix}_${idp.dbFile}"),
            journal = File(dbFile.parent, "${idp.dbFile}-journal"),
            backupJournal = File(dbFile.parent, "${suffix}_${idp.dbFile}-journal"),
        )
    }

    private fun backupExists(suffix: String): Boolean = getDatabaseFiles(suffix).backupDb.exists()

    private fun postRestoreActions() {
        ModelDbController(context).let { RestoreDbTask.performRestore(context, it) }
        MainScope().launch(Dispatchers.Main) {
            LauncherAppState.getInstance(context).model.forceReload()
        }
    }

    private fun addAllAppsToWorkspace(
        onProgress: ((Int) -> Unit)?,
        onComplete: (() -> Unit)?,
    ) {
        val apps = launcher?.mAppsView?.appsStore?.apps ?: return
        if (apps.isEmpty()) {
            onComplete?.invoke()
            return
        }

        onProgress?.invoke(R.string.deck_progress_categorizing)

        val validApps = apps.mapNotNull { it as? AppInfo }
        val finalCategorizedApps = categorizeAppsWithSystemAndGoogle(validApps, context)

        onProgress?.invoke(R.string.deck_progress_adding)

        val launcher = this.launcher ?: return
        val model = launcher.model

        // Collect folders to add and count single apps
        val foldersToAdd = mutableListOf<FolderInfo>()
        var singleAppCount = 0

        // Process each category
        finalCategorizedApps.forEach { (category, categoryApps) ->
            if (categoryApps.isEmpty()) return@forEach

            if (categoryApps.size == 1) {
                // Single app - add directly to workspace
                val app = categoryApps.first()
                ItemInstallQueue.INSTANCE.get(context).queueItem(app.targetPackage, app.user)
                singleAppCount++
            } else {
                // Multiple apps - create folder
                onProgress?.invoke(R.string.deck_progress_folder)
                val folderInfo = createFolderInfo(category, categoryApps)
                if (folderInfo != null) {
                    foldersToAdd.add(folderInfo)
                }
            }
        }

        // Add all folders with their items to workspace using custom task
        if (foldersToAdd.isNotEmpty()) {
            // Wait for folder task to complete
            model.enqueueModelUpdateTask(
                AddFoldersWithItemsTask(foldersToAdd) {
                    // Callback runs on UI thread from model task
                    // Also wait for ItemInstallQueue to finish for single apps
                    // ItemInstallQueue processes asynchronously, so we need to wait a bit
                    if (singleAppCount > 0) {
                        // Post to handler to give ItemInstallQueue time to process
                        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                            onComplete?.invoke()
                        }, 800) // Wait for queue to process
                    } else {
                        onComplete?.invoke()
                    }
                },
            )
        } else {
            // No folders, but may have single apps
            if (singleAppCount > 0) {
                // Give ItemInstallQueue time to process
                android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                    onComplete?.invoke()
                }, 800) // Wait for queue to process
            } else {
                onComplete?.invoke()
            }
        }
    }

    /**
     * Adds a newly installed app to the workspace with proper categorization.
     * This is called when a new app is installed and deck layout is enabled.
     *
     * @param packageName The package name of the newly installed app
     * @param user The user handle for the app
     * @param modelWriter The ModelWriter to use for database operations (must be called from model thread)
     * @param dataModel The BgDataModel to search for existing folders
     */
    fun addNewlyInstalledApp(
        packageName: String,
        user: android.os.UserHandle,
        modelWriter: com.unbolt.home.launcher.model.ModelWriter,
        dataModel: com.unbolt.home.launcher.model.BgDataModel,
    ) {
        // Get app info from LauncherApps directly (app might not be in all apps list yet)
        val launcherApps = context.getSystemService(android.content.pm.LauncherApps::class.java)
            ?: return
        val activities = launcherApps.getActivityList(packageName, user)
        if (activities.isEmpty()) return

        val activityInfo = activities[0]
        val appInfo = AppInfo(context, activityInfo, user)

        val intent = appInfo.intent

        // Determine category: Google Apps > System Apps > Flowerpot categories
        val category = when {
            packageName.startsWith("com.google.") -> "Google Apps"

            intent != null && ApplicationInfoWrapper(context, intent).isSystem() -> "System Apps"

            else -> {
                // Use flowerpot to categorize the app
                val potsManager = Flowerpot.Manager.getInstance(context)
                val categorizedApps = potsManager.categorizeApps(listOf(appInfo))

                if (categorizedApps.isEmpty()) {
                    // No category found, add directly to workspace
                    ItemInstallQueue.INSTANCE.get(context).queueItem(packageName, user)
                    return
                }

                // Get the category from flowerpot
                categorizedApps.entries.firstOrNull()?.key ?: run {
                    ItemInstallQueue.INSTANCE.get(context).queueItem(packageName, user)
                    return
                }
            }
        }

        // Check if there's already a folder for this category on workspace
        val existingFolder = findFolderByCategory(category, dataModel)

        if (existingFolder != null) {
            // Add app to existing folder
            val workspaceItem = appInfo.makeWorkspaceItem(context) ?: return
            existingFolder.add(workspaceItem)
            // Update folder in database
            modelWriter.addOrMoveItemInDatabase(
                workspaceItem,
                existingFolder.id,
                0,
                existingFolder.getContents().size % 4,
                existingFolder.getContents().size / 4,
            )
        } else {
            // Single app in category, add directly to workspace
            // The app will be categorized properly when added
            ItemInstallQueue.INSTANCE.get(context).queueItem(packageName, user)
        }
    }

    private fun findFolderByCategory(category: String, dataModel: com.unbolt.home.launcher.model.BgDataModel): FolderInfo? {
        // Search through workspace items to find folder with matching category name
        synchronized(dataModel) {
            dataModel.itemsIdMap.forEach { item ->
                if (item is FolderInfo && item.title?.toString() == category) {
                    return item
                }
            }
        }
        return null
    }

    private fun createFolderInfo(categoryName: String, apps: List<AppInfo>): FolderInfo? {
        if (apps.isEmpty()) return null

        val folderInfo = FolderInfo().apply {
            title = categoryName
        }

        // Create workspace items for each app and add to folder
        apps.forEach { app ->
            val workspaceItem = app.makeWorkspaceItem(context) ?: return@forEach
            folderInfo.add(workspaceItem)
        }

        // Only return folder if it has items
        return if (folderInfo.getContents().isNotEmpty()) folderInfo else null
    }

    private data class DatabaseFiles(
        val db: File,
        val backupDb: File,
        val journal: File,
        val backupJournal: File,
    )
}
