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

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.navigation.PreferenceRoute
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.util.preview.PreferenceGroupPreviewContainer
import com.unbolt.home.ui.util.preview.PreviewUnboltHome
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun NavigationActionPreference(
    label: String,
    modifier: Modifier = Modifier,
    destination: PreferenceRoute? = null,
    subtitle: String? = null,
    endWidget: (@Composable () -> Unit)? = null,
) {
    val navController = if (destination != null) LocalNavController.current else null
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    PreferenceTemplate(
        title = { Text(text = label) },
        modifier = modifier,
        description = subtitle?.let {
            {
                Text(
                    text = it,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        endWidget = endWidget,
        onClick = if (destination != null) {
            {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                navController?.navigate(
                    route = destination,
                )
            }
        } else {
            null
        },
    )
}

@PreviewUnboltHome
@Composable
private fun SliderPreferencePreview() {
    UnboltHomeTheme {
        PreferenceGroupPreviewContainer {
            NavigationActionPreference(
                label = "Label",
                modifier = Modifier,
                destination = null,
                subtitle = "Subtitle",
                // A literal: navigation_action_end lives in res-unbolt, which the
                // Github flavour does not compile, and a preview must build everywhere.
                endWidget = { Text("End") },
            )
        }
    }
}
