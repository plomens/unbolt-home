// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * The one launcher-icon switch, same contract as Manager's: four activity-aliases
 * (default + three colourways) point at the real launcher activity, exactly one is
 * enabled at a time, and the stored choice is re-applied on every start.
 */
object AppIconSwitcher {

    const val KEY = "app_icon_variant"
    const val DEFAULT = "default"

    val VARIANTS = listOf(DEFAULT, "violet", "green", "dark")

    private fun alias(context: Context, variant: String): ComponentName =
        ComponentName(context.packageName, context.packageName + ".Icon" +
            variant.replaceFirstChar { it.uppercase() })

    fun current(context: Context): String {
        val saved = context.getSharedPreferences("app_icon", Context.MODE_PRIVATE)
            .getString(KEY, DEFAULT)
        return if (saved in VARIANTS) saved!! else DEFAULT
    }

    fun apply(context: Context, variant: String) {
        val chosen = if (variant in VARIANTS) variant else DEFAULT
        val pm = context.packageManager
        VARIANTS.forEach { v ->
            runCatching {
                // Local alias for the component; shadows the alias() helper only here.
                val alias = alias(context, v)
                val wanted = if (v == chosen) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                // PackageManager writes are persisted state; skip the ones that
                // are already correct so a warm start does no disk writes at all.
                if (pm.getComponentEnabledSetting(alias) != wanted) {
                    pm.setComponentEnabledSetting(alias, wanted, PackageManager.DONT_KILL_APP)
                }
            }
        }
        context.getSharedPreferences("app_icon", Context.MODE_PRIVATE)
            .edit().putString(KEY, chosen).apply()
    }

    fun reapply(context: Context) = apply(context, current(context))
}
