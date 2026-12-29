// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import com.unbolt.home.design.PackTheme
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.theme.preset.ThemePalette
import com.unbolt.home.theme.preset.ThemePreset
import com.unbolt.home.theme.preset.ThemePresets
import com.unbolt.home.ui.preferences.components.layout.UnboltHelpLine
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.theme.isSelectedThemeDark
import com.unbolt.home.launcher.R

/**
 * The family theme picker: six preset tiles, each previewed with its own
 * background, surface and accents in the current light/dark mode. Picking one
 * writes the persisted `theme_preset` value; the launcher is recreated by the
 * preference's onSet and the settings shell repaints immediately because
 * [UnboltTheme.colors] observes the same preference.
 */
@Composable
fun ThemePresetPreference(modifier: Modifier = Modifier) {
    val adapter = preferenceManager2().themePreset.getAdapter()
    val selectedPreset = adapter.state.value
    val dark = isSelectedThemeDark
    val colors = UnboltTheme.colors()

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        UnboltSectionLabel(text = stringResource(id = R.string.theme_preset_label))
        Spacer(Modifier.height(6.dp))
        UnboltHelpLine(text = stringResource(id = R.string.theme_preset_help))
        val pack = PackTheme.tokens(LocalContext.current)
        Text(
            text = if (pack != null) stringResource(R.string.design_pack_active, pack.name)
                   else stringResource(R.string.design_pack_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(12.dp))
        ThemePresets.all.chunked(3).forEachIndexed { rowIndex, row ->
            if (rowIndex > 0) {
                Spacer(Modifier.height(8.dp))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { preset ->
                    ThemePresetTile(
                        preset = preset,
                        palette = preset.palette(dark),
                        selected = preset.id == selectedPreset.id,
                        onClick = { adapter.onChange(preset) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(id = R.string.theme_preset_selected, selectedPreset.name()),
            style = UnboltTheme.type.small,
            color = colors.dim,
        )
    }
}

@Composable
private fun ThemePresetTile(
    preset: ThemePreset,
    palette: ThemePalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape((preset.radiusDp * 0.8f).dp)
    val markerColor = Color(palette.primary)
    Box(
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(shape)
            .background(Color(palette.bg))
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) markerColor else Color(palette.line),
                shape = shape,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(10.dp)
            .semantics { this.selected = selected },
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Swatch(Color(palette.primary))
                Swatch(Color(palette.surfaceHigh))
                Swatch(Color(palette.tertiary))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preset.name(),
                    style = UnboltTheme.type.small,
                    color = Color(palette.text),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = markerColor,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Swatch(color: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
    )
}

@Composable
private fun ThemePreset.name(): String = stringResource(id = nameResourceId)
