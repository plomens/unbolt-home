// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme.preset

import androidx.annotation.StringRes
import com.unbolt.home.launcher.R

/**
 * One colour role of a [ThemePreset] palette.
 *
 * The roles are the same nine values every Unbolt app exposes, so a palette
 * defined here reads identically in RootForge, Hub, Orbit, PolyQon and Home.
 */
enum class ThemePaletteRole {
    Bg,
    Surface,
    SurfaceHigh,
    Line,
    Text,
    Dim,
    Primary,
    OnPrimary,
    Secondary,
    Tertiary,
}

/**
 * A complete palette: both a dark and a light expression of one preset.
 * Colours are opaque ARGB ints so they can be used by the View layer, the
 * Compose shell and the XML colour tokens without conversion.
 */
data class ThemePalette(
    val bg: Int,
    val surface: Int,
    val surfaceHigh: Int,
    val line: Int,
    val text: Int,
    val dim: Int,
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
    val tertiary: Int,
) {
    fun color(role: ThemePaletteRole): Int = when (role) {
        ThemePaletteRole.Bg -> bg
        ThemePaletteRole.Surface -> surface
        ThemePaletteRole.SurfaceHigh -> surfaceHigh
        ThemePaletteRole.Line -> line
        ThemePaletteRole.Text -> text
        ThemePaletteRole.Dim -> dim
        ThemePaletteRole.Primary -> primary
        ThemePaletteRole.OnPrimary -> onPrimary
        ThemePaletteRole.Secondary -> secondary
        ThemePaletteRole.Tertiary -> tertiary
    }
}

/**
 * A named palette plus the corner radius the family uses for that theme.
 *
 * [radiusDp] is the card/panel radius: the settings shell and the launcher
 * popup surfaces derive their shapes from it, and small controls scale down
 * from it rather than keeping a fixed number of their own.
 */
data class ThemePreset(
    val id: String,
    @StringRes val nameResourceId: Int,
    val radiusDp: Int,
    val darkPalette: ThemePalette,
    val lightPalette: ThemePalette,
) {
    fun palette(isDark: Boolean): ThemePalette = if (isDark) darkPalette else lightPalette
}

/**
 * The six presets shared by the Unbolt family. Ids are part of the public
 * contract: the desktop apps store the same strings, so do not rename them.
 *
 * Every hex here is byte-identical to the reference palette in the Manager
 * (`ui/theme/Theme.kt` -> `paletteFor`, which is itself matched to the desktop
 * `hub-qt/qml/Theme.qml`), to PolyQon's `theme-presets.js` and to the Hub's
 * `res/values{,-night}/presets.xml`. [ThemePalette.surfaceHigh] is the one role
 * the Manager does not define; it follows the family "surfaceHigh" token used by
 * Home and PolyQon. Re-check all four tables together before changing a value.
 */
object ThemePresets {

    val Orbit = ThemePreset(
        id = "orbit",
        nameResourceId = R.string.theme_preset_orbit,
        radiusDp = 24,
        darkPalette = ThemePalette(
            bg = c(0xFF0A0C14),
            surface = c(0xFF131A2C),
            surfaceHigh = c(0xFF24304C),
            line = c(0xFF36415C),
            text = c(0xFFF2F5FF),
            dim = c(0xFF9AA6C3),
            primary = c(0xFF6F8CFF),
            onPrimary = c(0xFF08122B),
            secondary = c(0xFFB083FF),
            tertiary = c(0xFF4ADE80),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFF4F6FB),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFE4E9F2),
            line = c(0xFFD9DCE3),
            text = c(0xFF1C1C1E),
            dim = c(0xFF5C6472),
            primary = c(0xFF3B5BDB),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF7B3FD4),
            tertiary = c(0xFF1B8A44),
        ),
    )

    val Obsidian = ThemePreset(
        id = "obsidian",
        nameResourceId = R.string.theme_preset_obsidian,
        radiusDp = 14,
        darkPalette = ThemePalette(
            bg = c(0xFF08090A),
            surface = c(0xFF121315),
            surfaceHigh = c(0xFF202226),
            line = c(0xFF2E3136),
            text = c(0xFFF5F5F2),
            dim = c(0xFFA3A39C),
            primary = c(0xFFFFB454),
            onPrimary = c(0xFF1A1204),
            secondary = c(0xFFE6E6E6),
            tertiary = c(0xFF9ECE6A),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFF5F4EF),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFE7E4D9),
            line = c(0xFFD3CFC2),
            text = c(0xFF16171A),
            dim = c(0xFF55565C),
            primary = c(0xFF8A5A00),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF3B3D42),
            tertiary = c(0xFF3E6B18),
        ),
    )

    val Paper = ThemePreset(
        id = "paper",
        nameResourceId = R.string.theme_preset_paper,
        radiusDp = 20,
        darkPalette = ThemePalette(
            bg = c(0xFF17150F),
            surface = c(0xFF211E16),
            surfaceHigh = c(0xFF38321F),
            line = c(0xFF4C4529),
            text = c(0xFFF5EFDF),
            dim = c(0xFFC0B69E),
            primary = c(0xFFA5A1FF),
            onPrimary = c(0xFF10103A),
            secondary = c(0xFFE8C07A),
            tertiary = c(0xFF7FD1A8),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFF6F2E9),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFEFE9DC),
            line = c(0xFFDCD3C2),
            text = c(0xFF211D16),
            dim = c(0xFF5C5445),
            primary = c(0xFF3F3D9E),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF8A5A2B),
            tertiary = c(0xFF2F6B4F),
        ),
    )

    val Phosphor = ThemePreset(
        id = "phosphor",
        nameResourceId = R.string.theme_preset_phosphor,
        radiusDp = 8,
        darkPalette = ThemePalette(
            bg = c(0xFF000000),
            surface = c(0xFF07110A),
            surfaceHigh = c(0xFF122B18),
            line = c(0xFF1E4A2A),
            text = c(0xFFC8FFD4),
            dim = c(0xFF6FCF8B),
            primary = c(0xFF39FF6A),
            onPrimary = c(0xFF001605),
            secondary = c(0xFFB6FF6A),
            tertiary = c(0xFF22D3EE),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFEFFBF2),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFDCF0E3),
            line = c(0xFFBFD9C8),
            text = c(0xFF10281A),
            dim = c(0xFF3F6B4F),
            primary = c(0xFF0E7A38),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF3C7A00),
            tertiary = c(0xFF006B7A),
        ),
    )

    val Sakura = ThemePreset(
        id = "sakura",
        nameResourceId = R.string.theme_preset_sakura,
        radiusDp = 28,
        darkPalette = ThemePalette(
            bg = c(0xFF1A0F18),
            surface = c(0xFF2A1826),
            surfaceHigh = c(0xFF452A3D),
            line = c(0xFF5C3A50),
            text = c(0xFFFFE9F3),
            dim = c(0xFFD9A8C0),
            primary = c(0xFFFF8FC7),
            onPrimary = c(0xFF2B0016),
            secondary = c(0xFFC49BFF),
            tertiary = c(0xFFFFC46B),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFFFF6FA),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFFFE3EF),
            line = c(0xFFF2CBDD),
            text = c(0xFF2B1220),
            dim = c(0xFF8A4F6B),
            primary = c(0xFFC2185B),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF6A1FB0),
            tertiary = c(0xFF8A5100),
        ),
    )

    val Abyss = ThemePreset(
        id = "abyss",
        nameResourceId = R.string.theme_preset_abyss,
        radiusDp = 20,
        darkPalette = ThemePalette(
            bg = c(0xFF04121A),
            surface = c(0xFF0A2230),
            surfaceHigh = c(0xFF12394C),
            line = c(0xFF1E5470),
            text = c(0xFFE0F7FF),
            dim = c(0xFF8FC4D6),
            primary = c(0xFF22D3EE),
            onPrimary = c(0xFF00222B),
            secondary = c(0xFF6FB1FF),
            tertiary = c(0xFF4ADE80),
        ),
        lightPalette = ThemePalette(
            bg = c(0xFFEFFAFF),
            surface = c(0xFFFFFFFF),
            surfaceHigh = c(0xFFDDF1FB),
            line = c(0xFFC3E2EF),
            text = c(0xFF06232E),
            dim = c(0xFF3C6B7C),
            primary = c(0xFF00708C),
            onPrimary = c(0xFFFFFFFF),
            secondary = c(0xFF005FC4),
            tertiary = c(0xFF067A35),
        ),
    )

    /** Display order of the picker, matching the family. */
    val all: List<ThemePreset> = listOf(Orbit, Obsidian, Paper, Phosphor, Sakura, Abyss)

    /** Orbit Ice, the existing Unbolt brand palette, stays the default. */
    val DEFAULT: ThemePreset = Orbit

    fun fromId(id: String?): ThemePreset = all.firstOrNull { it.id == id } ?: DEFAULT

    private fun c(value: Long): Int = value.toInt()
}
