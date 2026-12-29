/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2

/**
 * PolyQon aurora backdrop for the settings shell, matched to Manager's
 * three-colour field. Static by design: the launcher settings must never keep
 * the GPU awake. The stored backdrop choice (aurora / plain / grid) is honoured.
 */
@Composable
fun UnboltSettingsBackdrop(modifier: Modifier = Modifier) {
    val colors = UnboltTheme.colors()
    val backdrop by preferenceManager2().backdrop.asState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Settings shell: flat family surface. Hub has no coloured wash
                // behind its header, and the old green/blue radials made Home
                // look like a different product.
                drawRect(colors.bg)
                if (true) return@drawBehind
                when (backdrop) {
                    "plain" -> Unit
                    "grid" -> {
                        val step = 56f * density
                        val line = colors.border
                        var x = 0.5f
                        while (x < size.width) {
                            drawLine(line, Offset(x, 0f), Offset(x, size.height), 1f)
                            x += step
                        }
                        var y = 0.5f
                        while (y < size.height) {
                            drawLine(line, Offset(0f, y), Offset(size.width, y), 1f)
                            y += step
                        }
                    }
                    else -> {
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(colors.green.copy(alpha = 0.40f), Color.Transparent),
                                center = Offset(size.width * 0.85f, size.height * 0.08f),
                                radius = size.width * 0.62f,
                            ),
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(colors.blue.copy(alpha = 0.33f), Color.Transparent),
                                center = Offset(size.width * 0.10f, size.height * 0.85f),
                                radius = size.width * 0.68f,
                            ),
                        )
                        drawRect(
                            Brush.radialGradient(
                                colors = listOf(colors.purple.copy(alpha = 0.27f), Color.Transparent),
                                center = Offset(size.width * 0.50f, size.height * 0.50f),
                                radius = size.width * 0.50f,
                            ),
                        )
                    }
                }
            },
    )
}
