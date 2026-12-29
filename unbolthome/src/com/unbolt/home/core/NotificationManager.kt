// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home

import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.StatusBarNotification
import com.unbolt.home.util.checkPackagePermission
import com.unbolt.home.launcher.dagger.ApplicationContext
import com.unbolt.home.launcher.dagger.LauncherAppComponent
import com.unbolt.home.launcher.dagger.LauncherAppSingleton
import com.unbolt.home.launcher.notification.NotificationListener
import com.unbolt.home.launcher.util.DaggerSingletonObject
import com.unbolt.home.launcher.util.SafeCloseable
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@LauncherAppSingleton
class NotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : SafeCloseable {

    private val scope = MainScope()
    private val notificationsMap = mutableMapOf<String, StatusBarNotification>()

    val notifications: StateFlow<List<StatusBarNotification>>
        field = MutableStateFlow(emptyList<StatusBarNotification>())

    fun onNotificationPosted(sbn: StatusBarNotification) {
        notificationsMap[sbn.key] = sbn
        onChange()
    }

    fun onNotificationRemoved(sbn: StatusBarNotification) {
        notificationsMap.remove(sbn.key)
        onChange()
    }

    fun onNotificationFullRefresh() {
        scope.launch(Dispatchers.IO) {
            val tmpMap = runCatching {
                NotificationListener.getInstanceIfConnected()?.activeNotifications?.associateBy { it.key }
            }.getOrNull()
            withContext(Dispatchers.Main) {
                notificationsMap.clear()
                if (tmpMap != null) {
                    notificationsMap.putAll(tmpMap)
                }
                onChange()
            }
        }
    }

    private fun onChange() {
        notifications.value = notificationsMap.values.toList()
    }

    override fun close() {
        // Nothing to release yet.
    }

    companion object {
        @JvmField val INSTANCE = DaggerSingletonObject(LauncherAppComponent::getNotificationManager)
    }
}

private const val PERM_SUBSTITUTE_APP_NAME = "android.permission.SUBSTITUTE_NOTIFICATION_APP_NAME"
private const val EXTRA_SUBSTITUTE_APP_NAME = "android.substName"

fun StatusBarNotification.getAppName(context: Context): CharSequence {
    val subName = notification.extras.getString(EXTRA_SUBSTITUTE_APP_NAME)
    if (subName != null) {
        if (context.checkPackagePermission(packageName, PERM_SUBSTITUTE_APP_NAME)) {
            return subName
        }
    }
    return context.getAppName(packageName)
}

fun Context.getAppName(name: String): CharSequence {
    try {
        return packageManager.getApplicationLabel(
            packageManager.getApplicationInfo(name, PackageManager.GET_META_DATA),
        )
    } catch (_: PackageManager.NameNotFoundException) {
    }
    return name
}
