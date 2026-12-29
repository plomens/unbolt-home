/*
 * Copyright 2021, Lawnchair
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

package com.unbolt.home.ui.preferences

import android.content.Context
import android.content.Intent
import com.unbolt.home.theme.LauncherThemeController
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.core.content.edit
import com.unbolt.home.smartspace.provider.OnboardingProvider
import com.unbolt.home.ui.preferences.navigation.PreferenceRoute
import com.unbolt.home.ui.theme.EdgeToEdge
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.theme.UnboltSettingsTheme
import com.unbolt.home.launcher.LauncherPrefs
import com.google.accompanist.adaptive.calculateDisplayFeatures
import kotlinx.serialization.json.Json

class PreferenceActivity : ComponentActivity() {
    /**
     * The intent currently driving navigation. It is observable so a deep link
     * delivered to an already-running settings screen (notification, shortcut,
     * desktop bridge) is routed by the existing NavHost instead of being dropped.
     */
    private var currentIntent by mutableStateOf<Intent?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LauncherThemeController.wrap(newBase))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra(EXTRA_DESTINATION_ROUTE)) {
            // An explicit route can only be applied when the graph is built.
            recreate()
        } else {
            currentIntent = intent
        }
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        currentIntent = intent

        val initialRoute: PreferenceRoute? = intent.getStringExtra(EXTRA_DESTINATION_ROUTE)?.let { routeString ->
            try {
                Json.decodeFromString<PreferenceRoute>(routeString)
            } catch (e: Exception) {
                null // Fallback to default if deserialization fails
            }
        }

        setContent {
            UnboltHomeTheme {
                UnboltSettingsTheme {
                    EdgeToEdge()
                    Preferences(
                        windowSizeClass = calculateWindowSizeClass(this),
                        displayFeatures = calculateDisplayFeatures(this),
                        startDestination = initialRoute,
                        intent = currentIntent,
                    )
                }
            }
        }
        LauncherPrefs.getPrefs(this).edit {
            putBoolean(
                OnboardingProvider.PREF_HAS_OPENED_SETTINGS,
                true,
            )
        }
    }

    companion object {

        private const val EXTRA_DESTINATION_ROUTE = "com.unbolt.home.ui.preferences.DESTINATION_ROUTE"

        @JvmStatic
        fun createIntent(context: Context, destination: PreferenceRoute): Intent {
            val intent = Intent(context, PreferenceActivity::class.java)
            val routeString = Json.encodeToString(destination)
            intent.putExtra(EXTRA_DESTINATION_ROUTE, routeString)
            return intent
        }
    }
}
