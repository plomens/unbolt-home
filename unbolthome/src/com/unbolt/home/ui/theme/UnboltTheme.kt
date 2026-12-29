/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.theme

import com.unbolt.home.animations.HomeAnimationPrefs
import com.unbolt.home.theme.LauncherThemeController
import com.unbolt.home.theme.preset.ThemePalette
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * Canonical Unbolt palette. Values come from BRAND-SYSTEM-2026-11.md.
 *
 * The dark palette is the canonical expression of the brand. The light palette
 * keeps the same roles and accents so the launcher's existing light theme stays
 * usable. Settings follows the launcher's light/dark choice.
 */
@Immutable
data class UnboltColors(
    val bg: Color,
    val bgAlt: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val border: Color,
    val borderHot: Color,
    val text: Color,
    val dim: Color,
    val muted: Color,
    val blue: Color,
    val green: Color,
    val cyan: Color,
    val gold: Color,
    val lava: Color,
    val purple: Color,
)

@Immutable
data class UnboltType(
    val display: TextStyle,
    val title: TextStyle,
    val section: TextStyle,
    val body: TextStyle,
    val small: TextStyle,
    val micro: TextStyle,
    val monoMicro: TextStyle,
    val monoData: TextStyle,
    val button: TextStyle,
)

@Immutable
data class UnboltShapes(
    val input: RoundedCornerShape,
    val card: RoundedCornerShape,
    val sheet: RoundedCornerShape,
)

@Immutable
data class UnboltMotion(
    val quick: Int = 140,
    val standard: Int = 180,
    val large: Int = 220,
)

/**
 * The single token object for the Unbolt settings shell. Compose reads
 * [UnboltTheme.colors] so the shell can follow the launcher's light/dark choice;
 * type, radii and motion stay fixed by the brand.
 */
object UnboltTheme {
    val dark = UnboltColors(
        bg = Color(0xFF0A0C14),
        bgAlt = Color(0xFF0D1220),
        surface = Color(0xFF131A2C),
        surface2 = Color(0xFF1A2438),
        surface3 = Color(0xFF24304C),
        border = Color(0x1FFFFFFF),
        borderHot = Color(0xFFC49BFF),
        text = Color(0xFFF2F5FF),
        dim = Color(0xFF9AA6C3),
        muted = Color(0xFF6F7C94),
        // Vivid family inks: the same hues as before, pushed up in chroma so the
        // dashboard reads as colour rather than tinted grey.
        blue = Color(0xFF4D7CFF),
        green = Color(0xFF2BE884),
        cyan = Color(0xFF2FE0FF),
        gold = Color(0xFFFFC23A),
        lava = Color(0xFFFF6A47),
        purple = Color(0xFFB77BFF),
    )

    /**
     * Light counterpart for the launcher's existing light theme. The darker
     * accent values preserve contrast on light surfaces.
     */
    /**
     * Black (AMOLED): the dark palette with true-black surfaces, so every card,
     * sheet and page background is #000 on an OLED panel.
     */
    val blackColors = dark.copy(
        bg = Color(0xFF000000),
        bgAlt = Color(0xFF000000),
        surface = Color(0xFF070707),
        surface2 = Color(0xFF0E0E0E),
        surface3 = Color(0xFF161616),
    )

    val light = UnboltColors(
        bg = Color(0xFFF2F2F7),
        bgAlt = Color(0xFFE9EDF5),
        surface = Color(0xFFFFFFFF),
        surface2 = Color(0xFFF3F5FA),
        surface3 = Color(0xFFE4E9F2),
        border = Color(0x1F000000),
        borderHot = Color(0xFF6A1FB0),
        text = Color(0xFF1C1C1E),
        dim = Color(0xFF6E6E73),
        muted = Color(0xFF8E8E93),
        blue = Color(0xFF4F6BDB),
        green = Color(0xFF1B8A44),
        cyan = Color(0xFF0B7C9A),
        gold = Color(0xFF9A6400),
        lava = Color(0xFFC44A2A),
        purple = Color(0xFF6A1FB0),
    )

    val type = UnboltType(
        display = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            letterSpacing = (-0.01).em,
        ),
        title = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 22.sp,
        ),
        section = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            lineHeight = 22.sp,
        ),
        body = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        ),
        small = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = 11.sp,
            lineHeight = 16.sp,
        ),
        micro = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 14.sp,
        ),
        monoMicro = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.16.em,
        ),
        monoData = TextStyle(
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        button = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
            lineHeight = 18.sp,
        ),
    )

    val shapes: UnboltShapes
        @Composable get() {
            // The family radius comes from the selected preset: a 24 dp orbit
            // card, an 8 dp phosphor card, and so on. Controls scale down from
            // it so every corner belongs to the same scale. The Appearance
            // slider's explicit radius wins over the preset.
            val prefs2 = preferenceManager2()
            val preset by prefs2.themePreset.asState()
            val override by prefs2.cornerRadiusDp.asState()
            val radius = LauncherThemeController.radiusDpOr(preset.radiusDp, override).toFloat()
            val inset = (radius * 0.66f).coerceIn(6f, 18f)
            return UnboltShapes(
                input = RoundedCornerShape(inset.dp),
                card = RoundedCornerShape(radius.dp),
                sheet = RoundedCornerShape(radius.dp),
            )
        }

    /** Fixed durations; shell animations should use [motionOrInstant] instead. */
    val motion = UnboltMotion(quick = 130, standard = 220, large = 260)

    /**
     * Durations for the shell, zeroed when the launcher's motion profile is
     * "reduced" (or the system animator scale is off) so every fade, expand and
     * press animation becomes an instant state change instead of running.
     */
    val motionOrInstant: UnboltMotion
        @Composable get() {
            val context = LocalContext.current
            val reduced = HomeAnimationPrefs.resolvedProfile(context) == "reduced"
            return if (reduced) UnboltMotion(0, 0, 0) else UnboltMotion(130, 220, 260)
        }

    /** True when the launcher's motion setting asks for no animation. */
    val reducedMotion: Boolean
        @Composable get() =
            HomeAnimationPrefs.resolvedProfile(LocalContext.current) == "reduced"

    @Composable
    fun colors(): UnboltColors {
        val context = LocalContext.current
        // An explicit legacy mode preset (Black, Midnight, Graphite, Sand,
        // Forest) keeps its own surfaces; otherwise the family preset owns the
        // whole palette in both light and dark mode.
        val surfaces = LauncherThemeController.presetSurfaces(LauncherThemeController.mode(context))
        if (surfaces != null) {
            return dark.copy(
                bg = Color(surfaces[0]),
                bgAlt = Color(surfaces[0]),
                surface = Color(surfaces[1]),
                surface2 = Color(surfaces[2]),
                surface3 = Color(surfaces[2]),
            )
        }
        val preset by preferenceManager2().themePreset.asState()
        return preset.palette(isSelectedThemeDark).toUnboltColors(isSelectedThemeDark)
    }

    @Composable
    fun materialColorScheme(): ColorScheme {
        val colors = colors()
        // The legacy surface presets are dark palettes and already report dark
        // through isSelectedThemeDark, so the theme choice alone decides.
        return if (isSelectedThemeDark) colors.toDarkColorScheme() else colors.toLightColorScheme()
    }

    @Composable
    fun materialTypography(): Typography {
        val base = Typography()
        return Typography(
            displayLarge = type.display,
            displayMedium = type.title,
            displaySmall = type.title,
            headlineLarge = type.display,
            headlineMedium = type.title,
            headlineSmall = type.section,
            titleLarge = type.title,
            titleMedium = type.section,
            titleSmall = type.body.copy(fontWeight = FontWeight.SemiBold),
            bodyLarge = type.body,
            bodyMedium = type.body,
            bodySmall = type.small,
            labelLarge = type.button,
            labelMedium = type.body.copy(fontWeight = FontWeight.SemiBold),
            labelSmall = type.micro,
            displayLargeEmphasized = base.displayLargeEmphasized,
            displayMediumEmphasized = base.displayMediumEmphasized,
            displaySmallEmphasized = base.displaySmallEmphasized,
            headlineLargeEmphasized = base.headlineLargeEmphasized,
            headlineMediumEmphasized = base.headlineMediumEmphasized,
            headlineSmallEmphasized = base.headlineSmallEmphasized,
            titleLargeEmphasized = base.titleLargeEmphasized,
            titleMediumEmphasized = base.titleMediumEmphasized,
            titleSmallEmphasized = base.titleSmallEmphasized,
            bodyLargeEmphasized = base.bodyLargeEmphasized,
            bodyMediumEmphasized = base.bodyMediumEmphasized,
            bodySmallEmphasized = base.bodySmallEmphasized,
            labelLargeEmphasized = base.labelLargeEmphasized,
            labelMediumEmphasized = base.labelMediumEmphasized,
            labelSmallEmphasized = base.labelSmallEmphasized,
        )
    }

    @Composable
    fun materialShapes(): Shapes {
        val prefs2 = preferenceManager2()
        val preset by prefs2.themePreset.asState()
        val override by prefs2.cornerRadiusDp.asState()
        val radius = LauncherThemeController.radiusDpOr(preset.radiusDp, override).toFloat()
        fun shape(factor: Float) =
            RoundedCornerShape((radius * factor).coerceIn(0f, 40f).dp)
        return Shapes(
            extraSmall = shape(0.42f),
            small = shape(0.5f),
            medium = shape(0.66f),
            large = shape(0.83f),
            largeIncreased = shape(1f),
            extraLarge = shape(0.66f),
            extraLargeIncreased = shape(1.16f),
            extraExtraLarge = shape(1.33f),
        )
    }

    /** Maps a family palette onto the settings shell's token names. */
    private fun ThemePalette.toUnboltColors(isDark: Boolean): UnboltColors {
        val brand = if (isDark) dark else light
        return UnboltColors(
        bg = Color(bg),
        bgAlt = Color(bg),
        surface = Color(surface),
        surface2 = Color(surfaceHigh),
        surface3 = Color(surfaceHigh),
        border = Color(line),
        borderHot = Color(secondary),
        text = Color(text),
        dim = Color(dim),
        muted = Color(dim).copy(alpha = 0.72f),
        // The family accents are fixed brand values and never follow the preset:
        // the dock, the cards and the accent gradient look the same in every
        // theme. Only surfaces, text lines and the preset's own graphics change.
        blue = brand.blue,
        green = brand.green,
        cyan = brand.cyan,
        gold = brand.gold,
        lava = brand.lava,
        purple = brand.purple,
        )
    }

    private fun UnboltColors.toDarkColorScheme(): ColorScheme = darkColorScheme(
        primary = blue,
        onPrimary = bg,
        primaryContainer = surface3,
        onPrimaryContainer = text,
        inversePrimary = blue,
        secondary = cyan,
        onSecondary = bg,
        secondaryContainer = surface2,
        onSecondaryContainer = text,
        tertiary = purple,
        onTertiary = Color.White,
        tertiaryContainer = surface2,
        onTertiaryContainer = text,
        background = bg,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = dim,
        surfaceTint = blue,
        inverseSurface = text,
        inverseOnSurface = bg,
        error = lava,
        onError = Color.White,
        errorContainer = lava.copy(alpha = 0.18f),
        onErrorContainer = lava,
        outline = border,
        outlineVariant = border.copy(alpha = 0.55f),
        scrim = Color.Black,
        surfaceBright = surface3,
        surfaceDim = bg,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface3,
        surfaceContainerLow = bgAlt,
        surfaceContainerLowest = bg,
    )

    private fun UnboltColors.toLightColorScheme(): ColorScheme = lightColorScheme(
        primary = blue,
        onPrimary = Color.White,
        primaryContainer = surface3,
        onPrimaryContainer = text,
        inversePrimary = blue,
        secondary = cyan,
        onSecondary = Color.White,
        secondaryContainer = surface2,
        onSecondaryContainer = text,
        tertiary = purple,
        onTertiary = Color.White,
        tertiaryContainer = surface2,
        onTertiaryContainer = text,
        background = bg,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface2,
        onSurfaceVariant = dim,
        surfaceTint = blue,
        inverseSurface = text,
        inverseOnSurface = surface,
        error = lava,
        onError = Color.White,
        errorContainer = lava.copy(alpha = 0.14f),
        onErrorContainer = lava,
        outline = border,
        outlineVariant = border.copy(alpha = 0.55f),
        scrim = Color.Black,
        surfaceBright = surface,
        surfaceDim = surface2,
        surfaceContainer = surface,
        surfaceContainerHigh = surface2,
        surfaceContainerHighest = surface3,
        surfaceContainerLow = bg,
        surfaceContainerLowest = bg,
    )
}

@Composable
fun UnboltSettingsTheme(content: @Composable () -> Unit) {
    val prefs2 = preferenceManager2()
    val uiScale by prefs2.uiScale.asState()
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density * uiScale.coerceIn(0.9f, 1.2f),
        fontScale = baseDensity.fontScale,
    )
    MaterialTheme(
        colorScheme = UnboltTheme.materialColorScheme(),
        typography = UnboltTheme.materialTypography(),
        shapes = UnboltTheme.materialShapes(),
    ) {
        CompositionLocalProvider(LocalDensity provides scaledDensity) {
            content()
        }
    }
}
