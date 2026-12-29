// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.unbolt.home.Haptics
import com.unbolt.home.ui.theme.UnboltTheme
import androidx.compose.ui.platform.LocalContext

/**
 * The haptics card — one design for every app in the suite.
 *
 * Geometry is PolyQon's `section` card copied from `polyqon-web/build/pkg/assets/index.html`:
 * 18 px radius, 1 px border, 24 px padding, 11 px monospace uppercase heading with 1.4 px
 * tracking and 14 px below (`:138-142`). Rows follow `.setting` (`:206-209`): 15 px label,
 * 13 px accent value on the right, 14 px gap, 18 px vertical rhythm.
 *
 * The identical file exists in Unpaq, Manager and Home; Hub carries the same numbers in XML.
 * Change one, change all.
 */
@Composable
fun HapticsCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val colors = UnboltTheme.colors()
    var enabled by remember { mutableStateOf(Haptics.enabled(ctx)) }
    var level by remember { mutableFloatStateOf(Haptics.intensity(ctx).toFloat()) }

    PolyqonCard(title = "Haptics", modifier = modifier) {
        Text(
            "Precise ticks, clicks and a double-tap on success.",
            color = colors.dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Haptic feedback",
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = enabled,
                onCheckedChange = { on ->
                    enabled = on
                    Haptics.setEnabled(ctx, on)
                    Haptics.success(ctx)
                },
            )
        }
        Text(
            "Intensity: ${level.toInt()}%",
            color = colors.text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
        )
        Slider(
            value = level,
            valueRange = 0f..100f,
            steps = 19,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = colors.blue,
                activeTrackColor = colors.blue,
                inactiveTrackColor = colors.surface3,
                activeTickColor = colors.blue,
                inactiveTickColor = colors.border,
            ),
            onValueChange = { v ->
                level = v
                Haptics.setIntensity(ctx, v.toInt())
                Haptics.tick(ctx)
            },
            onValueChangeFinished = { Haptics.success(ctx) },
        )
        OutlinedButton(
            onClick = { Haptics.success(ctx) },
            modifier = Modifier.fillMaxWidth().height(44.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text("Test haptics", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(2.dp))
        Box(Modifier.fillMaxWidth().height(0.dp).clip(RoundedCornerShape(0.dp)).background(colors.border))
    }
}
