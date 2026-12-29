/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.theme.preset

import android.content.Context
import androidx.annotation.StringRes
import com.unbolt.home.launcher.R
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.theme.LauncherThemeController

/**
 * The twelve Manager accent schemes, byte-identical to the desktop family and to
 * the Manager's `ui/theme/Theme.kt` (`accentFor`). "preset" is the neutral default
 * (the selected [ThemePreset] supplies its own primary); "custom" derives from the
 * user's seed.
 */
data class Accent(
    val primary: Int,
    val onPrimary: Int,
    val secondary: Int,
    val tertiary: Int,
)

object ThemeAccents {

    /** Display order, matching the family. */
    val ids: List<String> = listOf(
        "polyqon", "ocean", "sunset", "emerald", "bubblegum", "midnight",
        "aurora", "cyan", "magenta", "lime", "amber", "violet",
    )

    @StringRes
    fun label(id: String): Int = when (id) {
        "polyqon" -> R.string.accent_polyqon
        "ocean" -> R.string.accent_ocean
        "sunset" -> R.string.accent_sunset
        "emerald" -> R.string.accent_emerald
        "bubblegum" -> R.string.accent_bubblegum
        "midnight" -> R.string.accent_midnight
        "aurora" -> R.string.accent_aurora
        "cyan" -> R.string.accent_cyan
        "magenta" -> R.string.accent_magenta
        "lime" -> R.string.accent_lime
        "amber" -> R.string.accent_amber
        "violet" -> R.string.accent_violet
        else -> R.string.accent_preset
    }

    fun isAccent(id: String): Boolean = id == "preset" || id == "custom" || id in ids

    /**
     * The five family accents in dock order — blue, purple, cyan, green, gold —
     * the same values as [com.unbolt.home.ui.theme.UnboltColors]. Used by the
     * View layer (long-press menu, docks) so it matches the Compose shell.
     */
    @JvmStatic
    fun family(dark: Boolean): IntArray = if (dark) intArrayOf(
        0xFF6F8CFF.toInt(), 0xFFC49BFF.toInt(), 0xFF5EE7FF.toInt(),
        0xFF4ADE80.toInt(), 0xFFFFC24D.toInt(),
    ) else intArrayOf(
        0xFF4F6BDB.toInt(), 0xFF6A1FB0.toInt(), 0xFF0B7C9A.toInt(),
        0xFF1B8A44.toInt(), 0xFF9A6400.toInt(),
    )

    /** One accent scheme, dark and light. Ported verbatim from the Manager. */
    fun forName(name: String, dark: Boolean): Accent = when (name) {
        "polyqon" -> if (dark) Accent(0xFFFF7A59.toInt(), 0xFF1B0B06.toInt(), 0xFF6F8CFF.toInt(), 0xFF4ADE80.toInt())
                     else Accent(0xFFC44A2A.toInt(), 0xFFFFFFFF.toInt(), 0xFF4F6BDB.toInt(), 0xFF1B8A44.toInt())
        "ocean" -> if (dark) Accent(0xFF6FB1FF.toInt(), 0xFF001A38.toInt(), 0xFF5EE7FF.toInt(), 0xFF30D158.toInt())
                   else Accent(0xFF1D5FBF.toInt(), 0xFFFFFFFF.toInt(), 0xFF006B7A.toInt(), 0xFF067A35.toInt())
        "sunset" -> if (dark) Accent(0xFFFFA45E.toInt(), 0xFF2A1200.toInt(), 0xFFFF6A3D.toInt(), 0xFF5EE7FF.toInt())
                    else Accent(0xFFB45309.toInt(), 0xFFFFFFFF.toInt(), 0xFFC2410A.toInt(), 0xFF006B7A.toInt())
        "emerald" -> if (dark) Accent(0xFF5BE39A.toInt(), 0xFF00230F.toInt(), 0xFF5EE7FF.toInt(), 0xFFFFC24D.toInt())
                     else Accent(0xFF067A4A.toInt(), 0xFFFFFFFF.toInt(), 0xFF006B7A.toInt(), 0xFF8A5100.toInt())
        "bubblegum" -> if (dark) Accent(0xFFFF8FC7.toInt(), 0xFF2B0018.toInt(), 0xFFC49BFF.toInt(), 0xFF5EE7FF.toInt())
                       else Accent(0xFFA8005C.toInt(), 0xFFFFFFFF.toInt(), 0xFF6A1FB0.toInt(), 0xFF006B7A.toInt())
        "midnight" -> if (dark) Accent(0xFFB9A4FF.toInt(), 0xFF140033.toInt(), 0xFF5EE7FF.toInt(), 0xFFFF9BE1.toInt())
                      else Accent(0xFF4F3AA8.toInt(), 0xFFFFFFFF.toInt(), 0xFF006B7A.toInt(), 0xFFB0006F.toInt())
        "aurora" -> if (dark) Accent(0xFFC49BFF.toInt(), 0xFF1A0033.toInt(), 0xFF5EE7FF.toInt(), 0xFFFF9BE1.toInt())
                    else Accent(0xFF7B2CBF.toInt(), 0xFFFFFFFF.toInt(), 0xFF007A8A.toInt(), 0xFFB0006F.toInt())
        "cyan" -> if (dark) Accent(0xFF5EE7FF.toInt(), 0xFF001F26.toInt(), 0xFF3787FF.toInt(), 0xFF30D158.toInt())
                  else Accent(0xFF006B7A.toInt(), 0xFFFFFFFF.toInt(), 0xFF005FC4.toInt(), 0xFF067A35.toInt())
        "magenta" -> if (dark) Accent(0xFFFF6AD5.toInt(), 0xFF2B0020.toInt(), 0xFFC49BFF.toInt(), 0xFF5EE7FF.toInt())
                     else Accent(0xFFA8006F.toInt(), 0xFFFFFFFF.toInt(), 0xFF6A1FB0.toInt(), 0xFF006B7A.toInt())
        "lime" -> if (dark) Accent(0xFFA8FF60.toInt(), 0xFF102400.toInt(), 0xFF5EE7FF.toInt(), 0xFFFF9BE1.toInt())
                  else Accent(0xFF3C7A00.toInt(), 0xFFFFFFFF.toInt(), 0xFF006B7A.toInt(), 0xFFB0006F.toInt())
        "amber" -> if (dark) Accent(0xFFFFC24D.toInt(), 0xFF2A1800.toInt(), 0xFFFF6A3D.toInt(), 0xFF5EE7FF.toInt())
                   else Accent(0xFF8A5100.toInt(), 0xFFFFFFFF.toInt(), 0xFFC2410A.toInt(), 0xFF006B7A.toInt())
        "violet" -> if (dark) Accent(0xFFB49BFF.toInt(), 0xFF16003A.toInt(), 0xFFFF8FC7.toInt(), 0xFF5EE7FF.toInt())
                    else Accent(0xFF5B2BB8.toInt(), 0xFFFFFFFF.toInt(), 0xFFA8006F.toInt(), 0xFF006B7A.toInt())
        else -> if (dark) Accent(0xFF6F8CFF.toInt(), 0xFF08122B.toInt(), 0xFFB083FF.toInt(), 0xFF4ADE80.toInt())
                else Accent(0xFF3B5BDB.toInt(), 0xFFFFFFFF.toInt(), 0xFF7B3FD4.toInt(), 0xFF1B8A44.toInt())
    }

    /**
     * The accent the launcher actually uses. Precedence matches the Manager:
     *  1. a manual accent scheme always wins;
     *  2. otherwise the selected preset supplies its own primary.
     */
    fun resolve(context: Context, dark: Boolean): Accent {
        val prefs2 = PreferenceManager2.getInstance(context)
        val accent = prefs2.accentScheme.firstCached(prefs2)
        val preset = LauncherThemeController.themePreset(context)
        return when {
            accent != "preset" && accent != "custom" -> forName(accent, dark)
            else -> {
                val pal = preset.palette(dark)
                Accent(pal.primary, pal.onPrimary, pal.secondary, pal.tertiary)
            }
        }
    }
}
