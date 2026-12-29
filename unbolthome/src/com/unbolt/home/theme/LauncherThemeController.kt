/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.theme

import android.content.Context
import android.content.res.Configuration
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.theme.preset.ThemePalette
import com.unbolt.home.theme.preset.ThemePreset
import com.unbolt.home.ui.preferences.components.ThemeChoice
import kotlin.math.roundToInt

/**
 * Applies the launcher's own theme choice to the activity tree.
 *
 * The launcher follows the system by default, but the user can pin Light, Dark
 * or Black (AMOLED). Pinning is done once, centrally, by wrapping the base
 * context's configuration before anything inflates — so every view, drawable
 * and resource qualifier in the activity agrees on one mode.
 *
 * Black is Dark plus a pure-#000000 surface rule, which the surface tokens read
 * through [isBlack]. It is deliberately a launcher-level setting: it does not
 * touch SystemUI or other apps.
 */
object LauncherThemeController {

    /** Bounds of the Appearance corner-radius slider (PolyQon's 4..40). */
    const val MIN_RADIUS_DP = 4
    const val MAX_RADIUS_DP = 40

    fun mode(context: Context): String =
        PreferenceManager.INSTANCE.get(context).launcherTheme.get()

    fun isBlack(context: Context): Boolean = mode(context) == ThemeChoice.BLACK

    /**
     * Surface palette for the appearance presets. Each preset is a complete,
     * deliberately chosen palette (background / surface / raised surface), not a
     * tint of the default dark theme. Returns null for System, Light and the
     * stock Dark, which use the theme's own colours.
     */
    fun presetSurfaces(mode: String): IntArray? = when (mode) {
        ThemeChoice.BLACK -> intArrayOf(0xFF000000.toInt(), 0xFF070707.toInt(), 0xFF0E0E0E.toInt())
        ThemeChoice.MIDNIGHT -> intArrayOf(0xFF0A1020.toInt(), 0xFF111A30.toInt(), 0xFF17233D.toInt())
        ThemeChoice.GRAPHITE -> intArrayOf(0xFF0E0F11.toInt(), 0xFF16181B.toInt(), 0xFF1E2126.toInt())
        ThemeChoice.SAND -> intArrayOf(0xFF17120E.toInt(), 0xFF221A14.toInt(), 0xFF2C2219.toInt())
        ThemeChoice.FOREST -> intArrayOf(0xFF0A120C.toInt(), 0xFF101B13.toInt(), 0xFF16241A.toInt())
        else -> null
    }

    /** The surface colour launcher views should use for the current preset. */
    fun presetSurface(context: Context): Int {
        // A legacy theme-mode preset (Black, Midnight, Graphite, Sand, Forest)
        // was chosen explicitly, so it keeps its own surfaces.
        presetSurfaces(mode(context))?.let { return it[1] }
        return presetPalette(context).surface
    }

    /** The family palette currently selected in the appearance settings. */
    fun themePreset(context: Context): ThemePreset {
        val prefs2 = PreferenceManager2.getInstance(context)
        return prefs2.themePreset.firstCached(prefs2)
    }

    /**
     * The palette for the mode the activity is actually in. The activity tree
     * is wrapped by [wrap] first, so the configuration already carries the
     * user's Light/Dark choice.
     */
    fun presetPalette(context: Context): ThemePalette {
        val night = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return themePreset(context).palette(night)
    }

    /** The resolved accent colour (Appearance dot, then scheme, then the preset primary). */
    fun accent(context: Context): Int {
        val manual = accentOverride(context)
        if (manual != 0) return manual
        val night = (context.resources.configuration.uiMode and
            Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        return com.unbolt.home.theme.preset.ThemeAccents.resolve(context, night).primary
    }

    /**
     * The accent picked on the Appearance dots as an ARGB int, or 0 when none
     * is picked and the preset supplies it.
     */
    fun accentOverride(context: Context): Int {
        val prefs2 = PreferenceManager2.getInstance(context)
        val hex = prefs2.accentHex.firstCached(prefs2).trim().removePrefix("#")
        if (hex.length != 6) return 0
        val rgb = hex.toLongOrNull(16) ?: return 0
        return (0xFF000000L or rgb).toInt()
    }

    /**
     * Card/panel radius in dp: the Appearance slider's value first, else the
     * selected preset's own radius.
     */
    fun presetRadiusDp(context: Context): Int {
        val prefs2 = PreferenceManager2.getInstance(context)
        val override = prefs2.cornerRadiusDp.firstCached(prefs2)
        return radiusDpOr(themePreset(context).radiusDp, override)
    }

    /** The override when it is inside the slider's range, else [presetDp]. */
    @JvmStatic
    fun radiusDpOr(presetDp: Int, override: Int): Int =
        if (override in MIN_RADIUS_DP..MAX_RADIUS_DP) override else presetDp

    /** Card/panel radius of the selected preset, in pixels, with the user's corner scale. */
    fun presetRadiusPx(context: Context): Int {
        val prefs2 = PreferenceManager2.getInstance(context)
        val scale = prefs2.cornerScale.firstCached(prefs2).coerceIn(0.6f, 1.6f)
        return (presetRadiusDp(context) * context.resources.displayMetrics.density * scale).roundToInt()
    }

    /**
     * Returns a context whose configuration carries the user's night mode and
     * a clamped font scale. System keeps the platform configuration untouched.
     */
    fun wrap(base: Context): Context {
        val chosen = mode(base)
        val config = base.resources.configuration
        val clampedFontScale =
            config.fontScale.coerceAtMost(com.unbolt.home.launcher.Utilities.MAX_FONT_SCALE)
        if (chosen == ThemeChoice.SYSTEM && clampedFontScale == config.fontScale) {
            return base
        }
        val wrapped = Configuration(config)
        if (chosen != ThemeChoice.SYSTEM) {
            // Every preset (Black, Midnight, Graphite, Sand, Forest) is a dark palette.
            // Only Light is a light one; System follows the platform.
            val night = if (chosen == ThemeChoice.LIGHT) {
                Configuration.UI_MODE_NIGHT_NO
            } else {
                Configuration.UI_MODE_NIGHT_YES
            }
            wrapped.uiMode =
                (wrapped.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        }
        // Respect the system font scale, but never above 1.3: on the 240x320 dp
        // screen the launcher text stops fitting past that (same bound as
        // Utilities.pxFromSp).
        wrapped.fontScale = clampedFontScale
        return base.createConfigurationContext(wrapped)
    }
}
