// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.preferences.core.Preferences
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.controls.MainSwitchPreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.controls.TextPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.data.liveinfo.liveInformationManager
import com.unbolt.home.ui.preferences.data.liveinfo.model.LiveInformation
import com.unbolt.home.ui.preferences.navigation.FeatureFlags
import com.android.systemui.shared.system.BlurUtils
import com.patrykmichalik.opto.domain.Preference
import kotlinx.coroutines.runBlocking

/**
 * A screen to house unfinished preferences and debug flags
 */
@Composable
fun DebugMenuPreferences(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val liveInfoManager = liveInformationManager()
    val flags = remember { prefs.debugFlags }
    val flags2 = remember { prefs2.debugFlags }
    val textFlags = remember { prefs2.textFlags }
    val navController = LocalNavController.current

    val enableDebug = prefs.enableDebugMenu.getAdapter()

    PreferenceLayout(
        label = "Debug menu",
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        MainSwitchPreference(adapter = enableDebug, label = "Show debug menu") {
            PreferenceGroup {
                ClickablePreference(
                    label = "Feature flags",
                    onClick = {
                        navController.navigate(FeatureFlags)
                    },
                )
                ClickablePreference(
                    label = "Crash launcher",
                    onClick = { throw RuntimeException("User triggered crash") },
                )
                SwitchPreference(
                    adapter = liveInfoManager.enabled.getAdapter(),
                    label = "Enable live information",
                )
                TextPreference(
                    adapter = liveInfoManager.endpoint.getAdapter(),
                    label = "Live information endpoint",
                )
                ClickablePreference(
                    label = "Reset live information",
                    onClick = {
                        runBlocking {
                            liveInfoManager.liveInformation.set(LiveInformation())
                            liveInfoManager.dismissedAnnouncementIds.set(emptySet())
                        }
                    },
                )
            }

            // Developer mode is a user option, not a hidden flag: it opens the pack
            // ("Unpaq") bridge in this launcher and nothing else. Unpaq itself is
            // always on — it is the source; every host opts in.
            PreferenceGroup(heading = "Packs") {
                val devOn = remember {
                    androidx.compose.runtime.mutableStateOf(
                        com.unbolt.home.design.PackTheme.devMode(context)
                    )
                }
                val unpaq = remember {
                    runCatching {
                        context.packageManager.getPackageInfo("com.unbolt.unpaq", 0)
                        true
                    }.getOrDefault(false)
                }
                ClickablePreference(
                    label = if (devOn.value) "Developer mode: on" else "Developer mode: off",
                    onClick = {
                        devOn.value = com.unbolt.home.design.PackTheme.setDevMode(
                            context, !devOn.value
                        )
                    },
                )
                ClickablePreference(
                    label = when {
                        !unpaq -> "Unpaq: not installed"
                        devOn.value -> "Unpaq synced"
                        else -> "Packs off"
                    },
                    onClick = { },
                )
            }

            PreferenceGroup(heading = "Debug flags") {
                flags2.forEach {
                    SwitchPreference(
                        adapter = it.getAdapter(),
                        label = it.key.name,
                    )
                }
                flags.forEach {
                    SwitchPreference(
                        adapter = it.getAdapter(),
                        label = it.key,
                    )
                }
                textFlags.forEach {
                    TextPreference(
                        adapter = it.getAdapter(),
                        label = it.key.name,
                    )
                }
                // Codename for UnboltHome to intentionally omit version number from the public,
                // Crash log will continue to show them normally.
                TextPreference(
                    label = "Custom version info",
                    adapter = prefs.pseudonymVersion.getAdapter(),
                )
            }

            val hasOpenedSettings = prefs.hasOpenedSettings.getAdapter()
            PreferenceGroup(heading = "Smartspace Onboarding") {
                ClickablePreference(
                    label = "Reset the settings-opened flag",
                    subtitle = hasOpenedSettings.state.value.toString(),
                ) {
                    hasOpenedSettings.onChange(false)
                }
            }

            val apmSupport = context.checkCallingOrSelfPermission(Manifest.permission.PACKAGE_USAGE_STATS) == PackageManager.PERMISSION_GRANTED
            // These two are capability reports, not actions: they must not look
            // tappable. PreferenceTemplate renders a plain row when onClick is null.
            PreferenceGroup(heading = "Supported features") {
                PreferenceTemplate(
                    title = { Text("Window blurs") },
                    description = { Text(BlurUtils.supportsBlursOnWindows().toString()) },
                )
                PreferenceTemplate(
                    title = { Text("App prediction") },
                    description = { Text(apmSupport.toString()) },
                )
            }
        }
    }
}

private val PreferenceManager2.debugFlags: List<Preference<Boolean, Boolean, Preferences.Key<Boolean>>>
    get() = listOf(showComponentNames, legacyPopupOptionsMigrated)

private val PreferenceManager2.textFlags: List<Preference<String, String, Preferences.Key<String>>>
    get() = listOf(additionalFonts, launcherPopupOrder)

private val PreferenceManager.debugFlags
    get() = listOf(ignoreFeedWhitelist, hideVersionInfo)
