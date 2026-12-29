// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.predictions

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.patrykmichalik.opto.core.PreferenceManager
import javax.inject.Inject

/**
 * [PreferenceManager] for prediction-related data.
 *
 * Exposes three [UnboltHomePredictionStore] for hotseat, allapps usage, and dismissed apps.
 */
@LauncherAppSingleton
class UnboltHomePredictionManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : PreferenceManager {

    companion object {
        private const val STORE_DELIMITER = ";"

        private val Context.predictionDataStore by preferencesDataStore(
            name = "unbolthome-predictions",
        )

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getUnboltHomePredictionManager)

        @JvmStatic
        fun getInstance(context: Context) = INSTANCE.get(context)!!
    }

    override val preferencesDataStore = context.predictionDataStore

    /** Ordered store tracking hotseat app launches. */
    val hotseatStore = UnboltHomePredictionStore(
        preference = preference(
            key = stringPreferencesKey("hotseat_usage"),
            defaultValue = emptyList(),
            parse = { it.split(STORE_DELIMITER).filter { s -> s.isNotEmpty() } },
            save = { it.joinToString(STORE_DELIMITER) },
        ),
        isOrdered = true,
    )

    /** Ordered store tracking allapps app launches. */
    val allAppsStore = UnboltHomePredictionStore(
        preference = preference(
            key = stringPreferencesKey("all_apps_usage"),
            defaultValue = emptyList(),
            parse = { it.split(STORE_DELIMITER).filter { s -> s.isNotEmpty() } },
            save = { it.joinToString(STORE_DELIMITER) },
        ),
        isOrdered = true,
    )

    /** Unordered store of dismissed prediction app keys. */
    val dismissedAppsStore = UnboltHomePredictionStore(
        preference = preference(
            key = stringPreferencesKey("dismissed_apps"),
            defaultValue = emptyList(),
            parse = { it.split(STORE_DELIMITER).filter { s -> s.isNotEmpty() } },
            save = { it.joinToString(STORE_DELIMITER) },
        ),
        isOrdered = false,
    )
}
