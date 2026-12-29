// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.navigation

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navDeepLink
import androidx.navigation.toRoute
import com.unbolt.home.backup.ui.CreateBackupScreen
import com.unbolt.home.backup.ui.restoreBackupGraph
import com.unbolt.home.backup.ui.restoreNovaBackupGraph
import com.unbolt.home.preferences.BasePreferenceManager
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.ui.preferences.LocalShowRootDock
import com.unbolt.home.ui.preferences.components.layout.UnboltDashboardDock
import com.unbolt.home.ui.preferences.components.layout.UnboltRootTab
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.about.About
import com.unbolt.home.ui.preferences.about.acknowledgements.Acknowledgements
import com.unbolt.home.ui.preferences.components.colorpreference.ColorPreferenceModelList
import com.unbolt.home.ui.preferences.components.colorpreference.ColorSelection
import com.unbolt.home.ui.preferences.components.search.SearchProviderId
import com.unbolt.home.ui.preferences.components.search.SearchProviderPreferenceScreen
import com.unbolt.home.ui.preferences.destinations.AdvancedPreferences
import com.unbolt.home.ui.preferences.destinations.CreditsScreen
import com.unbolt.home.ui.preferences.destinations.AppearanceScreen
import com.unbolt.home.ui.preferences.destinations.CommunityScreen
import com.unbolt.home.ui.preferences.destinations.SavedScreen
import com.unbolt.home.ui.preferences.destinations.AppDrawerFoldersPreference
import com.unbolt.home.ui.preferences.destinations.AppDrawerPreferences
import com.unbolt.home.ui.preferences.destinations.BackupAndRestorePreference
import com.unbolt.home.ui.preferences.destinations.CustomIconShapePreference
import com.unbolt.home.ui.preferences.destinations.DebugMenuPreferences
import com.unbolt.home.ui.preferences.destinations.DismissedPredictionAppsPreferences
import com.unbolt.home.ui.preferences.destinations.DockPreferences
import com.unbolt.home.ui.preferences.destinations.ExperimentalFeaturesPreferences
import com.unbolt.home.ui.preferences.destinations.FeatureFlagsPreference
import com.unbolt.home.ui.preferences.destinations.FolderPreferences
import com.unbolt.home.ui.preferences.destinations.FontSelection
import com.unbolt.home.ui.preferences.destinations.GeneralPreferences
import com.unbolt.home.ui.preferences.destinations.GesturePreferences
import com.unbolt.home.ui.preferences.destinations.HiddenAppsPreferences
import com.unbolt.home.ui.preferences.destinations.HomeScreenGridPreferences
import com.unbolt.home.ui.preferences.destinations.HomeScreenPreferences
import com.unbolt.home.ui.preferences.destinations.IconPickerPreference
import com.unbolt.home.ui.preferences.destinations.LauncherPopupPreference
import com.unbolt.home.ui.preferences.destinations.PickAppForGesture
import com.unbolt.home.ui.preferences.destinations.PredictionsPreferences
import com.unbolt.home.ui.preferences.destinations.PreferencesDashboard
import com.unbolt.home.ui.preferences.destinations.QuickstepPreferences
import com.unbolt.home.ui.preferences.destinations.LockedAppsScreen
import com.unbolt.home.ui.preferences.destinations.SearchPreferences
import com.unbolt.home.ui.preferences.destinations.SettingsSearchScreen
import com.unbolt.home.ui.preferences.destinations.SearchProviderPreferences
import com.unbolt.home.ui.preferences.destinations.SelectAppsForDrawerFolder
import com.unbolt.home.ui.preferences.destinations.SelectIconPreference
import com.unbolt.home.ui.preferences.destinations.ShapePreference
import com.unbolt.home.ui.preferences.destinations.SmartspacePreferences
import com.unbolt.home.ui.preferences.destinations.WidgetPreferences
import com.unbolt.home.ui.preferences.destinations.icons.AdvancedIconPreferences
import com.unbolt.home.ui.preferences.destinations.icons.IconPackPreferences
import com.unbolt.home.ui.preferences.destinations.icons.ThemedIconsPreferences
import com.unbolt.home.launcher.util.ComponentKey
import soup.compose.material.motion.animation.materialSharedAxisXIn
import soup.compose.material.motion.animation.materialSharedAxisXOut
import soup.compose.material.motion.animation.rememberSlideDistance

inline fun <reified T> getDeepLink(route: T) where T : PreferenceRoute, T : PreferenceDeepLink = listOf(navDeepLink<T>(basePath = route.deepLink))

@Composable
fun PreferenceNavigation(
    navController: NavHostController,
    startDestination: PreferenceRoute,
    intent: Intent? = null,
) {
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val slideDistance = rememberSlideDistance()

    LaunchedEffect(intent) {
        intent?.let { navController.handleDeepLink(it) }
    }

    // Motion gating: with the "reduced" motion profile (or animations disabled)
    // every page change is an instant swap, exactly like the rest of the shell.
    val reducedMotion = UnboltTheme.reducedMotion
    // TODO: navigate to nav3: https://developer.android.com/guide/navigation/navigation-3
    Box(modifier = Modifier.fillMaxSize()) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // Reserve the floating dock's height for every settings page, including
        // drill-downs, so the last row can never sit underneath it.
        modifier = Modifier.padding(bottom = if (LocalShowRootDock.current) 92.dp else 0.dp),
        enterTransition = {
            when {
                reducedMotion -> EnterTransition.None
                initialState.destination.rootTabRoute() != null &&
                    targetState.destination.rootTabRoute() != null ->
                    fadeIn(tween(180)) +
                        scaleIn(tween(220, easing = FastOutSlowInEasing), initialScale = 0.985f)
                else -> materialSharedAxisXIn(!isRtl, slideDistance)
            }
        },
        exitTransition = {
            when {
                reducedMotion -> ExitTransition.None
                initialState.destination.rootTabRoute() != null &&
                    targetState.destination.rootTabRoute() != null ->
                    fadeOut(tween(120)) +
                        scaleOut(tween(160, easing = FastOutSlowInEasing), targetScale = 1.006f)
                else -> materialSharedAxisXOut(!isRtl, slideDistance)
            }
        },
        popEnterTransition = { if (reducedMotion) EnterTransition.None else materialSharedAxisXIn(isRtl, slideDistance) },
        popExitTransition = { if (reducedMotion) ExitTransition.None else materialSharedAxisXOut(isRtl, slideDistance) },
        predictivePopEnterTransition = { if (reducedMotion) EnterTransition.None else materialSharedAxisXIn(isRtl, slideDistance) },
        predictivePopExitTransition = { if (reducedMotion) ExitTransition.None else materialSharedAxisXOut(isRtl, slideDistance) },
    ) {
        composable<Root> {
            val isExpandedScreen = LocalIsExpandedScreen.current

            UnboltRootTab {
                PreferencesDashboard(
                    currentRoute = Root,
                    onNavigate = { route ->
                        // Dashboard cards are tabs, not drill-downs: switch in
                        // place so the bottom dock keeps working and no Back
                        // arrow is needed to get home.
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }

            LaunchedEffect(isExpandedScreen) {
                if (isExpandedScreen) {
                    navController.navigate(General) {
                        launchSingleTop = true
                        popUpTo(navController.graph.id)
                    }
                }
            }
        }
        composable<General>(
            deepLinks = getDeepLink(General),
        ) { UnboltRootTab { GeneralPreferences() } }
        composable<GeneralFontSelection> { backStackEntry ->
            val route: GeneralFontSelection = backStackEntry.toRoute()
            val pref = preferenceManager().prefsMap[route.prefKey]
                as? BasePreferenceManager.FontPref ?: return@composable
            FontSelection(pref)
        }
        composable<GeneralIconPack>(
            deepLinks = getDeepLink(GeneralIconPack),
        ) { IconPackPreferences() }
        composable<GeneralThemedIcons>(
            deepLinks = getDeepLink(GeneralThemedIcons),
        ) { ThemedIconsPreferences() }
        composable<GeneralAdvancedIcons>(
            deepLinks = getDeepLink(GeneralAdvancedIcons),
        ) { AdvancedIconPreferences() }
        composable<GeneralIconShape> { backStackEntry ->
            val route: GeneralIconShape = backStackEntry.toRoute()
            ShapePreference(currentTab = route.selectedId)
        }
        composable<GeneralCustomIconShapeCreator>(
            deepLinks = getDeepLink(GeneralCustomIconShapeCreator()),
        ) { backStackEntry ->
            val route: GeneralCustomIconShapeCreator = backStackEntry.toRoute()
            CustomIconShapePreference(currentTab = route.selectedId)
        }

        composable<HomeScreen>(
            deepLinks = getDeepLink(HomeScreen),
        ) { UnboltRootTab { HomeScreenPreferences() } }
        composable<HomeScreenGrid>(
            deepLinks = getDeepLink(HomeScreenGrid),
        ) { HomeScreenGridPreferences() }
        composable<HomeScreenPopupEditor>(
            deepLinks = getDeepLink(HomeScreenPopupEditor),
        ) { LauncherPopupPreference() }

        composable<Dock>(
            deepLinks = getDeepLink(Dock),
        ) { DockPreferences() }
        composable<DockSearchProvider>(
            deepLinks = getDeepLink(DockSearchProvider),
        ) { SearchProviderPreferences() }

        composable<Smartspace>(
            deepLinks = getDeepLink(Smartspace),
        ) { SmartspacePreferences(fromWidget = false) }
        composable<SmartspaceWidget> { SmartspacePreferences(fromWidget = true) }

        composable<AppDrawer>(
            deepLinks = getDeepLink(AppDrawer),
        ) { UnboltRootTab { AppDrawerPreferences() } }
        composable<Appearance>(
            deepLinks = getDeepLink(Appearance),
        ) { UnboltRootTab { AppearanceScreen() } }
        composable<Community>(
            deepLinks = getDeepLink(Community),
        ) { UnboltRootTab { CommunityScreen() } }
        composable<Saved>(
            deepLinks = getDeepLink(Saved),
        ) { UnboltRootTab { SavedScreen(onSaveCurrent = { navController.navigate(BackupAndRestore) }) } }
        composable<AppDrawerHiddenApps>(
            deepLinks = getDeepLink(AppDrawerHiddenApps),
        ) { HiddenAppsPreferences() }
        composable<AppDrawerAppListToFolder> { backStackEntry ->
            val args = backStackEntry.arguments!!
            val folderInfoId = args.getInt("id")
            SelectAppsForDrawerFolder(folderInfoId)
        }
        composable<AppDrawerFolder>(
            deepLinks = getDeepLink(AppDrawerFolder),
        ) { AppDrawerFoldersPreference() }

        composable<Search>(
            deepLinks = getDeepLink(Search()),
        ) { backStackEntry ->
            val route: Search = backStackEntry.toRoute()
            SearchPreferences(currentTab = route.selectedId)
        }
        composable<SearchProviderPreference>(
            deepLinks = getDeepLink(SearchProviderPreference(SearchProviderId.entries.first())),
        ) { backStackEntry ->
            val route: SearchProviderPreference = backStackEntry.toRoute()
            SearchProviderPreferenceScreen(route.id)
        }

        composable<Folders>(
            deepLinks = getDeepLink(Folders),
        ) { FolderPreferences() }

        composable<Gestures>(
            deepLinks = getDeepLink(Gestures),
        ) { UnboltRootTab { GesturePreferences() } }
        composable<GesturesPickApp> { PickAppForGesture() }

        composable<Quickstep>(
            deepLinks = getDeepLink(Quickstep),
        ) { QuickstepPreferences() }
        composable<BackupAndRestore>(
            deepLinks = getDeepLink(BackupAndRestore),
        ) { BackupAndRestorePreference() }
        composable<Widgets>(
            deepLinks = getDeepLink(Widgets),
        ) { WidgetPreferences() }

        composable<About>(
            deepLinks = getDeepLink(About),
        ) { About() }
        composable<Credits>(
            deepLinks = getDeepLink(Credits),
        ) { CreditsScreen() }

        composable<AboutLicenses>(
            deepLinks = getDeepLink(AboutLicenses),
        ) { Acknowledgements() }

        composable<LockedApps>(
            deepLinks = getDeepLink(LockedApps),
        ) { LockedAppsScreen() }

        composable<SettingsSearch>(
            deepLinks = getDeepLink(SettingsSearch),
        ) { SettingsSearchScreen() }

        composable<AdvancedSettings>(
            deepLinks = getDeepLink(AdvancedSettings),
        ) { UnboltRootTab { AdvancedPreferences() } }

        composable<DebugMenu> { DebugMenuPreferences() }
        composable<FeatureFlags> { FeatureFlagsPreference() }

        composable<SelectIcon> { backStackEntry ->
            val args: SelectIcon = backStackEntry.toRoute()
            val componentKey = args.componentKey
            // A stale key (app uninstalled, old deep link) must not crash the nav graph.
            val key = ComponentKey.fromString(componentKey) ?: return@composable
            SelectIconPreference(key)
        }
        composable<IconPicker> { backStackEntry ->
            val args: IconPicker = backStackEntry.toRoute()
            IconPickerPreference(packageName = args.packageName)
        }

        composable<ExperimentalFeatures>(
            deepLinks = getDeepLink(ExperimentalFeatures),
        ) { ExperimentalFeaturesPreferences() }
        composable<Predictions>(
            deepLinks = getDeepLink(Predictions),
        ) { PredictionsPreferences() }
        composable<DismissedPredictionApps> { DismissedPredictionAppsPreferences() }
        composable<ColorSelection> { backStackEntry ->
            val screen: ColorSelection = backStackEntry.toRoute()
            val modelList = ColorPreferenceModelList.INSTANCE.get(LocalContext.current)
            val model = modelList[screen.prefKey]
            ColorSelection(
                label = stringResource(id = model.labelRes),
                preference = model.prefObject,
                dynamicEntries = model.dynamicEntries,
            )
        }

        composable<CreateBackup>(
            deepLinks = getDeepLink(CreateBackup),
        ) { CreateBackupScreen(viewModel()) }

        restoreBackupGraph()
        restoreNovaBackupGraph()
    }

        val backStackEntry by navController.currentBackStackEntryAsState()
        // The dock stays available everywhere in settings, not just on tab
        // roots: on a sub-page we walk the stack to find which tab owns it, so
        // the right tab stays highlighted and switching needs no Back arrow.
        val dockEntries by navController.currentBackStack.collectAsState()
        val owningRoot = if (LocalShowRootDock.current) {
            dockEntries.asReversed().firstNotNullOfOrNull { it.destination.rootTabRoute() }
        } else {
            null
        }
        val actualRoot = if (LocalShowRootDock.current) {
            backStackEntry?.destination.rootTabRoute() ?: owningRoot
        } else {
            null
        }
        val selectedRoot = if (actualRoot is HomeScreen) Root else actualRoot
        AnimatedVisibility(
            visible = LocalShowRootDock.current,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(160)) + slideInVertically(tween(200)) { it / 3 },
            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)) + slideOutVertically(tween(160)) { it / 4 },
        ) {
            UnboltDashboardDock(
                currentRoute = selectedRoot ?: Root,
                onNavigate = { route ->
                    // Works from any depth: pops sub-pages back to the tab root
                    // and switches tabs in place. Home must NOT restore state:
                    // its saved stack still held More, so the Home tab opened
                    // More.
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = route !is Root
                        }
                        launchSingleTop = true
                        restoreState = route !is Root
                    }
                },
            )
        }
    }
}

fun NavDestination?.rootTabRoute(): PreferenceRootRoute? = when {
    this?.hasRoute<Root>() == true -> Root
    this?.hasRoute<HomeScreen>() == true -> HomeScreen
    this?.hasRoute<General>() == true -> General
    this?.hasRoute<AppDrawer>() == true -> AppDrawer
    this?.hasRoute<Appearance>() == true -> Appearance
    this?.hasRoute<Community>() == true -> Community
    this?.hasRoute<Saved>() == true -> Saved
    this?.hasRoute<Gestures>() == true -> Gestures
    this?.hasRoute<AdvancedSettings>() == true -> AdvancedSettings
    else -> null
}
