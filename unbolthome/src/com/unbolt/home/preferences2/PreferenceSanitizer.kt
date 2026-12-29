// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.preferences2

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/**
 * Repairs a preferences snapshot before any reader can see it.
 *
 * Two classes of damage are possible in the wild and both used to be able to kill the
 * launcher during startup (the `Preferences` object is read synchronously while the
 * dependency graph is being built):
 *
 *  1. **Type damage.** A value written under a key with a different type (`Float` where an
 *     `Int` is expected, a `String` under a `Boolean` key, ...). `Preferences.get()` erases
 *     the type, so the `ClassCastException` only surfaces inside the preference's `parse`
 *     lambda — outside every `runCatching` in the tree. The value is dropped here instead,
 *     so the preference falls back to its default.
 *  2. **Range/enum damage.** A value of the right type but outside what the UI can render:
 *     an unknown motion profile, a preset id from a deleted theme, a dim amount of 900,
 *     a zero column count (an infinite layout loop). Unknown enum ids and out-of-range
 *     numbers are clamped to the nearest legal value or dropped in favour of the default.
 *
 * Every key that this fork writes is covered by [expectedType]; keys that belong to other
 * components (the AOSP preference blob, icon pack state, ...) are left untouched on purpose.
 *
 * This object is pure JVM code so it can be exercised by the unit test
 * `unbolthome/test/.../PreferenceSanitizerTest.kt`; do not add Android dependencies.
 */
object PreferenceSanitizer {

    // ---------------------------------------------------------------- type tables

    private val BOOLEAN_KEYS = setOf(
        "dark_status_bar", "glow_cards", "always_reload_icons",
        "all_apps_search_bar_background", "work_profile_tab_container_background",
        "show_notification_count", "themed_hotseat_qsb", "pref_show_hotseat",
        "dock_search_bar_force_website", "rounded_widgets", "allow_widget_overlap",
        "widget_stacking_actions", "force_widget_resize", "widget_unlimited_size",
        "show_status_bar", "status_bar_clock", "all_apps_remember_position",
        "all_apps_show_scrollbar", "lock_home_screen", "legacy_popup_options_migrated",
        "enable_global_prediction", "unbolthome_prediction_use_weighted_usage",
        "lock_home_screen_on_popup", "edit_home_screen_on_popup",
        "show_system_settings_entry_on_popup", "hide_app_drawer_search_bar",
        "search_bar_at_bottom", "app_drawer_haptic_feedback",
        "show_suggested_apps_at_drawer_top", "enable_font_selection",
        "auto_show_keyboard_in_drawer", "folder_cover_swipe",
        "show_icon_labels_on_home_screen", "show_icon_labels_on_home_screen_folder",
        "show_icon_labels_in_drawer", "always_show_page_indicator", "one_ui_page_indicator",
        "enable_fuzzy_search", "use_drawer_search_icon", "enable_smartspace",
        "two_line_all_apps", "enable_feed", "show_component_names",
        "enable_taskbar_on_phone", "enable_smartspace_aag_widget",
        "enable_smartspace_battery_status", "smartspace_weather", "enable_smartspace_torch",
        "enable_smartspace_now_playing", "enable_smartspace_onboarding",
        "smartspace_show_date", "smartspace_show_time", "enable_wallpaper_depth_effect",
        "enable_lawn_deck", "settings_advanced_mode", "tutorial_seen", "show_deck_layout",
        "enable_label_dock", "enable_nightly_auto_updater",
        // Legacy seeds kept for the Vol.4 -> Vol.5 conversions.
        "show_top_shadow",
    )

    private val FLOAT_KEYS = setOf(
        "hotseat_bg_corner_radius", "wallpaper_dim_amount", "hotseat_width_factor",
        "folder_preview_background_opacity", "folder_background_opacity",
        "home_icon_size_factor", "drawer_icon_size_factor", "home_icon_label_size_factor",
        "home_icon_label_folder_size_factor", "drawer_icon_label_size_factor",
        "dock_icon_label_size_factor", "drawer_cell_height_factor",
        "drawer_left_right_factor", "hotseat_bottom_factor",
        "workspace_padding_horizontal", "workspace_padding_vertical",
        "widget_padding_factor", "drawer_padding_top", "page_indicator_height_factor",
    )

    private val INT_KEYS = setOf(
        "default_home_page", "drawer_columns", "drawer_columns_unfolded", "folder_columns",
        "smartspace_max_count", "max_search_result_count", "max_suggestion_result_count",
        "max_files_result_count", "max_people_result_count", "max_web_suggestion_delay",
        "max_settings_entry_result_count", "max_recent_result_count",
    )

    private val STRING_SET_KEYS = setOf("hidden_apps", "locked_apps")

    private val STRING_KEYS = setOf(
        "motion_profile", "page_transition_style", "app_open_animation", "app_close_animation",
        "hotseat_mode", "icon_shape", "folder_shape", "custom_icon_shape", "custom_folder_shape",
        "color_style", "theme_preset", "stroke_color", "hotseat_bg_color",
        "app_drawer_bg_color", "work_profile_tab_background_color", "notification_dot_color",
        "notification_dot_text_color", "folder_color", "badge_appearance",
        "dock_search_bar_provider", "accent_color", "drawer_sort_order", "folder_sort_order",
        "drawer_layout_style", "prediction_mode", "launcher_popup_order", "launcher_popup_style",
        "hidden_apps_in_search", "search_algorithm", "workspace_text_color",
        "closing_app_overlay", "web_suggestion_provider", "web_suggestion_provider_url",
        "web_suggestions_provider_suggestions_url", "web_suggestion_provider_name",
        "additional_fonts", "smartspace_mode", "smartspace_time_format", "smartspace_calendar",
        "sleep_mode", "double_tap_gesture_handler", "swipe_up_gesture_handler",
        "swipe_down_gesture_handler", "two_finger_swipe_up_gesture_handler",
        "two_finger_swipe_down_gesture_handler", "pinch_in_gesture_handler",
        "pinch_out_gesture_handler", "rotate_clockwise_gesture_handler",
        "rotate_counter_clockwise_gesture_handler", "home_press_gesture_handler",
        "back_press_gesture_handler",
        // Migrated keys that no `preference(...)` in this fork reads yet but that the
        // migration writes; type-check them so a bad copy is dropped rather than served.
        "dock_search_bar",
    )

    // ------------------------------------------------------------ allowed values

    /** Enum-like values. Anything else is dropped so the preference default wins. */
    private val VALID_STRINGS: Map<String, Set<String>> = mapOf(
        "motion_profile" to setOf("auto", "full", "reduced"),
        "page_transition_style" to setOf("auto", "stack", "fade", "none", "cube", "flip"),
        "app_open_animation" to setOf("auto", "zoom", "fade", "slide", "none"),
        "app_close_animation" to setOf("auto", "zoom", "fade", "slide", "none"),
        "hotseat_mode" to setOf("unbolthome", "google_search", "disabled"),
        "prediction_mode" to setOf("system", "unbolthome", "none"),
        "smartspace_mode" to setOf("unbolthome", "google", "google_search", "smartspacer"),
        "color_style" to setOf(
            "tonal_spot", "spritz", "vibrant", "expressive", "rainbow", "fruit_salad",
            "content", "monochromatic",
        ),
        "theme_preset" to setOf("orbit", "obsidian", "paper", "phosphor", "sakura", "abyss"),
        "badge_appearance" to setOf("dot", "count", "both"),
        "drawer_sort_order" to setOf("alphabetical", "most_used", "recent_installed"),
        "folder_sort_order" to setOf("alphabetical", "most_used"),
        "drawer_layout_style" to setOf("vertical", "horizontal"),
        "launcher_popup_style" to setOf("sheet", "cards"),
        "closing_app_overlay" to setOf("none", "fade_in", "suck_in"),
        "hidden_apps_in_search" to setOf("off", "if_name_typed", "on"),
        "sleep_mode" to setOf("AUTO", "ROOT", "ACCESSIBILITY", "DEVICE_ADMIN"),
    )

    /** Numeric clamps. Out-of-range values are pulled to the nearest legal value. */
    private val FLOAT_RANGES: Map<String, ClosedFloatingPointRange<Float>> = mapOf(
        "hotseat_bg_corner_radius" to 0f..64f,
        "wallpaper_dim_amount" to 0f..1f,
        "hotseat_width_factor" to 0.5f..1f,
        "folder_preview_background_opacity" to 0f..1f,
        "folder_background_opacity" to 0f..1f,
        "home_icon_size_factor" to 0.5f..1.5f,
        "drawer_icon_size_factor" to 0.5f..1.5f,
        "home_icon_label_size_factor" to 0.5f..2f,
        "home_icon_label_folder_size_factor" to 0.5f..2f,
        "drawer_icon_label_size_factor" to 0.5f..2f,
        "dock_icon_label_size_factor" to 0.5f..2f,
        "drawer_cell_height_factor" to 0.5f..2f,
        "drawer_left_right_factor" to 0f..3f,
        "hotseat_bottom_factor" to 0f..3f,
        "workspace_padding_horizontal" to 0f..3f,
        "workspace_padding_vertical" to 0f..3f,
        "widget_padding_factor" to 0f..3f,
        "drawer_padding_top" to 0f..3f,
        "page_indicator_height_factor" to 0.5f..3f,
    )

    /**
     * `-1` is the "use the grid default" sentinel of [IdpPreference], so it is legal for the
     * column keys even though a real count is never negative.
     */
    private val INT_RANGES: Map<String, IntRange> = mapOf(
        "drawer_columns" to -1..12,
        "drawer_columns_unfolded" to -1..14,
        "folder_columns" to -1..10,
        "default_home_page" to 0..100,
        "smartspace_max_count" to 0..20,
        "max_search_result_count" to 1..100,
        "max_suggestion_result_count" to 1..100,
        "max_files_result_count" to 0..100,
        "max_people_result_count" to 0..100,
        "max_settings_entry_result_count" to 0..100,
        "max_recent_result_count" to 0..100,
        "max_web_suggestion_delay" to 0..5_000,
    )

    // ------------------------------------------------------------------- public

    /** The class a key is allowed to hold, or `null` for keys this fork does not know. */
    fun expectedType(name: String): Class<*>? = when {
        name in BOOLEAN_KEYS -> Boolean::class.javaObjectType
        name in FLOAT_KEYS || name in FLOAT_RANGES -> Float::class.javaObjectType
        name in INT_KEYS || name in INT_RANGES -> Int::class.javaObjectType
        name in STRING_SET_KEYS -> Set::class.java
        name in STRING_KEYS -> String::class.java
        else -> null
    }

    /**
     * Returns [input] unchanged when it is already clean (so DataStore does not rewrite the
     * file on every read), otherwise a repaired copy.
     */
    fun sanitize(input: Preferences): Preferences {
        val source = input.asMap()
        if (source.isEmpty()) return input
        val out = input.toMutablePreferences()

        // 1. Drop values whose stored type does not match the key's type.
        for ((key, value) in source) {
            val expected = expectedType(key.name) ?: continue
            if (!expected.isInstance(value)) {
                out.remove(key)
            }
        }

        // 2. Drop unknown enum ids.
        for ((name, allowed) in VALID_STRINGS) {
            out.normalize(stringPreferencesKey(name), String::class.java) {
                if (it in allowed) it else null
            }
        }

        // 3. Clamp numbers.
        for ((name, range) in FLOAT_RANGES) {
            out.normalize(floatPreferencesKey(name), Float::class.javaObjectType) { value ->
                if (value.isNaN() || value.isInfinite()) null else value.coerceIn(range)
            }
        }
        for ((name, range) in INT_RANGES) {
            out.normalize(intPreferencesKey(name), Int::class.javaObjectType) { it.coerceIn(range) }
        }

        // 4. Strip foreign entries out of string sets (a corrupt set copy can carry any type).
        for (name in STRING_SET_KEYS) {
            out.normalize(stringSetPreferencesKey(name), Set::class.java) { set ->
                set.filterIsInstance<String>().toSet()
            }
        }

        // 5. Type-only validation for the plain boolean and string keys: a wrong type was
        //    already removed in step 1, so nothing else to do here.

        return if (out.asMap() == source) input else out.toPreferences()
    }

    /** Applies [fix]; removes the key when [fix] rejects it. */
    private fun <T : Any> MutablePreferences.normalize(
        key: Preferences.Key<T>,
        expectedClass: Class<*>,
        fix: (T) -> T?,
    ) {
        val raw = asMap()[key] ?: return
        if (!expectedClass.isInstance(raw)) {
            remove(key)
            return
        }
        @Suppress("UNCHECKED_CAST")
        val value = raw as T
        val fixed = fix(value) ?: run {
            remove(key)
            return
        }
        if (fixed != value) set(key, fixed)
    }
}
