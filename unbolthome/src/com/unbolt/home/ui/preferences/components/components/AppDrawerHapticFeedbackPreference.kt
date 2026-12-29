// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.ui.preferences.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.unbolt.home.preferences.getAdapter
import com.unbolt.home.preferences2.preferenceManager2
import com.unbolt.home.ui.preferences.components.controls.SwitchPreference
import com.unbolt.home.launcher.Flags
import com.unbolt.home.launcher.R

@Composable
fun AppDrawerHapticFeedbackPreference() {
    val context = LocalContext.current
    val isSupported = remember { isDrawerHapticFeedbackSupported(context) }

    if (isSupported) {
        SwitchPreference(
            adapter = preferenceManager2().appDrawerHapticFeedback.getAdapter(),
            label = stringResource(id = R.string.app_drawer_haptic_feedback_label),
        )
    }
}

private fun isDrawerHapticFeedbackSupported(context: Context): Boolean {
    val vibrator = context.getSystemService(Vibrator::class.java) ?: return false
    if (!vibrator.hasVibrator()) return false

    if (Flags.msdlFeedback() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        return vibrator.arePrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_CLICK)[0] ||
            vibrator.areEffectsSupported(VibrationEffect.EFFECT_CLICK)[0] == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
    }

    return true
}
