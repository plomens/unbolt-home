// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.layout

import android.animation.ValueAnimator
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.unbolt.home.preferences.observeAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PolyQon's theme chip, verbatim from `build/pkg/assets/index.html` + `shared/tokens.css`:
 * 44 dp squircle, 12 dp corners, chip surface at 55 % with a 1 dp token border, the current
 * mode's glyph at 16 sp, press scale 0.92 over 180 ms on the site's curve, no ripple.
 *
 * Same file as Manager, Dev and Unpaq — one button, five apps.
 */
@Composable
fun PolyQonThemeButton(
    dark: Boolean,
    mode: String,
    contentLabel: String,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && ValueAnimator.areAnimatorsEnabled()) 0.92f else 1f,
        animationSpec = tween(180, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)),
        label = "polyqon-theme-press",
    )
    val border = if (dark) Color(0xFF36415C) else Color(0xFFD9DCE3)
    val chip = if (dark) Color(0xFF24304C) else Color(0xFFE4E9F2)
    val ink = if (dark) Color(0xFFF2F5FF) else Color(0xFF1C1C1E)
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(44.dp)
            .scale(scale)
            .clip(shape)
            .background(chip.copy(alpha = 0.55f))
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = contentLabel },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = when (mode) {
                "dark" -> "\uD83C\uDF19"
                "light" -> "\u2600\uFE0F"
                else -> "\uD83D\uDD01"
            },
            fontSize = 16.sp,
            color = ink,
        )
    }
}

/**
 * The family help chip: Manager's `polyqonChip()` verbatim,
 * 44 dp squircle with the PolyQon border, `?` at 20 sp bold. Same chip in all
 * five apps; this replaces Home's HelpOutline icon.
 */
@Composable
fun FamilyHelpChip(onClick: () -> Unit, contentLabel: String = "Help") {
    val dark = com.unbolt.home.ui.theme.UnboltTheme.colors().text.luminance() > 0.5f
    val shape = RoundedCornerShape(12.dp)
    val fill = if (dark) Color(0x0FFFFFFF) else Color(0x0D000000)
    val border = if (dark) Color(0xFF36415C) else Color(0xFFD9DCE3)
    val ink = if (dark) Color(0xFFE9EEFF) else Color(0xFF1B2438)
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, border, shape)
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(color = ink),
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = contentLabel },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = "?", fontSize = 20.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = ink)
    }
}

/**
 * The theme control itself: PolyQon's chip, wired to Home's `launcherTheme`.
 * Lives here (not in a home page) so every screen's bar carries the same button.
 */
@Composable
fun FamilyThemeChip() {
    val themePref = com.unbolt.home.preferences.preferenceManager().launcherTheme
    val themeChoice by themePref.observeAsState()
    val mode = when (themeChoice) {
        com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT -> "light"
        com.unbolt.home.ui.preferences.components.ThemeChoice.SYSTEM -> "system"
        else -> "dark"
    }
    PolyQonThemeButton(
        dark = mode != "light",
        mode = mode,
        contentLabel = "Switch light, dark or system",
        onClick = {
            themePref.set(
                when (mode) {
                    "dark" -> com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT
                    "light" -> com.unbolt.home.ui.preferences.components.ThemeChoice.SYSTEM
                    else -> com.unbolt.home.ui.preferences.components.ThemeChoice.DARK
                },
            )
        },
    )
}
