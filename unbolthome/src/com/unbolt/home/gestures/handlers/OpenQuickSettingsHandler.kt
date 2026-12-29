// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.gestures.handlers

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.launcher.R

class OpenQuickSettingsHandler(
    context: Context,
) : GestureHandler(context) {

    @SuppressLint("WrongConstant")
    override suspend fun onTrigger(launcher: UnboltHomeLauncher) {
        try {
            Log.v(OpenQuickSettingsHandler::class.java.simpleName, "(Tried reflection)")
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandSettingsPanel")
                .apply { isAccessible = true }
                .invoke(context.getSystemService("statusbar"))
        } catch (e: Exception) {
            e.printStackTrace()

            // Root fallback: the platform's own command, works without any
            // accessibility service being enabled (verified on One UI 7/8.5).
            try {
                val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", "cmd statusbar expand-settings"))
                proc.waitFor()
                if (proc.exitValue() == 0) return
            } catch (_: Exception) {
            }

            // Last resort: accessibility service
            GestureWithAccessibilityHandler.onTrigger(
                launcher,
                R.string.quick_settings_a11y_hint,
                AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS,
            )
        }
    }
}
