// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.polyqon.HomeSpaces
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.LocalSnackbarHostState
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.launcher.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

// Strings are read in snackbar callbacks after composition; the context is
// only used off the composition path, so the configuration snapshot is fine.
@SuppressLint("LocalContextGetResourceValueCall")
@Composable
fun SpaceSettingsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbarHostState.current
    val undoLabel = stringResource(R.string.undo)
    var refresh by remember { mutableIntStateOf(0) }
    val infos = remember(refresh) {
        (0 until HomeSpaces.SLOT_COUNT).associateWith { HomeSpaces.info(context, it) }
    }
    val activeSlot = remember(refresh) { HomeSpaces.activeSlot(context) }
    val canUndo = remember(refresh) { HomeSpaces.canUndo(context) }
    var actionSlot by remember { mutableStateOf<Int?>(null) }
    var overwriteSlot by remember { mutableStateOf<Int?>(null) }
    var deleteSlot by remember { mutableStateOf<Int?>(null) }
    var renameSlot by remember { mutableStateOf<Int?>(null) }
    var renameText by remember { mutableStateOf("") }

    fun showUndoMessage(message: String) {
        scope.launch {
            val result = snackbar?.showSnackbar(
                message = message,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                when (HomeSpaces.undo(context)) {
                    is HomeSpaces.UndoResult.Success -> {
                        refresh++
                        snackbar?.showSnackbar(spaceUndoMessage(context, success = true))
                    }

                    else -> snackbar?.showSnackbar(spaceUndoMessage(context, success = false))
                }
            }
        }
    }

    fun save(slot: Int) {
        scope.launch {
            when (val result = HomeSpaces.save(context, slot)) {
                is HomeSpaces.SaveResult.Success -> {
                    refresh++
                    snackbar?.showSnackbar(spaceSavedMessage(context, result))
                }

                is HomeSpaces.SaveResult.Failure -> {
                    snackbar?.showSnackbar(
                        spaceInvalidMessage(context, HomeSpaces.names[slot], result.message),
                    )
                }
            }
        }
    }

    fun apply(slot: Int) {
        scope.launch {
            when (val result = HomeSpaces.apply(context, slot)) {
                is HomeSpaces.ApplyResult.Success -> {
                    refresh++
                    showUndoMessage(spaceAppliedMessage(context, result))
                }

                is HomeSpaces.ApplyResult.Empty -> snackbar?.showSnackbar(
                    spaceEmptyMessage(context, result.name),
                )

                is HomeSpaces.ApplyResult.Invalid -> snackbar?.showSnackbar(
                    spaceInvalidMessage(context, result.name, result.message),
                )

                is HomeSpaces.ApplyResult.Failure -> snackbar?.showSnackbar(
                    spaceInvalidMessage(context, HomeSpaces.names[slot], result.message),
                )
            }
        }
    }

    val activeName = infos[activeSlot]?.name
    val summary = if (activeName != null) {
        "${stringResource(R.string.spaces_active)}: $activeName"
    } else {
        stringResource(R.string.spaces_no_active)
    }

    PreferenceGroup(
        heading = stringResource(R.string.spaces_heading),
        description = stringResource(R.string.spaces_help),
        summary = summary,
        collapsible = true,
        stateKey = "spaces",
        initiallyExpanded = false,
    ) {
        if (canUndo) {
            ClickablePreference(
                label = stringResource(R.string.spaces_undo),
                subtitle = stringResource(R.string.spaces_undo_help),
                confirmationText = stringResource(R.string.spaces_undo_help),
                onClick = {
                    scope.launch {
                        when (HomeSpaces.undo(context)) {
                            is HomeSpaces.UndoResult.Success -> {
                                refresh++
                                snackbar?.showSnackbar(spaceUndoMessage(context, true))
                            }

                            else -> snackbar?.showSnackbar(
                                spaceUndoMessage(context, false),
                            )
                        }
                    }
                },
            )
        }
        infos.forEach { (slot, info) ->
            val name = info?.name ?: HomeSpaces.names[slot]
            val label = if (slot == activeSlot) {
                "$name · ${stringResource(R.string.spaces_active)}"
            } else {
                name
            }
            ClickablePreference(
                label = label,
                subtitle = info?.let {
                    val date = if (it.savedAt > 0L) {
                        SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                            .format(Date(it.savedAt))
                    } else {
                        stringResource(R.string.spaces_saved_unknown_time)
                    }
                    val grid = it.layout?.let { layout ->
                        "${layout.workspaceColumns}×${layout.workspaceRows}"
                    } ?: "?"
                    val wallpaper = if (it.wallpaper) {
                        stringResource(R.string.spaces_wallpaper_saved)
                    } else {
                        stringResource(R.string.spaces_wallpaper_missing)
                    }
                    "$date · $grid · $wallpaper"
                } ?: stringResource(R.string.spaces_empty, name),
                onClick = { actionSlot = slot },
            )
        }
    }

    val action = actionSlot
    if (action != null) {
        val info = infos[action]
        val name = info?.name ?: HomeSpaces.names[action]
        AlertDialog(
            onDismissRequest = { actionSlot = null },
            title = { Text(name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (info != null) {
                            stringResource(R.string.spaces_apply_help)
                        } else {
                            stringResource(R.string.spaces_save_empty_help)
                        },
                    )
                    Button(
                        onClick = {
                            actionSlot = null
                            apply(action)
                        },
                        enabled = info != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.spaces_action_apply))
                    }
                    OutlinedButton(
                        onClick = {
                            actionSlot = null
                            if (info != null) {
                                overwriteSlot = action
                            } else {
                                save(action)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.spaces_action_save))
                    }
                    OutlinedButton(
                        onClick = {
                            actionSlot = null
                            renameText = name
                            renameSlot = action
                        },
                        enabled = info != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.spaces_action_rename))
                    }
                    OutlinedButton(
                        onClick = {
                            actionSlot = null
                            deleteSlot = action
                        },
                        enabled = info != null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.spaces_action_delete))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { actionSlot = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val overwrite = overwriteSlot
    if (overwrite != null) {
        val name = infos[overwrite]?.name ?: HomeSpaces.names[overwrite]
        AlertDialog(
            onDismissRequest = { overwriteSlot = null },
            title = { Text(stringResource(R.string.spaces_action_save)) },
            text = { Text(stringResource(R.string.spaces_overwrite_confirmation, name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        overwriteSlot = null
                        save(overwrite)
                    },
                ) {
                    Text(stringResource(R.string.spaces_action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { overwriteSlot = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val delete = deleteSlot
    if (delete != null) {
        val name = infos[delete]?.name ?: HomeSpaces.names[delete]
        AlertDialog(
            onDismissRequest = { deleteSlot = null },
            title = { Text(stringResource(R.string.spaces_action_delete)) },
            text = { Text(stringResource(R.string.spaces_delete_confirmation, name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteSlot = null
                        if (HomeSpaces.delete(context, delete)) {
                            refresh++
                            scope.launch {
                                snackbar?.showSnackbar(
                                    spaceDeletedMessage(context, name),
                                )
                            }
                        }
                    },
                ) {
                    Text(stringResource(R.string.spaces_action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteSlot = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }

    val rename = renameSlot
    if (rename != null) {
        AlertDialog(
            onDismissRequest = { renameSlot = null },
            title = { Text(stringResource(R.string.spaces_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it.take(40) },
                    label = { Text(stringResource(R.string.spaces_rename_hint)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameText.trim()
                        if (trimmed.isNotEmpty() && HomeSpaces.rename(context, rename, trimmed)) {
                            renameSlot = null
                            refresh++
                            scope.launch {
                                snackbar?.showSnackbar(
                                    spaceRenamedMessage(context, trimmed),
                                )
                            }
                        }
                    },
                    enabled = renameText.trim().isNotEmpty(),
                ) {
                    Text(stringResource(R.string.spaces_action_rename))
                }
            },
            dismissButton = {
                TextButton(onClick = { renameSlot = null }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

private fun spaceSavedMessage(
    context: Context,
    result: HomeSpaces.SaveResult.Success,
): String = if (result.wallpaperSaved) {
    context.getString(R.string.spaces_saved, result.name)
} else {
    context.getString(
        R.string.spaces_saved_wallpaper_failed,
        result.name,
        result.wallpaperError ?: context.getString(R.string.settings_profile_error_unknown),
    )
}

private fun spaceAppliedMessage(
    context: Context,
    result: HomeSpaces.ApplyResult.Success,
): String = when {
    result.wallpaperError != null -> context.getString(
        R.string.spaces_applied_wallpaper_failed,
        result.name,
        result.wallpaperError,
    )

    result.wallpaperApplied && !result.undoWallpaperStored -> context.getString(
        R.string.spaces_applied_undo_layout_only,
        result.name,
    )

    else -> context.getString(R.string.spaces_applied, result.name)
}

private fun spaceEmptyMessage(context: Context, name: String): String = context.getString(R.string.spaces_empty, name)

private fun spaceInvalidMessage(context: Context, name: String, detail: String): String = context.getString(R.string.spaces_invalid, name, detail)

private fun spaceUndoMessage(context: Context, success: Boolean): String = context.getString(if (success) R.string.spaces_undone else R.string.spaces_undo_failed)

private fun spaceDeletedMessage(context: Context, name: String): String = context.getString(R.string.spaces_deleted, name)

private fun spaceRenamedMessage(context: Context, name: String): String = context.getString(R.string.spaces_renamed, name)
