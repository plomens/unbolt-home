// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.unbolt.home.launcher.R

/**
 * Opens the two apps in a pair.
 *
 * Android only treats split screen as a request. We ask the window manager for
 * side-by-side launch first and fall back to opening both apps normally, with
 * copy that says which happened instead of pretending split screen is certain.
 */
class AppPairActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val first = intent.getStringExtra(EXTRA_FIRST)
        val second = intent.getStringExtra(EXTRA_SECOND)
        if (first == null || second == null) {
            finish()
            return
        }
        val intent1 = packageManager.getLaunchIntentForPackage(first)
        val intent2 = packageManager.getLaunchIntentForPackage(second)
        if (intent1 == null || intent2 == null) {
            Toast.makeText(this, R.string.app_pair_app_missing, Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        intent1.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent2.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)

        val primaryOptions = splitOptions(WINDOWING_MODE_SPLIT_SCREEN_PRIMARY, SPLIT_TOP_OR_LEFT)
        val secondaryOptions = splitOptions(WINDOWING_MODE_SPLIT_SCREEN_SECONDARY, SPLIT_BOTTOM_OR_RIGHT)
        if (primaryOptions != null && secondaryOptions != null) {
            val started = runCatching {
                startActivity(intent1, primaryOptions.toBundle())
                startActivity(intent2, secondaryOptions.toBundle())
            }.isSuccess
            if (started) {
                finish()
                return
            }
        }

        runCatching {
            startActivity(intent1)
            startActivity(intent2)
        }.onSuccess {
            Toast.makeText(this, R.string.app_pair_opened_both, Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, R.string.app_pair_open_failed, Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    private fun splitOptions(windowingMode: Int, createMode: Int): ActivityOptions? = runCatching {
        val options = ActivityOptions.makeBasic()
        val windowing = ActivityOptions::class.java.getMethod(
            "setLaunchWindowingMode",
            Int::class.javaPrimitiveType,
        )
        windowing.invoke(options, windowingMode)
        runCatching {
            ActivityOptions::class.java.getMethod(
                "setSplitScreenCreateMode",
                Int::class.javaPrimitiveType,
            ).invoke(options, createMode)
        }
        options
    }.getOrNull()

    companion object {
        const val EXTRA_FIRST = "first_package"
        const val EXTRA_SECOND = "second_package"
        const val EXTRA_LABEL = "pair_label"

        // WindowConfiguration.WINDOWING_MODE_SPLIT_SCREEN_* values. Kept as
        // literals so this file does not depend on hidden framework constants.
        private const val WINDOWING_MODE_SPLIT_SCREEN_PRIMARY = 3
        private const val WINDOWING_MODE_SPLIT_SCREEN_SECONDARY = 4
        private const val SPLIT_TOP_OR_LEFT = 0
        private const val SPLIT_BOTTOM_OR_RIGHT = 1
    }
}
