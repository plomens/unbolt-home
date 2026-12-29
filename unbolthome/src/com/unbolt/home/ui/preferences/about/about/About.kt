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

package com.unbolt.home.ui.preferences.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.ui.preferences.LocalIsExpandedScreen
import com.unbolt.home.ui.preferences.components.NavigationActionPreference
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroupHeading
import com.unbolt.home.ui.preferences.components.layout.PreferenceGroupItem
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayoutLazyColumn
import com.unbolt.home.ui.preferences.components.layout.preferenceGroupItems
import com.unbolt.home.ui.preferences.navigation.AboutLicenses
import com.unbolt.home.launcher.BuildConfig
import com.unbolt.home.launcher.R
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun About(
    modifier: Modifier = Modifier,
    viewModel: AboutViewModel = viewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val sheetState = rememberModalBottomSheetState(true)
    var openBottomSheet by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val prefs: PreferenceManager = PreferenceManager.getInstance(context)

    if (openBottomSheet) {
        val updateState = uiState.updateState
        if (updateState is UpdateState.Available) {
            ChangesDialog(
                changelogState = updateState.changelogState,
                onDismiss = {
                    scope.launch {
                        sheetState.hide()
                    }.invokeOnCompletion {
                        openBottomSheet = false
                    }
                },
                onDownload = {
                    viewModel.downloadUpdate()
                },
                sheetState = sheetState,
            )
        }
    }

    PreferenceLayoutLazyColumn(
        label = stringResource(id = R.string.about_label),
        subtitle = stringResource(id = R.string.subtitle_about),
        modifier = modifier,
        backArrowVisible = !LocalIsExpandedScreen.current,
    ) {
        item {
            Spacer(Modifier.padding(top = 8.dp))
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_home_comp),
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape),
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(12.dp))
        }
        item {
            Text(
                text = stringResource(id = R.string.unbolt_app_label),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = if (prefs.hideVersionInfo.get()) {
                        prefs.pseudonymVersion.get() + " (pseudonym)"
                    } else {
                        BuildConfig.VERSION_DISPLAY_NAME
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier,
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
        // Update lifecycle (checking, downloading, downloaded, failed, disabled,
        // major-version warning). Without this the download finishes with no way
        // to install, which looked like a dead control.
        item {
            UpdateSection(
                updateState = uiState.updateState,
                onViewChanges = { openBottomSheet = true },
                onInstall = { viewModel.installUpdate(it) },
                onForceInstall = { viewModel.installUpdate(it, forceInstall = true) },
                onDismissMajorUpdate = { viewModel.resetToDownloaded(it) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            Spacer(modifier = Modifier.requiredHeight(16.dp))
        }
        if (uiState.topLinks.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                ) {
                    uiState.topLinks.forEach { link ->
                        UnboltHomeLink(
                            iconResId = link.iconResId,
                            label = stringResource(id = link.labelResId),
                            modifier = Modifier.weight(weight = 1f),
                            url = link.url,
                        )
                    }
                }
            }
        }
        if (uiState.coreTeam.isNotEmpty()) {
            preferenceGroupItems(
                items = uiState.coreTeam,
                isFirstChild = false,
                heading = { stringResource(id = R.string.product) },
                key = { _, it -> it.name },
            ) { _, it ->
                ContributorRow(
                    member = it,
                )
            }
        }
        if (uiState.supportAndPr.isNotEmpty()) {
            preferenceGroupItems(
                items = uiState.supportAndPr,
                isFirstChild = false,
                heading = { stringResource(id = R.string.support_and_pr) },
                key = { _, it -> it.name },
            ) { _, it ->
                ContributorRow(
                    member = it,
                )
            }
        }
        if (uiState.bottomLinks.isNotEmpty()) {
            preferenceGroupItems(
                items = uiState.bottomLinks,
                isFirstChild = false,
                heading = { stringResource(id = R.string.community) },
                key = { _, it -> it.labelResId },
            ) { _, it ->
                HorizontalUnboltHomeLink(
                    iconResId = it.iconResId,
                    label = stringResource(id = it.labelResId),
                    url = it.url,
                )
            }
        }
        item {
            PreferenceGroupHeading(
                stringResource(R.string.legal),
            )
        }
        item {
            PreferenceGroupItem(
                cutTop = false,
                cutBottom = true,
            ) {
                NavigationActionPreference(
                    label = stringResource(id = R.string.acknowledgements),
                    destination = AboutLicenses,
                )
            }
        }
    }
}

