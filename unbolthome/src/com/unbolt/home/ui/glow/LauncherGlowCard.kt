/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.glow

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.view.View
import androidx.core.graphics.ColorUtils
import com.unbolt.home.animations.HomeAnimationPrefs
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.theme.LauncherThemeController
import java.util.WeakHashMap

/**
 * The single card glow primitive for the launcher's View layer.
 *
 * It gives a card-shaped surface the same treatment as the family
 * `GlowCard`: an accent halo hugging the edge ([GlowCardDrawable]), an
 * accent-tinted elevation shadow, a 1 dp accent rim and the travelling light
 * sweep of the window's shared [GlowSweep] clock.
 *
 * Nothing here changes padding, size or hit areas — the glow is drawn in the
 * view's overlay and the shadow colours only tint the elevation the view
 * already has. The accent always comes from the selected theme preset, and the
 * whole thing is off when the glow preference is off or the motion profile is
 * "reduced" (or the platform animator scale is 0).
 */
object LauncherGlowCard {

    /** Benchmark halo strength: an accent radial wash at 0.42 in the family app. */
    const val HALO_ALPHA = 0.42f

    /** Benchmark rim: 1 dp accent border at 0.28. */
    const val BORDER_ALPHA = 0.28f

    /**
     * The beam is reserved for one or two feature surfaces per screen, so it is
     * a thin strand of light, not a wash across the card.
     */
    const val BEAM_GLOW_WIDTH_DP = 7f
    const val BEAM_CORE_WIDTH_DP = 2.5f
    const val BEAM_SPARK_WIDTH_DP = 0.7f
    const val BEAM_GLOW_ALPHA = 0.06f
    const val BEAM_CORE_ALPHA = 0.09f
    const val BEAM_SPARK_ALPHA = 0.14f

    /** Tints applied to the elevation shadow on API 28+. */
    private const val SHADOW_AMBIENT_ALPHA = 0x4D // ~0.30
    private const val SHADOW_SPOT_ALPHA = 0x59 // ~0.35

    private class Entry(
        val glow: GlowCardDrawable,
        val layoutListener: View.OnLayoutChangeListener,
    )

    private val installed = WeakHashMap<View, Entry>()

    /** The resolved accent of the current theme (manual scheme, else preset), as an ARGB int. */
    @JvmStatic
    fun accent(context: Context): Int =
        LauncherThemeController.accent(context)

    /** True when the glow preference is on and motion allows animation. */
    @JvmStatic
    fun enabled(context: Context): Boolean {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return false
        }
        if (HomeAnimationPrefs.resolvedProfile(context) == "reduced") {
            return false
        }
        val prefs = PreferenceManager2.getInstance(context)
        return runCatching { prefs.glowCards.firstCached(prefs) }.getOrDefault(true)
    }

    /**
     * Decorates [view] as a glow card of [radiusPx] corner radius.
     *
     * Every surface breathes its halo. Only pass `beam = true` for a feature
     * surface — one or two per screen at most — otherwise the travelling line
     * repeats everywhere and stops reading as light.
     *
     * @return true when the glow was applied.
     */
    @JvmStatic
    @JvmOverloads
    fun apply(view: View, radiusPx: Float, accent: Int, beam: Boolean = false): Boolean {
        if (!enabled(view.context)) {
            return false
        }
        clear(view)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            view.outlineAmbientShadowColor =
                ColorUtils.setAlphaComponent(accent, SHADOW_AMBIENT_ALPHA)
            view.outlineSpotShadowColor =
                ColorUtils.setAlphaComponent(accent, SHADOW_SPOT_ALPHA)
        }

        val density = view.resources.displayMetrics.density
        // The travelling sweep can be switched off independently of the halo.
        val sweepOn = runCatching {
            val prefs = PreferenceManager2.getInstance(view.context)
            prefs.glowSweep.firstCached(prefs)
        }.getOrDefault(true)
        val glow = GlowCardDrawable(accent, radiusPx, density, beam && sweepOn)
        glow.setBounds(0, 0, view.width, view.height)
        val layoutListener = View.OnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
            glow.setBounds(0, 0, right - left, bottom - top)
        }
        view.addOnLayoutChangeListener(layoutListener)
        view.overlay.add(glow)
        glow.attachTo(view)
        installed[view] = Entry(glow, layoutListener)
        view.invalidate()
        return true
    }

    /** Removes a glow installed by [apply]; other overlay content is untouched. */
    @JvmStatic
    fun clear(view: View) {
        val entry = installed.remove(view) ?: return
        view.removeOnLayoutChangeListener(entry.layoutListener)
        view.overlay.remove(entry.glow)
        entry.glow.detachFrom(view)
        view.invalidate()
    }

    /** Re-anchors the overlay bounds, e.g. after a size change without a layout pass. */
    @JvmStatic
    fun bounds(view: View) {
        val glow = installed[view]?.glow ?: return
        glow.setBounds(Rect(0, 0, view.width, view.height))
    }
}
