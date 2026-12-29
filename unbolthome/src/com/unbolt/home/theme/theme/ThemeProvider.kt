// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.os.PatternMatcher
import androidx.core.graphics.ColorUtils
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.theme.color.AndroidColor
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.theme.color.ColorStyle
import com.unbolt.home.theme.color.MonetColorSchemeCompat
import com.unbolt.home.theme.color.SystemColorScheme
import com.unbolt.home.theme.preset.ThemePalette
import com.unbolt.home.theme.preset.ThemePreset
import com.unbolt.home.ui.theme.getSystemAccent
import com.unbolt.home.wallpaper.WallpaperManagerCompat
import com.unbolt.home.launcher.Utilities
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.SafeCloseable
import com.android.systemui.monet.Style
import com.patrykmichalik.opto.core.onEach
import dev.kdrag0n.colorkt.Color
import dev.kdrag0n.colorkt.conversion.ConversionGraph.convert
import dev.kdrag0n.colorkt.rgb.Srgb
import dev.kdrag0n.monet.theme.ColorScheme
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

@LauncherAppSingleton
class ThemeProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) : SafeCloseable {
    private val preferenceManager2 = PreferenceManager2.getInstance(context)
    private val wallpaperManager = WallpaperManagerCompat.INSTANCE.get(context)
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    private var accentColor: ColorOption = preferenceManager2.accentColor.firstCached()
    private var colorStyle: ColorStyle = preferenceManager2.colorStyle.firstCached()

    @Volatile
    private var themePreset: ThemePreset = preferenceManager2.themePreset.firstCached()

    private val colorSchemeMap = HashMap<Pair<Int, Style>, ColorScheme>()
    private val listeners = mutableListOf<ColorSchemeChangeListener>()

    init {
        if (Utilities.ATLEAST_S) {
            colorSchemeMap[Pair(0, Style.TONAL_SPOT)] = SystemColorScheme(context)
            registerOverlayChangedListener()
        }
        wallpaperManager.addOnChangeListener(object : WallpaperManagerCompat.OnColorsChangedListener {
            override fun onColorsChanged() {
                if (accentColor is ColorOption.WallpaperPrimary) {
                    notifyColorSchemeChanged()
                }
            }
        })
        preferenceManager2.accentColor.onEach(launchIn = coroutineScope) {
            accentColor = it
            notifyColorSchemeChanged()
        }
        preferenceManager2.colorStyle.onEach(launchIn = coroutineScope) {
            colorStyle = it
            notifyColorSchemeChanged()
        }
        preferenceManager2.themePreset.onEach(launchIn = coroutineScope) {
            themePreset = it
            notifyColorSchemeChanged()
        }
    }

    private fun registerOverlayChangedListener() {
        val packageFilter = IntentFilter("android.intent.action.OVERLAY_CHANGED")
        packageFilter.addDataScheme("package")
        packageFilter.addDataSchemeSpecificPart("android", PatternMatcher.PATTERN_LITERAL)
        context.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    colorSchemeMap[Pair(0, Style.TONAL_SPOT)] = SystemColorScheme(context)
                    if (accentColor is ColorOption.SystemAccent) {
                        notifyColorSchemeChanged()
                    }
                }
            },
            packageFilter,
            null,
            Handler(Looper.getMainLooper()),
        )
    }

    val colorScheme get() = when (val accentColor = this.accentColor) {
        is ColorOption.SystemAccent -> systemColorScheme

        is ColorOption.WallpaperPrimary -> {
            val wallpaperPrimary = wallpaperManager.wallpaperColors?.primaryColor
            getColorScheme(wallpaperPrimary ?: ColorOption.UnboltHomeBlue.color, colorStyle.style)
        }

        is ColorOption.CustomColor -> getColorScheme(accentColor.color, colorStyle.style)

        // "Managed by Unbolt Home": the preset supplies the seed, so the
        // family palette and the accent agree instead of drifting apart.
        is ColorOption.Default -> getColorScheme(themePreset.palette(false).primary, colorStyle.style)

        else -> getColorScheme(ColorOption.UnboltHomeBlue.color, colorStyle.style)
    }

    /** The family preset currently persisted by the appearance settings. */
    val preset: ThemePreset get() = themePreset

    /** The palette for the requested mode. */
    fun palette(isDark: Boolean): ThemePalette = themePreset.palette(isDark)

    private val systemColorScheme get() = when {
        Utilities.ATLEAST_S -> getColorScheme(0, colorStyle.style)
        else -> getColorScheme(context.getSystemAccent(darkTheme = false), colorStyle.style)
    }

    private fun getColorScheme(
        colorInt: Int,
        colorStyle: Style,
    ): ColorScheme {
        val key = Pair(colorInt, colorStyle)
        var colorScheme = colorSchemeMap[key]
        if (colorScheme == null) {
            colorScheme = MonetColorSchemeCompat(colorInt, colorStyle)
            colorSchemeMap[key] = colorScheme
        }
        return colorScheme
    }

    fun addListener(listener: ColorSchemeChangeListener) {
        listeners.add(listener)
    }

    fun removeListener(listener: ColorSchemeChangeListener) {
        listeners.remove(listener)
    }

    private fun notifyColorSchemeChanged() {
        ArrayList(listeners)
            .forEach(ColorSchemeChangeListener::onColorSchemeChanged)
    }

    override fun close() {
        // Nothing to release yet.
    }

    companion object {
        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getThemeProvider)
    }

    sealed interface ColorSchemeChangeListener {
        fun onColorSchemeChanged()
    }
}

fun Color.toAndroidColor(): Int {
    return when (this) {
        is AndroidColor -> color
        is Srgb -> ColorUtils.setAlphaComponent(toRgb8(), 255)
        else -> convert<Srgb>().toAndroidColor()
    }
}
