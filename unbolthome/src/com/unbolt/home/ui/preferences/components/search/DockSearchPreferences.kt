// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.search

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.hotseat.DisabledHotseat
import com.unbolt.home.hotseat.HotseatMode
import com.unbolt.home.hotseat.UnboltHomeHotseat
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.qsb.LawnQsbLayout
import com.unbolt.home.qsb.LawnQsbUi
import com.unbolt.home.qsb.QsbActions
import com.unbolt.home.qsb.buildQsbStyle
import com.unbolt.home.qsb.getHotseatBackgroundColor
import com.unbolt.home.qsb.providers.Google
import com.unbolt.home.qsb.providers.PixelSearch
import com.unbolt.home.qsb.providers.QsbSearchProvider
import com.unbolt.home.qsb.rememberHotseatQsbState
import com.unbolt.home.theme.UiColorMode
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.theme.color.tokens.ColorTokens
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.ui.preferences.components.controls.SliderPreference
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.ui.preferences.components.layout.ExpandAndShrink
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.navigation.DockSearchProvider
import com.unbolt.home.ui.theme.isSelectedThemeDark
import com.unbolt.home.ui.theme.preferenceGroupColor
import com.unbolt.home.launcher.R

@Composable
fun DockSearchPreference(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()

    val isHotseatEnabled = prefs2.isHotseatEnabled.getAdapter()
    val hotseatModeAdapter = prefs2.hotseatMode.getAdapter()
    val themeQsbAdapter = prefs2.themedHotseatQsb.getAdapter()
    val qsbCornerAdapter = prefs.hotseatQsbCornerRadius.getAdapter()
    val qsbAlphaAdapter = prefs.hotseatQsbAlpha.getAdapter()
    val qsbHotseatStrokeWidth = prefs.hotseatQsbStrokeWidth.getAdapter()
    val strokeColorStyleAdapter = prefs2.strokeColorStyle.getAdapter()
    val hotseatQsbProviderAdapter by prefs2.hotseatQsbProvider.getAdapter()

    Crossfade(isHotseatEnabled.state.value, label = "transition", modifier = modifier) { hotseatEnabled ->
        val isUnboltHomeHotseat = hotseatModeAdapter.state.value == UnboltHomeHotseat
        if (hotseatEnabled) {
            Column {
                PreferenceGroup {
                    HotseatModePreference(
                        adapter = hotseatModeAdapter,
                    )
                }
                ExpandAndShrink(visible = hotseatModeAdapter.state.value != DisabledHotseat) {
                    Column {
                        DockSearchBarPreview(
                            provider = hotseatQsbProviderAdapter,
                            themed = themeQsbAdapter.state.value,
                            cornerRadiusFactor = qsbCornerAdapter.state.value,
                            transparency = qsbAlphaAdapter.state.value,
                            strokeWidth = qsbHotseatStrokeWidth.state.value,
                            strokeColor = strokeColorStyleAdapter.state.value,
                        )
                    }
                }
                ExpandAndShrink(visible = isUnboltHomeHotseat) {
                    Column {
                        PreferenceGroup(
                            heading = stringResource(R.string.search_bar_settings),
                        ) {
                            NavigationActionPreference(
                                label = stringResource(R.string.search_provider),
                                destination = DockSearchProvider,
                                subtitle = stringResource(
                                    id = QsbSearchProvider.values()
                                        .first { it == hotseatQsbProviderAdapter }
                                        .name,
                                ),
                            )
                        }
                        PreferenceGroup(
                            heading = stringResource(R.string.style),
                        ) {
                            SwitchPreference(
                                adapter = themeQsbAdapter,
                                label = stringResource(id = R.string.apply_accent_color_label),
                            )
                            SliderPreference(
                                label = stringResource(id = R.string.corner_radius_label),
                                adapter = qsbCornerAdapter,
                                step = 0.05F,
                                valueRange = 0F..1F,
                                showAsPercentage = true,
                            )
                            SliderPreference(
                                label = stringResource(id = R.string.qsb_hotseat_background_transparency),
                                adapter = qsbAlphaAdapter,
                                step = 5,
                                valueRange = 0..100,
                                showUnit = "%",
                            )
                            SliderPreference(
                                label = stringResource(id = R.string.qsb_hotseat_stroke_width),
                                adapter = qsbHotseatStrokeWidth,
                                step = 1f,
                                valueRange = 0f..10f,
                                showUnit = "vw",
                            )
                            if (qsbHotseatStrokeWidth.state.value > 0f) {
                                ColorPreference(preference = prefs2.strokeColorStyle)
                            }
                        }
                    }
                }
            }
        } else {
            PreferenceTemplate(
                modifier = Modifier.padding(horizontal = 16.dp),
                onClick = {
                    isHotseatEnabled.onChange(true)
                },
                title = {},
                description = {
                    Text(
                        text = stringResource(id = R.string.enable_dock_to_access_qsb_settings),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                startWidget = {
                    Icon(
                        imageVector = Icons.Rounded.TipsAndUpdates,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        contentDescription = null,
                    )
                },
            )
        }
    }
}

@Composable
private fun DockSearchBarPreview(
    provider: QsbSearchProvider,
    themed: Boolean,
    cornerRadiusFactor: Float,
    transparency: Int,
    strokeWidth: Float,
    strokeColor: ColorOption,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val searchProvider = provider
    val supportsLens = searchProvider == Google || searchProvider == PixelSearch
    val voiceIntent = remember(searchProvider, context) {
        LawnQsbLayout.getVoiceIntent(searchProvider, context)
    }
    val lensIntent = remember(supportsLens, context) {
        if (supportsLens) LawnQsbLayout.getLensIntent(context) else null
    }

    PreferenceGroup(
        heading = stringResource(id = R.string.preview_label),
    ) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(color = preferenceGroupColor(), shape = MaterialTheme.shapes.large)
                .padding(horizontal = 16.dp)
                .width(IntrinsicSize.Max)
                .height(dimensionResource(id = R.dimen.qsb_widget_height) + 24.dp),
            contentAlignment = Alignment.Center,
        ) {
            LawnQsbUi(
                state = rememberHotseatQsbState(
                    searchProvider,
                    themed,
                    showMic = voiceIntent != null,
                    showLens = lensIntent != null,
                ),
                style = buildQsbStyle(
                    context = context,
                    themed = themed,
                    backgroundColor = getHotseatBackgroundColor(
                        context,
                        themed,
                        getThemedQsbBackgroundColor(),
                    ),
                    cornerRadius = cornerRadiusFactor,
                    backgroundAlpha = transparency,
                    strokeWidth = strokeWidth,
                    // Use light color as strokeColor is a static color that doesn't use darkColor
                    strokeColor = strokeColor.colorPreferenceEntry.lightColor.invoke(context),
                ),
                actions = QsbActions(
                    onQsbClick = {},
                    onEndIconClick = {},
                ),
                modifier = Modifier.height(48.dp),
            )
        }
    }
}

@Composable
private fun HotseatModePreference(
    adapter: PreferenceAdapter<HotseatMode>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    val entries = remember {
        HotseatMode.values().map { mode ->
            ListPreferenceEntry(
                value = mode,
                label = { stringResource(id = mode.nameResourceId) },
                enabled = mode.isAvailable(context = context),
            )
        }
    }

    ListPreference(
        adapter = adapter,
        entries = entries,
        label = stringResource(id = R.string.hotseat_mode_label),
        modifier = modifier,
    )
}

@Composable
private fun getThemedQsbBackgroundColor(): Int {
    return ColorTokens.ColorBackground.resolveColor(
        LocalContext.current,
        if (isSelectedThemeDark) UiColorMode.Dark else UiColorMode.Light,
    )
}
