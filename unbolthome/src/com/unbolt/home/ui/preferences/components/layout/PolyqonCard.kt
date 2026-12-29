// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.unbolt.home.ui.theme.UnboltTheme

/**
 * PolyQon's `section` card, copied from `build/pkg/assets/index.html:138-141`:
 * panel fill, 1 px border, 18 px radius, 24 px padding, 16 px bottom margin; the
 * heading is PolyQon's `h2` — 700 11 px monospace, dim, uppercase, 1.4 px tracking,
 * 14 px below (index.html:142).
 *
 * Home's own preference cards are a different design entirely (gradient, chevron,
 * Apply/Reset). This exists so the pages the owner compares against PolyQon —
 * Appearance and More — are PolyQon's card, not Home's.
 */
@Composable
fun PolyqonCard(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = UnboltTheme.colors()
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.border, shape)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        if (!title.isNullOrEmpty()) {
            Text(
                text = title.uppercase(),
                color = colors.dim,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.4.sp,
            )
            Spacer(Modifier.height(14.dp))
        }
        content()
    }
}
