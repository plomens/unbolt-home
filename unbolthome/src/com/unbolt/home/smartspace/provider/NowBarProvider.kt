// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.provider

import android.app.Activity
import android.app.Notification
import android.content.Context
import android.service.notification.StatusBarNotification
import com.unbolt.home.BlankActivity
import com.unbolt.home.NotificationManager
import com.unbolt.home.getAppName
import com.unbolt.home.smartspace.model.SmartspaceAction
import com.unbolt.home.smartspace.model.SmartspaceScores
import com.unbolt.home.smartspace.model.SmartspaceTarget
import com.unbolt.home.ui.preferences.PreferenceActivity
import com.unbolt.home.ui.preferences.components.isNotificationServiceEnabled
import com.unbolt.home.ui.preferences.components.notificationDotsEnabled
import com.unbolt.home.ui.preferences.navigation.General
import com.unbolt.home.launcher.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Now Bar: the top live notification that carries a progress value, rendered as
 * a capsule card. Progress comes from the standard notification extras, so
 * downloads, timers and media surface without a new permission.
 */
class NowBarProvider(context: Context) :
    SmartspaceDataSource(
        context,
        R.string.smartspace_now_bar,
        { smartspaceNowBar },
    ) {

    private val notificationManager = NotificationManager.INSTANCE.get(context)

    override val internalTargets = notificationManager.notifications.map { notifications ->
        listOfNotNull(buildTarget(notifications))
    }

    private fun buildTarget(notifications: List<StatusBarNotification>): SmartspaceTarget? {
        val sbn = notifications.asSequence()
            .filter { it.packageName != context.packageName }
            .filter { it.notification.flags and Notification.FLAG_GROUP_SUMMARY == 0 }
            .filter { progressOf(it) != null }
            .maxByOrNull { it.postTime }
            ?: return null
        val progress = progressOf(sbn) ?: return null
        val notification = sbn.notification
        val extras = notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.takeIf { it.isNotEmpty() }
            ?: sbn.getAppName(context)
        val subtitle = extras.getCharSequence(Notification.EXTRA_TEXT)?.takeIf { it.isNotEmpty() }
        return SmartspaceTarget(
            id = "nowBar-${sbn.key}-${progress.hashCode()}",
            headerAction = SmartspaceAction(
                id = "nowBarAction-${sbn.key}",
                icon = notification.smallIcon,
                title = title,
                subtitle = subtitle,
                pendingIntent = notification.contentIntent,
            ),
            score = SmartspaceScores.SCORE_NOW_BAR,
            featureType = SmartspaceTarget.FeatureType.FEATURE_LIVE_UPDATE,
            progress = progress.fraction,
            progressIndeterminate = progress.indeterminate,
        )
    }

    private data class Progress(val fraction: Float, val indeterminate: Boolean)

    private fun progressOf(sbn: StatusBarNotification): Progress? {
        val extras = sbn.notification.extras
        if (extras.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE)) {
            return Progress(0f, true)
        }
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        val value = extras.getInt(Notification.EXTRA_PROGRESS, -1)
        if (max <= 0 || value < 0) return null
        return Progress(value.toFloat() / max, false)
    }

    override suspend fun requiresSetup(): Boolean = isNotificationServiceEnabled(context = context).not() ||
        notificationDotsEnabled(context = context).first().not()

    override suspend fun startSetup(activity: Activity) {
        val intent = PreferenceActivity.createIntent(activity, General)
        val message = activity.getString(
            R.string.event_provider_missing_notification_dots,
            activity.getString(providerName),
        )
        BlankActivity.startBlankActivityDialog(
            activity,
            intent,
            activity.getString(R.string.title_missing_notification_access),
            message,
            context.getString(R.string.title_change_settings),
        )
    }
}
