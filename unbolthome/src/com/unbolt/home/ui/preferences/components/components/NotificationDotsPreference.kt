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

package com.unbolt.home.ui.preferences.components

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.bundleOf
import androidx.lifecycle.Lifecycle
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.util.lifecycleState
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.notification.NotificationListener
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.unbolt.home.launcher.util.SettingsCache
import com.unbolt.home.launcher.util.SettingsCache.NOTIFICATION_BADGING_URI
import com.google.android.msdl.data.model.MSDLToken
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

/** Extras understood by the Android Settings app, not by Unbolt Home. */
private const val EXTRA_FRAGMENT_ARGS = ":settings:fragment_args"
private const val EXTRA_FRAGMENT_HIGHLIGHT_KEY = ":settings:fragment_args_key"

@Composable
fun NotificationDotsPreference(
    enabled: Boolean,
    serviceEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var showPermissionDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val showWarning = enabled && !serviceEnabled
    val summary = when {
        showWarning -> R.string.missing_notification_access_label
        enabled -> R.string.notification_dots_desc_on
        else -> R.string.notification_dots_desc_off
    }
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context)

    PreferenceTemplate(
        title = { Text(text = stringResource(id = R.string.notification_dots)) },
        modifier = modifier,
        description = { Text(text = stringResource(id = summary)) },
        endWidget = if (showWarning) {
            {
                Icon(
                    modifier = Modifier
                        .padding(8.dp)
                        .size(24.dp),
                    painter = painterResource(id = R.drawable.ic_warning),
                    contentDescription = "",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            null
        },
        onClick = {
            if (showWarning) {
                mMSDLPlayerWrapper.playToken(MSDLToken.FAILURE)
                showPermissionDialog = true
            } else {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                val extras = bundleOf(EXTRA_FRAGMENT_HIGHLIGHT_KEY to "notification_badging")
                val intent = Intent("android.settings.NOTIFICATION_SETTINGS")
                    .putExtra(EXTRA_FRAGMENT_ARGS, extras)
                context.startActivity(intent)
            }
        },
    )

    if (showPermissionDialog) {
        NotificationAccessConfirmation {
            showPermissionDialog = false
        }
    }
}

/**
 * Unbolt: dot vs count vs both, plus the folder aggregate badge (folders sum
 * their children's counts automatically in FolderDotInfo).
 */
@Composable
fun BadgeStylePreference(modifier: Modifier = Modifier) {
    val prefs = preferenceManager2()
    ListPreference(
        adapter = prefs.badgeAppearance.getAdapter(),
        entries = listOf(
            ListPreferenceEntry("dot") { stringResource(R.string.badge_style_dot) },
            ListPreferenceEntry("count") { stringResource(R.string.badge_style_count) },
            ListPreferenceEntry("both") { stringResource(R.string.badge_style_both) },
        ),
        label = stringResource(R.string.badge_style_label),
        description = stringResource(R.string.badge_style_help),
        modifier = modifier,
    )
}

@Composable
fun NotificationAccessConfirmation(
    modifier: Modifier = Modifier,
    onDismissRequest: () -> Unit,
) {
    val context = LocalContext.current
    val appName = stringResource(id = R.string.derived_app_name)

    PermissionDialog(
        title = stringResource(id = R.string.missing_notification_access_label),
        modifier = modifier,
        text = stringResource(id = R.string.missing_notification_access_desc, appName),
        isPermanentlyDenied = true,
        onConfirm = {},
        onDismiss = onDismissRequest,
        onGoToSettings = {
            onDismissRequest()

            val cn = ComponentName(context, NotificationListener::class.java)
            val showFragmentArgs = Bundle()
            showFragmentArgs.putString(
                EXTRA_FRAGMENT_HIGHLIGHT_KEY,
                cn.flattenToString(),
            )

            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(EXTRA_FRAGMENT_HIGHLIGHT_KEY, cn.flattenToString())
                .putExtra(EXTRA_FRAGMENT_ARGS, showFragmentArgs)
            context.startActivity(intent)
        },
    )
}

fun notificationDotsEnabled(context: Context) = callbackFlow {
    val observer = SettingsCache.OnChangeListener {
        val enabled = SettingsCache.INSTANCE.get(context).getValue(NOTIFICATION_BADGING_URI)
        trySend(enabled)
    }
    val settingsCache = SettingsCache.INSTANCE.get(context)
    observer.onSettingsChanged(false)
    settingsCache.register(NOTIFICATION_BADGING_URI, observer)
    awaitClose { settingsCache.unregister(NOTIFICATION_BADGING_URI, observer) }
}

fun isNotificationServiceEnabled(context: Context): Boolean {
    val enabledListeners = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners",
    )
    val myListener = ComponentName(context, NotificationListener::class.java)
    return enabledListeners != null &&
        (
            enabledListeners.contains(myListener.flattenToString()) ||
                enabledListeners.contains(myListener.flattenToShortString())
            )
}

@Composable
fun notificationServiceEnabled(): Boolean {
    val context = LocalContext.current

    val enabledState = remember { mutableStateOf(isNotificationServiceEnabled(context)) }
    val resumed = lifecycleState().isAtLeast(Lifecycle.State.RESUMED)

    if (resumed) {
        DisposableEffect(null) {
            enabledState.value = isNotificationServiceEnabled(context)
            onDispose { }
        }
    }

    return enabledState.value
}
