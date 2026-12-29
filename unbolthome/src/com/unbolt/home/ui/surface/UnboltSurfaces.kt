// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.surface

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.StateListDrawable
import androidx.core.graphics.ColorUtils
import com.unbolt.home.theme.LauncherThemeController
import com.unbolt.home.theme.preset.ThemePaletteRole

/**
 * Builds the launcher's floating surfaces from the selected family preset.
 *
 * The View layer cannot read a runtime palette through `?attr/…`, so every
 * surface that is styled in code (search field, drawer chips, folder sheet,
 * widget search bar) asks this helper instead of inflating a colour from
 * `res/values/colors.xml`. Fill, border and corner radius therefore always
 * agree with the Compose shell and with Hub / PolyQon / Manager.
 */
object UnboltSurfaces {

    /** A palette colour for the mode the activity is currently in. */
    @JvmStatic
    fun color(context: Context, role: ThemePaletteRole): Int =
        LauncherThemeController.presetPalette(context).color(role)

    /** Preset radius in px, optionally scaled down for a smaller control. */
    @JvmStatic
    @JvmOverloads
    fun radiusPx(
        context: Context,
        scale: Float = 1f,
        maxPx: Int = Int.MAX_VALUE,
    ): Float = (LauncherThemeController.presetRadiusPx(context) * scale)
        .coerceIn(0f, maxPx.toFloat())

    /**
     * A filled card: preset surface, a hairline preset border and one corner
     * from the shared radius scale. [maxRadiusPx] clamps pills (a 24 dp preset
     * on a 48 dp field is a pill, an 8 dp preset is a rounded rectangle).
     */
    @JvmStatic
    @JvmOverloads
    fun card(
        context: Context,
        fill: ThemePaletteRole = ThemePaletteRole.Surface,
        stroke: ThemePaletteRole? = ThemePaletteRole.Line,
        radiusScale: Float = 1f,
        maxRadiusPx: Int = Int.MAX_VALUE,
    ): GradientDrawable {
        val drawable = GradientDrawable()
        drawable.shape = GradientDrawable.RECTANGLE
        drawable.setColor(color(context, fill))
        if (stroke != null) {
            val density = context.resources.displayMetrics.density
            drawable.setStroke(maxOf(1, Math.round(density)), color(context, stroke))
        }
        drawable.cornerRadius = radiusPx(context, radiusScale, maxRadiusPx)
        return drawable
    }

    /**
     * A two-state chip (idle / selected) on the preset scale, with a preset
     * press ripple. Used by the Personal/Work drawer tabs, which otherwise keep
     * the platform 12 dp pill.
     */
    @JvmStatic
    fun stateChip(
        context: Context,
        fill: ThemePaletteRole,
        selectedFill: ThemePaletteRole,
    ): Drawable {
        val list = StateListDrawable()
        list.setEnterFadeDuration(100)
        val press = ColorUtils.setAlphaComponent(color(context, ThemePaletteRole.Primary), 60)
        fun layer(fillRole: ThemePaletteRole): Drawable {
            val shape = card(context, fillRole, ThemePaletteRole.Line, 0.66f)
            return RippleDrawable(ColorStateList.valueOf(press), shape, null)
        }
        list.addState(intArrayOf(-android.R.attr.state_selected), layer(fill))
        list.addState(intArrayOf(android.R.attr.state_selected), layer(selectedFill))
        return list
    }
}
