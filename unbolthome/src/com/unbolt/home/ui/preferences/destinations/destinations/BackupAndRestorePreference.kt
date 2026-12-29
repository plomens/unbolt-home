// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.unbolt.home.backup.ui.restoreBackupOpener
import com.unbolt.home.backup.ui.restoreNovaBackupOpener
import com.unbolt.home.polyqon.LauncherBackup
import com.unbolt.home.polyqon.SettingsUndoStore
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.LocalSnackbarHostState
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.navigation.CreateBackup
import com.unbolt.home.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun BackupAndRestorePreference(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHost = LocalSnackbarHostState.current
    val undoLabel = stringResource(R.string.undo)
    var refresh by remember { mutableIntStateOf(0) }
    val canUndo = remember(refresh) { SettingsUndoStore.canUndo(context) }

    fun showMessage(message: String, action: (() -> Unit)? = null) {
        scope.launch {
            val result = snackbarHost?.showSnackbar(
                message = message,
                actionLabel = if (action != null) undoLabel else null,
                withDismissAction = action == null,
                duration = androidx.compose.material3.SnackbarDuration.Long,
            )
            if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                action?.invoke()
            }
        }
    }

    val exportProfile = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(LauncherBackup.export(context).toByteArray())
                    } != null
                }.getOrDefault(false)
            }
            showMessage(exportResultMessage(context, ok))
        }
    }

    val importProfile = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val read = LauncherBackup.readProfileText(context, uri)
            if (read is LauncherBackup.ReadResult.Failure) {
                val message = profileError(context, read.error)
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                showMessage(message)
                return@launch
            }
            val result = LauncherBackup.importProfile(
                context,
                (read as LauncherBackup.ReadResult.Success).text,
            )
            when (result) {
                is LauncherBackup.ImportResult.Failure -> {
                    refresh++
                    val message = profileError(context, result.error)
                    // The snackbar is the normal path, but a toast keeps a
                    // validation failure visible even if the settings host is
                    // recreated around an import.
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                    showMessage(message)
                }

                is LauncherBackup.ImportResult.Success -> {
                    refresh++
                    Toast.makeText(
                        context,
                        importSuccessMessage(context, result.spaceCount),
                        Toast.LENGTH_SHORT,
                    ).show()
                    showMessage(importSuccessMessage(context, result.spaceCount)) {
                        scope.launch {
                            val undone = LauncherBackup.undoLastImport(context)
                            refresh++
                            showMessage(
                                undoResultMessage(
                                    context,
                                    undone is LauncherBackup.ImportResult.Success,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    PreferenceLayout(
        label = stringResource(R.string.backup_and_restore_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        subtitle = stringResource(id = R.string.subtitle_backup),
        modifier = modifier,
    ) {
        PreferenceGroup(
            heading = stringResource(R.string.backup_heading),
            description = stringResource(R.string.backup_scope_help),
        ) {
            NavigationActionPreference(
                label = stringResource(R.string.create_backup),
                subtitle = stringResource(R.string.create_backup_description),
                destination = CreateBackup,
            )
            ClickablePreference(
                label = stringResource(R.string.restore_backup),
                subtitle = stringResource(R.string.restore_backup_help),
                onClick = restoreBackupOpener(),
            )
        }
        PreferenceGroup(
            heading = stringResource(R.string.settings_profile_heading),
            description = stringResource(R.string.settings_profile_description),
        ) {
            ClickablePreference(
                label = stringResource(R.string.backup_export),
                subtitle = stringResource(R.string.settings_profile_export_desc),
                onClick = { exportProfile.launch(LauncherBackup.exportFileName()) },
            )
            ClickablePreference(
                label = stringResource(R.string.backup_import),
                subtitle = stringResource(R.string.settings_profile_import_desc),
                onClick = {
                    importProfile.launch(
                        arrayOf(
                            "application/json",
                            "text/plain",
                            "application/octet-stream",
                            "*/*",
                        ),
                    )
                },
            )
            if (canUndo) {
                ClickablePreference(
                    label = stringResource(R.string.settings_profile_undo),
                    subtitle = stringResource(R.string.settings_profile_undo_help),
                    confirmationText = stringResource(R.string.settings_profile_undo_help),
                    onClick = {
                        scope.launch {
                            val undone = LauncherBackup.undoLastImport(context)
                            refresh++
                            Toast.makeText(
                                context,
                                if (undone is LauncherBackup.ImportResult.Success) {
                                    R.string.settings_profile_undone
                                } else {
                                    R.string.settings_profile_undo_failed
                                },
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
            }
        }
        PreferenceGroup(
            heading = stringResource(R.string.import_heading),
            description = stringResource(R.string.nova_import_help),
        ) {
            ClickablePreference(
                label = stringResource(R.string.restore_nova_backup),
                subtitle = stringResource(R.string.restore_nova_backup_description),
                onClick = restoreNovaBackupOpener(),
            )
        }
    }
}

private fun exportResultMessage(context: Context, ok: Boolean): String = context.getString(if (ok) R.string.backup_done else R.string.backup_failed)

private fun importSuccessMessage(context: Context, spaceCount: Int): String = context.getString(R.string.settings_profile_imported, spaceCount)

private fun undoResultMessage(context: Context, success: Boolean): String = context.getString(
    if (success) R.string.settings_profile_undone else R.string.settings_profile_undo_failed,
)

private fun profileError(context: Context, error: LauncherBackup.ProfileError): String = when (error) {
    LauncherBackup.ProfileError.Empty -> context.getString(R.string.settings_profile_error_empty)

    LauncherBackup.ProfileError.TooLarge -> context.getString(R.string.settings_profile_error_too_large)

    LauncherBackup.ProfileError.InvalidJson -> context.getString(R.string.settings_profile_error_invalid_json)

    LauncherBackup.ProfileError.MissingSchema -> context.getString(R.string.settings_profile_error_missing_schema)

    is LauncherBackup.ProfileError.UnsupportedSchema -> context.getString(
        R.string.settings_profile_error_schema,
        error.schema,
    )

    is LauncherBackup.ProfileError.MissingKey -> context.getString(
        R.string.settings_profile_error_missing_key,
        error.key,
    )

    is LauncherBackup.ProfileError.WrongType -> context.getString(
        R.string.settings_profile_error_wrong_type,
        error.key,
    )

    is LauncherBackup.ProfileError.OutOfRange -> context.getString(
        R.string.settings_profile_error_range,
        error.key,
        error.range,
    )

    is LauncherBackup.ProfileError.InvalidSpace -> context.getString(
        R.string.settings_profile_error_space,
        error.slot,
        // Never surface the parser's own exception text: it is English, and it
        // leaks internal wording into a user-facing message.
        context.getString(R.string.spaces_error_incomplete),
    )

    is LauncherBackup.ProfileError.Io -> context.getString(R.string.settings_profile_error_unknown)
}
