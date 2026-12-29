// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.provider

import android.content.Context
import android.graphics.drawable.Icon
import android.os.SystemClock
import com.unbolt.home.smartspace.model.SmartspaceAction
import com.unbolt.home.smartspace.model.SmartspaceScores
import com.unbolt.home.smartspace.model.SmartspaceTarget
import com.unbolt.home.smartspace.plugin.SmartspacePluginCard
import com.unbolt.home.smartspace.plugin.SmartspacePluginContract
import com.unbolt.home.smartspace.plugin.SmartspacePluginStore
import com.unbolt.home.launcher.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/**
 * At a Glance as a plugin surface: cards sent through
 * [SmartspacePluginContract] appear here, newest first within their priority.
 * The contract, the bounds and the receiver live in `smartspace/plugin`.
 */
class SmartspacePluginProvider(context: Context) :
    SmartspaceDataSource(
        context,
        R.string.smartspace_plugins,
        { smartspacePlugins },
    ) {

    init {
        SmartspacePluginStore.ensureRegistered(context)
    }

    override val internalTargets: Flow<List<SmartspaceTarget>> = combine(
        SmartspacePluginStore.cards,
        expiryTicks(),
    ) { cards, now ->
        cards.filterNot { it.isExpired(now) }
            .sortedWith(compareByDescending<SmartspacePluginCard> { it.priority }.thenByDescending { it.receivedAt })
            .map { it.toTarget() }
    }.distinctUntilChanged()

    /** Re-evaluates expiries while the pager is visible, without a wakeup per card. */
    private fun expiryTicks(): Flow<Long> = flow {
        while (true) {
            emit(SystemClock.elapsedRealtime())
            delay(SmartspacePluginContract.EXPIRY_TICK_MS)
        }
    }

    private fun SmartspacePluginCard.toTarget(): SmartspaceTarget = SmartspaceTarget(
        id = "plugin-$id",
        headerAction = SmartspaceAction(
            id = "pluginAction-$id",
            icon = icon?.let { Icon.createWithBitmap(it) },
            title = title,
            subtitle = subtitle,
            pendingIntent = action,
        ),
        score = SmartspaceScores.SCORE_PLUGIN,
        featureType = SmartspaceTarget.FeatureType.FEATURE_UNDEFINED,
    )
}
