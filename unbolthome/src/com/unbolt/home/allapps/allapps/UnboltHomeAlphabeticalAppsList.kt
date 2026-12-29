// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.unbolt.home.data.folder.FolderEntry
import com.unbolt.home.data.folder.model.FolderViewModel
import com.unbolt.home.launcher
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.util.categorizeAppsWithSystemAndGoogle
import com.unbolt.home.util.observeOnce
import com.unbolt.home.launcher.InvariantDeviceProfile.OnIDPChangeListener
import com.unbolt.home.launcher.allapps.AllAppsStore
import com.unbolt.home.launcher.allapps.AlphabeticalAppsList
import com.unbolt.home.launcher.allapps.BaseAllAppsAdapter.AdapterItem
import com.unbolt.home.launcher.allapps.PrivateProfileManager
import com.unbolt.home.launcher.allapps.WorkProfileManager
import com.unbolt.home.launcher.model.data.AppInfo
import com.unbolt.home.launcher.model.data.FolderInfo
import com.unbolt.home.launcher.model.data.ItemInfo
import com.unbolt.home.launcher.util.ComponentKey
import com.unbolt.home.launcher.views.ActivityContext
import com.patrykmichalik.opto.core.onEach
import java.util.function.Predicate

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class UnboltHomeAlphabeticalAppsList<T>(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener,
    DefaultLifecycleObserver
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = setOf()
    private var drawerSortMode: String = LauncherSorting.MODE_ALPHABETICAL
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    /**
     * Component keys of the drawer tab currently selected, or null for the All tab.
     * Applied inside [addAppsWithSections] so search results are never tab-filtered.
     */
    private var drawerTabKeys: Set<String>? = null

    private val viewModel = FolderViewModel(
        (context as? ComponentActivity)?.application ?: context.launcher.application,
    )
    private val folderList = mutableListOf<FolderEntry>()
    private val filteredList = mutableListOf<AppInfo>()

    init {
        context.launcher.deviceProfile.inv.addOnChangeListener(this)
        (context as? LifecycleOwner)?.lifecycle?.addObserver(this)
        try {
            prefs2.hiddenApps.onEach(launchIn = context.launcher.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        try {
            prefs2.drawerSortOrder.onEach(launchIn = context.launcher.lifecycleScope) { mode ->
                drawerSortMode = mode
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize the drawer sort order", t)
        }
        observeFolders()
    }

    override fun onDestroy {
        context.launcher.deviceProfile.inv.removeOnChangeListener(this)
    }

    private fun observeFolders() {
        viewModel.folders.observeOnce(context as LifecycleOwner) { folders ->
            if (folders != null) {
                folderList.clear()
                folderList.addAll(folders)
                updateAdapterItems()
            }
        }
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { info ->
            require(info is AppInfo) { "`info` must be an instance of `AppInfo`." }
            val componentKey = info.toComponentKey().toString()
            (itemFilter?.test(info) != false) && !hiddenApps.contains(componentKey)
        }
        onAppsUpdated()
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.drawerList.get()
        // Read once per rebuild: these are synchronous SharedPreferences reads that used to
        // happen inside the folder loop (once per folder) on the main thread.
        val folderAppsEnabled = prefs.folderApps.get()
        filteredList.clear()
        var position = startPosition

        // Show app drawer folders only on main profile, to prevent state complexity
        if (isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, position)

        // A selected drawer tab narrows the list to that folder's apps.
        val tabKeys = drawerTabKeys
        if (tabKeys != null && prefs.drawerTabs.get()) {
            val tabApps = appList.filterNotNull()
                .filter { tabKeys.contains(it.toComponentKey().toString()) }
            return super.addAppsWithSections(tabApps, position)
        }

        if (!drawerListDefault) {
            val validApps = appList.mapNotNull { it }
            val finalCategorizedApps = categorizeAppsWithSystemAndGoogle(validApps, context)

            finalCategorizedApps.forEach { (category, apps) ->
                if (apps.size == 1) {
                    mAdapterItems.add(AdapterItem.asApp(apps.first()))
                } else {
                    val folderInfo = FolderInfo().apply {
                        title = category
                        apps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                }
                position++
            }
        } else {
            folderList.forEach { folderEntry ->
                val resolvedApps = folderEntry.itemComponentKeys.mapNotNull { keyString ->
                    val componentKey = ComponentKey.fromString(keyString) ?: return@mapNotNull null
                    appsStore.getApp(componentKey) as? AppInfo
                }

                if (resolvedApps.size > 1) {
                    val folderInfo = FolderInfo().apply {
                        id = folderEntry.id
                        title = folderEntry.title
                        resolvedApps.forEach { add(it) }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    position++

                    if (folderAppsEnabled) {
                        filteredList.addAll(resolvedApps)
                    }
                }
            }
            // Set lookup: the list contains() was O(apps * shown apps) on every rebuild.
            val filteredSet = if (folderAppsEnabled) filteredList.toHashSet() else emptySet<AppInfo>()
            val remainingApps = appList.filterNot { app ->
                app != null && filteredSet.contains(app)
            }
            position = super.addAppsWithSections(remainingApps, position)
        }

        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }

    /** A-Z headers and the fast scroller only make sense in alphabetical order. */
    override fun useSectionHeaders(): Boolean =
        drawerSortMode == LauncherSorting.MODE_ALPHABETICAL

    /** Selects a drawer tab by component keys, or null for All. Empty set means "no apps". */
    fun setDrawerTab(componentKeys: Set<String>?) {
        if (drawerTabKeys == componentKeys) return
        drawerTabKeys = componentKeys
        onAppsUpdated()
    }
}
