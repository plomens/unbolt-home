// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutManager
import android.os.Build
import android.widget.Toast
import com.unbolt.home.launcher.R

/**
 * Result callback for requestPinShortcut. It is only invoked after the user
 * confirms the pin request, so the pair is added to the managed list here.
 */
class AppPairPinReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(EXTRA_ID) ?: return
        val first = intent.getStringExtra(EXTRA_FIRST) ?: return
        val second = intent.getStringExtra(EXTRA_SECOND) ?: return
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "$first + $second"
        val replaceId = intent.getStringExtra(EXTRA_REPLACE_ID)

        AppPairStore.add(
            context,
            AppPair(
                id = id,
                first = first,
                second = second,
                label = label,
            ),
        )
        if (!replaceId.isNullOrBlank()) {
            AppPairStore.remove(context, replaceId)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    context.getSystemService(ShortcutManager::class.java)
                        ?.removeLongLivedShortcuts(listOf(replaceId))
                }
            }
        }
        Toast.makeText(context, R.string.app_pair_pinned, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_ID = "pair_id"
        const val EXTRA_FIRST = "first_package"
        const val EXTRA_SECOND = "second_package"
        const val EXTRA_LABEL = "pair_label"
        const val EXTRA_REPLACE_ID = "replace_pair_id"
    }
}
