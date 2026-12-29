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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.unbolt.home.ui.theme.UnboltTheme

@Composable
fun PreferenceGroup(
    modifier: Modifier = Modifier,
    heading: String? = null,
    description: String? = null,
    showDescription: Boolean = false,
    itemSpacing: Dp = 0.dp,
    // Every settings card in a module is a dropdown; a group with no heading
    // would have an empty header, so those stay plain.
    collapsible: Boolean = true,
    summary: String? = null,
    stateKey: String? = null,
    initiallyExpanded: Boolean = false,
    // Info-only cards (About, Help, Updates) have nothing to write, so they
    // show no Apply/Reset pair.
    showActions: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colors = UnboltTheme.colors()
    // PolyQon's `section` card, copied exactly from index.html:138-141: panel
    // fill, 1 px border, 18 px radius, 24 px padding. The rows inside carry
    // 18 dp of their own inset, so the card adds 6 dp to land on 24.
    val shape = RoundedCornerShape(18.dp)
    val accent = colors.blue

    var expanded by rememberSaveable(stateKey) { mutableStateOf(initiallyExpanded) }
    // No heading means no dropdown: an empty header would be a dead control.
    val openable = collapsible && !heading.isNullOrBlank()
    // Everything this card shows, captured so Reset has something to restore.
    val groupState = rememberPrefGroupState()
    val context = androidx.compose.ui.platform.LocalContext.current

    // 10 dp is the settings screen gutter every section shares. On a 240 dp
    // screen the old 16 dp gutter plus the card's 6 dp plus the row inset ate a
    // third of the width before any text was drawn.
    Column(
        modifier = modifier.padding(horizontal = 10.dp),
    ) {
        if (!openable) {
            PreferenceGroupHeading(heading)
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(1.dp, colors.border, shape)
                .padding(horizontal = 4.dp, vertical = if (openable) 2.dp else 6.dp),
        ) {
            if (openable) {
                UnboltAccordionHeader(
                    accent = accent,
                    label = heading.orEmpty(),
                    summary = summary ?: description,
                    expanded = expanded,
                    onClick = { expanded = !expanded },
                )
            }
            AnimatedVisibility(
                visible = !openable || expanded,
                enter = fadeIn(tween(UnboltTheme.motionOrInstant.quick)) +
                    expandVertically(tween(UnboltTheme.motionOrInstant.standard)),
                exit = fadeOut(tween(UnboltTheme.motionOrInstant.quick)) +
                    shrinkVertically(tween(UnboltTheme.motionOrInstant.quick)),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(itemSpacing),
                ) {
                    CompositionLocalProvider(LocalPrefGroup provides groupState) {
                        content()
                    }
                }
            }
            // Only on an open card: a collapsed dropdown does not need a
            // persistent Apply/Reset bar (values are written as you tap them;
            // Apply only restarts the launcher).
            if (showActions && (!openable || expanded)) PreferenceCardActions(
                accent = accent,
                onApply = { applyPreferences(context) },
                onReset = {
                    groupState.reset()
                    android.widget.Toast.makeText(context, "Reset", android.widget.Toast.LENGTH_SHORT).show()
                },
            )
        }
        PreferenceGroupDescription(
            description = description,
            showDescription = showDescription && (!openable || expanded),
            onClick = if (openable) {
                { expanded = !expanded }
            } else {
                null
            },
        )
    }
}

@Composable
fun PreferenceGroupHeading(
    heading: String?,
    modifier: Modifier = Modifier,
) {
    val colors = UnboltTheme.colors()
    if (heading != null) {
        // PolyQon's `h2` (index.html:142), same as the accordion header.
        Text(
            text = heading.uppercase(),
            color = colors.dim,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
                .fillMaxWidth()
                .padding(start = 2.dp, top = 4.dp, bottom = 4.dp)
                .semantics { this.heading() },
        )
    } else {
        SpacerSmall()
    }
}

@Composable
private fun SpacerSmall() {
    androidx.compose.foundation.layout.Spacer(modifier = Modifier.requiredHeight(2.dp))
}

@Composable
fun PreferenceGroupDescription(
    modifier: Modifier = Modifier,
    description: String? = null,
    showDescription: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    description?.let {
        ExpandAndShrink(
            modifier = modifier,
            visible = showDescription,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (onClick != null) {
                            Modifier.clickable(onClick = onClick)
                        } else {
                            Modifier
                        },
                    )
                    .padding(start = 2.dp, end = 10.dp, top = 4.dp),
            ) {
                UnboltHelpLine(text = it)
            }
        }
    }
}

/**
 * A card's Apply / Reset pair: small, right-aligned, one per card. Apply makes
 * the launcher re-read the values it was just given; Reset puts the card back to
 * the values it opened with.
 */
@Composable
private fun PreferenceCardActions(
    accent: androidx.compose.ui.graphics.Color,
    onApply: () -> Unit,
    onReset: () -> Unit,
) {
    val colors = UnboltTheme.colors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardActionButton(text = "Reset", accent = colors.dim, filled = false, onClick = onReset)
        Spacer(Modifier.width(8.dp))
        CardActionButton(text = "Apply", accent = accent, filled = true, onClick = onApply)
    }
}

@Composable
private fun CardActionButton(
    text: String,
    accent: androidx.compose.ui.graphics.Color,
    filled: Boolean,
    onClick: () -> Unit,
) {
    val colors = UnboltTheme.colors()
    Box(
        modifier = Modifier
            .clip(UnboltTheme.shapes.input)
            .background(if (filled) accent.copy(alpha = 0.20f) else androidx.compose.ui.graphics.Color.Transparent)
            .border(1.dp, accent.copy(alpha = if (filled) 0.70f else 0.35f), UnboltTheme.shapes.input)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        androidx.compose.material3.Text(
            text = text,
            style = UnboltTheme.type.small,
            color = if (filled) accent else colors.dim,
        )
    }
}
