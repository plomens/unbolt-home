/*
 * Copyright 2021, Lawnchair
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

package com.unbolt.home.ui.preferences

import android.content.Intent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.Surface
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import androidx.window.layout.DisplayFeature
import com.unbolt.home.ui.glow.GlowSweepHost
import com.unbolt.home.ui.preferences.components.layout.UnboltTutorialSheet
import com.unbolt.home.ui.preferences.components.layout.rememberTutorialSteps
import com.unbolt.home.ui.preferences.destinations.PreferencesDashboard
import com.unbolt.home.ui.preferences.navigation.HomeScreen
import com.unbolt.home.ui.preferences.navigation.IconPicker
import com.unbolt.home.ui.preferences.navigation.PreferenceNavigation
import com.unbolt.home.ui.preferences.navigation.PreferenceRootRoute
import com.unbolt.home.ui.preferences.navigation.PreferenceRoute
import com.unbolt.home.ui.preferences.navigation.Root
import com.unbolt.home.ui.preferences.navigation.SelectIcon
import com.unbolt.home.ui.util.ProvideBottomSheetHandler
import com.unbolt.home.ui.theme.UnboltSettingsBackdrop
import com.unbolt.home.util.ProvideLifecycleState
import com.unbolt.home.launcher.R
import com.google.accompanist.adaptive.HorizontalTwoPaneStrategy
import com.google.accompanist.adaptive.TwoPane

// todo migrate away from implicit navcontroller
val LocalNavController = staticCompositionLocalOf<NavController> {
    error("CompositionLocal LocalNavController not present")
}

val LocalPreferenceInteractor = staticCompositionLocalOf<PreferenceInteractor> {
    error("CompositionLocal LocalPreferenceInteractor not present")
}

val LocalIsExpandedScreen = compositionLocalOf { false }

/**
 * Whether root settings screens show the floating tab dock. Two-pane layouts
 * use the dashboard cards for navigation instead, so the dock is suppressed.
 */
val LocalShowRootDock = compositionLocalOf { true }

/**
 * Lets any settings screen reopen the shared tutorial sheet from the persistent
 * "?" action in the top bar.
 */
class TutorialController(private val onShow: () -> Unit) {
    fun show() = onShow()
}

val LocalTutorialController = staticCompositionLocalOf<TutorialController?> { null }

val twoPaneBlacklist = setOf(
    IconPicker::class,
    SelectIcon::class,
)

@Composable
fun Preferences(
    windowSizeClass: WindowSizeClass,
    displayFeatures: List<DisplayFeature>,
    modifier: Modifier = Modifier,
    startDestination: PreferenceRoute? = null,
    intent: Intent? = null,
    interactor: PreferenceInteractor = viewModel<PreferenceViewModel>(),
) {
    val navController = rememberNavController()
    val isExpandedScreen = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded &&
        windowSizeClass.heightSizeClass in
        setOf(WindowHeightSizeClass.Expanded, WindowHeightSizeClass.Medium)

    val defaultStartingRoute = if (isExpandedScreen) HomeScreen else Root
    val startingRoute = startDestination ?: defaultStartingRoute

    val blacklistedRoute = startingRoute::class in twoPaneBlacklist
    val useTwoPane = !blacklistedRoute && isExpandedScreen

    var currentTopRoute by remember { mutableStateOf(defaultStartingRoute) }

    val context = LocalContext.current
    var tutorialVisible by rememberSaveable { mutableStateOf(false) }
    val firstRun = remember { TutorialLauncher.shouldShow(context) }
    LaunchedEffect(firstRun) {
        if (firstRun) tutorialVisible = true
    }
    val hideTutorial = {
        TutorialLauncher.markSeen(context)
        tutorialVisible = false
    }
    val tutorialSteps = rememberTutorialSteps()

    Providers {
        // One sweep clock for the whole settings screen, shared by every card.
        GlowSweepHost {
            CompositionLocalProvider(
                LocalTutorialController provides TutorialController { tutorialVisible = true },
            ) {
                Box(modifier = modifier.fillMaxSize()) {
                    UnboltSettingsBackdrop(Modifier.matchParentSize())
                    Surface(
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        CompositionLocalProvider(
                            LocalNavController provides navController,
                            LocalPreferenceInteractor provides interactor,
                            LocalIsExpandedScreen provides isExpandedScreen,
                        ) {
                            PreferenceScreen(
                                currentTopRoute = currentTopRoute,
                                onRouteChange = {
                                    currentTopRoute = it
                                },
                                useTwoPane = useTwoPane,
                                displayFeatures = displayFeatures,
                                isExpandedScreen = isExpandedScreen,
                                navController = navController,
                            ) {
                                PreferenceNavigation(
                                    navController = navController,
                                    startDestination = startingRoute,
                                    intent = intent,
                                )
                            }
                        }
                    }
                }
                if (tutorialVisible) {
                    UnboltTutorialSheet(
                        steps = tutorialSteps,
                        onSkip = hideTutorial,
                        onComplete = hideTutorial,
                        onDismiss = hideTutorial,
                    )
                }
            }
        }
    }
}

@Composable
private fun PreferenceScreen(
    currentTopRoute: PreferenceRootRoute,
    onRouteChange: (PreferenceRootRoute) -> Unit,
    useTwoPane: Boolean,
    displayFeatures: List<DisplayFeature>,
    isExpandedScreen: Boolean,
    navController: NavHostController,
    navHost: @Composable () -> Unit,
) {
    val moveableNavHost = remember { movableContentOf { navHost() } }
    when {
        useTwoPane -> {
            CompositionLocalProvider(LocalShowRootDock provides false) {
                TwoPane(
                first = {
                    PreferencesDashboard(
                        currentRoute = currentTopRoute,
                        onNavigate = {
                            navController.navigate(it) {
                                launchSingleTop = true
                                popUpTo(navController.graph.id)
                            }
                            onRouteChange(it)
                        },
                    )
                },
                second = {
                    moveableNavHost()
                },
                    strategy = HorizontalTwoPaneStrategy(splitOffset = 420.dp),
                    displayFeatures = displayFeatures,
                )
            }
        }

        isExpandedScreen -> {
            Surface(
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier.requiredWidth(640.dp),
                ) {
                    moveableNavHost()
                }
            }
        }

        else -> {
            moveableNavHost()
        }
    }
}

@Composable
private fun Providers(
    content: @Composable () -> Unit,
) {
    ProvideLifecycleState {
        ProvideBottomSheetHandler {
            content()
        }
    }
}
