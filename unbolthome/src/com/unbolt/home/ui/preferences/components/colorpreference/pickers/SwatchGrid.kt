// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.colorpreference.pickers

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreferenceEntry
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.theme.isSelectedThemeDark
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

object SwatchGridDefaults {
    val GutterSize = 12.dp
    val SwatchMaxWidth = 56.dp
    const val COLUMN_COUNT = 6
}

@Composable
fun <T> SwatchGrid(
    entries: List<ColorPreferenceEntry<T>>,
    onSwatchClick: (T) -> Unit,
    isSwatchSelected: (T) -> Boolean,
    modifier: Modifier = Modifier,
    contentModifier: Modifier = Modifier,
) {
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)

    PreferenceGroup(
        heading = stringResource(id = R.string.swatches),
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .background(color = MaterialTheme.colorScheme.surfaceContainer)
                .then(contentModifier),
        ) {
            // 40 dp minimum per swatch: at 240 dp the fixed six columns gave
            // 25 dp squares, below a real touch target. The grid now takes as
            // many columns as fit and never more than six.
            val gutter = SwatchGridDefaults.GutterSize
            val columnCount = ((maxWidth + gutter) / (40.dp + gutter))
                .toInt()
                .coerceIn(3, SwatchGridDefaults.COLUMN_COUNT)
            val rowCount = (entries.size - 1) / columnCount + 1
            Column {
                for (rowNo in 1..rowCount) {
                    val firstIndex = (rowNo - 1) * columnCount
                    val lastIndex = firstIndex + columnCount - 1
                    val indices = firstIndex..lastIndex

                    Row {
                        entries.slice(indices).forEachIndexed { index, colorOption ->
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.Center,
                            ) {
                                ColorSwatch(
                                    entry = colorOption,
                                    onClick = {
                                        mMSDLPlayerWrapper.playToken(MSDLToken.TAP_LOW_EMPHASIS)
                                        onSwatchClick(colorOption.value)
                                    },
                                    modifier = Modifier.widthIn(0.dp, SwatchGridDefaults.SwatchMaxWidth),
                                    selected = isSwatchSelected(colorOption.value),
                                )
                            }
                            if (index != columnCount - 1) {
                                Spacer(modifier = Modifier.width(gutter))
                            }
                        }
                    }
                    if (rowNo != rowCount) {
                        Spacer(modifier = Modifier.height(gutter))
                    }
                }
            }
        }
    }
}

@Composable
fun <T> ColorSwatch(
    entry: ColorPreferenceEntry<T>,
    onClick: () -> Unit,
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val color = if (isSelectedThemeDark) {
        entry.darkColor(LocalContext.current)
    } else {
        entry.lightColor(LocalContext.current)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(ratio = 1F)
            .clip(CircleShape)
            .background(Color(color))
            .clickable(onClick = onClick),
    ) {
        Crossfade(targetState = selected, label = "") {
            if (it) {
                Icon(
                    imageVector = Icons.Rounded.Done,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                )
            }
        }
    }
}
