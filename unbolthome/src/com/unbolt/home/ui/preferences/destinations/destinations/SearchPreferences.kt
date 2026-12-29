// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.destinations

import androidx.annotation.Keep
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.LocalNavController
import com.unbolt.home.ui.preferences.components.controls.ClickablePreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroup
import com.unbolt.home.ui.preferences.components.layout.TwoTabPreferenceLayout
import com.unbolt.home.ui.preferences.components.search.DockSearchPreference
import com.unbolt.home.ui.preferences.components.search.DrawerSearchPreference
import com.unbolt.home.ui.preferences.navigation.Search
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import com.google.android.msdl.data.model.MSDLToken

@Keep // This is refed by a Kotlin serializer, we must keep it's fully qualified name.
enum class SearchRoute {
    DOCK_SEARCH,
    DRAWER_SEARCH,
}

@Composable
fun SearchBarPreference(
    id: SearchRoute,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(LocalContext.current)
    val navController = LocalNavController.current
    val preference = remember {
        movableContentOf {
            ClickablePreference(
                label = stringResource(R.string.search_bar_settings),
                modifier = modifier,
                hapticToken = null,
            ) {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_HIGH_EMPHASIS)
                navController.navigate(route = Search(id))
            }
        }
    }

    if (showLabel) {
        PreferenceGroup(
            heading = stringResource(id = R.string.search_bar_label),
        ) {
            preference()
        }
    } else {
        preference()
    }
}

@Composable
fun SearchPreferences(
    modifier: Modifier = Modifier,
    currentTab: SearchRoute = SearchRoute.DOCK_SEARCH,
) {
    TwoTabPreferenceLayout(
        label = stringResource(id = R.string.search_bar_label),
        subtitle = stringResource(id = R.string.subtitle_search),
        backArrowVisible = !LocalIsExpandedScreen.current,
        defaultPage = currentTab.ordinal,
        firstPageLabel = stringResource(id = R.string.dock_label),
        firstPageContent = {
            DockSearchPreference()
        },
        secondPageLabel = stringResource(id = R.string.app_drawer_label),
        secondPageContent = {
            Spacer(Modifier.height(8.dp))
            DrawerSearchPreference()
        },
        modifier = modifier,
    )
}
