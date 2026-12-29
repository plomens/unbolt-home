// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.unbolt.home.polyqon.AppPair
import com.unbolt.home.polyqon.AppPairActivity
import com.unbolt.home.polyqon.AppPairPicker
import com.unbolt.home.polyqon.AppPairStore
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.launcher.R

@Composable
fun AppPairSettingsSection() {
    val context = LocalContext.current
    val pairs by AppPairStore.observe(context)
        .collectAsStateWithLifecycle(initialValue = AppPairStore.list(context))
    var manage by remember { mutableStateOf<AppPair?>(null) }
    var renamePair by remember { mutableStateOf<AppPair?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deletePair by remember { mutableStateOf<AppPair?>(null) }

    PreferenceGroup(
        heading = stringResource(R.string.app_pair_settings),
        description = stringResource(R.string.app_pair_settings_desc),
    ) {
        ClickablePreference(
            label = stringResource(R.string.app_pair_create_new),
            subtitle = stringResource(R.string.app_pair_settings_desc),
            onClick = { AppPairPicker.show(context) },
        )
        pairs.forEach { pair ->
            ClickablePreference(
                label = pair.label,
                subtitle = "${appLabel(context, pair.first)} + ${appLabel(context, pair.second)} · " +
                    stringResource(R.string.app_pair_manage_help),
                onClick = { manage = pair },
            )
        }
        if (pairs.isEmpty()) {
            PreferenceTemplate(
                title = { Text(stringResource(R.string.app_pair_empty)) },
            )
        }
    }

    val current = manage
    if (current != null) {
        AlertDialog(
            onDismissRequest = { manage = null },
            title = { Text(current.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "${appLabel(context, current.first)} + ${appLabel(context, current.second)}",
                    )
                    Button(
                        onClick = {
                            manage = null
                            context.startActivity(
                                Intent(context, AppPairActivity::class.java)
                                    .putExtra(AppPairActivity.EXTRA_FIRST, current.first)
                                    .putExtra(AppPairActivity.EXTRA_SECOND, current.second)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_pair_open))
                    }
                    OutlinedButton(
                        onClick = {
                            manage = null
                            AppPairPicker.show(context, current)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_pair_edit))
                    }
                    OutlinedButton(
                        onClick = {
                            manage = null
                            renameText = current.label
                            renamePair = current
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_pair_rename))
                    }
                    OutlinedButton(
                        onClick = {
                            manage = null
                            deletePair = current
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.app_pair_delete))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { manage = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val renaming = renamePair
    if (renaming != null) {
        AlertDialog(
            onDismissRequest = { renamePair = null },
            title = { Text(stringResource(R.string.app_pair_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(40) },
                    label = { Text(stringResource(R.string.app_pair_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val label = renameText.trim()
                        if (label.isNotEmpty()) {
                            AppPairStore.update(context, renaming.copy(label = label))
                            renamePair = null
                        }
                    },
                    enabled = renameText.trim().isNotEmpty(),
                ) {
                    Text(stringResource(R.string.app_pair_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { renamePair = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val deleting = deletePair
    if (deleting != null) {
        AlertDialog(
            onDismissRequest = { deletePair = null },
            title = { Text(stringResource(R.string.app_pair_delete)) },
            text = {
                Text(stringResource(R.string.app_pair_delete_confirmation, deleting.label))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        AppPairStore.remove(context, deleting.id)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            runCatching {
                                context.getSystemService(ShortcutManager::class.java)
                                    ?.removeLongLivedShortcuts(listOf(deleting.id))
                            }
                        }
                        deletePair = null
                    },
                ) {
                    Text(stringResource(R.string.app_pair_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletePair = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

private fun appLabel(context: Context, packageName: String): String = runCatching {
    val info = context.packageManager.getApplicationInfo(packageName, 0)
    context.packageManager.getApplicationLabel(info).toString()
}.getOrDefault(packageName)
