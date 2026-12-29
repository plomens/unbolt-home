// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.colorpreference.pickers

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.ui.preferences.components.colorpreference.ColorDot
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreferenceEntry
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun PresetsList(
    dynamicEntries: List<ColorPreferenceEntry<ColorOption>>,
    onPresetClick: (ColorOption) -> Unit,
    isPresetSelected: (ColorOption) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    PreferenceGroup(
        heading = stringResource(id = R.string.dynamic),
        modifier = modifier.padding(top = 12.dp),
    ) {
        dynamicEntries.forEach { entry ->
            PreferenceTemplate(
                title = { Text(text = entry.label()) },
                startWidget = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = isPresetSelected(entry.value),
                            onClick = null,
                        )
                        ColorDot(
                            entry = entry,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                },
                onClick = {
                    mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                    onPresetClick(entry.value)
                },
            )
        }
    }
}
