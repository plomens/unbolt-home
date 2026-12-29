// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.preferences2

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * A [DataStore] view that repairs every snapshot with [PreferenceSanitizer] before anyone
 * can read it.
 *
 * Every `preference(...)` in [PreferenceManager2] is built against this store, so a single
 * choke point protects the raw `first()` reads, the opto preference flows, the idp grid
 * overrides and any direct `data.first()` in the launcher.
 *
 * The `catch` is the last line of defence: a store that fails for a reason the corruption
 * handler cannot repair (an IOException the DataStore could not recover from, an
 * unreadable directory, ...) still lets the launcher start with defaults instead of
 * force-closing on the main thread while the dependency graph is being built.
 */
class SanitizingPreferencesDataStore(
    private val delegate: DataStore<Preferences>,
) : DataStore<Preferences> {

    override val data: Flow<Preferences> = delegate.data
        .map { PreferenceSanitizer.sanitize(it) }
        .catch { error ->
            Log.e(TAG, "preferences read failed; falling back to defaults", error)
            emit(emptyPreferences())
        }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        delegate.updateData { current -> PreferenceSanitizer.sanitize(transform(current)) }

    private companion object {
        const val TAG = "PreferenceDataStore"
    }
}
