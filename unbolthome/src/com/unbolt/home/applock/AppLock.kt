/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.applock

import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.launcher.Launcher

/**
 * Optional app lock: chosen apps ask for the device credential before launching.
 *
 * This is a launcher-level gate, not a security boundary — it stops someone
 * tapping an icon, nothing more. Apps with no device credential set are left
 * alone (the prompt would be meaningless), and the flow is a plain
 * confirm-credential intent, so no extra permission or dependency is needed.
 */
object AppLock {
    private const val REQUEST_CODE = 0x0A10

    private var pendingIntent: Intent? = null
    private var pendingComponent: ComponentName? = null

    fun isLocked(context: Context, component: ComponentName?): Boolean {
        if (component == null) return false
        val locked = PreferenceManager2.getInstance(context).lockedApps.firstCached()
        return locked.contains(component.flattenToString())
    }

    /** @return true when the app launched a credential prompt instead of opening the app. */
    fun requestIfLocked(launcher: Launcher, component: ComponentName?, intent: Intent?): Boolean {
        if (component == null || intent == null || !isLocked(launcher, component)) return false
        val keyguard = launcher.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            ?: return false
        if (keyguard.isDeviceSecure != true) return false
        val confirm = keyguard.createConfirmDeviceCredentialIntent(null, null) ?: return false
        pendingIntent = intent
        pendingComponent = component
        return try {
            launcher.startActivityForResult(confirm, REQUEST_CODE)
            true
        } catch (e: Exception) {
            pendingIntent = null
            pendingComponent = null
            false
        }
    }

    /** @return true when this result belongs to the app lock. */
    fun onActivityResult(launcher: Launcher, requestCode: Int, resultCode: Int): Boolean {
        if (requestCode != REQUEST_CODE) return false
        val intent = pendingIntent
        pendingIntent = null
        pendingComponent = null
        if (resultCode == Activity.RESULT_OK && intent != null) {
            try {
                launcher.startActivity(intent)
            } catch (_: Exception) {
                // The app may have been uninstalled while the prompt was up.
            }
        }
        return true
    }
}
