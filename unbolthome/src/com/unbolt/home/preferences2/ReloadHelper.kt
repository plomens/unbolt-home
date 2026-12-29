/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.preferences2

import android.content.Context
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.graphics.ThemeManager
import com.unbolt.home.launcher.util.Executors
import com.android.quickstep.TouchInteractionService
import com.android.quickstep.util.TISBindHelper

class ReloadHelper(private val context: Context) {

    private val idp: InvariantDeviceProfile
        get() = InvariantDeviceProfile.INSTANCE.get(context)
    private var tis: TouchInteractionService.TISBinder? = null
    private val tisBinder = TISBindHelper(context) { tis = it }

    fun reloadGrid() {
        if (PreferenceManager2.getInstance(context).isPresetBatch) return
        // The grid reads the preferences from the cache of PreferenceManager2, which may not have
        // the value just set yet.
        PreferenceManager2.getInstance(context).withFreshCache { idp.onPreferencesChanged(context) }
    }

    fun recreate() {
        if (PreferenceManager2.getInstance(context).isPresetBatch) return
        UnboltHomeLauncher.instance?.recreateIfNotScheduled()
    }

    fun restart() {
        if (PreferenceManager2.getInstance(context).isPresetBatch) return
        // Recreate only after withFreshCache has installed the new snapshot,
        // otherwise the re-inflated page indicator reads the stale value.
        PreferenceManager2.getInstance(context).withFreshCache {
            idp.onPreferencesChanged(context)
            UnboltHomeLauncher.instance?.recreateIfNotScheduled()
        }
    }

    /**
     * This doesn't work, please migrate this to being a [ThemeManager] reload,
     * as of right now the behaviour is defaulted to L3 that listens on prefs changes
     */
    fun reloadIcons() {
        if (PreferenceManager2.getInstance(context).isPresetBatch) return
        Executors.MODEL_EXECUTOR.execute {
            LauncherAppState.INSTANCE.get(context).iconCache.clearMemoryCache()
            LauncherAppState.INSTANCE.get(context).model.reloadIfActive()
        }
    }

    fun reloadTaskbar() {
        tisBinder.runOnBindToTouchInteractionService {
            tis?.taskbarManager?.recreateTaskbars()
        }
    }
}
