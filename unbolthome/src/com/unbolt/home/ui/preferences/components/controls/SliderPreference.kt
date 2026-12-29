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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.unbolt.home.preferences.PreferenceAdapter
import com.unbolt.home.preferences.rememberTransformAdapter
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.util.preview.PreferenceGroupPreviewContainer
import com.unbolt.home.ui.util.preview.PreviewUnboltHome
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Utilities
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken
import kotlin.math.roundToInt

private enum class SliderThreshold {
    START,
    END,
}

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Int>,
    valueRange: ClosedRange<Int>,
    step: Int,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
) {
    val transformedAdapter = rememberTransformAdapter(
        adapter = adapter,
        transformGet = { it.toFloat() },
        transformSet = { it.roundToInt() },
    )
    val start = valueRange.start.toFloat()
    val endInclusive = valueRange.endInclusive.toFloat()
    SliderPreference(
        label = label,
        adapter = transformedAdapter,
        valueRange = start..endInclusive,
        step = step.toFloat(),
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
    )
}

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
) {
    var adapterValue by adapter

    SliderPreference(
        label = label,
        value = adapterValue,
        onValueChangeFinished = { newValue ->
            adapterValue = newValue
        },
        valueRange = valueRange,
        step = step,
        modifier = modifier,
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
    )
}

@Composable
private fun SliderPreference(
    label: String,
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
) {
    var sliderValue by remember { mutableFloatStateOf(value) }
    var thresholdReached by remember { mutableStateOf<SliderThreshold?>(null) }
    val unboltColors = UnboltTheme.colors()
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    val getAppropriateHaptic = if (step == 0f) {
        MSDLToken.DRAG_INDICATOR_CONTINUOUS
    } else {
        MSDLToken.DRAG_INDICATOR_DISCRETE
    }

    DisposableEffect(value) {
        sliderValue = value
        thresholdReached = null
        onDispose { }
    }

    PreferenceTemplate(
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = label,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                    LocalTextStyle provides MaterialTheme.typography.bodyLarge,
                ) {
                    val value = snapSliderValue(valueRange.start, sliderValue, step)
                    Text(
                        text = if (showAsPercentage) {
                            stringResource(
                                id = R.string.n_percent,
                                (value * 100).roundToInt(),
                            ) + " $showUnit"
                        } else {
                            value.roundToInt().toString() + " $showUnit"
                        },
                        color = unboltColors.blue,
                    )
                }
            }
        },
        modifier = modifier,
        description = {
            Slider(
                value = sliderValue,
                onValueChange = { newValue ->
                    sliderValue = newValue
                    val threshold = when {
                        newValue <= valueRange.start -> SliderThreshold.START
                        newValue >= valueRange.endInclusive -> SliderThreshold.END
                        else -> null
                    }
                    if (threshold != null) {
                        if (threshold != thresholdReached) {
                            thresholdReached = threshold
                            mMSDLPlayerWrapper.playToken(
                                MSDLToken.DRAG_THRESHOLD_INDICATOR_LIMIT,
                            )
                        }
                    } else {
                        thresholdReached = null
                        val range = valueRange.endInclusive - valueRange.start
                        val scale = if (range == 0f) {
                            1f
                        } else {
                            ((newValue - valueRange.start) / range).coerceIn(0f, 1f)
                        }
                        if (Utilities.ATLEAST_S) {
                            playScaledSliderHaptic(
                                mMSDLPlayerWrapper,
                                getAppropriateHaptic,
                                scale,
                            )
                        } else {
                            mMSDLPlayerWrapper.playToken(getAppropriateHaptic)
                        }
                    }
                },
                onValueChangeFinished = { onValueChangeFinished(sliderValue) },
                valueRange = valueRange,
                steps = getSteps(valueRange, step),
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 8.dp)
                    .height(24.dp),
                colors = SliderDefaults.colors(
                    thumbColor = unboltColors.blue,
                    activeTrackColor = unboltColors.blue,
                    inactiveTrackColor = unboltColors.surface3,
                    activeTickColor = unboltColors.blue,
                    inactiveTickColor = unboltColors.border,
                ),
                enabled = enabled,
            )
        },
    )
}

fun getSteps(valueRange: ClosedFloatingPointRange<Float>, step: Float): Int {
    // Never throw here: this runs inside composition, so a throw takes the whole
    // settings screen (and the launcher) down. Float literals such as 0.95f are
    // 0.9499999…, so exact BigDecimal divisibility is the wrong test — round the
    // tick count and clamp instead (crash reproduced on 0.21.41, 2026-11-20).
    if (step <= 0f) return 0
    val span = valueRange.endInclusive - valueRange.start
    if (span <= 0f) return 0
    val ticks = (span / step).roundToInt()
    return (ticks - 1).coerceAtLeast(0)
}

fun snapSliderValue(start: Float, value: Float, step: Float): Float {
    if (step == 0f) return value
    val distance = value - start
    val stepsFromStart = (distance / step).roundToInt()
    val snappedDistance = stepsFromStart * step
    return start + snappedDistance
}

@PreviewUnboltHome
@Composable
private fun SliderPreferencePreview(
    @PreviewParameter(SliderPreferencePreviewParameterProvider::class) sliderValue: Float,
) {
    UnboltHomeTheme {
        PreferenceGroupPreviewContainer {
            SliderPreference(
                label = "Label",
                value = sliderValue,
                onValueChangeFinished = {},
                valueRange = 0f..1f,
                step = 0.1f,
                showAsPercentage = true,
            )
        }
    }
}

private class SliderPreferencePreviewParameterProvider : PreviewParameterProvider<Float> {
    override val values = sequenceOf(0f, 0.25f, 0.5f, 0.75f, 1f)
}
