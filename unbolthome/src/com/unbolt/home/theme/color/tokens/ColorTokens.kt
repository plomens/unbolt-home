// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.theme.color.tokens

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.unbolt.home.theme.preset.ThemePaletteRole

@Suppress("MemberVisibilityCanBePrivate", "unused")
object ColorTokens {
    val Neutral1_0 = SwatchColorToken(Swatch.Neutral1, Shade.S0)
    val Neutral1_10 = SwatchColorToken(Swatch.Neutral1, Shade.S10)
    val Neutral1_50 = SwatchColorToken(Swatch.Neutral1, Shade.S50)
    val Neutral1_100 = SwatchColorToken(Swatch.Neutral1, Shade.S100)
    val Neutral1_200 = SwatchColorToken(Swatch.Neutral1, Shade.S200)
    val Neutral1_400 = SwatchColorToken(Swatch.Neutral1, Shade.S400)
    val Neutral1_500 = SwatchColorToken(Swatch.Neutral1, Shade.S500)
    val Neutral1_700 = SwatchColorToken(Swatch.Neutral1, Shade.S700)
    val Neutral1_800 = SwatchColorToken(Swatch.Neutral1, Shade.S800)
    val Neutral1_900 = SwatchColorToken(Swatch.Neutral1, Shade.S900)

    val Neutral2_50 = SwatchColorToken(Swatch.Neutral2, Shade.S50)
    val Neutral2_100 = SwatchColorToken(Swatch.Neutral2, Shade.S100)
    val Neutral2_200 = SwatchColorToken(Swatch.Neutral2, Shade.S200)
    val Neutral2_300 = SwatchColorToken(Swatch.Neutral2, Shade.S300)
    val Neutral2_500 = SwatchColorToken(Swatch.Neutral2, Shade.S500)
    val Neutral2_600 = SwatchColorToken(Swatch.Neutral2, Shade.S600)
    val Neutral2_700 = SwatchColorToken(Swatch.Neutral2, Shade.S700)
    val Neutral2_800 = SwatchColorToken(Swatch.Neutral2, Shade.S800)
    val Neutral2_900 = SwatchColorToken(Swatch.Neutral2, Shade.S900)

    val Accent1_10 = SwatchColorToken(Swatch.Accent1, Shade.S10)
    val Accent1_50 = SwatchColorToken(Swatch.Accent1, Shade.S50)
    val Accent1_100 = SwatchColorToken(Swatch.Accent1, Shade.S100)
    val Accent1_200 = SwatchColorToken(Swatch.Accent1, Shade.S200)
    val Accent1_300 = SwatchColorToken(Swatch.Accent1, Shade.S300)
    val Accent1_400 = SwatchColorToken(Swatch.Accent1, Shade.S400)
    val Accent1_500 = SwatchColorToken(Swatch.Accent1, Shade.S500)
    val Accent1_600 = SwatchColorToken(Swatch.Accent1, Shade.S600)
    val Accent1_700 = SwatchColorToken(Swatch.Accent1, Shade.S700)
    val Accent1_800 = SwatchColorToken(Swatch.Accent1, Shade.S800)
    val Accent1_900 = SwatchColorToken(Swatch.Accent1, Shade.S900)

    val Accent2_10 = SwatchColorToken(Swatch.Accent2, Shade.S10)
    val Accent2_50 = SwatchColorToken(Swatch.Accent2, Shade.S50)
    val Accent2_100 = SwatchColorToken(Swatch.Accent2, Shade.S100)
    val Accent2_200 = SwatchColorToken(Swatch.Accent2, Shade.S200)
    val Accent2_300 = SwatchColorToken(Swatch.Accent2, Shade.S300)
    val Accent2_500 = SwatchColorToken(Swatch.Accent2, Shade.S500)
    val Accent2_600 = SwatchColorToken(Swatch.Accent2, Shade.S600)
    val Accent2_800 = SwatchColorToken(Swatch.Accent2, Shade.S800)

    val Accent3_10 = SwatchColorToken(Swatch.Accent3, Shade.S10)
    val Accent3_50 = SwatchColorToken(Swatch.Accent3, Shade.S50)
    val Accent3_100 = SwatchColorToken(Swatch.Accent3, Shade.S100)
    val Accent3_200 = SwatchColorToken(Swatch.Accent3, Shade.S200)
    val Accent3_400 = SwatchColorToken(Swatch.Accent3, Shade.S400)
    val Accent3_600 = SwatchColorToken(Swatch.Accent3, Shade.S600)
    val Accent3_800 = SwatchColorToken(Swatch.Accent3, Shade.S800)

    @JvmField val SearchResultSmallIcon = DayNightColorToken(Accent1_100, Accent2_800)

    @JvmField val SurfaceContainerHighest = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val SurfaceContainerLow = ThemePaletteColorToken(
        ThemePaletteRole.Bg, ThemePaletteRole.Bg)

    val Scrim = Neutral1_0
    val Shadow = Neutral1_0

    val SurfaceLight = Neutral1_500.setLStar(98.0)
    val SurfaceDark = Neutral1_500.setLStar(6.0)

    @JvmField val Surface = ThemePaletteColorToken(
        ThemePaletteRole.Surface, ThemePaletteRole.Surface)

    val SurfaceVariantLight = Neutral2_100
    val SurfaceVariantDark = Neutral1_700

    @JvmField val SurfaceDimColor = ThemePaletteColorToken(
        ThemePaletteRole.Bg, ThemePaletteRole.SurfaceHigh)

    @JvmField val SurfaceBrightColor = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.Surface)

    @JvmField val ColorAccent = ThemePaletteColorToken(
        ThemePaletteRole.Primary, ThemePaletteRole.Primary)

    @JvmField val ColorBackground = ThemePaletteColorToken(
        ThemePaletteRole.Bg, ThemePaletteRole.Bg)

    @JvmField val ColorBackgroundFloating = ThemePaletteColorToken(
        ThemePaletteRole.Surface, ThemePaletteRole.Surface)

    @JvmField val ColorPrimary = DayNightColorToken(Neutral1_50, Neutral1_900)

    @JvmField val TextColorPrimary = ThemePaletteColorToken(
        ThemePaletteRole.Text, ThemePaletteRole.Text)

    @JvmField val TextColorPrimaryInverse = ThemePaletteColorToken(
        ThemePaletteRole.OnPrimary, ThemePaletteRole.OnPrimary)

    @JvmField val TextColorSecondary = ThemePaletteColorToken(
        ThemePaletteRole.Dim, ThemePaletteRole.Dim)

    @JvmField val AllAppsHeaderProtectionColor = DayNightColorToken(SurfaceContainerHighest, SurfaceContainerLow)

    @JvmField val AllAppsScrimColor = StaticColorToken(0x404040).setAlpha(.40f)

    @JvmField val AllAppsTabBackground = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val AllAppsTabBackgroundSelected = ThemePaletteColorToken(
        ThemePaletteRole.Primary, ThemePaletteRole.Primary)

    @JvmField val FocusHighlight = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val FocusHighlightBlur = DayNightColorToken(
        Neutral1_0.setAlpha(0.32f),
        Accent1_100.setAlpha(0.15f),
    )

    @JvmField val GroupHighlight = Surface

    @JvmField val GroupHighlightBlur = Surface.setAlpha(0.54f)

    @JvmField val OverviewScrimColor = DayNightColorToken(Neutral2_100.setLStar(87.0), Neutral1_800)

    @JvmField val OverviewScrimOverBlurColor = DayNightColorToken(
        StaticColorToken(0x80FFFFFF),
        StaticColorToken(0x80000000),
    )

    @JvmField val OverviewScrim = OverviewScrimColor
        .withPreferences { prefs ->
            val translucent = prefs.recentsTranslucentBackground.get()
            val translucentIntensity = prefs.recentsTranslucentBackgroundAlpha.get()
            if (translucent) setAlpha(translucentIntensity) else this
        }

    @JvmField val OverviewScrimOverBlur = OverviewScrimOverBlurColor
        .withPreferences { prefs ->
            val translucent = prefs.recentsTranslucentBackground.get()
            val translucentIntensity = prefs.recentsTranslucentBackgroundAlpha.get()
            if (translucent) setAlpha(translucentIntensity) else this
        }

    @JvmField val SearchboxHighlight = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val SearchboxHighlightBlur = SearchboxHighlight.setAlpha(.54f)

    @JvmField val DotColor = Accent3_200

    // Folder surfaces are cards too: the open sheet is the preset surface and
    // the closed preview is its raised tone, so a folder reads like the rest of
    // the family instead of a platform L* shade.
    @JvmField val FolderBackgroundColor = ThemePaletteColorToken(
        ThemePaletteRole.Surface, ThemePaletteRole.Surface)

    @JvmField val FolderIconBorderColor = ThemePaletteColorToken(
        ThemePaletteRole.Line, ThemePaletteRole.Line)

    @JvmField val FolderPaginationColor = ThemePaletteColorToken(
        ThemePaletteRole.Primary, ThemePaletteRole.Primary)

    @JvmField val FolderPreviewColor = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val PopupColorPrimary = ThemePaletteColorToken(
        ThemePaletteRole.Surface, ThemePaletteRole.Surface)

    @JvmField val PopupColorSecondary = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val PopupColorTertiary = ThemePaletteColorToken(
        ThemePaletteRole.Line, ThemePaletteRole.Line)

    // Unbolt family surfaces, not L* shades of the platform grey: the long-press
    // sheet (ArrowPopup) paints every row with PopupShadeFirst, so this token is
    // the sheet's actual colour. They follow the selected family preset.
    @JvmField val PopupShadeFirst = ThemePaletteColorToken(
        ThemePaletteRole.Surface, ThemePaletteRole.Bg)

    @JvmField val PopupShadeSecond = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.Surface)

    @JvmField val PopupShadeThird = ThemePaletteColorToken(
        ThemePaletteRole.Line, ThemePaletteRole.SurfaceHigh)

    @JvmField val PopupArrow = PopupShadeFirst

    @JvmField val QsbIconTintPrimary = DayNightColorToken(Accent3_400, Accent3_100)

    @JvmField val QsbIconTintSecondary = DayNightColorToken(Accent1_500, Accent1_400)

    @JvmField val QsbIconTintTertiary = DayNightColorToken(Accent2_300, Accent2_10)

    @JvmField val QsbIconTintQuaternary = DayNightColorToken(Accent1_600, Accent1_200)

    @JvmField val WallpaperPopupScrim = Neutral1_900

    @JvmField val WidgetsPickerScrim = Scrim.setAlpha(.32f)

    @JvmField val AccentRippleColor = ThemePaletteColorToken(
        ThemePaletteRole.Primary, ThemePaletteRole.Primary).setAlpha(0.24f)

    @JvmField val WorkspaceAccentColor = DarkTextColorToken(Accent1_100, Accent1_900)

    @JvmField val DropTargetHoverTextColor = DarkTextColorToken(Accent1_900, Accent1_100)

    @JvmField val WidgetListRowColor = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val PrimaryButton = DayNightColorToken(Accent1_600, Accent1_200)

    @JvmField val WidgetAddButtonBackgroundColor = PrimaryButton

    val SwitchThumbOn = Accent1_100
    val SwitchThumbOff = DayNightColorToken(Neutral2_300, Neutral1_400)
    val SwitchThumbDisabled = DayNightColorToken(Neutral2_100, Neutral1_700)

    val SwitchTrackOn = DayNightColorToken(Accent1_600, Accent2_500.setLStar(51.0))
    val SwitchTrackOff = DayNightColorToken(Neutral2_500.setLStar(45.0), Neutral1_700)

    @JvmField val PredictedPlateColor = Accent1_300

    // Material 3 Expressive
    @JvmField val ExpressiveAllApps = DayNightColorToken(Accent1_100, Accent1_800).setAlpha(0.5f)

    @JvmField val BottomSheetBackgroundColorBlurFallback = ThemePaletteColorToken(
        ThemePaletteRole.SurfaceHigh, ThemePaletteRole.SurfaceHigh)

    @JvmField val shade_panel_fg_color = DayNightColorToken(
        Accent1_100.setAlpha(0.32f),
        Accent1_800.setAlpha(0.32f),
    )

    @JvmField val shade_panel_bg_color = Surface.setAlpha(0.32f)

    @JvmField val pageIndicatorDotColor = ThemePaletteColorToken(
        ThemePaletteRole.Primary,
        ThemePaletteRole.Primary,
    )
}

@Composable
fun colorToken(token: ColorToken): Color {
    val context = LocalContext.current
    val intColor = token.resolveColor(context)
    return Color(intColor)
}
