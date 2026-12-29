/*
 * Copyright (C) 2024 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.launcher.dagger;

import android.content.Context;

import androidx.annotation.Nullable;

import com.unbolt.home.launcher.InvariantDeviceProfile;
import com.unbolt.home.launcher.LauncherAppState;
import com.unbolt.home.launcher.LauncherPrefs;
import com.unbolt.home.launcher.RemoveAnimationSettingsTracker;
import com.unbolt.home.launcher.backuprestore.LauncherRestoreEventLogger;
import com.unbolt.home.launcher.compose.core.widgetpicker.WidgetPickerComposeWrapper;
import com.unbolt.home.launcher.folder.FolderNameSuggestionLoader;
import com.unbolt.home.launcher.graphics.GridCustomizationsProxy;
import com.unbolt.home.launcher.graphics.ThemeManager;
import com.unbolt.home.launcher.icons.LauncherIcons.IconPool;
import com.unbolt.home.launcher.logging.DumpManager;
import com.unbolt.home.launcher.logging.StatsLogManager;
import com.unbolt.home.launcher.model.ItemInstallQueue;
import com.unbolt.home.launcher.model.LoaderCursor.LoaderCursorFactory;
import com.unbolt.home.launcher.pm.InstallSessionHelper;
import com.unbolt.home.launcher.pm.UserCache;
import com.unbolt.home.launcher.util.ApiWrapper;
import com.unbolt.home.launcher.util.DaggerSingletonTracker;
import com.unbolt.home.launcher.util.DisplayController;
import com.unbolt.home.launcher.util.DynamicResource;
import com.unbolt.home.launcher.util.InstantAppResolver;
import com.unbolt.home.launcher.util.LockedUserState;
import com.unbolt.home.launcher.util.MSDLPlayerWrapper;
import com.unbolt.home.launcher.util.PackageManagerHelper;
import com.unbolt.home.launcher.util.PluginManagerWrapper;
import com.unbolt.home.launcher.util.ScreenOnTracker;
import com.unbolt.home.launcher.util.SettingsCache;
import com.unbolt.home.launcher.util.VibratorWrapper;
import com.unbolt.home.launcher.util.WallpaperColorHints;
import com.unbolt.home.launcher.util.window.RefreshRateTracker;
import com.unbolt.home.launcher.util.window.WindowManagerProxy;
import com.unbolt.home.launcher.widget.LauncherWidgetHolder.WidgetHolderFactory;
import com.unbolt.home.launcher.widget.custom.CustomWidgetManager;
import com.unbolt.home.launcher.widget.util.WidgetSizeHandler;

import javax.inject.Named;

import com.unbolt.home.DeviceProfileOverrides;
import com.unbolt.home.HeadlessWidgetsManager;
import com.unbolt.home.UnboltHomeActivityCachingLogic;
import com.unbolt.home.NotificationManager;
import com.unbolt.home.data.folder.service.FolderService;
import com.unbolt.home.data.iconoverride.IconOverrideRepository;
import com.unbolt.home.data.wallpaper.service.WallpaperService;
import com.unbolt.home.font.FontCache;
import com.unbolt.home.font.FontManager;
import com.unbolt.home.font.googlefonts.GoogleFontsListing;
import com.unbolt.home.icons.iconpack.IconPackProvider;
import com.unbolt.home.icons.shape.IconShapeManager;
import com.unbolt.home.preferences.PreferenceManager;
import com.unbolt.home.predictions.UnboltHomePredictionManager;
import com.unbolt.home.preferences2.PreferenceManager2;
import com.unbolt.home.smartspace.provider.SmartspaceProvider;
import com.unbolt.home.theme.ThemeProvider;
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreferenceModelList;
import com.unbolt.home.ui.preferences.data.liveinfo.LiveInformationManager;
import com.unbolt.home.util.UnboltHomeWindowManagerProxy;
import dagger.BindsInstance;

/**
 * Launcher base component for Dagger injection.
 *
 * This class is not actually annotated as a Dagger component, since it is not used directly as one.
 * Doing so generates unnecessary code bloat.
 *
 * See {@link LauncherAppComponent} for the one actually used by AOSP.
 */
public interface LauncherBaseAppComponent {
    DaggerSingletonTracker getDaggerSingletonTracker();
    ApiWrapper getApiWrapper();
    CustomWidgetManager getCustomWidgetManager();
    DynamicResource getDynamicResource();
    InstallSessionHelper getInstallSessionHelper();
    ItemInstallQueue getItemInstallQueue();
    RefreshRateTracker getRefreshRateTracker();
    ScreenOnTracker getScreenOnTracker();
    SettingsCache getSettingsCache();
    PackageManagerHelper getPackageManagerHelper();
    PluginManagerWrapper getPluginManagerWrapper();
    VibratorWrapper getVibratorWrapper();
    MSDLPlayerWrapper getMSDLPlayerWrapper();
    WindowManagerProxy getWmProxy();
    LauncherPrefs getLauncherPrefs();
    ThemeManager getThemeManager();
    UserCache getUserCache();
    DisplayController getDisplayController();
    WallpaperColorHints getWallpaperColorHints();
    LockedUserState getLockedUserState();
    InvariantDeviceProfile getIDP();
    IconPool getIconPool();
    RemoveAnimationSettingsTracker getRemoveAnimationSettingsTracker();
    LauncherAppState getLauncherAppState();

    LauncherRestoreEventLogger getLauncherRestoreEventLogger();
    GridCustomizationsProxy getGridCustomizationsProxy();
    FolderNameSuggestionLoader getFolderNameSuggestionLoader();
    LoaderCursorFactory getLoaderCursorFactory();
    WidgetHolderFactory getWidgetHolderFactory();
    RefreshRateTracker getFrameRateProvider();
    InstantAppResolver getInstantAppResolver();
    DumpManager getDumpManager();
    StatsLogManager.StatsLogManagerFactory getStatsLogManagerFactory();
    ActivityContextComponent.Builder getActivityContextComponentBuilder();
    WidgetPickerComposeWrapper getWidgetPickerComposeWrapper();
    WidgetSizeHandler getWidgetSizeHandler();


    // UnboltHome-specific
    
    UnboltHomeWindowManagerProxy getLWMP();
    DeviceProfileOverrides getDPO();
    ThemeProvider getThemeProvider();
    SmartspaceProvider getSmartspaceProvider();
    HeadlessWidgetsManager getHeadlessWidgetsManager();
    NotificationManager getNotificationManager();
    ColorPreferenceModelList getColorPreferenceModelList();
    LiveInformationManager getLiveInformationManager();
    UnboltHomePredictionManager getUnboltHomePredictionManager();
    PreferenceManager2 getPreferenceManager2();
    PreferenceManager getPreferenceManager();
    FontCache getFontCache();
    FontManager getFontManager();
    IconShapeManager getIconShapeManager();
    IconPackProvider getIconPackProvider();
    GoogleFontsListing getGoogleFontsListing();
    WallpaperService getWallpaperService();
    IconOverrideRepository getIconOverrideRepository();

    UnboltHomeActivityCachingLogic getUnboltHomeActivityCachingLogic();
    FolderService getFolderService();

    /** Builder for LauncherBaseAppComponent. */
    interface Builder {
        @BindsInstance Builder appContext(@ApplicationContext Context context);
        @BindsInstance Builder iconsDbName(@Nullable @Named("ICONS_DB") String dbFileName);
        @BindsInstance Builder setSafeModeEnabled(@Named("SAFE_MODE") boolean safeModeEnabled);
        LauncherBaseAppComponent build();
    }
}
