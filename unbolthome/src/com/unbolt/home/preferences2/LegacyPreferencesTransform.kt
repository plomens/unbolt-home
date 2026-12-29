// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.preferences2

import android.util.Log
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.unbolt.home.gestures.config.GestureHandlerConfig
import kotlinx.serialization.json.Json

/**
 * The pure half of the Vol.4 (SharedPreferences) -> Vol.5 (DataStore / Alive UI) migration.
 *
 * Split out from [SharedPreferencesMigration] so the rules can be exercised by
 * `PreferenceMigrationTest` on a plain JVM with no Android framework and no device.
 *
 * Rules:
 *  - only keys listed in [RENAMED_KEYS] are read from the legacy file (the old code copied
 *    every key, including launcher bookkeeping);
 *  - a value that already exists in the Vol.5 store is never overwritten;
 *  - a value stored in the wrong representation is converted where the Vol.5 type is
 *    known, and dropped where it cannot be expressed;
 *  - the result is passed through [PreferenceSanitizer], so an out-of-range or unknown
 *    enum value from a Vol.4 file can never reach a reader.
 */
internal object LegacyPreferencesTransform {

    /**
     * Local Json instance: `com.unbolt.home.util.kotlinxJson` lives in a file whose class
     * initialiser reads Android system resources, which makes it unusable from this pure
     * transform (and from its unit test). Same configuration, so the encoded value is
     * byte-identical to what the preference readers decode.
     */
    private val json = Json { ignoreUnknownKeys = true }

    /** Written by the migration itself; makes the migration run exactly once. */
    internal val MIGRATION_DONE_KEY = booleanPreferencesKey("legacy_prefs_migration_v5_done")

    /**
     * Vol.4 key -> Vol.5 key, copied verbatim when the stored type already matches.
     *
     * `pref_showSysUiScrim` is present so the toggle survives as `show_top_shadow`; the
     * numeric `wallpaper_dim_amount` conversion below is the explicit Vol.4 -> Vol.5 (Alive
     * UI) mapping for the scrim.
     */
    val RENAMED_KEYS: Map<String, String> = mapOf(
        "pref_darkStatusBar" to "dark_status_bar",
        "pref_dockSearchBar" to "dock_search_bar",
        "pref_iconShape" to "icon_shape",
        "pref_themedHotseatQsb" to "themed_hotseat_qsb",
        "pref_accentColor2" to "accent_color",
        "hidden-app-set" to "hidden_apps",
        "pref_showStatusBar" to "show_status_bar",
        "pref_showSysUiScrim" to "show_top_shadow",
        "pref_hideAppSearchBar" to "hide_app_drawer_search_bar",
        "pref_enableFontSelection" to "enable_font_selection",
        "pref_searchAutoShowKeyboard" to "auto_show_keyboard_in_drawer",
        "pref_iconSizeFactor" to "home_icon_size_factor",
        "pref_folderPreviewBgOpacity" to "folder_preview_background_opacity",
        "pref_showHomeLabels" to "show_icon_labels_on_home_screen",
        "pref_allAppsIconSizeFactor" to "drawer_icon_size_factor",
        "pref_allAppsIconLabels" to "show_icon_labels_in_drawer",
        "pref_textSizeFactor" to "home_icon_label_size_factor",
        "pref_allAppsTextSizeFactor" to "drawer_icon_label_size_factor",
        "pref_allAppsCellHeightMultiplier" to "drawer_cell_height_factor",
        "pref_useFuzzySearch" to "enable_fuzzy_search",
        "pref_smartSpaceEnable" to "enable_smartspace",
        "pref_enableMinusOne" to "enable_feed",
        "pref_showComponentName" to "show_component_names",
        "pref_allAppsColumns" to "drawer_columns",
        "pref_folderColumns" to "folder_columns",
        "pref_maxSearchResultCount" to "max_search_result_count",
    )

    /** Keys that are converted rather than copied; nothing is written under these names. */
    val CONVERTED_KEYS: Set<String> = setOf("pref_doubleTap2Sleep", "pref_enableIconSelection")

    /**
     * Vol.4 keys dropped on purpose. Vol.5 has no reader for them, and copying them would
     * only leave dead values in the new store:
     *  - `pref_enableIconSelection`: per-icon theming replaced the global toggle; the
     *    per-icon choice lives in the icon cache, so the boolean is meaningless.
     *  - `pref_showTopShadow`: replaced by the `wallpaper_dim_amount` slider, which is
     *    seeded from `show_top_shadow` below.
     *  - `pref_pageIndicatorStyle`: replaced by the `always_show_page_indicator` /
     *    `one_ui_page_indicator` pair; the old integer style id cannot be mapped onto it
     *    without guessing which style the user had.
     */
    val DROPPED_KEYS: Set<String> = setOf(
        "pref_enableIconSelection",
        "pref_showTopShadow",
        "pref_pageIndicatorStyle",
    )

    /**
     * Converts [legacy] on top of [currentData]. Never throws in practice (everything that
     * can fail is narrowed), and returns a store that already passed [PreferenceSanitizer].
     */
    fun transform(legacy: Map<String, *>, currentData: Preferences): Preferences {
        val out = currentData.toMutablePreferences()
        out[MIGRATION_DONE_KEY] = true

        for ((oldKey, newKey) in RENAMED_KEYS) {
            if (out.hasKey(newKey)) continue
            if (oldKey in DROPPED_KEYS) continue
            val value = legacy[oldKey] ?: continue
            putConverted(out, newKey, value)
        }

        // Vol.4 modelled the scrim as a boolean toggle; Vol.5 has a 0..1 slider. This is
        // the explicit Vol.4 -> Vol.5 (Alive UI) value conversion.
        if (!out.hasKey("wallpaper_dim_amount")) {
            val asBoolean = asBoolean(legacy["pref_showSysUiScrim"] ?: legacy["pref_showTopShadow"])
            if (asBoolean != null) {
                out[floatPreferencesKey("wallpaper_dim_amount")] = if (asBoolean) 1f else 0f
            }
        }

        // Lawnchair stored double-tap-to-sleep as a boolean; Unbolt Home models it as a
        // gesture handler, so carry the choice over instead of dropping it. Only when the
        // Vol.5 key is absent, so a later user change survives a re-run.
        if (!out.hasKey("double_tap_gesture_handler") &&
            asBoolean(legacy["pref_doubleTap2Sleep"]) == true
        ) {
            out[stringPreferencesKey("double_tap_gesture_handler")] =
                json.encodeToString<GestureHandlerConfig>(GestureHandlerConfig.Sleep)
        }

        return PreferenceSanitizer.sanitize(out.toPreferences())
    }

    /**
     * Wraps [transform] so no failure can propagate into DataStore and abort startup. A
     * failure still writes the done marker, otherwise a permanently unreadable file would
     * retry the migration on every single boot.
     */
    fun migrateSafely(legacy: Map<String, *>, currentData: Preferences): Preferences =
        try {
            transform(legacy, currentData)
        } catch (error: Throwable) {
            Log.e("SharedPrefsMigration", "preferences migration failed; keeping the store", error)
            runCatching {
                currentData.toMutablePreferences().apply { this[MIGRATION_DONE_KEY] = true }
                    .toPreferences()
            }.getOrDefault(currentData)
        }

    /**
     * Writes [value] under [name] using the type Vol.5 expects for that key, converting
     * scalars stored in the wrong representation (a float stored as a String, a toggle
     * stored as an Int, ...). Anything that cannot be converted is dropped.
     */
    private fun putConverted(target: MutablePreferences, name: String, value: Any?) {
        when (PreferenceSanitizer.expectedType(name)) {
            Boolean::class.javaObjectType -> {
                val converted = asBoolean(value) ?: return
                target[booleanPreferencesKey(name)] = converted
            }

            Float::class.javaObjectType -> {
                val converted = when (value) {
                    is Float -> value
                    is Double -> value.toFloat()
                    is Int -> value.toFloat()
                    is Long -> value.toFloat()
                    is String -> value.toFloatOrNull()
                    else -> null
                } ?: return
                if (converted.isNaN() || converted.isInfinite()) return
                target[floatPreferencesKey(name)] = converted
            }

            Int::class.javaObjectType -> {
                val converted = when (value) {
                    is Int -> value
                    is Long -> value.toInt()
                    is Float -> value.toInt()
                    is String -> value.toIntOrNull()
                    else -> null
                } ?: return
                target[intPreferencesKey(name)] = converted
            }

            String::class.java -> {
                val converted = when (value) {
                    is String -> value
                    // A number under a string key is safe to stringify (legacy column
                    // counts); a boolean is a rename mistake and is dropped.
                    is Int, is Long, is Float, is Double -> value.toString()
                    else -> null
                } ?: return
                target[stringPreferencesKey(name)] = converted
            }

            Set::class.java -> {
                val set = value as? Set<*> ?: return
                val strings = set.filterIsInstance<String>()
                if (strings.size != set.size) return
                target[stringSetPreferencesKey(name)] = strings.toSet()
            }

            // Key without a declared Vol.5 type (nothing in this fork reads it): keep the
            // natural representation, but only for the types DataStore can store.
            else -> when (value) {
                is Boolean -> target[booleanPreferencesKey(name)] = value
                is Float -> target[floatPreferencesKey(name)] = value
                is Int -> target[intPreferencesKey(name)] = value
                is Long -> target[longPreferencesKey(name)] = value
                is String -> target[stringPreferencesKey(name)] = value
                is Set<*> -> {
                    val strings = value.filterIsInstance<String>()
                    if (strings.size == value.size) {
                        target[stringSetPreferencesKey(name)] = strings.toSet()
                    }
                }
                else -> Unit
            }
        }
    }

    private fun asBoolean(value: Any?): Boolean? = when (value) {
        is Boolean -> value
        is String -> value.toBooleanStrictOrNull()
        is Int -> value != 0
        is Long -> value != 0L
        else -> null
    }

    private fun Preferences.hasKey(name: String): Boolean = asMap().keys.any { it.name == name }
}
