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

package com.unbolt.home.ui.preferences.destinations

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.getSystemService
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.preferences.observeAsState
import com.unbolt.home.preferences.preferenceManager
import com.unbolt.home.preferences2.asState
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.OverflowMenuGrouped
import com.unbolt.home.ui.preferences.components.layout.ClickableIcon
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.PreferenceTemplate
import com.unbolt.home.ui.preferences.components.layout.ProvideDescriptionTextStyle
import androidx.compose.foundation.layout.Arrangement
import com.unbolt.home.ui.preferences.components.layout.UnboltGridCard
import com.unbolt.home.ui.preferences.components.layout.UnboltHelpLine
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.preferences.data.liveinfo.SyncLiveInformation
import com.unbolt.home.ui.preferences.isAdvancedSettingsMode
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.LaunchedEffect
import com.unbolt.home.ui.preferences.navigation.About
import com.unbolt.home.ui.preferences.navigation.AdvancedSettings
import com.unbolt.home.ui.preferences.navigation.AppDrawer
import com.unbolt.home.ui.preferences.navigation.DebugMenu
import com.unbolt.home.ui.preferences.navigation.ExperimentalFeatures
import com.unbolt.home.ui.preferences.navigation.General
import com.unbolt.home.ui.preferences.navigation.Gestures
import com.unbolt.home.ui.preferences.navigation.HomeScreen
import com.unbolt.home.ui.preferences.navigation.PreferenceRootRoute
import com.unbolt.home.ui.preferences.navigation.Quickstep
import com.unbolt.home.ui.preferences.navigation.BackupAndRestore
import com.unbolt.home.ui.preferences.navigation.Smartspace
import com.unbolt.home.ui.preferences.navigation.Dock
import com.unbolt.home.ui.preferences.navigation.Folders
import com.unbolt.home.ui.preferences.navigation.SettingsSearch
import com.unbolt.home.ui.theme.UnboltTheme
import com.unbolt.home.ui.util.addIf
import com.unbolt.home.util.isDefaultLauncher
import com.unbolt.home.util.restartLauncher
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.util.MSDLPlayerWrapper
import java.io.File
import com.google.android.msdl.data.model.MSDLToken

@Composable
fun PreferencesDashboard(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    SyncLiveInformation()
    val prefs2 = preferenceManager2()
    val advancedMode by prefs2.settingsAdvancedMode.asState()
    val deckLayout by prefs2.deckLayout.asState()
    val context = LocalContext.current
    val colors = UnboltTheme.colors()

    PreferenceLayout(
        label = "",
        subtitle = "",
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        backArrowVisible = false,
        brandTitle = true,
        brandPill = true,
        flat = true,
        actions = {
            // Family header order (Hub): wordmark · root pill · help · theme.
            // Search lives in the content area; the overflow lives at the end of
            // the list.
            ThemeChip()
        },
    ) {
        // Always the full set: the grouping is what makes it easy, not a
        // reduced mode. One write keeps every other screen in step.
        LaunchedEffect(advancedMode) {
            if (!advancedMode) {
                try { prefs2.settingsAdvancedMode.set(true) } catch (e: Throwable) {}
            }
        }

        var sectionFilter by rememberSaveable { mutableStateOf("all") }

        // PolyQon's top half: kicker, ruled headline, purpose line, search. The
        // accent wash is the column's own background, so it hugs the content
        // instead of adding an empty block above it.
        // PolyQon's top half: kicker, ruled headline, purpose line, search.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
        ) {
            UnboltSectionLabel(text = "WELCOME", accent = true)
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.height(IntrinsicSize.Min)) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(colors.blue),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "MAKE YOUR HOME YOURS.",
                    style = UnboltTheme.type.display.copy(fontSize = 22.sp, lineHeight = 26.sp),
                    color = colors.text,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "One module per part of your home screen. Open it, change it, undo any time.",
                style = UnboltTheme.type.body,
                color = colors.dim,
            )
            Spacer(Modifier.height(8.dp))
            Surface(
                onClick = { onNavigate(SettingsSearch) },
                shape = UnboltTheme.shapes.input,
                color = colors.surface2,
                border = BorderStroke(1.dp, colors.blue.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = colors.blue,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Search every setting — e.g. grid, dock, icons",
                        style = UnboltTheme.type.small,
                        color = colors.dim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "All", "make" to "Make up", "life" to "Life up").forEach { (key, label) ->
                    val on = sectionFilter == key
                    Surface(
                        onClick = { sectionFilter = key },
                        shape = UnboltTheme.shapes.input,
                        color = if (on) colors.blue.copy(alpha = 0.22f) else colors.surface2,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = label,
                            style = UnboltTheme.type.small,
                            color = if (on) colors.text else colors.dim,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 6.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))
        }

        // One continuous ramp down the page, the PolyQon gesture.
        val ramp = listOf(colors.blue, colors.purple, colors.cyan, colors.green, colors.gold)
        // One colour per ROW, not per card: both tiles in a row share it and the
        // ramp walks down the page — blue, purple, cyan, green, gold. Cleaner than
        // every tile having its own hue.
        fun accentAt(index: Int, total: Int): Color = ramp[(index / 2) % ramp.size]
        val totalCards = if (advancedMode) 12 else 11

        if (sectionFilter != "life") {
            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                UnboltSectionLabel(text = "MAKE UP · 6 MODULES")
                Spacer(Modifier.height(8.dp))
            }
            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnboltGridCard(
                        label = stringResource(R.string.dashboard_home_label),
                        description = "Grid, dock, wallpaper",
                        icon = R.drawable.ic_home_screen,
                        onClick = { onNavigate(HomeScreen) },
                        accent = accentAt(0, totalCards),
                        selected = currentRoute is HomeScreen,
                        staggerIndex = 0,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    UnboltGridCard(
                        label = stringResource(R.string.dashboard_style_label),
                        description = "Theme and icons",
                        icon = R.drawable.ic_general,
                        onClick = { onNavigate(General) },
                        accent = accentAt(1, totalCards),
                        selected = currentRoute is General,
                        staggerIndex = 1,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnboltGridCard(
                        label = "Dock",
                        description = "Icons and search bar",
                        icon = R.drawable.ic_dock,
                        onClick = { onNavigate(Dock) },
                        accent = accentAt(2, totalCards),
                        selected = currentRoute is Dock,
                        staggerIndex = 2,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    UnboltGridCard(
                        label = "Folders",
                        description = "Look and layout",
                        icon = R.drawable.ic_folder,
                        onClick = { onNavigate(Folders) },
                        accent = accentAt(3, totalCards),
                        selected = currentRoute is Folders,
                        staggerIndex = 3,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnboltGridCard(
                        label = "Apps",
                        description = "Drawer and hidden apps",
                        icon = R.drawable.ic_apps,
                        onClick = { onNavigate(AppDrawer) },
                        accent = accentAt(4, totalCards),
                        selected = currentRoute is AppDrawer,
                        enabled = !deckLayout,
                        staggerIndex = 4,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    UnboltGridCard(
                        label = "Info strip",
                        description = "Above the dock",
                        icon = R.drawable.info_24px,
                        onClick = { onNavigate(Smartspace) },
                        accent = accentAt(5, totalCards),
                        selected = currentRoute is Smartspace,
                        staggerIndex = 5,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (sectionFilter != "make") {
            Spacer(Modifier.height(6.dp))
            Column(modifier = Modifier.padding(horizontal = 8.dp)) {
                UnboltSectionLabel(text = "LIFE UP · 6 MODULES")
                Spacer(Modifier.height(8.dp))
            }
            Column(
                modifier = Modifier.padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnboltGridCard(
                        label = stringResource(R.string.dashboard_gestures_label),
                        description = "Swipes and shortcuts",
                        icon = R.drawable.ic_gestures,
                        onClick = { onNavigate(Gestures) },
                        accent = accentAt(6, totalCards),
                        selected = currentRoute is Gestures,
                        staggerIndex = 0,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    UnboltGridCard(
                        label = "Animations",
                        description = "Home, app, transitions",
                        icon = R.drawable.ic_animations,
                        onClick = { onNavigate(Quickstep) },
                        accent = accentAt(7, totalCards),
                        selected = currentRoute is Quickstep,
                        staggerIndex = 1,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UnboltGridCard(
                        label = "Backup",
                        description = "Save and restore",
                        icon = R.drawable.backup_restore,
                        onClick = { onNavigate(BackupAndRestore) },
                        accent = accentAt(8, totalCards),
                        selected = currentRoute is BackupAndRestore,
                        staggerIndex = 2,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                    UnboltGridCard(
                        label = "About",
                        description = "Version and credits",
                        icon = R.drawable.ic_about,
                        onClick = { onNavigate(About) },
                        accent = accentAt(9, totalCards),
                        selected = currentRoute is About,
                        staggerIndex = 3,
                        titleMaxLines = 2,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (advancedMode) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UnboltGridCard(
                            label = stringResource(R.string.dashboard_more_label),
                            description = "Help, credits, reply",
                            icon = R.drawable.ic_dock_more,
                            onClick = { onNavigate(AdvancedSettings) },
                            accent = accentAt(10, totalCards),
                            selected = currentRoute is AdvancedSettings,
                            staggerIndex = 4,
                            titleMaxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                        UnboltGridCard(
                            label = "Experimental",
                            description = "Flags and experiments",
                            icon = R.drawable.ic_setting,
                            onClick = { onNavigate(ExperimentalFeatures) },
                            accent = accentAt(11, totalCards),
                            selected = currentRoute is ExperimentalFeatures,
                            staggerIndex = 5,
                            titleMaxLines = 2,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else if (deckLayout) {
                    UnboltHelpLine(
                        text = stringResource(R.string.dashboard_deck_locked),
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
                // Published alongside PolyQon: one card in the last row of the
                // list, so it reads as the final card of the page rather than an
                // orphan under its own heading.
                Spacer(Modifier.height(8.dp))
                UnboltGridCard(
                    label = "PolyQon",
                    description = "Themes, status bar and boot animation",
                    icon = R.drawable.ic_polyqon,
                    onClick = {
                        val intent = context.packageManager.getLaunchIntentForPackage("com.polyqon.app")
                        if (intent != null) {
                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    },
                    accent = accentAt(12, totalCards),
                    selected = false,
                    staggerIndex = 12,
                    titleMaxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
fun RowScope.PreferencesOverflowMenu(
    currentRoute: PreferenceRootRoute,
    onNavigate: (PreferenceRootRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    val enableDebug by preferenceManager().enableDebugMenu.observeAsState()
    val colors = UnboltTheme.colors()
    val highlightColor = colors.surface3
    val highlightShape = UnboltTheme.shapes.input
    var showRestartDialog by remember { mutableStateOf(false) }

    if (enableDebug) {
        ClickableIcon(
            imageVector = Icons.Rounded.Build,
            onClick = { onNavigate(DebugMenu) },
            contentDescription = stringResource(R.string.developer_label),
            tint = colors.dim,
            modifier = Modifier.addIf(currentRoute == DebugMenu) {
                Modifier
                    .clip(highlightShape)
                    .background(highlightColor)
            },
        )
    }
    val context = LocalContext.current

    // PolyQon's header: a light/dark toggle next to the help button, no root
    // status chip. Tapping it flips the launcher's own theme choice and the
    // whole shell repaints.
    val themePref = com.unbolt.home.preferences.preferenceManager().launcherTheme
    val themeChoice by themePref.observeAsState()
    val dark = themeChoice != com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT
    ClickableIcon(
        painter = painterResource(R.drawable.ic_theme_dark),
        onClick = {
            val next = if (dark) com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT
                       else com.unbolt.home.ui.preferences.components.ThemeChoice.DARK
            themePref.set(next)
        },
        contentDescription = if (dark) "Switch to light mode" else "Switch to dark mode",
        tint = colors.dim,
    )

    OverflowMenuGrouped(
        modifier = modifier.addIf(
            listOf(ExperimentalFeatures).any {
                currentRoute == it
            },
        ) {
            Modifier
                .clip(highlightShape)
                .background(highlightColor)
        },
    ) {
        DropdownMenuGroup(
            shapes = MenuDefaults.groupShape(0, 1),
        ) {
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_about),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    openAppInfo(context)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.app_info_drop_target_label))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    showRestartDialog = true
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.debug_restart_launcher))
                },
            )
            DropdownMenuItem(
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                onClick = {
                    onNavigate(ExperimentalFeatures)
                    hideMenu()
                },
                text = {
                    Text(text = stringResource(id = R.string.experimental_features_label))
                },
            )
        }

        Spacer(Modifier.height(MenuDefaults.GroupSpacing))
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            title = { Text(stringResource(R.string.restart_launcher_confirm_title)) },
            text = { Text(stringResource(R.string.restart_launcher_confirm_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRestartDialog = false
                        restartLauncher(context)
                    },
                ) {
                    Text(stringResource(R.string.restart_launcher_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRestartDialog = false }) {
                    Text(stringResource(android.R.string.cancel))
                }
            },
        )
    }
}

@Composable
fun PreferencesSetDefaultLauncherWarning(
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val mMSDLPlayerWrapper = MSDLPlayerWrapper.INSTANCE.get(context)
    Surface(
        modifier = modifier.padding(horizontal = 18.dp),
        shape = UnboltTheme.shapes.card,
        color = UnboltTheme.colors().surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, UnboltTheme.colors().border),
    ) {
        PreferenceTemplate(
            modifier = Modifier,
            onClick = {
                mMSDLPlayerWrapper.playToken(MSDLToken.TAP_MEDIUM_EMPHASIS)
                Intent(Settings.ACTION_HOME_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .let { context.startActivity(it) }
                (context as? Activity)?.finish()
            },
            title = {
                ProvideDescriptionTextStyle {
                    Text(
                        text = stringResource(id = R.string.set_default_launcher_tip),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            startWidget = {
                Icon(
                    imageVector = Icons.Rounded.TipsAndUpdates,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            },
        )
    }
}

/** 40 dp round light/dark toggle, same position as Hub's theme chip. */
@Composable
private fun ThemeChip(modifier: Modifier = Modifier) {
    val themePref = com.unbolt.home.preferences.preferenceManager().launcherTheme
    val themeChoice by themePref.observeAsState()
    val dark = themeChoice != com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT
    ClickableIcon(
        painter = painterResource(if (dark) R.drawable.ic_theme_light else R.drawable.ic_theme_dark),
        onClick = {
            themePref.set(
                if (dark) com.unbolt.home.ui.preferences.components.ThemeChoice.LIGHT
                else com.unbolt.home.ui.preferences.components.ThemeChoice.DARK,
            )
        },
        contentDescription = if (dark) "Switch to light mode" else "Switch to dark mode",
        tint = UnboltTheme.colors().dim,
        modifier = modifier,
    )
}

/**
 * The family root pill: 28 dp tall, 11 dp side padding, 7 dp dot, one honest
 * line. Detection is a cheap path probe, run once per composition.
 */
@Composable
private fun RootPill(modifier: Modifier = Modifier) {
    val colors = UnboltTheme.colors()
    val rooted = remember {
        File("/data/adb/ksu").exists() ||
            File("/data/adb/ksud").exists() ||
            File("/system/bin/su").exists() ||
            File("/system/xbin/su").exists() ||
            File("/sbin/su").exists()
    }
    val accent = if (rooted) colors.green else colors.dim
    Row(
        modifier = modifier
            .height(28.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(if (rooted) colors.green.copy(alpha = 0.16f) else colors.surface2)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(accent),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (rooted) "Root" else "No root",
            style = UnboltTheme.type.small,
            color = if (rooted) colors.text else colors.dim,
        )
    }
}

fun openAppInfo(context: Context) {
    val launcherApps = context.getSystemService<LauncherApps>()
    val componentName = ComponentName(context, UnboltHomeLauncher::class.java)
    launcherApps?.startAppDetailsActivity(componentName, Process.myUserHandle(), null, null)
}
