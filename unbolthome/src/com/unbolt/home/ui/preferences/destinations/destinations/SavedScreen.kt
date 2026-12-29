/*
 * Copyright 2026, Unbolt Inc.
 * Licensed under the Apache License, Version 2.0.
 */
package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.unbolt.home.preferences.getAdapter
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.launcher.R
import com.unbolt.home.backup.LookPresets
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.UnboltCard
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.util.restartLauncher
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Saved, the PolyQon way: the looks you saved, the one you applied last, and the
 * button that saves the current setup. Applying a look copies the settings files
 * back and restarts the launcher, which is the same path Backup uses.
 */
@Composable
fun SavedScreen(
    onSaveCurrent: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = UnboltTheme.colors()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = preferenceManager2()
    var refresh by remember { mutableStateOf(0) }
    val looks = remember(refresh) { LookPresets.list(context) }
    val lastAppliedName by prefs.lastAppliedLook.getAdapter().state
    val stamp = remember { SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()) }

    PreferenceLayout(
        label = "Saved",
        subtitle = "Looks you saved, and the one running now.",
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        backArrowVisible = false,
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            UnboltSectionLabel(text = "SAVED LOOKS")
            Spacer(Modifier.height(8.dp))
            if (looks.isEmpty()) {
                UnboltCard(accent = colors.gold, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Nothing saved yet",
                        style = UnboltTheme.type.section,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Save your grid, dock, icons and colours as a look, then put it " +
                            "back in one tap after you have been experimenting.",
                        style = UnboltTheme.type.small,
                        color = colors.dim,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onSaveCurrent) { Text(stringResource(R.string.saved_save_current)) }
                }
            } else {
                looks.forEachIndexed { index, file ->
                    SavedLookCard(
                        file = file,
                        stamp = stamp.format(Date(file.lastModified())),
                        accent = listOf(colors.blue, colors.purple, colors.cyan, colors.green, colors.gold)[index % 5],
                        onApply = {
                            scope.launch {
                                if (LookPresets.apply(context, file)) {
                                    prefs.lastAppliedLook.set(file.nameWithoutExtension)
                                    restartLauncher(context)
                                }
                            }
                        },
                        onDelete = {
                            LookPresets.delete(file)
                            refresh++
                        },
                    )
                    Spacer(Modifier.height(12.dp))
                }
                UnboltCard(accent = colors.gold, modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onSaveCurrent) { Text(stringResource(R.string.saved_save_current)) }
                }
            }
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            UnboltSectionLabel(text = "RECENTLY APPLIED")
            Spacer(Modifier.height(8.dp))
            UnboltCard(accent = colors.green, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (lastAppliedName.isBlank()) "Nothing applied yet" else lastAppliedName,
                    style = UnboltTheme.type.section,
                    color = colors.text,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "The last look Unbolt Home put back on this phone.",
                    style = UnboltTheme.type.small,
                    color = colors.dim,
                )
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

@Composable
private fun SavedLookCard(
    file: File,
    stamp: String,
    accent: androidx.compose.ui.graphics.Color,
    onApply: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = UnboltTheme.colors()
    UnboltCard(accent = accent, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = file.nameWithoutExtension,
            style = UnboltTheme.type.section,
            color = colors.text,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = "Saved $stamp · ${file.length() / 1024} KB",
            style = UnboltTheme.type.small,
            color = colors.dim,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onApply) { Text(stringResource(R.string.apply_label)) }
            Button(onClick = onDelete) { Text(stringResource(R.string.saved_delete)) }
        }
    }
}
