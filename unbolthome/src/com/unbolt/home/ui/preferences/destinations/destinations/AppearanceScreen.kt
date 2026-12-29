/*
 * Copyright 2026, Unbolt Inc.
 * Licensed under the Apache License, Version 2.0.
 */
package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.unbolt.home.AppIconSwitcher
import com.unbolt.home.launcher.R
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.theme.LauncherThemeController
import com.unbolt.home.ui.preferences.components.ThemeChoice
import com.unbolt.home.ui.preferences.components.controls.ListPreference
import com.unbolt.home.ui.preferences.components.controls.ListPreferenceEntry
import com.unbolt.home.ui.preferences.components.controls.getSteps
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.applyPreferences
import com.unbolt.home.ui.preferences.components.themeEntries
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.theme.isSelectedThemeDark
import kotlin.math.roundToInt

/**
 * PolyQon's six Appearance accents, in its order, with the labels its dots
 * carry (name + "accent"). The stored value is the hex itself; "" is "preset".
 */
private val ACCENT_HEXES = listOf(
    "#3787ff" to R.string.appearance_accent_blue,
    "#30d158" to R.string.appearance_accent_green,
    "#ffb84d" to R.string.appearance_accent_gold,
    "#ff6a3d" to R.string.appearance_accent_ember,
    "#8b5cf6" to R.string.appearance_accent_purple,
    "#64d2ff" to R.string.appearance_accent_cyan,
)

/** Adaptive-icon XML cannot be loaded by painterResource; rasterise it instead. */
@Composable
private fun appIconPainter(res: Int): Painter {
    val ctx = LocalContext.current
    return remember(res) {
        val d = ContextCompat.getDrawable(ctx, res)
            ?: android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT)
        val bmp = android.graphics.Bitmap.createBitmap(
            96, 96, android.graphics.Bitmap.Config.ARGB_8888,
        )
        d.setBounds(0, 0, 96, 96)
        d.draw(android.graphics.Canvas(bmp))
        BitmapPainter(bmp.asImageBitmap())
    }
}

/**
 * Home's four-alias launcher icon replaces PolyQon's icon picker, and keeps
 * this tab's own card treatment.
 */
@Composable
private fun AppIconCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var variant by remember { mutableStateOf(AppIconSwitcher.current(context)) }
    val colors = UnboltTheme.colors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(UnboltTheme.shapes.card)
            .background(colors.surface)
            .border(1.dp, colors.border, UnboltTheme.shapes.card)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 22.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.width(3.dp).height(14.dp).clip(RoundedCornerShape(1.5.dp)).background(colors.blue))
            Text(
                stringResource(R.string.appearance_icon_label),
                color = colors.text,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Text(
            stringResource(R.string.appearance_icon_desc),
            color = colors.dim,
            fontSize = 13.sp,
            modifier = Modifier.padding(bottom = 12.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                Triple("default", R.string.appearance_icon_original, R.drawable.ic_launcher_home),
                Triple("violet", R.string.appearance_icon_violet, R.mipmap.ic_launcher_home_violet),
                Triple("green", R.string.appearance_icon_green, R.mipmap.ic_launcher_home_green),
                Triple("dark", R.string.appearance_icon_dark, R.mipmap.ic_launcher_home_dark),
            ).forEach { (key, labelRes, res) ->
                val label = stringResource(labelRes)
                val active = variant == key
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(UnboltTheme.shapes.input)
                        .background(if (active) colors.blue.copy(alpha = 0.14f) else colors.surface2)
                        .border(
                            1.dp,
                            if (active) colors.blue else colors.border,
                            UnboltTheme.shapes.input,
                        )
                        .clickable {
                            AppIconSwitcher.apply(context, key)
                            variant = key
                        }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Image(
                        painter = appIconPainter(res),
                        contentDescription = label,
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        label,
                        style = UnboltTheme.type.small,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = colors.text,
                        maxLines = 1,
                    )
                    Text(
                        stringResource(
                            if (active) R.string.appearance_icon_active
                            else R.string.appearance_icon_tap,
                        ),
                        style = UnboltTheme.type.monoMicro,
                        color = if (active) colors.blue else colors.muted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** A label on PolyQon's .lbl: 14 dp, medium, on-surface. */
@Composable
private fun SettingLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = UnboltTheme.type.body.copy(fontWeight = FontWeight.Medium, fontSize = 14.sp),
        color = UnboltTheme.colors().text,
        modifier = modifier.widthIn(min = 105.dp),
    )
}

/** PolyQon's .hint: 11 px dim, 14 px above and 16 px below (the dump measures 11 px). */
@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        style = UnboltTheme.type.body.copy(fontWeight = FontWeight.Normal, fontSize = 11.sp),
        color = UnboltTheme.colors().dim,
        modifier = Modifier.padding(top = 14.dp, bottom = 16.dp),
    )
}

/** A .setting's hairline border-top (55% of the theme's border colour). */
@Composable
private fun SettingRule() {
    HorizontalDivider(
        thickness = 1.dp,
        color = UnboltTheme.colors().border.copy(alpha = 0.55f),
    )
}

/** The .preset-tile swatch: the theme's own background and line. */
private fun swatch(theme: String, dark: Boolean): Pair<Color, Color> {
    LauncherThemeController.presetSurfaces(theme)?.let { return Color(it[0]) to Color(it[2]) }
    val brand = when {
        theme == ThemeChoice.LIGHT -> UnboltTheme.light
        theme == ThemeChoice.SYSTEM -> if (dark) UnboltTheme.dark else UnboltTheme.light
        else -> UnboltTheme.dark
    }
    return brand.bg to brand.border
}

@Composable
private fun ThemeTile(
    value: String,
    label: String,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = UnboltTheme.colors()
    // --radius-md: 16px; the swatch inside it is 16 - 4 = 12px.
    val shape = RoundedCornerShape(16.dp)
    val swatchShape = RoundedCornerShape(12.dp)
    val (swatchBg, swatchLine) = swatch(value, dark)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface2)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) colors.blue else colors.border,
                shape = shape,
            )
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(swatchShape)
                .background(swatchBg)
                .border(1.dp, swatchLine, swatchShape),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(colors.blue, colors.purple, colors.cyan).forEach { dot ->
                Box(Modifier.size(9.dp).clip(CircleShape).background(dot))
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                style = UnboltTheme.type.small.copy(
                    fontWeight = FontWeight(650),
                    fontSize = 12.sp,
                ),
                color = colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.blue,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/** .preset-tiles: three columns above 430 dp, two at and below it, 10 dp gap. */
@Composable
private fun ThemeTiles(selected: String, onSelect: (String) -> Unit) {
    val dark = isSelectedThemeDark
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth <= 430.dp) 2 else 3
        Column(modifier = Modifier.fillMaxWidth()) {
            themeEntries.chunked(columns).forEachIndexed { index, row ->
                if (index > 0) {
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { entry ->
                        ThemeTile(
                            value = entry.value,
                            label = entry.label(),
                            selected = entry.value == selected,
                            dark = dark,
                            onClick = { onSelect(entry.value) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(columns - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * .accent-dot: a 44 dp touch box, a 26 dp dot, a 2 dp on-surface ring and a
 * further 2 dp accent ring when the dot is the active one.
 */
@Composable
private fun AccentDot(
    hex: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = UnboltTheme.colors()
    val dot = remember(hex) { Color(android.graphics.Color.parseColor(hex)) }
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .semantics {
                this.selected = selected
                contentDescription = label
            },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            // box-shadow: 0 0 0 2px var(--accent)
            Box(
                Modifier
                    .size(34.dp)
                    .border(2.dp, colors.blue, CircleShape),
            )
            // border: 2px solid var(--text), drawn over the dot's own edge.
            Box(
                Modifier
                    .size(30.dp)
                    .border(2.dp, colors.text, CircleShape),
            )
        }
        // 44 box - 2 border - 7 padding each side = 26 dp of colour.
        Box(Modifier.size(26.dp).clip(CircleShape).background(dot))
    }
}

/** .card-actions: 44 dp buttons, 8 dp apart, Apply at 1.25 and Reset at 1. */
@Composable
private fun CardActions(onApply: () -> Unit, onReset: () -> Unit) {
    val colors = UnboltTheme.colors()
    // The caller's 12 dp spacer is the row's margin-top; the divider is its
    // border-top and the 12 dp under it is its padding-top.
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CardActionButton(
                text = stringResource(R.string.action_apply),
                filled = true,
                onClick = onApply,
                modifier = Modifier.weight(1.25f),
            )
            CardActionButton(
                text = stringResource(R.string.action_reset),
                filled = false,
                onClick = onReset,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun CardActionButton(
    text: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = UnboltTheme.colors()
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .clip(shape)
            .background(if (filled) colors.blue.copy(alpha = 0.18f) else colors.surface2)
            .border(1.dp, if (filled) colors.blue.copy(alpha = 0.55f) else colors.border, shape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = UnboltTheme.type.small.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.5.sp,
            ),
            color = if (filled) colors.text else colors.dim,
            maxLines = 1,
        )
    }
}

/**
 * Appearance — PolyQon's Appearance tab, in its order and at its geometry:
 * theme tiles, corner radius, accent dots, motion, then Apply / Reset. Every
 * value is the launcher's own; nothing here touches the phone.
 */
@Composable
fun AppearanceScreen(modifier: Modifier = Modifier) {
    val prefs = preferenceManager2()
    val context = LocalContext.current
    val colors = UnboltTheme.colors()

    val themeAdapter = preferenceManager().launcherTheme.getAdapter()
    val theme by themeAdapter.state
    val radiusAdapter = prefs.cornerRadiusDp.getAdapter()
    val accentAdapter = prefs.accentHex.getAdapter()
    val accentHex by accentAdapter.state

    // The slider is in real dp: the override when one is set, else the theme's
    // own radius. Writing 0 hands the shape back to the theme.
    val minDp = LauncherThemeController.MIN_RADIUS_DP.toFloat()
    val maxDp = LauncherThemeController.MAX_RADIUS_DP.toFloat()
    val effectiveDp = LauncherThemeController.presetRadiusDp(context)
    var sliderDp by remember { mutableFloatStateOf(effectiveDp.toFloat()) }
    LaunchedEffect(effectiveDp) { sliderDp = effectiveDp.toFloat() }

    PreferenceLayout(
        label = stringResource(R.string.appearance_title),
        subtitle = stringResource(R.string.appearance_intro),
        modifier = modifier,
        backArrowVisible = false,
        brandTitle = false,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            // PolyQon's Appearance tab opens with the App icon card (its
            // #appIconGroup is the first child of #tab-look), then the settings.
            AppIconCard()
            Spacer(Modifier.height(10.dp))
            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                SettingLabel(stringResource(R.string.theme_label))
                Spacer(Modifier.height(12.dp))
                ThemeTiles(
                    selected = theme,
                    onSelect = { themeAdapter.onChange(it) },
                )
            }
            Hint(stringResource(R.string.appearance_theme_hint))
            SettingRule()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SettingLabel(stringResource(R.string.corner_radius_label))
                Slider(
                    value = sliderDp,
                    onValueChange = { sliderDp = it },
                    onValueChangeFinished = { radiusAdapter.onChange(sliderDp.roundToInt()) },
                    valueRange = minDp..maxDp,
                    steps = getSteps(minDp..maxDp, 1f),
                    modifier = Modifier.weight(1f).height(24.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = colors.blue,
                        activeTrackColor = colors.blue,
                        inactiveTrackColor = colors.surface3,
                        activeTickColor = colors.blue,
                        inactiveTickColor = colors.border,
                    ),
                )
                Text(
                    text = stringResource(
                        R.string.n_dp,
                        sliderDp.roundToInt(),
                    ),
                    style = UnboltTheme.type.body.copy(
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                    ),
                    color = colors.text,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    modifier = Modifier.widthIn(min = 52.dp),
                )
            }
            Hint(stringResource(R.string.appearance_radius_hint))
            SettingRule()

            Column(modifier = Modifier.padding(vertical = 10.dp)) {
                SettingLabel(stringResource(R.string.appearance_accent_label))
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ACCENT_HEXES.forEach { (hex, labelRes) ->
                        AccentDot(
                            hex = hex,
                            label = stringResource(labelRes),
                            selected = accentHex.equals(hex, ignoreCase = true),
                            onClick = {
                                accentAdapter.onChange(
                                    if (accentHex.equals(hex, ignoreCase = true)) "" else hex,
                                )
                            },
                        )
                    }
                }
            }
            Hint(stringResource(R.string.appearance_accent_hint))
            SettingRule()
        }

        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            Spacer(Modifier.height(12.dp))
            CardActions(
                onApply = { applyPreferences(context) },
                onReset = {
                    themeAdapter.onChange(ThemeChoice.DARK)
                    radiusAdapter.onChange(0)
                    accentAdapter.onChange("")
                    applyPreferences(context)
                },
            )
            // The dock floats over the content; keep the last card clear of it.
            Spacer(Modifier.height(96.dp))
        }
    }
}
