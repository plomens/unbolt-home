/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */
package com.unbolt.home.ui.preferences.destinations

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.unbolt.home.ui.preferences.components.layout.PreferenceLayout
import com.unbolt.home.ui.preferences.components.layout.UnboltCard
import com.unbolt.home.ui.preferences.components.layout.UnboltSectionLabel
import com.unbolt.home.ui.theme.UnboltTheme

internal data class Work(val title: String, val what: String)

internal data class Foundation(val name: String, val what: String, val licence: String)

/** What we built. This is the part of the page that leads. */
internal val OUR_WORK = listOf(
    Work(
        "Launcher engine",
        "Home screen, drawer, dock, folders and widgets, plus the Quickstep recents engine — " +
            "built and maintained in this fork.",
    ),
    Work(
        "Gestures and transitions",
        "Swipe, dock and taskbar behaviour wired to One UI 7 and One UI 8.5, with the " +
            "transition engine that drives them.",
    ),
    Work(
        "Saved looks",
        "Looks stored as data, applied as a theme layer and undone in one step.",
    ),
    Work(
        "UI system",
        "The dashboard, card and gradient system, the settings search index and the " +
            "preference shell every Unbolt app shares.",
    ),
    Work(
        "Backup and diagnostics",
        "Backup and restore, the debug menu, feature flags and the log export.",
    ),
    Work(
        "Preset engine",
        "Six family presets, each with a dark and a light palette, a corner-radius scale and " +
            "per-display layout for folded and unfolded screens.",
    ),
    Work(
        "App icon system",
        "Four launcher icon looks per app, switched live through activity aliases, plus the " +
            "adaptive and monochrome layers.",
    ),
    Work(
        "Splash and motion",
        "The startup lockup and its timeline, the reduced-motion profiles, and the shared " +
            "root pill/ring animation.",
    ),
    Work(
        "PolyQon bridge",
        "The read-only theme provider and the public bridge the PolyQon module binds to.",
    ),
    Work(
        "Tooling",
        "The parity gate, the suite audits, the icon generator and the staged-release pipeline.",
    ),
)

/** Foundations we studied. Copyright holders of the parts we build on, with their licence. */
internal val BUILT_ON = listOf(
    Foundation(
        "AOSP Launcher3",
        "The launcher core this engine is built on and stays in step with. " +
            "Copyright 2005-2024, The Android Open Source Project.",
        "Apache-2.0",
    ),
    Foundation(
        "Lawnchair",
        "The fork lineage our launcher base started from. " +
            "Copyright 2024, Lawnchair and contributors.",
        "GPL-3.0",
    ),
    Foundation(
        "AndroidX and Material",
        "Support and UI libraries linked by the build. " +
            "Copyright, The Android Open Source Project.",
        "Apache-2.0",
    ),
    Foundation(
        "Inter and JetBrains Mono",
        "Interface and monospace type.",
        "SIL OFL 1.1",
    ),
)

internal const val TM_TRADEMARKS =
    "\u201CUnbolt\u201D, \u201CUnbolt One\u201D, \u201CUnbolt Home\u201D, \u201CUnbolt Hub\u201D, " +
        "\u201CUnbolt Manager\u201D, \u201CPolyQon\u201D, \u201CRootForge\u201D and \u201COrbit\u201D " +
        "are trademarks of Unbolt Inc. The GPL grants rights to the code only; it grants no " +
        "trademark rights."

/**
 * Credits: what we built first, then the foundations it stands on, then the licence.
 */
@Composable
fun CreditsScreen(modifier: Modifier = Modifier) {
    val colors = UnboltTheme.colors()
    val ramp = listOf(colors.blue, colors.purple, colors.cyan, colors.green, colors.gold)

    PreferenceLayout(
        label = "Credits",
        subtitle = "What Unbolt Home adds, and the foundations it stands on.",
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            UnboltSectionLabel(text = "WHAT WE BUILT")
            Spacer(Modifier.height(8.dp))
            OUR_WORK.forEachIndexed { index, work ->
                UnboltCard(
                    accent = ramp[index % ramp.size],
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = work.title,
                        style = UnboltTheme.type.section,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = work.what,
                        style = UnboltTheme.type.small,
                        color = colors.dim,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            Spacer(Modifier.height(4.dp))
            UnboltSectionLabel(text = "BUILT ON")
            Spacer(Modifier.height(8.dp))
            BUILT_ON.forEachIndexed { index, foundation ->
                UnboltCard(
                    accent = ramp[(index + OUR_WORK.size) % ramp.size],
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = foundation.name,
                        style = UnboltTheme.type.section,
                        color = colors.text,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = foundation.what,
                        style = UnboltTheme.type.small,
                        color = colors.dim,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = foundation.licence,
                        style = UnboltTheme.type.monoMicro,
                        color = ramp[(index + OUR_WORK.size) % ramp.size],
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            UnboltCard(accent = colors.gold, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Licences",
                    style = UnboltTheme.type.section,
                    color = colors.text,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Unbolt Home is GPL-3.0-or-later. The launcher core stays Apache-2.0. " +
                        "Full texts ship in the repository as LICENSE and LICENSE.txt, and in-app " +
                        "under More \u2192 Licences.",
                    style = UnboltTheme.type.small,
                    color = colors.dim,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = TM_TRADEMARKS,
                    style = UnboltTheme.type.monoMicro,
                    color = colors.gold,
                )
            }
            Spacer(Modifier.height(96.dp))
        }
    }
}
