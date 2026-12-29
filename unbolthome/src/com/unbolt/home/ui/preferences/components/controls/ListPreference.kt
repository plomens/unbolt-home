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

package com.unbolt.home.ui.preferences.components.controls

import android.R as AndroidR
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.ui.ModalBottomSheetContent
import com.unbolt.home.ui.preferences.components.layout.PreferenceDivider
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.util.bottomSheetHandler
import com.unbolt.home.ui.util.preview.PreferenceGroupPreviewContainer
import com.unbolt.home.ui.util.preview.PreviewUnboltHome
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun <T> ListPreference(
    adapter: PreferenceAdapter<T>,
    entries: List<ListPreferenceEntry<T>>,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    endWidget: (@Composable () -> Unit)? = null,
) {
    val value = adapter.state.value
    ListPreference(
        entries = entries,
        value = value,
        onValueChange = adapter::onChange,
        label = label,
        modifier = modifier,
        enabled = enabled,
        description = description,
        endWidget = endWidget,
    )
}

@Composable
fun <T> ListPreference(
    entries: List<ListPreferenceEntry<T>>,
    value: T,
    onValueChange: (T) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    description: String? = null,
    endWidget: (@Composable () -> Unit)? = null,
) {
    val bottomSheetHandler = bottomSheetHandler
    val currentValueLabel = entries.firstOrNull { it.value == value }?.label?.invoke()
    val currentDescription = description ?: currentValueLabel
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    PreferenceTemplate(
        title = { Text(text = label, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        enabled = enabled,
        description = currentDescription?.let {
            {
                Text(
                    text = it,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        // A help line must not hide which value is active: show it on the right.
        endWidget = endWidget ?: if (description != null && currentValueLabel != null) {
            {
                Text(
                    text = currentValueLabel,
                    color = com.unbolt.home.ui.theme.UnboltTheme.colors().blue,
                )
            }
        } else {
            null
        },
        onClick = if (enabled) {
            {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                bottomSheetHandler.show {
                    ModalBottomSheetContent(
                        title = { Text(label) },
                        buttons = {
                            OutlinedButton(
                                onClick = { bottomSheetHandler.hide() },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(text = stringResource(id = AndroidR.string.cancel))
                            }
                        },
                    ) {
                        LazyColumn {
                            itemsIndexed(entries) { index, item ->
                                if (index > 0) {
                                    PreferenceDivider(startIndent = 32.dp)
                                }
                                PreferenceTemplate(
                                    enabled = item.enabled,
                                    title = { Text(item.label()) },
                                    onClick = {
                                        mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                                        if (item.enabled) {
                                            onValueChange(item.value)
                                            bottomSheetHandler.hide()
                                        }
                                    },
                                    startWidget = {
                                        RadioButton(
                                            selected = item.value == value,
                                            onClick = null,
                                            enabled = item.enabled,
                                        )
                                    },
                                    endWidget = item.endWidget,
                                    colors = ListItemDefaults.colors(
                                        containerColor = Color.Transparent,
                                        disabledContainerColor = Color.Transparent,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        } else {
            null
        },
    )
}

class ListPreferenceEntry<T>(
    val value: T,
    val enabled: Boolean = true,
    val endWidget: (@Composable () -> Unit)? = null,
    val label: @Composable () -> String,
)

@PreviewUnboltHome
@Composable
private fun ListPreferencePreview() {
    val entries = listOf(
        ListPreferenceEntry(value = "option1", label = { "Option 1" }),
        ListPreferenceEntry(value = "option2", label = { "Option 2" }),
        ListPreferenceEntry(value = "option3", label = { "Option 3" }, enabled = false),
    )
    UnboltHomeTheme {
        PreferenceGroupPreviewContainer {
            ListPreference(
                entries = entries,
                value = "option1",
                onValueChange = {},
                label = "List Preference",
                description = "Description",
            )
        }
    }
}
