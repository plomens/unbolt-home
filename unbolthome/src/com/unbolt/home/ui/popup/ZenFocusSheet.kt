// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.popup

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.launcher.Launcher
import com.unbolt.home.launcher.R
import com.unbolt.home.views.ComposeBottomSheet
import kotlinx.coroutines.delay

/**
 * Zen focus mode: pick 5/15/25 minutes and watch a dot breathe while the
 * countdown runs. Deliberately plain - one animated circle and a timer cost
 * nothing on the R1's MT6765, and there is no service left running after the
 * sheet closes.
 */
@Composable
fun ZenFocusSheet(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var minutes by rememberSaveable { mutableStateOf(15) }
    var running by rememberSaveable { mutableStateOf(false) }
    var remaining by rememberSaveable { mutableStateOf(15 * 60) }

    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1_000)
            remaining -= 1
        }
        if (remaining <= 0) {
            running = false
        }
    }

    val breath = rememberInfiniteTransition(label = "zen-breath")
    val dotScale by breath.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "zen-dot",
    )
    val dotColor = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(id = R.string.focus_mode),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = formatRemaining(remaining),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        Canvas(modifier = Modifier.size(64.dp)) {
            drawCircle(
                color = dotColor,
                radius = size.minDimension / 2f * dotScale,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(5, 15, 25).forEach { option ->
                val selected = option == minutes
                val onClick = {
                    minutes = option
                    remaining = option * 60
                }
                if (selected) {
                    Button(onClick = onClick, enabled = !running) { Text("$option") }
                } else {
                    OutlinedButton(onClick = onClick, enabled = !running) { Text("$option") }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    if (!running && remaining <= 0) {
                        remaining = minutes * 60
                    }
                    running = !running
                },
            ) {
                Text(
                    stringResource(
                        id = if (running) R.string.focus_pause else R.string.focus_start,
                    ),
                )
            }
            TextButton(onClick = onClose) {
                Text(stringResource(id = R.string.focus_done))
            }
        }
    }
}

private fun formatRemaining(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    return "%02d:%02d".format(safe / 60, safe % 60)
}

/** Opens the focus sheet from anywhere the launcher is available. */
fun showZenFocusSheet(launcher: Launcher) {
    ComposeBottomSheet.show(launcher) {
        ZenFocusSheet(onClose = { close(true) })
    }
}
