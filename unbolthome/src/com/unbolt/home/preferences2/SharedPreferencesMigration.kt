/*
 * Copyright 2020 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modifications copyright 2022 Lawnchair
 */

package com.unbolt.home.preferences2

import android.content.Context
import android.util.Log
import androidx.datastore.migrations.SharedPreferencesView
import androidx.datastore.preferences.core.Preferences
import com.unbolt.home.launcher.LauncherFiles

/**
 * Vol.4 (SharedPreferences) -> Vol.5 (DataStore / Alive UI) migration glue.
 *
 * The rules live in [LegacyPreferencesTransform]; this class only connects them to
 * androidx.datastore:
 *  - **It can never crash startup.** Reading the legacy file and running the transform are
 *    both wrapped; a corrupt, partial or foreign file logs one line and leaves the store
 *    untouched, so every preference falls back to its in-code default.
 *  - **It runs exactly once.** A marker key is written in the same transaction, so a
 *    setting the user changes after upgrading is never overwritten by a re-run. (The old
 *    implementation re-ran on every boot while the target key set was incomplete, and its
 *    double-tap-to-sleep conversion overwrote the user's choice each time.)
 *  - **It only reads keys it knows** and removes them from the legacy file afterwards
 *    (`cleanUp` deletes the keys passed as `keysToMigrate`).
 */
class SharedPreferencesMigration(private val context: Context) {

    private val sharedPreferencesName = LauncherFiles.SHARED_PREFERENCES_KEY

    fun produceMigration() = androidx.datastore.migrations.SharedPreferencesMigration(
        context = context,
        sharedPreferencesName = sharedPreferencesName,
        keysToMigrate = LegacyPreferencesTransform.RENAMED_KEYS.keys,
        shouldRunMigration = getShouldRunMigration(),
        migrate = produceMigrationFunction(),
    )

    private fun getShouldRunMigration(): suspend (Preferences) -> Boolean = { preferences ->
        preferences[LegacyPreferencesTransform.MIGRATION_DONE_KEY] != true
    }

    private fun produceMigrationFunction(): suspend (SharedPreferencesView, Preferences) -> Preferences =
        { sharedPreferences: SharedPreferencesView, currentData: Preferences ->
            val legacy = runCatching { sharedPreferences.getAll() }.getOrElse { error ->
                Log.e(TAG, "unreadable legacy preferences; keeping Vol.5 defaults", error)
                emptyMap()
            }
            LegacyPreferencesTransform.migrateSafely(legacy, currentData)
        }

    private companion object {
        const val TAG = "SharedPreferencesMigr"
    }
}
