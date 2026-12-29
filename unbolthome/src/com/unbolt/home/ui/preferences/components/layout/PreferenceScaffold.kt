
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

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import com.unbolt.home.ui.preferences.navigation.HomeScreen
import com.unbolt.home.ui.preferences.navigation.rootTabRoute
import com.unbolt.home.ui.preferences.LocalNavController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.unbolt.home.ui.preferences.LocalTutorialController

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferenceScaffold(
    label: String,
    isExpandedScreen: Boolean,
    modifier: Modifier = Modifier,
    backArrowVisible: Boolean = true,
    brandTitle: Boolean = false,
    brandPill: Boolean = false,
    flat: Boolean = true,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = { BottomSpacer() },
    content: @Composable (PaddingValues) -> Unit,
) {
    // Tab pages are destinations you click through with the dock; they must not
    // offer a Back arrow. HomeScreen is not one of the dock's pages (the dock's
    // "Home" is the dashboard), so it keeps its arrow unless a tablet shows it
    // as a permanent second pane.
    val navController = LocalNavController.current
    val currentEntry by navController.currentBackStackEntryAsState()
    val rootTab = currentEntry?.destination?.rootTabRoute()
    val isTabRoot = rootTab != null &&
        (rootTab != HomeScreen || isExpandedScreen)
    val showBackArrow = backArrowVisible && !isTabRoot
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val tutorialController = LocalTutorialController.current
    val snackbarHostState = remember { SnackbarHostState() }
    CompositionLocalProvider(LocalSnackbarHostState provides snackbarHostState) {
        Scaffold(
            containerColor = Color.Transparent,
            modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                TopBar(
                    backArrowVisible = showBackArrow,
                    label = label,
                    isExpandedScreen = isExpandedScreen,
                    brandTitle = brandTitle,
                    brandPill = brandPill,
                    flat = flat,
                    subtitle = subtitle,
                    actions = actions,
                    onHelpClick = tutorialController?.let { controller -> { controller.show() } },
                    scrollBehavior = scrollBehavior,
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = bottomBar,
        ) {
            // One counter per page: every card takes the next colour in the ramp.
            val ramp = remember { intArrayOf(0) }
            CompositionLocalProvider(LocalGroupRamp provides ramp) {
                content(it)
            }
        }
    }
}
