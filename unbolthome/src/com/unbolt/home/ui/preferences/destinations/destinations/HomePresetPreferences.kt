// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.polyqon.LauncherPresets
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.LocalSnackbarHostState
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.launcher.R
import kotlinx.coroutines.launch

@Composable
fun LauncherPresetsSection() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbarHostState.current ?: return
    val undoLabel = stringResource(R.string.preset_undo)
    val undoFailed = stringResource(R.string.preset_undo_failed)
    val undoneText = stringResource(R.string.preset_undone)
    var previewId by remember { mutableStateOf<String?>(null) }
    val rows = listOf(
        Triple("clean", R.string.preset_clean, R.string.preset_clean_desc),
        Triple("dense", R.string.preset_dense, R.string.preset_dense_desc),
        Triple("fold", R.string.preset_fold, R.string.preset_fold_desc),
    )

    fun applyPreset(id: String, label: String) {
        scope.launch {
            if (!LauncherPresets.apply(context, id)) {
                snackbar.showSnackbar(undoFailed)
                return@launch
            }
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.preset_applied, label),
                actionLabel = undoLabel,
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) {
                val undone = LauncherPresets.undo(context)
                snackbar.showSnackbar(if (undone) undoneText else undoFailed)
            }
        }
    }

    PreferenceGroup(
        heading = stringResource(R.string.presets_heading),
        description = stringResource(R.string.presets_help),
    ) {
        rows.forEach { (id, label, description) ->
            val labelText = stringResource(label)
            ClickablePreference(
                label = labelText,
                subtitle = stringResource(description),
                onClick = { previewId = id },
            )
        }
    }

    previewId?.let { id ->
        val label = stringResource(rows.first { it.first == id }.second)
        PresetPreviewDialog(
            id = id,
            name = label,
            onDismiss = { previewId = null },
            onApply = {
                previewId = null
                applyPreset(id, label)
            },
        )
    }
}

@Composable
private fun PresetPreviewDialog(
    id: String,
    name: String,
    onDismiss: () -> Unit,
    onApply: () -> Unit,
) {
    val preview = LauncherPresets.preview(id)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(name) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.preset_preview_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                PhonePreview(preview)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.preset_preview_summary,
                        preview.coverDrawer,
                        preview.innerDrawer,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = listOf(
                        stringResource(
                            if (preview.labels) R.string.preset_preview_labels_on
                            else R.string.preset_preview_labels_off,
                        ),
                        stringResource(
                            if (preview.searchBar) R.string.preset_preview_search_on
                            else R.string.preset_preview_search_off,
                        ),
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onApply) { Text(stringResource(R.string.preset_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun PhonePreview(preview: LauncherPresets.Preview) {
    val reduced = UnboltTheme.reducedMotion
    var entered by remember { mutableStateOf(reduced) }
    LaunchedEffect(Unit) { entered = true }
    val previewScale by animateFloatAsState(
        targetValue = if (entered) 1f else 0.9f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.62f, stiffness = 420f),
        label = "presetPreviewScale",
    )
    val previewAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = if (reduced) snap() else androidx.compose.animation.core.tween(220),
        label = "presetPreviewAlpha",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = previewScale
                scaleY = previewScale
                alpha = previewAlpha
            }
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    ),
                ),
            )
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .width(34.dp)
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.onSurfaceVariant),
            )
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(10.dp))
        repeat(preview.rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                repeat(preview.columns) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        if (preview.labels) {
                            Spacer(Modifier.height(3.dp))
                            Box(
                                Modifier
                                    .width(14.dp)
                                    .height(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (preview.pageDots) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(3) { index ->
                    Box(
                        Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(
                                if (index == 0) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline,
                            ),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            repeat(preview.dockIcons) {
                Box(
                    Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.secondary),
                )
            }
        }
        if (preview.searchBar) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surface),
            )
        }
    }
}
