// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.graphics.Color
import org.json.JSONObject

/**
 * Versioned theme payload shared by PolyQon and Unbolt Launcher.
 *
 * This class is deliberately dependency-free (org.json only) so the Xposed
 * module can construct the same payload without linking the launcher.
 */
data class PolyQonPalette(
    val version: Int = 1,
    val seed: Int = 0,
    val primary: Int = 0,
    val secondary: Int = 0,
    val tertiary: Int = 0,
    val neutral: Int = 0,
    val neutralVariant: Int = 0,
    val background: Int = 0,
    val surface: Int = 0,
    val onSurface: Int = 0,
    val iconShape: String? = null,
    val fontFamily: String? = null,
    val source: String = "polyqon",
    val updatedAt: Long = 0L,
) {
    fun toJson(): String = JSONObject().apply {
        put("version", version)
        put("seed", seed)
        put("primary", primary)
        put("secondary", secondary)
        put("tertiary", tertiary)
        put("neutral", neutral)
        put("neutral_variant", neutralVariant)
        put("background", background)
        put("surface", surface)
        put("on_surface", onSurface)
        iconShape?.let { put("icon_shape", it) }
        fontFamily?.let { put("font_family", it) }
        put("source", source)
        put("updated_at", updatedAt)
    }.toString()

    companion object {
        private val SHAPES = setOf("sammy", "circle", "squircle", "rounded", "original")

        fun fromJson(raw: String?): PolyQonPalette? {
            if (raw.isNullOrBlank() || raw.length > 64 * 1024) return null
            return try {
                val o = JSONObject(raw)
                PolyQonPalette(
                    version = o.optInt("version", 1).coerceIn(1, 1000),
                    seed = color(o, "seed"),
                    primary = color(o, "primary"),
                    secondary = color(o, "secondary"),
                    tertiary = color(o, "tertiary"),
                    neutral = color(o, "neutral"),
                    neutralVariant = color(o, "neutral_variant"),
                    background = color(o, "background"),
                    surface = color(o, "surface"),
                    onSurface = color(o, "on_surface"),
                    iconShape = o.optString("icon_shape", "").takeIf { it in SHAPES },
                    fontFamily = o.optString("font_family", "").takeIf { it.isNotBlank() },
                    source = o.optString("source", "polyqon").take(32),
                    updatedAt = o.optLong("updated_at", 0L),
                )
            } catch (_: Throwable) {
                null
            }
        }

        private fun color(o: JSONObject, key: String): Int {
            val v = o.optInt(key, 0)
            return if (v == 0) Color.TRANSPARENT else v
        }
    }
}
