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

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.theme.UnboltTheme

/***
 * A template used to create most preference-related components in the Preference UI.
 *
 * One compact row for a 240 dp-wide screen (Rabbit R1): 44 dp minimum touch
 * height, 10 dp side inset, one-line-or-two summary. The row is transparent so it
 * sits inside one 1px-bordered Unbolt card, keeps the hot 2dp focus ring, and no
 * longer inflates a Material [SegmentedListItem] (whose 56/72/88 dp minimum
 * heights and 16/24 dp content padding wasted a third of the screen width).
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun PreferenceTemplate(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
    enabled: Boolean = true,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    description: (@Composable () -> Unit)? = null,
    startWidget: (@Composable () -> Unit)? = null,
    endWidget: (@Composable () -> Unit)? = null,
    shapes: ListItemShapes = unboltListItemShapes(),
    onClick: (() -> Unit)? = null,
    colors: ListItemColors = unboltListItemColors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val interaction = interactionSource ?: remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val unboltColors = UnboltTheme.colors()
    // Same emphasis as a Material list row: full on-surface when enabled, the
    // 38% disabled ink when not.
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .background(Color.Transparent)
            .border(
                width = if (focused) 2.dp else 0.dp,
                color = if (focused) unboltColors.borderHot else Color.Transparent,
                shape = UnboltTheme.shapes.input,
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = ripple(color = unboltColors.blue),
                        enabled = enabled,
                        role = Role.Button,
                        onClick = { onClick?.invoke() },
                    )
                } else {
                    Modifier
                },
            )
            .then(contentModifier)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = verticalAlignment,
    ) {
        if (startWidget != null) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                startWidget()
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                ProvideTitleTextStyle {
                    title()
                }
            }
            if (description != null) {
                Spacer(Modifier.height(1.dp))
                CompositionLocalProvider(LocalContentColor provides contentColor.copy(alpha = 0.72f)) {
                    ProvideDescriptionTextStyle {
                        description()
                    }
                }
            }
        }
        if (endWidget != null) {
            Spacer(Modifier.width(8.dp))
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                endWidget()
            }
        }
    }
}

@Composable
private fun unboltListItemColors(): ListItemColors {
    return ListItemDefaults.colors(
        containerColor = Color.Transparent,
        disabledContainerColor = Color.Transparent,
    )
}

@Composable
private fun unboltListItemShapes(): ListItemShapes = ListItemDefaults.shapes().copy(
    shape = RoundedCornerShape(0.dp),
    selectedShape = RoundedCornerShape(0.dp),
    pressedShape = RoundedCornerShape(0.dp),
    focusedShape = RoundedCornerShape(0.dp),
    hoveredShape = RoundedCornerShape(0.dp),
)

@Composable
fun ProvideTitleTextStyle(content: @Composable () -> Unit) {
    // 14 sp instead of the Material 16 sp headline: on a 240 dp screen the
    // extra 2 sp is what pushed most row labels onto a second line.
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.titleSmall,
        content = content,
    )
}

@Composable
fun ProvideDescriptionTextStyle(content: @Composable () -> Unit) {
    // 12 sp summary: long help strings used to wrap to three or four lines and
    // turn a 44 dp row into an 88 dp one.
    CompositionLocalProvider(
        LocalTextStyle provides MaterialTheme.typography.bodySmall,
        content = content,
    )
}
