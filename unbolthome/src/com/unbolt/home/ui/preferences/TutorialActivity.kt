// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.unbolt.home.theme.LauncherThemeController
import com.unbolt.home.ui.preferences.components.layout.UnboltTutorialSheet
import com.unbolt.home.ui.preferences.components.layout.rememberTutorialSteps
import com.unbolt.home.ui.theme.EdgeToEdge
import com.unbolt.home.ui.theme.UnboltHomeTheme
import com.unbolt.home.ui.theme.UnboltSettingsTheme

/**
 * First-run tutorial, shown over the home screen by [com.unbolt.home.launcher.Launcher]
 * while `prefs2.tutorialSeen` is false.
 *
 * The sheet is the same [UnboltTutorialSheet] Settings uses, fed by the same
 * [rememberTutorialSteps], so there is one copy of the words and one flag. Every
 * way out of the sheet — skip, got it, swipe down, back — writes the flag, so the
 * tour can only return through the Replay action in Settings.
 */
class TutorialActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(LauncherThemeController.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            UnboltHomeTheme {
                UnboltSettingsTheme {
                    EdgeToEdge()
                    var visible by rememberSaveable { mutableStateOf(true) }
                    val steps = rememberTutorialSteps()
                    val hide = remember {
                        {
                            TutorialLauncher.markSeen(this@TutorialActivity)
                            visible = false
                            finish()
                        }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (visible) {
                            UnboltTutorialSheet(
                                steps = steps,
                                onSkip = hide,
                                onComplete = hide,
                                onDismiss = hide,
                            )
                        }
                    }
                }
            }
        }
    }
}
