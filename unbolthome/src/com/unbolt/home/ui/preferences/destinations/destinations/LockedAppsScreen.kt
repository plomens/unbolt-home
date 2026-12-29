/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.destinations

import android.app.KeyguardManager
import android.content.pm.LauncherApps
import android.os.Process
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.getSystemService
import androidx.core.graphics.drawable.toBitmap
import com.patrykmichalik.opto.core.setBlocking
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.launcher.R
import java.util.Locale
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Picks which apps need the device credential to launch.
 *
 * Rows come from launchable activities, so only things a person can actually
 * open from the launcher are listed. The stored key is the flattened component
 * name, which is what the launcher's click path checks.
 */
@Composable
fun LockedAppsScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val prefs = preferenceManager2()
    val locked by prefs.lockedApps.asState()
    val colors = UnboltTheme.colors()

    val deviceSecure = (context.getSystemService<KeyguardManager>()?.isDeviceSecure == true)

    val apps = remember {
        val launcherApps = context.getSystemService<LauncherApps>()
        launcherApps
            ?.getActivityList(null, Process.myUserHandle())
            .orEmpty()
            .mapNotNull { info ->
                val component = info.componentName?.flattenToString() ?: return@mapNotNull null
                Triple(
                    component,
                    info.applicationInfo.loadLabel(context.packageManager).toString(),
                    info.applicationInfo,
                )
            }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase(Locale.getDefault()) }
    }

    PreferenceLayout(
        label = stringResource(id = R.string.app_lock_title),
        modifier = modifier,
        // PreferenceLayout already supplies the scrollable column; nesting another
        // verticalScroll here measured it with infinite height and crashed the screen.
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!deviceSecure) {
            Text(
                text = stringResource(id = R.string.app_lock_needs_device_lock),
                color = colors.gold,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, bottom = 6.dp),
            )
        }
        PreferenceGroup {
            if (apps.isEmpty()) {
                PreferenceTemplate(
                    title = { Text(stringResource(id = R.string.locked_apps_empty)) },
                )
            }
            val pm = context.packageManager
            apps.forEach { (component, label, appInfo) ->
                val isLocked = locked.contains(component)
                val icon = remember(component) {
                    appInfo.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
                }
                PreferenceTemplate(
                    title = { Text(text = label) },
                    description = if (isLocked) {
                        { Text(stringResource(id = R.string.app_lock_locked)) }
                    } else {
                        null
                    },
                    startWidget = {
                        Image(
                            bitmap = icon,
                            contentDescription = null,
                            modifier = Modifier.size(28.dp),
                        )
                    },
                    endWidget = {
                        Switch(checked = isLocked, onCheckedChange = null)
                    },
                    onClick = {
                        prefs.lockedApps.setBlocking(
                            if (isLocked) locked - component else locked + component,
                        )
                    },
                )
            }
        }
    }
}
