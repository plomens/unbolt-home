/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.preferences2

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.unbolt.home.data.Converters
import com.unbolt.home.font.FontCache
import com.unbolt.home.gestures.config.GestureHandlerConfig
import com.unbolt.home.gestures.handlers.SleepMode
import com.unbolt.home.gestures.type.GestureType
import com.unbolt.home.hotseat.HotseatMode
import com.unbolt.home.icons.CustomAdaptiveIconDrawable
import com.unbolt.home.icons.shape.IconShape
import com.unbolt.home.icons.shape.IconShapeManager
import com.unbolt.home.predictions.PredictionMode
import com.unbolt.home.preferences.PreferenceManager as UnboltHomePreferenceManager
import com.unbolt.home.qsb.providers.QsbSearchProvider
import com.unbolt.home.search.algorithms.UnboltHomeSearchAlgorithm
import com.unbolt.home.search.algorithms.engine.provider.web.WebSearchProvider
import com.unbolt.home.smartspace.model.SmartspaceCalendar
import com.unbolt.home.smartspace.model.SmartspaceMode
import com.unbolt.home.smartspace.model.SmartspaceTimeFormat
import com.unbolt.home.theme.color.ColorMode
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.theme.color.ColorStyle
import com.unbolt.home.theme.preset.ThemePreset
import com.unbolt.home.theme.preset.ThemePresets
import com.unbolt.home.ui.popup.LauncherOptionsPopup
import com.unbolt.home.ui.popup.toOptionOrderString
import com.unbolt.home.ui.preferences.components.HiddenAppsInSearch
import com.unbolt.home.ui.preferences.data.liveinfo.LiveInformationManager
import com.unbolt.home.util.kotlinxJson
import com.unbolt.home.views.overlay.FullScreenOverlayMode
import com.unbolt.home.launcher.BuildConfig
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.InvariantDeviceProfile.INDEX_DEFAULT
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.LauncherPrefs
import com.unbolt.home.launcher.LauncherPrefs.Companion.ENABLE_TWOLINE_ALLAPPS_TOGGLE
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.Workspace
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.graphics.ThemeManager as L3ThemeManager
import com.unbolt.home.launcher.util.ComponentKey
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.DynamicResource
import com.unbolt.home.launcher.util.SafeCloseable
import com.patrykmichalik.opto.core.PreferenceManager
import com.patrykmichalik.opto.core.firstBlocking
import com.patrykmichalik.opto.core.setBlocking
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

@LauncherAppSingleton
class PreferenceManager2 @Inject constructor(
    @ApplicationContext private val context: Context,
) : PreferenceManager,
    SafeCloseable {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var presetBatchDepth = 0
    internal val isPresetBatch: Boolean get() = presetBatchDepth > 0
    internal fun beginPresetBatch() { presetBatchDepth++ }
    internal fun endPresetBatch() { presetBatchDepth = (presetBatchDepth - 1).coerceAtLeast(0) }
    private val resourceProvider = DynamicResource.provider(context)
    private var liveInformationManager: LiveInformationManager =
        LiveInformationManager.getInstance(context)

    private fun idpPreference(
        key: Preferences.Key<Int>,
        defaultSelector: InvariantDeviceProfile.GridOption.() -> Int,
        onSet: (Int) -> Unit = {},
    ): IdpPreference = IdpPreference(
        key = key,
        defaultSelector = defaultSelector,
        preferencesDataStore = preferencesDataStore,
        onSet = onSet,
    )

    override val preferencesDataStore: DataStore<Preferences> =
        SanitizingPreferencesDataStore(context.preferencesDataStore)

    /**
     * Synchronous snapshot used while the launcher is being inflated. A corrupt or
     * unreadable store must never take the process down here: the store is already wrapped
     * in [SanitizingPreferencesDataStore] and backed by a replace-on-corruption handler, and
     * the catch below covers everything the flow cannot recover from.
     */
    @Volatile
    private var cachedPreferences: Preferences = runCatching {
        runBlocking { preferencesDataStore.data.first() }
    }.getOrElse { error ->
        Log.e(TAG, "preferences unavailable at startup; using defaults for this session", error)
        emptyPreferences()
    }


    fun getCachedPreferences(): Preferences = cachedPreferences

    /**
     * Runs [block] on the main thread once the cache has every value written so far. A preference's
     * onSet runs right after its DataStore write, but the cache is updated by its own collector,
     * which may not have run yet: refresh it from the DataStore, which already has the new value.
     * If the collector stores a newer value while the read is suspended, that value is kept.
     */
    internal fun withFreshCache(block: () -> Unit) {
        scope.launch {
            val cacheBeforeRead = cachedPreferences
            val freshPreferences = runCatching { preferencesDataStore.data.first() }
                .getOrElse { error ->
                    Log.e(TAG, "preference refresh failed; keeping the cached snapshot", error)
                    cacheBeforeRead
                }
            if (cachedPreferences === cacheBeforeRead) cachedPreferences = freshPreferences
            block()
        }
    }

    private val reloadHelper = ReloadHelper(context)

    val darkStatusBar = preference(
        key = booleanPreferencesKey(name = "dark_status_bar"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_dark_status_bar),
    )

    val motionProfile = preference(
        key = stringPreferencesKey("motion_profile"),
        defaultValue = "auto",
    )

    /**
     * Unbolt: refresh-rate cap for the home surface, in Hz. 0 follows the
     * display; a positive value locks the launcher window to the fastest
     * supported mode at or below it. The system-wide lock (min/max/peak and
     * per-app) belongs to Unbolt Settings, not here.
     */
    val homeRefreshRateCap = preference(
        key = intPreferencesKey("home_refresh_rate_cap"),
        defaultValue = 0,
    )

    /**
     * Unbolt: accent halo, tinted shadow, accent rim and the travelling light
     * sweep on card-shaped surfaces. Off here (or under the "reduced" motion
     * profile) removes all of it.
     */
    val glowCards = preference(
        key = booleanPreferencesKey("glow_cards"),
        defaultValue = true,
    )

    val pageTransitionStyle = preference(
        key = stringPreferencesKey("page_transition_style"),
        defaultValue = "auto",
    )

    val appOpenAnimation = preference(
        key = stringPreferencesKey("app_open_animation"),
        defaultValue = "auto",
    )

    val appCloseAnimation = preference(
        key = stringPreferencesKey("app_close_animation"),
        defaultValue = "auto",
    )

    val hotseatMode = preference(
        key = stringPreferencesKey("hotseat_mode"),
        defaultValue = HotseatMode.fromString(context.getString(R.string.config_default_hotseat_mode)),
        parse = { HotseatMode.fromString(it) },
        save = { it.toString() },
    )

    val iconShape = preference(
        key = stringPreferencesKey(name = "icon_shape"),
        defaultValue = IconShape.fromString(
            value = context.getString(R.string.config_default_icon_shape),
            context = context,
        ) ?: IconShape.Circle,
        parse = {
            IconShape.fromString(value = it, context = context)
                ?: IconShapeManager.getSystemIconShape(context)
        },
        save = { it.toString() },
        onSet = {
            reloadHelper.reloadIcons()
        },
    )

    val folderShape = preference(
        key = stringPreferencesKey(name = "folder_shape"),
        defaultValue = IconShape.fromString(
            value = context.getString(R.string.config_default_folder_shape),
            context = context,
        ) ?: IconShape.Circle,
        parse = {
            IconShape.fromString(value = it, context = context)
                ?: IconShapeManager.getSystemIconShape(context)
        },
        save = { it.toString() },
        onSet = {
            reloadHelper.reloadIcons()
        },
    )

    val customIconShape = preference(
        key = stringPreferencesKey(name = "custom_icon_shape"),
        defaultValue = null,
        parse = {
            IconShape.CustomCornerBased.fromStringOrNull(value = it)
                ?: IconShape.CustomCornerBased(
                    IconShapeManager.getSystemIconShape(context).findNearestShape(),
                )
        },
        save = { it.toString() },
        onSet = { it?.let(iconShape::setBlocking) },
    )

    val customFolderShape = preference(
        key = stringPreferencesKey(name = "custom_folder_shape"),
        defaultValue = null,
        parse = {
            IconShape.CustomCornerBased.fromStringOrNull(value = it)
                ?: IconShape.CustomCornerBased(
                    IconShapeManager.getSystemIconShape(context).findNearestShape(),
                )
        },
        save = { it.toString() },
        onSet = { it?.let(folderShape::setBlocking) },
    )

    val alwaysReloadIcons = preference(
        key = booleanPreferencesKey(name = "always_reload_icons"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_always_reload_icons),
    )

    val colorStyle = preference(
        key = stringPreferencesKey("color_style"),
        defaultValue = ColorStyle.fromString("tonal_spot"),
        parse = ColorStyle::fromString,
        save = ColorStyle::toString,
        onSet = { reloadHelper.restart() },
    )

    /**
     * The family palette preset. It sits alongside [colorStyle]: the preset
     * supplies the background/surface/text/border colours, while the accent
     * choice and colour mapping still control how dynamic colours are derived.
     */
    /** Name of the saved look applied most recently, shown on the Saved page. */
    val lastAppliedLook = preference(
        key = stringPreferencesKey("last_applied_look"),
        defaultValue = "",
    )

    val themePreset = preference(
        key = stringPreferencesKey("theme_preset"),
        defaultValue = ThemePresets.DEFAULT,
        parse = { ThemePresets.fromId(it) },
        save = ThemePreset::id,
        onSet = { reloadHelper.recreate() },
    )

    /** Manager accent scheme; "preset" lets the preset supply the accent. */
    val accentScheme = preference(
        key = stringPreferencesKey("accent_scheme"),
        defaultValue = "preset",
        onSet = { reloadHelper.recreate() },
    )

    /** Multiplier over the preset corner radius, 0.6..1.6. */
    val cornerScale = preference(
        key = floatPreferencesKey("corner_scale"),
        defaultValue = 1f,
        onSet = { reloadHelper.recreate() },
    )

    /**
     * Explicit card radius in dp, 4..40 (the Appearance slider). 0 means "use
     * the selected theme's own radius", so Reset can hand the shape back.
     */
    val cornerRadiusDp = preference(
        key = intPreferencesKey("corner_radius_dp"),
        defaultValue = 0,
        onSet = { reloadHelper.recreate() },
    )

    /** Manual accent from the Appearance dots ("#rrggbb"); "" keeps the preset. */
    val accentHex = preference(
        key = stringPreferencesKey("accent_hex"),
        defaultValue = "",
        onSet = { reloadHelper.recreate() },
    )

    /** Text/DP scale for the settings shell, 0.9..1.2. */
    val uiScale = preference(
        key = floatPreferencesKey("ui_scale"),
        defaultValue = 1f,
        onSet = { reloadHelper.recreate() },
    )

    /** comfortable / compact density for the settings shell. */
    val density = preference(
        key = stringPreferencesKey("density"),
        defaultValue = "comfortable",
    )

    /** aurora / plain / grid backdrop. */
    val backdrop = preference(
        key = stringPreferencesKey("backdrop"),
        defaultValue = "aurora",
        onSet = { reloadHelper.recreate() },
    )

    /** Freeze the backdrop motion (aurora blobs). */
    val backdropMotion = preference(
        key = booleanPreferencesKey("backdrop_motion"),
        defaultValue = true,
    )

    /** The travelling light sweep on glow cards (Manager's glowSweep). */
    val glowSweep = preference(
        key = booleanPreferencesKey("glow_sweep"),
        defaultValue = true,
    )

    val strokeColorStyle = preference(
        key = stringPreferencesKey(name = "stroke_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.restart() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_accent_color)),
    )

    val hotseatBackgroundColor = preference(
        key = stringPreferencesKey(name = "hotseat_bg_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.reloadGrid() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_hotseat_bg_color)),
    )

    val hotseatBackgroundCornerRadius = preference(
        key = floatPreferencesKey(name = "hotseat_bg_corner_radius"),
        // Family default; the dock resolves the live preset radius at layout
        // time while the value is still untouched (see Hotseat.setUpBackground).
        defaultValue = ThemePresets.DEFAULT.radiusDp.toFloat(),
        onSet = { reloadHelper.recreate() },
    )

    val appDrawerBackgroundColor = preference(
        key = stringPreferencesKey(name = "app_drawer_bg_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.recreate() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_app_drawer_bg_color)),
    )

    val appDrawerSearchBarBackground = preference(
        key = booleanPreferencesKey(name = "all_apps_search_bar_background"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_search_bar_background),
        onSet = { reloadHelper.recreate() },
    )

    val workProfileTabBackgroundColor = preference(
        key = stringPreferencesKey(name = "work_profile_tab_background_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.recreate() },
        defaultValue = ColorOption.SystemAccent,
    )

    val workProfileTabContainerBackground = preference(
        key = booleanPreferencesKey(name = "work_profile_tab_container_background"),
        defaultValue = true,
        onSet = { reloadHelper.recreate() },
    )

    val notificationDotColor = preference(
        key = stringPreferencesKey(name = "notification_dot_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.reloadGrid() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_notification_dot_color)),
    )

    val notificationDotTextColor = preference(
        key = stringPreferencesKey(name = "notification_dot_text_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.reloadGrid() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_notification_dot_text_color)),
    )

    val folderColor = preference(
        key = stringPreferencesKey(name = "folder_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.reloadGrid() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_folder_color)),
    )

    val showNotificationCount = preference(
        key = booleanPreferencesKey(name = "show_notification_count"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_notification_count),
        onSet = { reloadHelper.reloadGrid() },
    )

    /**
     * Unbolt: how badges are drawn on workspace and drawer icons.
     *  - "dot"   (default): the plain notification dot;
     *  - "count": the number of notifications inside the badge;
     *  - "both": a dot for a single notification, the count for two or more.
     * The legacy [showNotificationCount] boolean is only read as the initial
     * value, so existing users keep the look they had before the upgrade.
     */
    val badgeAppearance = preference(
        key = stringPreferencesKey(name = "badge_appearance"),
        defaultValue = if (cachedPreferences[booleanPreferencesKey("show_notification_count")]
                ?: context.resources.getBoolean(R.bool.config_default_show_notification_count)
        ) "count" else "dot",
        onSet = { reloadHelper.reloadGrid() },
    )

    val themedHotseatQsb = preference(
        key = booleanPreferencesKey(name = "themed_hotseat_qsb"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_themed_hotseat_qsb),
    )

    val isHotseatEnabled = preference(
        key = booleanPreferencesKey(name = "pref_show_hotseat"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_hotseat),
    )

    val hotseatQsbProvider = preference(
        key = stringPreferencesKey(name = "dock_search_bar_provider"),
        defaultValue = getRemoteDefault("dock_search_bar_provider")?.let {
            QsbSearchProvider.fromId(it)
        } ?: QsbSearchProvider.resolveDefault(context),
        parse = { QsbSearchProvider.fromId(it) },
        save = { it.id },
    )

    val hotseatQsbForceWebsite = preference(
        key = booleanPreferencesKey(name = "dock_search_bar_force_website"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_dock_search_bar_force_website),
    )

    val accentColor = preference(
        key = stringPreferencesKey(name = "accent_color"),
        parse = ColorOption::fromString,
        save = ColorOption::toString,
        onSet = { reloadHelper.recreate() },
        defaultValue = ColorOption.fromString(context.getString(R.string.config_default_accent_color)),
    )

    val hiddenApps = preference(
        key = stringSetPreferencesKey(name = "hidden_apps"),
        defaultValue = setOf(),
    )

    /** Components (flattenToString) that require device credentials to launch. */
    val lockedApps = preference(
        key = stringSetPreferencesKey(name = "locked_apps"),
        defaultValue = setOf(),
    )

    val roundedWidgets = preference(
        key = booleanPreferencesKey(name = "rounded_widgets"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_rounded_widgets),
        onSet = { reloadHelper.reloadGrid() },
    )

    val allowWidgetOverlap = preference(
        key = booleanPreferencesKey(name = "allow_widget_overlap"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_allow_widget_overlap),
        onSet = { reloadHelper.reloadGrid() },
    )

    /**
     * UnboltHome: adds "Send to back" / "Bring to front" to the widget long-press menu.
     * The actions are only offered while overlapping widgets are enabled, and the stacking
     * order itself is stored per item in the database (see CellLayout.persistStackingOrder).
     */
    val widgetStackingActions = preference(
        key = booleanPreferencesKey(name = "widget_stacking_actions"),
        defaultValue = true,
    )

    val forceWidgetResize = preference(
        key = booleanPreferencesKey(name = "force_widget_resize"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_force_widget_resize),
    )

    val widgetUnlimitedSize = preference(
        key = booleanPreferencesKey(name = "widget_unlimited_size"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_widget_unlimited_size),
    )

    val showStatusBar = preference(
        key = booleanPreferencesKey(name = "show_status_bar"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_status_bar),
    )

    val statusBarClock = preference(
        key = booleanPreferencesKey(name = "status_bar_clock"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_dynamic_hide_status_bar_clock),
        onSet = { reloadHelper.reloadGrid() },
    )

    val rememberPosition = preference(
        key = booleanPreferencesKey(name = "all_apps_remember_position"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_remember_position),
        onSet = { reloadHelper.reloadGrid() },
    )

    val showScrollbar = preference(
        key = booleanPreferencesKey(name = "all_apps_show_scrollbar"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_scrollbar),
        onSet = { reloadHelper.recreate() },
    )

    /**
     * Unbolt: order of the apps in the drawer.
     * "alphabetical" (default), "most_used", "recent_installed".
     */
    val drawerSortOrder = preference(
        key = stringPreferencesKey(name = "drawer_sort_order"),
        defaultValue = "alphabetical",
        onSet = { reloadHelper.reloadGrid() },
    )

    /**
     * Unbolt: order of the icons inside an opened folder.
     * "alphabetical" (default) or "most_used".
     */
    val folderSortOrder = preference(
        key = stringPreferencesKey(name = "folder_sort_order"),
        defaultValue = "alphabetical",
        onSet = { reloadHelper.reloadGrid() },
    )

    /**
     * Unbolt: app drawer layout. "vertical" is the classic scrolling grid
     * (default), "horizontal" lays the same grid out in horizontal pages.
     */
    val drawerLayoutStyle = preference(
        key = stringPreferencesKey(name = "drawer_layout_style"),
        defaultValue = "vertical",
        onSet = { reloadHelper.recreate() },
    )

    /**
     * Unbolt: strength of the workspace/wallpaper dim scrim, 0 (clear) to 1 (full).
     * It replaces the old boolean "show top shadow" toggle, which had no control
     * of its own and was no longer read by anything. Until the user touches the
     * slider the value is still seeded from that legacy key (migrated from
     * `pref_showSysUiScrim`), so nobody's wallpaper suddenly brightens.
     */
    val wallpaperDimAmount = preference(
        key = floatPreferencesKey(name = "wallpaper_dim_amount"),
        defaultValue = if (cachedPreferences[booleanPreferencesKey("show_top_shadow")]
                ?: context.resources.getBoolean(R.bool.config_default_show_top_shadow)
        ) 1f else 0f,
    )

    val lockHomeScreen = preference(
        key = booleanPreferencesKey(name = "lock_home_screen"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_lock_home_screen),
    )

    val defaultHomePage = preference(
        key = intPreferencesKey(name = "default_home_page"),
        defaultValue = Workspace.DEFAULT_PAGE,
    )

    val legacyPopupOptionsMigrated = preference(
        key = booleanPreferencesKey(name = "legacy_popup_options_migrated"),
        defaultValue = false,
    )

    val enableGlobalPrediction = preference(
        key = booleanPreferencesKey(name = "enable_global_prediction"),
        defaultValue = true,
    )

    val predictionMode = preference(
        key = stringPreferencesKey(name = "prediction_mode"),
        defaultValue = PredictionMode.fromString(context.getString(R.string.config_default_prediction_mode)),
        parse = { PredictionMode.fromString(it) },
        save = { it.toString() },
    )

    val unbolthomePredictorUseWeightedUsageStats = preference(
        key = booleanPreferencesKey(name = "unbolthome_prediction_use_weighted_usage"),
        defaultValue = false,
    )

    val launcherPopupOrder = preference(
        key = stringPreferencesKey(name = "launcher_popup_order"),
        defaultValue = LauncherOptionsPopup.DEFAULT_ORDER.toOptionOrderString(),
        onSet = { reloadHelper.reloadGrid() },
    )

    /**
     * How the long-press sheet is drawn:
     *  - "sheet" (default): one continuous surface with a gradient through the
     *    family accent order;
     *  - "cards": separate cards, each in its own accent, like the app docks.
     */
    val launcherPopupStyle = preference(
        key = stringPreferencesKey(name = "launcher_popup_style"),
        defaultValue = "sheet",
        onSet = { reloadHelper.reloadGrid() },
    )

    val lockHomeScreenButtonOnPopUp = preference(
        key = booleanPreferencesKey(name = "lock_home_screen_on_popup"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_lock_home_screen_on_popup),
        onSet = { reloadHelper.reloadGrid() },
    )

    val editHomeScreenButtonOnPopUp = preference(
        key = booleanPreferencesKey(name = "edit_home_screen_on_popup"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_edit_home_screen_on_popup),
        onSet = { reloadHelper.reloadGrid() },
    )

    val showSystemSettingsEntryOnPopUp = preference(
        key = booleanPreferencesKey(name = "show_system_settings_entry_on_popup"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_system_settings_entry_on_popup),
        onSet = { reloadHelper.reloadGrid() },
    )

    val hideAppDrawerSearchBar = preference(
        key = booleanPreferencesKey(name = "hide_app_drawer_search_bar"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_hide_app_drawer_search_bar),
        onSet = { reloadHelper.recreate() },
    )

    val searchBarAtBottom = preference(
        key = booleanPreferencesKey(name = "search_bar_at_bottom"),
        defaultValue = false,
        onSet = { reloadHelper.recreate() },
    )

    val hotseatWidthFactor = preference(
        key = floatPreferencesKey(name = "hotseat_width_factor"),
        defaultValue = 1.0f,
        onSet = { reloadHelper.reloadGrid() },
    )

    val appDrawerHapticFeedback = preference(
        key = booleanPreferencesKey(name = "app_drawer_haptic_feedback"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_app_drawer_haptic_feedback),
    )

    val hiddenAppsInSearch = preference(
        key = stringPreferencesKey(name = "hidden_apps_in_search"),
        defaultValue = HiddenAppsInSearch.NEVER,
        onSet = { reloadHelper.recreate() },
    )

    val searchAlgorithm = preference(
        key = stringPreferencesKey(name = "search_algorithm"),
        defaultValue = UnboltHomeSearchAlgorithm.LOCAL_SEARCH,
        onSet = { reloadHelper.recreate() },
    )

    val showSuggestedAppsInDrawer = preference(
        key = booleanPreferencesKey(name = "show_suggested_apps_at_drawer_top"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_suggested_apps_at_drawer_top),
        onSet = { reloadHelper.recreate() },
    )

    val enableFontSelection = preference(
        key = booleanPreferencesKey(name = "enable_font_selection"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_enable_font_selection),
        onSet = { newValue ->
            if (!newValue) {
                val fontCache = FontCache.INSTANCE.get(context)
                UnboltHomePreferenceManager.getInstance(context).fontWorkspace.set(newValue = fontCache.uiText)
            }
        },
    )

    val autoShowKeyboardInDrawer = preference(
        key = booleanPreferencesKey(name = "auto_show_keyboard_in_drawer"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_auto_show_keyboard_in_drawer),
    )

    val workspaceTextColor = preference(
        key = stringPreferencesKey(name = "workspace_text_color"),
        defaultValue = ColorMode.AUTO,
        parse = { ColorMode.fromString(it) ?: ColorMode.AUTO },
        save = { it.toString() },
        onSet = { reloadHelper.recreate() },
    )

    val homeIconSizeFactor = preference(
        key = floatPreferencesKey(name = "home_icon_size_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_home_icon_size_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val folderPreviewBackgroundOpacity = preference(
        key = floatPreferencesKey(name = "folder_preview_background_opacity"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_folder_preview_background_opacity),
        onSet = { reloadHelper.reloadGrid() },
    )

    /** Swipe up on a folder icon launches the folder's first app. */
    val folderCoverSwipe = preference(
        key = booleanPreferencesKey(name = "folder_cover_swipe"),
        defaultValue = false,
    )

    val folderBackgroundOpacity = preference(
        key = floatPreferencesKey(name = "folder_background_opacity"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_folder_background_opacity),
        onSet = { reloadHelper.reloadGrid() },
    )

    val showIconLabelsOnHomeScreen = preference(
        key = booleanPreferencesKey(name = "show_icon_labels_on_home_screen"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_icon_labels_on_home_screen),
        onSet = { reloadHelper.reloadGrid() },
    )

    val showIconLabelsOnHomeScreenFolder = preference(
        key = booleanPreferencesKey(name = "show_icon_labels_on_home_screen_folder"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_icon_labels_on_home_screen),
        onSet = { reloadHelper.reloadGrid() },
    )

    val drawerIconSizeFactor = preference(
        key = floatPreferencesKey(name = "drawer_icon_size_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_drawer_icon_size_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val showIconLabelsInDrawer = preference(
        key = booleanPreferencesKey(name = "show_icon_labels_in_drawer"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_icon_labels_in_drawer),
        onSet = { reloadHelper.reloadGrid() },
    )

    val homeIconLabelSizeFactor = preference(
        key = floatPreferencesKey(name = "home_icon_label_size_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_home_icon_label_size_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val homeIconLabelFolderSizeFactor = preference(
        key = floatPreferencesKey(name = "home_icon_label_folder_size_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_home_icon_label_folder_size_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val alwaysShowPageIndicator = preference(
        key = booleanPreferencesKey(name = "always_show_page_indicator"),
        defaultValue = false,
        // PageIndicatorDots captures this at inflation time.
        onSet = { reloadHelper.restart() },
    )

    val oneUiPageIndicator = preference(
        key = booleanPreferencesKey(name = "one_ui_page_indicator"),
        defaultValue = false,
        // Cached at inflation time to keep onDraw allocation-free.
        onSet = { reloadHelper.restart() },
    )

    val pageIndicatorHeightFactor = preference(
        key = floatPreferencesKey(name = "page_indicator_height_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.page_indicator_height_factor),
        // Dot size is fixed when the indicator view is inflated.
        onSet = { reloadHelper.restart() },
    )

    val drawerIconLabelSizeFactor = preference(
        key = floatPreferencesKey(name = "drawer_icon_label_size_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_drawer_icon_label_size_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val drawerCellHeightFactor = preference(
        key = floatPreferencesKey(name = "drawer_cell_height_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_drawer_cell_height_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val drawerLeftRightMarginFactor = preference(
        key = floatPreferencesKey(name = "drawer_left_right_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_drawer_left_right_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val hotseatBottomFactor = preference(
        key = floatPreferencesKey(name = "hotseat_bottom_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_hotseat_bottom_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val workspacePaddingHorizontalFactor = preference(
        key = floatPreferencesKey(name = "workspace_padding_horizontal"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_workspace_padding_horizontal),
        onSet = { reloadHelper.reloadGrid() },
    )

    val workspacePaddingVerticalFactor = preference(
        key = floatPreferencesKey(name = "workspace_padding_vertical"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_workspace_padding_vertical),
        onSet = { reloadHelper.reloadGrid() },
    )

    val widgetPaddingFactor = preference(
        key = floatPreferencesKey(name = "widget_padding_factor"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_widget_padding_factor),
        onSet = { reloadHelper.reloadGrid() },
    )

    val drawerPaddingTopFactor = preference(
        key = floatPreferencesKey(name = "drawer_padding_top"),
        defaultValue = resourceProvider.getFloat(R.dimen.config_default_drawer_padding_top),
        onSet = { reloadHelper.reloadGrid() },
    )

    val enableFuzzySearch = preference(
        key = booleanPreferencesKey(name = "enable_fuzzy_search"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_enable_fuzzy_search),
    )

    val closingAppOverlay = preference(
        key = stringPreferencesKey(name = "closing_app_overlay"),
        defaultValue = FullScreenOverlayMode.fromValue(context.resources.getString(R.string.config_default_overlay)),
        parse = { FullScreenOverlayMode.fromValue(it) },
        save = { it.value },
        onSet = { reloadHelper.reloadGrid() },
    )

    val matchHotseatQsbStyle = preference(
        key = booleanPreferencesKey(name = "use_drawer_search_icon"),
        defaultValue = false,
        onSet = { reloadHelper.recreate() },
    )

    val webSuggestionProvider = preference(
        key = stringPreferencesKey(name = "web_suggestion_provider"),
        defaultValue = WebSearchProvider.fromString(
            getRemoteDefault("web_suggestion_provider")
                ?: context.resources.getString(R.string.config_default_web_suggestion_provider),
        ),
        parse = { WebSearchProvider.fromString(it) },
        save = { it.toString() },
        onSet = { reloadHelper.recreate() },
    )

    val webSuggestionProviderUrl = preference(
        key = stringPreferencesKey(name = "web_suggestion_provider_url"),
        defaultValue = "",
    )

    val webSuggestionProviderSuggestionsUrl = preference(
        key = stringPreferencesKey(name = "web_suggestions_provider_suggestions_url"),
        defaultValue = "",
    )

    val webSuggestionProviderName = preference(
        key = stringPreferencesKey(name = "web_suggestion_provider_name"),
        defaultValue = context.resources.getString(R.string.custom),
    )

    val maxAppSearchResultCount = preference(
        key = intPreferencesKey(name = "max_search_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_search_max_result_count),
    )

    val maxWebSuggestionResultCount = preference(
        key = intPreferencesKey(name = "max_suggestion_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_suggestion_max_result_count),
    )

    val maxFileResultCount = preference(
        key = intPreferencesKey(name = "max_files_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_files_max_result_count),
    )

    val maxPeopleResultCount = preference(
        key = intPreferencesKey(name = "max_people_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_people_max_result_count),
    )

    val maxWebSuggestionDelay = preference(
        key = intPreferencesKey(name = "max_web_suggestion_delay"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_max_web_suggestion_delay),
    )

    val maxSettingsEntryResultCount = preference(
        key = intPreferencesKey(name = "max_settings_entry_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_settings_entry_max_result_count),
    )

    val maxRecentResultCount = preference(
        key = intPreferencesKey(name = "max_recent_result_count"),
        defaultValue = resourceProvider.getInt(R.dimen.config_default_recent_max_result_count),
    )

    val enableSmartspace = preference(
        key = booleanPreferencesKey(name = "enable_smartspace"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_enable_smartspace),
        onSet = { reloadHelper.restart() },
    )

    val twoLineAllApps = preference(
        key = booleanPreferencesKey(name = "two_line_all_apps"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_enable_two_line_allapps),
        onSet = { value ->
            LauncherPrefs.get(context).put(ENABLE_TWOLINE_ALLAPPS_TOGGLE, value)
        },
    )

    val enableFeed = preference(
        key = booleanPreferencesKey(name = "enable_feed"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_enable_feed),
    )

    val showComponentNames = preference(
        key = booleanPreferencesKey(name = "show_component_names"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_show_component_names),
    )

    val drawerColumns = idpPreference(
        key = intPreferencesKey(name = "drawer_columns"),
        defaultSelector = { numAllAppsColumns },
        onSet = { reloadHelper.reloadGrid() },
    )

    val drawerColumnsUnfolded = idpPreference(
        key = intPreferencesKey(name = "drawer_columns_unfolded"),
        defaultSelector = { numAllAppsColumns + 2 },
        onSet = { reloadHelper.reloadGrid() },
    )

    val folderColumns = idpPreference(
        key = intPreferencesKey(name = "folder_columns"),
        defaultSelector = { numFolderColumns[INDEX_DEFAULT] },
        onSet = { reloadHelper.reloadGrid() },
    )

    val additionalFonts = preference(
        key = stringPreferencesKey(name = "additional_fonts"),
        defaultValue = "",
    )

    val enableTaskbarOnPhone = preference(
        key = booleanPreferencesKey("enable_taskbar_on_phone"),
        defaultValue = false,
        onSet = {
            reloadHelper.reloadGrid()
            reloadHelper.reloadTaskbar()
            reloadHelper.recreate()
        },
    )

    val smartspaceMode = preference(
        key = stringPreferencesKey("smartspace_mode"),
        defaultValue = SmartspaceMode.fromString(context.getString(R.string.config_default_smartspace_mode)),
        parse = { SmartspaceMode.fromString(it) },
        save = { it.toString() },
        onSet = { reloadHelper.recreate() },
    )

    val smartspaceAagWidget = preference(
        key = booleanPreferencesKey("enable_smartspace_aag_widget"),
        defaultValue = true,
    )

    val smartspaceBatteryStatus = preference(
        key = booleanPreferencesKey("enable_smartspace_battery_status"),
        defaultValue = true,
    )

    /** Optional smartspace weather (Open-Meteo, no key). Off by default. */
    val smartspaceWeather = preference(
        key = booleanPreferencesKey("smartspace_weather"),
        defaultValue = false,
    )

    val smartspaceTorch = preference(
        key = booleanPreferencesKey("enable_smartspace_torch"),
        defaultValue = true,
    )

    /** At a Glance plugin cards sent by other apps over the launcher's broadcast contract. */
    val smartspacePlugins = preference(
        key = booleanPreferencesKey("enable_smartspace_plugins"),
        defaultValue = false,
    )

    val smartspaceNowPlaying = preference(
        key = booleanPreferencesKey("enable_smartspace_now_playing"),
        defaultValue = true,
    )

    /** The Now Bar capsule: live progress from the top ongoing notification. */
    val smartspaceNowBar = preference(
        key = booleanPreferencesKey("enable_smartspace_now_bar"),
        defaultValue = true,
    )

    val smartspaceOnboarding = preference(
        key = booleanPreferencesKey("enable_smartspace_onboarding"),
        defaultValue = true,
    )

    /** Dot-matrix clock page in the smartspace pager. */
    val smartspaceDotMatrixClock = preference(
        key = booleanPreferencesKey("smartspace_dot_matrix_clock"),
        defaultValue = true,
    )

    val smartspaceShowDate = preference(
        key = booleanPreferencesKey("smartspace_show_date"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_smartspace_show_date),
    )

    val smartspaceShowTime = preference(
        key = booleanPreferencesKey("smartspace_show_time"),
        defaultValue = context.resources.getBoolean(R.bool.config_default_smartspace_show_time),
    )

    val smartspaceTimeFormat = preference(
        key = stringPreferencesKey("smartspace_time_format"),
        defaultValue = SmartspaceTimeFormat.fromString(context.getString(R.string.config_default_smartspace_time_format)),
        parse = { SmartspaceTimeFormat.fromString(it) },
        save = { it.toString() },
    )

    val smartspaceCalendar = preference(
        key = stringPreferencesKey(name = "smartspace_calendar"),
        defaultValue = SmartspaceCalendar.fromString(context.getString(R.string.config_default_smart_space_calendar)),
        parse = { SmartspaceCalendar.fromString(it) },
        save = { it.toString() },
    )

    val smartspacerMaxCount = preference(
        key = intPreferencesKey(name = "smartspace_max_count"),
        defaultValue = 5,
        onSet = { reloadHelper.recreate() },
    )

    val wallpaperDepthEffect = preference(
        key = booleanPreferencesKey(name = "enable_wallpaper_depth_effect"),
        defaultValue = true,
        onSet = { reloadHelper.recreate() },
    )

    val deckLayout = preference(
        key = booleanPreferencesKey(name = "enable_lawn_deck"),
        defaultValue = false,
        onSet = { reloadHelper.reloadIcons() },
    )

    val settingsAdvancedMode = preference(
        key = booleanPreferencesKey(name = "settings_advanced_mode"),
        defaultValue = false,
    )

    val tutorialSeen = preference(
        key = booleanPreferencesKey(name = "tutorial_seen"),
        defaultValue = false,
    )

    val showDeckLayout = preference(
        key = booleanPreferencesKey(name = "show_deck_layout"),
        defaultValue = false,
    )

    val enableLabelInDock = preference(
        key = booleanPreferencesKey(name = "enable_label_dock"),
        defaultValue = false,
    )

    /**
     * Unbolt: text size multiplier for the dock labels, independent from the
     * home screen and drawer label sliders. 1.0 keeps the current size.
     */
    val dockIconLabelSizeFactor = preference(
        key = floatPreferencesKey(name = "dock_icon_label_size_factor"),
        defaultValue = 1f,
        // BubbleTextView reads its text size when it is inflated.
        onSet = { reloadHelper.restart() },
    )

    val doubleTapGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("double_tap_gesture_handler"),
        defaultValue = GestureHandlerConfig.Sleep,
    )

    val sleepMode = preference(
        key = stringPreferencesKey(name = "sleep_mode"),
        defaultValue = SleepMode.AUTO,
        parse = { SleepMode.fromString(it) ?: SleepMode.AUTO },
        save = { it.toString() },
    )

    val swipeUpGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("swipe_up_gesture_handler"),
        defaultValue = GestureHandlerConfig.OpenAppDrawer,
    )

    /** Swipe down gesture handler
     *
     * Important: It is imperative swipe down gesture handler only passed over to or handled by the native touch controller at [com.unbolt.home.launcher.uioverrides.touchcontrollers.StatusBarTouchController]
     *
     * This is needed for ease of touch slop implementation and smooth notifications panel pulling for rooted device via SystemUI Proxy.
     * */
    val swipeDownGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("swipe_down_gesture_handler"),
        defaultValue = GestureHandlerConfig.OpenNotifications,
    )

    val twoFingerSwipeUpGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("two_finger_swipe_up_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val twoFingerSwipeDownGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("two_finger_swipe_down_gesture_handler"),
        defaultValue = GestureHandlerConfig.OpenQuickSettings,
    )

    val pinchInGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("pinch_in_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val pinchOutGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("pinch_out_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val rotateClockwiseGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("rotate_clockwise_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val rotateCounterClockwiseGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("rotate_counter_clockwise_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val homePressGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("home_press_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val backPressGestureHandler = serializablePreference<GestureHandlerConfig>(
        key = stringPreferencesKey("back_press_gesture_handler"),
        defaultValue = GestureHandlerConfig.NoOp,
    )

    val autoUpdaterNightly = preference(
        key = booleanPreferencesKey(name = "enable_nightly_auto_updater"),
        defaultValue = if (BuildConfig.APPLICATION_ID.contains("nightly")) {
            context.resources.getBoolean(R.bool.config_default_enable_nightly_auto_updater)
        } else {
            false
        },
    )

    private inline fun <reified T> serializablePreference(
        key: Preferences.Key<String>,
        defaultValue: T,
    ) = preference(
        key = key,
        defaultValue = defaultValue,
        parse = { value ->
            runCatching { kotlinxJson.decodeFromString<T>(value) }.getOrDefault(defaultValue)
        },
        save = kotlinxJson::encodeToString,
    )

    init {
        preferencesDataStore.data
            .catch { error -> Log.e(TAG, "preference updates unavailable", error) }
            .onEach { cachedPreferences = it }
            .launchIn(scope)

        initializeIconShape(iconShape.firstCached(this))
        iconShape.get()
            .drop(1)
            .distinctUntilChanged()
            .onEach { shape ->
                initializeIconShape(shape)
                L3ThemeManager.INSTANCE.get(context)
                LauncherAppState.getInstance(context).model.reloadIfActive()
            }
            .launchIn(scope)

        hotseatMode.get()
            .drop(1)
            .distinctUntilChanged()
            .onEach { reloadHelper.restart() }
            .launchIn(scope)

        isHotseatEnabled.get()
            .drop(1)
            .distinctUntilChanged()
            .onEach {
                reloadHelper.recreate()
                reloadHelper.reloadGrid()
            }
            .launchIn(scope)

        hotseatQsbProvider.get()
            .drop(1)
            .distinctUntilChanged()
            .onEach { reloadHelper.recreate() }
            .launchIn(scope)

        enableLabelInDock.get()
            .drop(1)
            .distinctUntilChanged()
            .onEach { reloadHelper.reloadGrid() }
            .launchIn(scope)
    }

    suspend fun setGestureForApp(
        key: ComponentKey,
        gestureType: GestureType,
        gesture: GestureHandlerConfig,
    ) {
        val cmp = Converters().fromComponentKey(key)
        val key = stringPreferencesKey("$cmp:${gestureType.name}")
        preferencesDataStore.edit { prefs ->
            prefs[key] = kotlinxJson.encodeToString(gesture)
        }
    }

    fun getGestureForApp(key: ComponentKey, gestureType: GestureType): Flow<GestureHandlerConfig> {
        val cmp = Converters().fromComponentKey(key)
        val key = stringPreferencesKey("$cmp:${gestureType.name}")
        return preferencesDataStore.data.map { prefs ->
            prefs[key]?.let {
                runCatching { kotlinxJson.decodeFromString<GestureHandlerConfig>(it) }
                    .getOrDefault(GestureHandlerConfig.NoOp)
            } ?: GestureHandlerConfig.NoOp
        }
    }

    fun getGestureForAppCached(key: ComponentKey, gestureType: GestureType): GestureHandlerConfig {
        val cmp = Converters().fromComponentKey(key)
        val key = stringPreferencesKey("$cmp:${gestureType.name}")
        val prefs = getCachedPreferences()
        return prefs[key]?.let {
            runCatching { kotlinxJson.decodeFromString<GestureHandlerConfig>(it) }
                .getOrDefault(GestureHandlerConfig.NoOp)
        } ?: GestureHandlerConfig.NoOp
    }

    private fun initializeIconShape(shape: IconShape) {
        CustomAdaptiveIconDrawable.sInitialized = true
        CustomAdaptiveIconDrawable.sMaskId = shape.getHashString()
        CustomAdaptiveIconDrawable.sMask = shape.getMaskPath()
    }

    override fun close() {
        scope.cancel()
    }

    private fun getRemoteDefault(key: String): String? = liveInformationManager.liveInformation
        .firstBlocking()
        .features[key]

    companion object {
        private val Context.preferencesDataStore by preferencesDataStore(
            name = "preferences",
            // A truncated or partially written preferences file (power loss, a killed
            // process, a Vol.4-era file copied in by a backup) fails protobuf parsing.
            // Replacing it with an empty store means every preference falls back to its
            // default instead of the launcher force-closing during startup.
            corruptionHandler = ReplaceFileCorruptionHandler { corruption ->
                Log.e(TAG, "preferences file was corrupt; reset to defaults", corruption)
                emptyPreferences()
            },
            produceMigrations = { listOf(SharedPreferencesMigration(context = it).produceMigration()) },
        )

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getPreferenceManager2)

        @JvmStatic
        fun getInstance(context: Context) = INSTANCE.get(context)!!

        private const val TAG = "PreferenceManager2"
    }
}

@Composable
fun preferenceManager2() = PreferenceManager2.getInstance(LocalContext.current)
