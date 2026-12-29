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

package com.unbolt.home.ui.preferences.components.colorpreference

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.Preferences
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.navigation.ColorSelection as ColorSelectionRoute
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.util.preview.PreferenceGroupPreviewContainer
import com.unbolt.home.ui.util.preview.PreviewUnboltHome
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import com.patrykmichalik.opto.domain.Preference

/**
 * A custom implementation of [PreferenceTemplate] for [ColorOption] preferences.
 *
 * @see ColorSelection
 */
@Composable
fun ColorPreference(
    preference: Preference<ColorOption, String, Preferences.Key<String>>,
    modifier: Modifier = Modifier,
) {
    val modelList = ColorPreferenceModelList.INSTANCE.get(LocalContext.current)
    val model = modelList[preference.key.name]
    val adapter: PreferenceAdapter<ColorOption> = model.prefObject.getAdapter()
    val navController = LocalNavController.current
    ColorPreference(
        label = stringResource(id = model.labelRes),
        selectedColor = adapter.state.value,
        onClick = { navController.navigate(route = ColorSelectionRoute(model.prefObject.key.name)) },
        modifier = modifier,
    )
}

@Composable
fun ColorPreference(
    label: String,
    selectedColor: ColorOption,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    PreferenceTemplate(
        title = { Text(text = label) },
        modifier = modifier,
        description = {
            Text(text = selectedColor.colorPreferenceEntry.label())
        },
        endWidget = {
            ColorDot(selectedColor.colorPreferenceEntry)
        },
        onClick = {
            mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
            onClick()
        },
    )
}

@PreviewUnboltHome
@Composable
private fun ColorPreferencePreview() {
    UnboltHomeTheme {
        PreferenceGroupPreviewContainer {
            ColorPreference(
                label = "Accent Color",
                selectedColor = ColorOption.UnboltHomeBlue,
                onClick = {},
            )
        }
    }
}
