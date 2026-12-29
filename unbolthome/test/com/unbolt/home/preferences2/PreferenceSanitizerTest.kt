// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.preferences2

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit harness for the startup-safety work: a corrupt, partial or Vol.4-era preferences
 * file must never be able to crash the launcher, and every value that survives the
 * migration must be legal.
 */
class PreferenceSanitizerTest {

    // ---------------------------------------------------------------- type repair

    @Test
    fun dropsValuesStoredUnderTheWrongType() {
        val damage = mutablePreferencesOf(
            // An Int under a Float slider, a String under a Boolean toggle, a String under
            // the column count. Each of these used to throw ClassCastException inside the
            // preference's parse lambda during startup.
            intPreferencesKey("wallpaper_dim_amount") to 900,
            stringPreferencesKey("glow_cards") to "yes",
            stringPreferencesKey("drawer_columns") to "four",
            stringPreferencesKey("dock_icon_label_size_factor") to "big",
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(damage)

        assertNull(clean[floatPreferencesKey("wallpaper_dim_amount")])
        assertNull(clean[booleanPreferencesKey("glow_cards")])
        assertNull(clean[intPreferencesKey("drawer_columns")])
        assertNull(clean[floatPreferencesKey("dock_icon_label_size_factor")])
    }

    @Test
    fun keepsForeignKeysUntouched() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("pref_iconPackPackage") to "com.example.pack",
            intPreferencesKey("version") to 7,
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(prefs)

        assertEquals("com.example.pack", clean[stringPreferencesKey("pref_iconPackPackage")])
        assertEquals(7, clean[intPreferencesKey("version")])
    }

    // --------------------------------------------------------------- enum repair

    @Test
    fun dropsUnknownEnumValues() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("motion_profile") to "ludicrous",
            stringPreferencesKey("theme_preset") to "deleted-preset",
            stringPreferencesKey("badge_appearance") to "sparkle",
            stringPreferencesKey("drawer_sort_order") to "random",
            stringPreferencesKey("drawer_layout_style") to "diagonal",
            stringPreferencesKey("folder_sort_order") to "recent",
            stringPreferencesKey("hotseat_mode") to "carousel",
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(prefs)

        assertNull(clean[stringPreferencesKey("motion_profile")])
        assertNull(clean[stringPreferencesKey("theme_preset")])
        assertNull(clean[stringPreferencesKey("badge_appearance")])
        assertNull(clean[stringPreferencesKey("drawer_sort_order")])
        assertNull(clean[stringPreferencesKey("drawer_layout_style")])
        assertNull(clean[stringPreferencesKey("folder_sort_order")])
        assertNull(clean[stringPreferencesKey("hotseat_mode")])
    }

    @Test
    fun keepsKnownEnumValues() {
        val prefs = mutablePreferencesOf(
            stringPreferencesKey("motion_profile") to "reduced",
            stringPreferencesKey("theme_preset") to "obsidian",
            stringPreferencesKey("badge_appearance") to "both",
            stringPreferencesKey("drawer_sort_order") to "most_used",
            stringPreferencesKey("drawer_layout_style") to "horizontal",
        ).toPreferences()

        assertEquals(prefs, PreferenceSanitizer.sanitize(prefs))
    }

    // ------------------------------------------------------------- clamp numbers

    @Test
    fun clampsOutOfRangeNumbers() {
        val prefs = mutablePreferencesOf(
            floatPreferencesKey("wallpaper_dim_amount") to 900f,
            floatPreferencesKey("hotseat_bg_corner_radius") to -12f,
            floatPreferencesKey("dock_icon_label_size_factor") to 8f,
            floatPreferencesKey("home_icon_size_factor") to 0.01f,
            intPreferencesKey("drawer_columns") to 400,
            intPreferencesKey("folder_columns") to -9,
            intPreferencesKey("default_home_page") to -50,
            intPreferencesKey("max_search_result_count") to 0,
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(prefs)

        assertEquals(1f, clean[floatPreferencesKey("wallpaper_dim_amount")]!!, 0f)
        assertEquals(0f, clean[floatPreferencesKey("hotseat_bg_corner_radius")]!!, 0f)
        assertEquals(2f, clean[floatPreferencesKey("dock_icon_label_size_factor")]!!, 0f)
        assertEquals(0.5f, clean[floatPreferencesKey("home_icon_size_factor")]!!, 0f)
        assertEquals(12, clean[intPreferencesKey("drawer_columns")])
        assertEquals(-1, clean[intPreferencesKey("folder_columns")]) // grid-default sentinel
        assertEquals(0, clean[intPreferencesKey("default_home_page")])
        assertEquals(1, clean[intPreferencesKey("max_search_result_count")])
    }

    @Test
    fun rejectsNanAndInfinity() {
        val prefs = mutablePreferencesOf(
            floatPreferencesKey("wallpaper_dim_amount") to Float.NaN,
            floatPreferencesKey("hotseat_width_factor") to Float.POSITIVE_INFINITY,
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(prefs)

        assertNull(clean[floatPreferencesKey("wallpaper_dim_amount")])
        assertNull(clean[floatPreferencesKey("hotseat_width_factor")])
    }

    @Test
    fun replacesForeignElementsInStringSets() {
        val mixed = mutablePreferencesOf(
            stringSetPreferencesKey("hidden_apps") to setOf("pkg/a", "pkg/b"),
        ).toPreferences()

        val clean = PreferenceSanitizer.sanitize(mixed)

        assertEquals(setOf("pkg/a", "pkg/b"), clean[stringSetPreferencesKey("hidden_apps")])
    }

    @Test
    fun cleanInputIsReturnedUnchanged() {
        val prefs = mutablePreferencesOf(
            booleanPreferencesKey("glow_cards") to true,
            stringPreferencesKey("motion_profile") to "auto",
            floatPreferencesKey("wallpaper_dim_amount") to 0.35f,
        ).toPreferences()

        // Same instance: DataStore must not rewrite the file on every read.
        assertSame(prefs, PreferenceSanitizer.sanitize(prefs))
    }

    // -------------------------------------------------------------- migration

    @Test
    fun migrationConvertsWrongRepresentations() {
        val legacy = mapOf(
            "pref_iconSizeFactor" to "1.15", // float stored as String
            "pref_allAppsColumns" to "5", // int stored as String
            "pref_showStatusBar" to 1, // toggle stored as Int
            "pref_allAppsIconLabels" to true,
            "hidden-app-set" to setOf("com.example/a", "com.example/b"),
        )

        val result = LegacyPreferencesTransform.transform(legacy, emptyPreferences())

        assertEquals(1.15f, result[floatPreferencesKey("home_icon_size_factor")]!!, 0.0001f)
        assertEquals(5, result[intPreferencesKey("drawer_columns")])
        assertEquals(true, result[booleanPreferencesKey("show_status_bar")])
        assertEquals(true, result[booleanPreferencesKey("show_icon_labels_in_drawer")])
        assertEquals(
            setOf("com.example/a", "com.example/b"),
            result[stringSetPreferencesKey("hidden_apps")],
        )
        assertEquals(true, result[LegacyPreferencesTransform.MIGRATION_DONE_KEY])
    }

    @Test
    fun migrationDropsUnknownKeysAndUnconvertibleValues() {
        val legacy = mapOf(
            "version" to 4,
            "pref_currentDbSlot" to "b",
            "pref_pageIndicatorStyle" to 3,
            "pref_allAppsColumns" to "not-a-number",
            "pref_darkStatusBar" to listOf("nonsense"),
        )

        val result = LegacyPreferencesTransform.transform(legacy, emptyPreferences())

        assertNull(result.asMap().keys.firstOrNull { it.name == "version" })
        assertNull(result.asMap().keys.firstOrNull { it.name == "pref_currentDbSlot" })
        assertNull(result.asMap().keys.firstOrNull { it.name == "pref_pageIndicatorStyle" })
        assertNull(result[intPreferencesKey("drawer_columns")])
        assertNull(result[booleanPreferencesKey("dark_status_bar")])
        assertEquals(true, result[LegacyPreferencesTransform.MIGRATION_DONE_KEY])
    }

    @Test
    fun migrationMapsVol4ScrimToTheVol5DimSlider() {
        val dimmed = LegacyPreferencesTransform.transform(
            mapOf("pref_showSysUiScrim" to true),
            emptyPreferences(),
        )
        val clear = LegacyPreferencesTransform.transform(
            mapOf("pref_showSysUiScrim" to false),
            emptyPreferences(),
        )

        assertEquals(1f, dimmed[floatPreferencesKey("wallpaper_dim_amount")]!!, 0f)
        assertEquals(0f, clear[floatPreferencesKey("wallpaper_dim_amount")]!!, 0f)
        // The boolean itself is still carried for the legacy reader.
        assertEquals(true, dimmed[booleanPreferencesKey("show_top_shadow")])
    }

    @Test
    fun migrationMapsVol4DoubleTapToSleepToTheVol5Gesture() {
        val result = LegacyPreferencesTransform.transform(
            mapOf("pref_doubleTap2Sleep" to true),
            emptyPreferences(),
        )

        val json = result[stringPreferencesKey("double_tap_gesture_handler")]
        assertNotNull(json)
        assertTrue(json!!.isNotBlank())
    }

    @Test
    fun migrationNeverOverwritesAValueTheUserAlreadyChanged() {
        // The user upgraded, then set "reduced" and turned glow off and double-tap to NoOp.
        val user = mutablePreferencesOf(
            stringPreferencesKey("motion_profile") to "reduced",
            booleanPreferencesKey("glow_cards") to false,
            // A handler the user set after upgrading (the exact id does not matter here).
            stringPreferencesKey("double_tap_gesture_handler") to "{\"type\":\"noop\"}",
            floatPreferencesKey("wallpaper_dim_amount") to 0.25f,
        ).toPreferences()

        val legacy = mapOf(
            "pref_doubleTap2Sleep" to true,
            "pref_showSysUiScrim" to true,
        )

        val result = LegacyPreferencesTransform.transform(legacy, user)

        assertEquals("reduced", result[stringPreferencesKey("motion_profile")])
        assertEquals(false, result[booleanPreferencesKey("glow_cards")])
        assertEquals(0.25f, result[floatPreferencesKey("wallpaper_dim_amount")]!!, 0f)
        assertFalse(result[stringPreferencesKey("double_tap_gesture_handler")]!!.contains("Sleep"))
    }

    @Test
    fun migrationIsIdempotent() {
        val legacy = mapOf(
            "pref_iconSizeFactor" to 1.2f,
            "pref_doubleTap2Sleep" to true,
            "pref_showSysUiScrim" to true,
        )

        val first = LegacyPreferencesTransform.transform(legacy, emptyPreferences())
        val second = LegacyPreferencesTransform.transform(legacy, first)

        assertEquals(first.asMap(), second.asMap())
        // androidx removes the migrated keys from SharedPreferences after the first run;
        // a second run with an empty legacy file must not wipe the store either.
        val third = LegacyPreferencesTransform.transform(emptyMap<String, Any>(), first)
        assertEquals(first.asMap(), third.asMap())
    }

    @Test
    fun migrationSurvivesGarbage() {
        val garbage: Map<String, Any?> = mapOf(
            "pref_iconSizeFactor" to object {},
            "pref_allAppsColumns" to Double.NaN,
            "hidden-app-set" to setOf(1, 2, 3),
            "pref_showStatusBar" to null,
            "pref_accentColor2" to StringBuilder("custom#"),
            "pref_smartSpaceEnable" to 'x',
        )

        val result = LegacyPreferencesTransform.transform(garbage, emptyPreferences())

        assertEquals(true, result[LegacyPreferencesTransform.MIGRATION_DONE_KEY])
        assertNull(result[floatPreferencesKey("home_icon_size_factor")])
        assertNull(result[intPreferencesKey("drawer_columns")])
        assertNull(result[stringSetPreferencesKey("hidden_apps")])
        assertNull(result[booleanPreferencesKey("show_status_bar")])
    }

    @Test
    fun migrationResultIsAlwaysSanitised() {
        // A legal-typed but out-of-range legacy value must be clamped on the way in.
        val result = LegacyPreferencesTransform.transform(
            mapOf("pref_folderPreviewBgOpacity" to 42f),
            emptyPreferences(),
        )

        assertEquals(
            1f,
            result[floatPreferencesKey("folder_preview_background_opacity")]!!,
            0f,
        )
    }

}
