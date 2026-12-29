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

package com.unbolt.home.preferences

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.font.FontCache
import com.unbolt.home.util.getApkVersionComparison
import com.unbolt.home.util.isGestureNavContractCompatible
import com.unbolt.home.util.isOnePlusStock
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.InvariantDeviceProfile.INDEX_DEFAULT
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.icons.LauncherIcons
import com.unbolt.home.launcher.model.DeviceGridState
import com.unbolt.home.launcher.util.ComponentKey
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.DisplayController
import com.unbolt.home.launcher.util.Executors
import com.unbolt.home.launcher.util.SafeCloseable
import com.android.quickstep.RecentsModel
import com.google.android.msdl.data.model.FeedbackLevel
import com.google.android.msdl.domain.MSDLPlayer
import javax.inject.Inject
import kotlin.math.roundToInt

@LauncherAppSingleton
class PreferenceManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : BasePreferenceManager(context),
    SafeCloseable {
    private val idp get() = InvariantDeviceProfile.INSTANCE.get(context)
    private val dc get() = DisplayController.INSTANCE.get(context)
    private val mRecentsModel get() = RecentsModel.INSTANCE.get(context)
    private val las get() = LauncherAppState.INSTANCE.get(context)
    private val reloadIcons: () -> Unit = {
        mRecentsModel.onThemeChanged()
        Executors.MODEL_EXECUTOR.execute {
            // All of this is like refreshAndReloadLauncher in ModelInitializer
            LauncherIcons.clearPool(context)
            las.iconCache.clearMemoryCache()
            las.iconCache.updateIconParams(idp.fillResIconDpi, idp.iconBitmapSize)
            las.model.forceReload()
        }
    }
    private val reloadGrid: () -> Unit = { idp.onPreferencesChanged(context) }

    private val deviceType = dc.info.deviceType

    private val recreate = {
        UnboltHomeLauncher.instance?.recreateIfNotScheduled()
        Unit
    }

    val iconPackPackage = StringPref(this, "pref_iconPackPackage", "", reloadIcons)
    val themedIconPackPackage = StringPref(this, "pref_themedIconPackPackage", "", reloadIcons)
    val allowRotation = BoolPref(this, "pref_allowRotation", false)
    val wrapAdaptiveIcons = BoolPref(this, "prefs_wrapAdaptive", true)
    val transparentIconBackground = BoolPref(this, "prefs_transparentIconBackground", false)
    val shadowBGIcons = BoolPref(this, "pref_shadowBGIcons", true)
    val addIconToHome = BoolPref(this, "pref_add_icon_to_home", true)

    private val isPhone: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_PHONE
    private val isTablet: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_TABLET
    private val isFoldable: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_MULTI_DISPLAY
    private val isDesktop: Boolean get() = deviceType == InvariantDeviceProfile.TYPE_DESKTOP

    val calculatedGridSpec = when {
        // This grid configuration is perfect for Phone, tested against Pixel 7.
        // Five rows, not six: at 360x640 dp a sixth row leaves each cell ~63 dp,
        // which is what makes the workspace feel cramped (icon + label + 4 dp).
        isPhone -> LayoutConfig(4, 4, 5)

        // This grid configuration is perfect for Tablet, tested against Pixel Tablet
        isTablet -> LayoutConfig(6, 6, 5)

        // This grid configuration is perfect for Foldable, tested against Pixel 10 Pro Fold
        // Note: Hotseat column is 4 when folded, unfolded uses hotseatColumns + 2 or higher number
        // defined in numExtendedHotseatIcons from device profile
        isFoldable -> LayoutConfig(4, 4, 6, 6)

        // This grid configuration is not tested against actual desktop devices,
        // but tablet configuration works perfectly when displayed via emulator
        isDesktop -> LayoutConfig(6, 6, 5)

        // This grid configuration is the fallback for all devices type, this shouldn't be possible
        else -> LayoutConfig(4, 4, 7)
    }

    val hotseatColumns = IntPref(this, "pref_hotseatColumns", calculatedGridSpec.hotseatColumns, reloadGrid)
    val hotseatColumnsUnfolded = IntPref(this, "pref_hotseatColumnsUnfolded", calculatedGridSpec.hotseatColumnsUnfolded, reloadGrid)
    val hotseatRows = IntPref(this, "pref_hotseatRows", 1, reloadGrid)
    val dockPages = IntPref(this, "pref_dockPages", 1, reloadGrid)
    val workspaceColumns = IntPref(this, "pref_workspaceColumns", calculatedGridSpec.workspaceColumns)
    val workspaceRows = IntPref(this, "pref_workspaceRows", calculatedGridSpec.workspaceRows)
    val workspaceIncreaseMaxGridSize = BoolPref(this, "pref_workspace_increase_max_grid_size", false)
    val folderRows = IdpIntPref(this, "pref_folderRows", { numFolderRows[INDEX_DEFAULT] }, reloadGrid)

    val drawerOpacity = FloatPref(this, "pref_drawerOpacity", 1f, recreate)
    val coloredBackgroundLightness = FloatPref(this, "pref_coloredBackgroundLightness", 1F)
    val feedProvider = StringPref(this, "pref_feedProvider", "")
    val ignoreFeedWhitelist = BoolPref(this, "pref_ignoreFeedWhitelist", false)
    val launcherTheme = StringPref(this, "pref_launcherTheme", "dark")
    val overrideWindowCornerRadius = BoolPref(this, "pref_overrideWindowCornerRadius", false, recreate)
    val windowCornerRadius = IntPref(this, "pref_windowCornerRadius", 80, recreate)
    val autoLaunchRoot = BoolPref(this, "pref_autoLaunchRoot", false)
    val wallpaperScrolling = BoolPref(this, "pref_wallpaperScrolling", true)
    val infiniteScrolling = BoolPref(this, "pref_infiniteScrolling", false)
    val enableDebugMenu = BoolPref(this, "pref_enableDebugMenu", false)
    val vibrationFeedbackLevel: IntPref = IntPref(this, 
        "pref_vibrationFeedbackLevel",
        FeedbackLevel.DEFAULT.ordinal,
    ) {
        normalizeVibrationFeedbackLevel()
    }
    val customAppName = object : MutableMapPref<ComponentKey, String>(this, "pref_appNameMap", reloadGrid) {
        override fun flattenKey(key: ComponentKey) = key.toString()
        override fun unflattenKey(key: String) = ComponentKey.fromString(key)!!
        override fun flattenValue(value: String) = value
        override fun unflattenValue(value: String) = value
    }

    val recentActionOrder = StringPref(this, "pref_recentActionOrder", "0,1,2,3,4", recreate)

    private val fontCache = FontCache.INSTANCE.get(context)
    val fontWorkspace = FontPref(this, "pref_workspaceFont", fontCache.uiText, recreate)
    val fontHeading = FontPref(this, "pref_fontHeading", fontCache.uiRegular, recreate)
    val fontHeadingMedium = FontPref(this, "pref_fontHeadingMedium", fontCache.uiMedium, recreate)
    val fontBody = FontPref(this, "pref_fontBody", fontCache.uiText, recreate)
    val fontBodyMedium = FontPref(this, "pref_fontBodyMedium", fontCache.uiTextMedium, recreate)

    // Search result types. Each one is read by the search pipeline and by the
    // toggles in Settings → Search, so none of these are removable.
    val searchResultShortcuts = BoolPref(this, "pref_searchResultShortcuts", false)
    val searchResultPeople = BoolPref(this, "pref_searchResultPeople", false, recreate)
    val searchResultPixelTips = BoolPref(this, "pref_searchResultPixelTips", false)
    val searchResultSettings = BoolPref(this, "pref_searchResultSettings", false)
    val searchResultCalculator = BoolPref(this, "pref_searchResultCalculator", false)

    val searchResultApps = BoolPref(this, "pref_searchResultApps", true, recreate)
    val searchResultFilesToggle = BoolPref(this, "pref_searchResultFiles", false, recreate)
    val searchResultAllFiles = BoolPref(this, "pref_searchResultAllFiles", false, recreate)
    val searchResultAudio = BoolPref(this, "pref_searchResultAudio", false, recreate)
    val searchResultVisualMedia = BoolPref(this, "pref_searchResultVisualMedia", false, recreate)
    val searchResultStartPageSuggestion = BoolPref(this, "pref_searchResultStartPageSuggestion", true, recreate)
    val searchResultSettingsEntry = BoolPref(this, "pref_searchResultSettingsEntry", false, recreate)
    val searchResulRecentSuggestion = BoolPref(this, "pref_searchResultRecentSuggestion", false, recreate)

    val themedIcons = BoolPref(this, "themed_icons", false, reloadIcons)
    val drawerThemedIcons = BoolPref(this, "drawer_themed_icons", false, reloadIcons)

    val hotseatQsbCornerRadius = FloatPref(this, "pref_hotseatQsbCornerRadius", 1F, recreate)
    val hotseatQsbAlpha = IntPref(this, "pref_searchHotseatTranparency", 100, recreate)
    val hotseatQsbStrokeWidth = FloatPref(this, "pref_searchStrokeWidth", 0F, recreate)
    // On by default: the dock is part of the family look (accent-tinted glass bar).
    // Off was the stock Launcher3 default and left the dock as bare icons on wallpaper.
    val hotseatBG = BoolPref(this, "pref_hotseatBG", true, recreate)
    val hotseatBGHorizontalInsetLeft = IntPref(this, "pref_hotseatBGHRinsetLeft", 0, recreate)
    val hotseatBGVerticalInsetTop = IntPref(this, "pref_hotseatBGVRinsetTop", 0, recreate)
    val hotseatBGHorizontalInsetRight = IntPref(this, "pref_hotseatBGHRinsetRight", 0, recreate)
    val hotseatBGVerticalInsetBottom = IntPref(this, "pref_hotseatBGVRinsetBottom", 0, recreate)

    val hotseatBGAlpha = IntPref(this, "pref_hotseatBGTransparency", 100, recreate)

    val enableWallpaperBlur = BoolPref(this, "pref_enableWallpaperBlur", false, recreate)
    val wallpaperBlur = IntPref(this, "pref_wallpaperBlur", 25, recreate)
    /** Launcher animation speed, percent of normal (50-150). */
    val animationSpeed = IntPref(this, "pref_animationSpeed", 100, recreate)
    val drawerBlur = BoolPref(this, "pref_drawerBlur", false, recreate)
    val wallpaperBlurFactorThreshold = FloatPref(this, "pref_wallpaperBlurFactor", 3.0F, recreate)

    val drawerList = BoolPref(this, "pref_drawerList", true, recreate)
    val folderApps = BoolPref(this, "pref_hideFolderApps", true, reloadGrid)
    /** Named tab strip across the top of the app drawer, one tab per drawer folder. */
    val drawerTabs = BoolPref(this, "pref_drawerTabs", false, recreate)

    val recentsActionScreenshot = BoolPref(this, "pref_recentsActionScreenshot", !isOnePlusStock)
    val recentsActionShare = BoolPref(this, "pref_recentsActionShare", isOnePlusStock)
    val recentsActionLens = BoolPref(this, "pref_recentsActionLens", true)
    val recentsActionClearAll = BoolPref(this, "pref_clearAllAsAction", false)
    val recentsActionLocked = BoolPref(this, "pref_lockedAsAction", false)
    val recentsTranslucentBackground = BoolPref(this, "pref_recentsTranslucentBackground", false, recreate)
    val recentsGridLayout = BoolPref(this, "pref_recentsGridLayout", false)
    val recentsTranslucentBackgroundAlpha = FloatPref(this, "pref_recentTranslucentBackgroundAlpha", .8f, recreate)

    // Motion tuning, as a percentage of the platform's own constants. 100 is the
    // stock value on every device, so an untouched preference is a no-op; the
    // gesture springs are read again at the start of each animation, and the
    // recents metrics are re-applied by RecentsView when they change.
    val gestureSpringStiffness = IntPref(this, "pref_gestureSpringStiffness", 100)
    val gestureSpringDamping = IntPref(this, "pref_gestureSpringDamping", 100)
    val recentsCardScale = IntPref(this, "pref_recentsCardScale", 100)
    val recentsPageSpacingScale = IntPref(this, "pref_recentsPageSpacingScale", 100)

    val hideVersionInfo = BoolPref(this, "pref_hideVersionInfo", false)
    val pseudonymVersion = StringPref(this, "pref_pseudonymVersion", "Bubble Tea")
    val enableGnc = BoolPref(this, "pref_enableGnc", isGestureNavContractCompatible, recreate)
    val hasOpenedSettings = BoolPref(this, "pref_hasOpenedSettings", false)

    val unbolthomeMajorVersion = IntPref(this, 
        "pref_unbolthomeMajorVersion",
        context.getApkVersionComparison().first[0],
    )

    val forceIconMonochrome = BoolPref(this, "pref_forceIconMonochrome", false)

    override fun close() {
        // Nothing to release yet.
    }

    private fun normalizeVibrationFeedbackLevel() {
        val storedLevel = vibrationFeedbackLevel.get()
        val normalizedLevel = storedLevel.toFeedbackLevel().ordinal
        if (storedLevel != normalizedLevel) {
            vibrationFeedbackLevel.set(normalizedLevel)
        }
        MSDLPlayer.SYSTEM_FEEDBACK_LEVEL = FeedbackLevel.entries[normalizedLevel]
    }

    init {
        sp.registerOnSharedPreferenceChangeListener(this)
        migratePrefs(CURRENT_VERSION) { oldVersion ->
            if (oldVersion < 2) {
                val gridState = DeviceGridState(context).toProtoMessage()
                if (gridState.hotseatCount != -1) {
                    val colsAndRows = gridState.gridSize.split(",")
                    workspaceColumns.set(colsAndRows[0].toInt())
                    workspaceRows.set(colsAndRows[1].toInt())
                    hotseatColumns.set(gridState.hotseatCount)
                }
            }
            if (oldVersion in 0..2) {
                // 0.15 and earlier labelled these values as px. They are dp now.
                val density = context.resources.displayMetrics.density.coerceAtLeast(0.1f)
                listOf(
                    hotseatBGHorizontalInsetLeft,
                    hotseatBGHorizontalInsetRight,
                    hotseatBGVerticalInsetTop,
                    hotseatBGVerticalInsetBottom,
                ).forEach { pref ->
                    pref.set((pref.get() / density).roundToInt())
                }
            }
        }
        normalizeVibrationFeedbackLevel()
    }

    companion object {
        private const val CURRENT_VERSION = 3

        @JvmField
        val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getPreferenceManager)

        @JvmStatic
        fun getInstance(context: Context) = INSTANCE.get(context)!!
    }
}

private fun Int.toFeedbackLevel() = FeedbackLevel.entries.getOrNull(this) ?: FeedbackLevel.DEFAULT

@Composable
fun preferenceManager() = PreferenceManager.getInstance(LocalContext.current)

/**
 * Grid layout configuration for a device's workspace.
 *
 * @param hotseatColumns The amount of column the dock can contain
 * @param workspaceColumns The amount of column the home screen can contain
 * @param workspaceRows The amount of row the home screen can contain
 * @param hotseatColumnsUnfolded The amount of column the dock can contain when unfolded (foldables only)
 */
data class LayoutConfig(
    /**
     * Hotseat columns refer to the amount of column the dock can contain.
     * For foldables, this is the folded (closed) state.
     */
    val hotseatColumns: Int,

    /**
     * Workspace columns refer to the amount of column the home screen can contain.
     */
    val workspaceColumns: Int,

    /**
     * Workspace rows refer to the amount of row the home screen can contain.
     */
    val workspaceRows: Int,

    /**
     * Hotseat columns when the foldable is in unfolded (opened) state.
     * For non-foldable devices, this must be equals to [hotseatColumns].
     */
    val hotseatColumnsUnfolded: Int = hotseatColumns,
)
