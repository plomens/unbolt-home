// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.plugin

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.os.Build
import android.os.Parcelable
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One plugin card as received, already bounded and stamped with its expiry. */
data class SmartspacePluginCard(
    val id: String,
    val title: String,
    val subtitle: String?,
    val icon: Bitmap?,
    val action: PendingIntent?,
    val priority: Int,
    val receivedAt: Long,
    val expiresAt: Long,
) {
    fun isExpired(now: Long): Boolean = now >= expiresAt
}

/**
 * Process-wide inbox for [SmartspacePluginContract] cards.
 *
 * The receiver is registered once per process and lives as long as it: plugin
 * cards are ephemeral glance content and must survive the At a Glance view
 * being detached (for example while another app is in front). The store is
 * bounded - at most [SmartspacePluginContract.MAX_CARDS] cards - and the
 * preference only gates displaying them, so a disabled feature holds nothing
 * but a few small in-memory entries.
 */
object SmartspacePluginStore {
    private val _cards = MutableStateFlow<List<SmartspacePluginCard>>(emptyList())
    val cards: StateFlow<List<SmartspacePluginCard>> = _cards.asStateFlow()

    @Volatile
    private var registered = false

    /** Registers the plugin receiver for the life of the process; idempotent. */
    fun ensureRegistered(context: Context) {
        if (registered) return
        synchronized(this) {
            if (registered) return
            ContextCompat.registerReceiver(
                context.applicationContext,
                receiver,
                IntentFilter(SmartspacePluginContract.ACTION),
                ContextCompat.RECEIVER_EXPORTED,
            )
            registered = true
        }
    }

    fun clear(id: String) {
        _cards.update { cards -> cards.filterNot { it.id == id } }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != SmartspacePluginContract.ACTION) return
            val id = intent.getStringExtra(SmartspacePluginContract.EXTRA_ID)
            if (intent.getBooleanExtra(SmartspacePluginContract.EXTRA_CLEAR, false)) {
                id?.let(::clear)
                return
            }
            val data = SmartspacePluginContract.sanitize(
                id = id,
                title = intent.getStringExtra(SmartspacePluginContract.EXTRA_TITLE),
                subtitle = intent.getStringExtra(SmartspacePluginContract.EXTRA_SUBTITLE),
                priority = intent.getIntExtra(SmartspacePluginContract.EXTRA_PRIORITY, 0),
                ttlMs = intent.getLongExtra(
                    SmartspacePluginContract.EXTRA_TTL_MS,
                    SmartspacePluginContract.DEFAULT_TTL_MS,
                ),
            ) ?: return
            val now = SystemClock.elapsedRealtime()
            val card = SmartspacePluginCard(
                id = data.id,
                title = data.title,
                subtitle = data.subtitle,
                icon = intent.parcelableExtra<Bitmap>(SmartspacePluginContract.EXTRA_ICON)
                    ?.let(::boundedIcon),
                action = intent.parcelableExtra<PendingIntent>(SmartspacePluginContract.EXTRA_ACTION),
                priority = data.priority,
                receivedAt = now,
                expiresAt = now + data.ttlMs,
            )
            _cards.update { cards ->
                (cards.filterNot { it.id == card.id } + card)
                    .sortedBy { it.receivedAt }
                    .takeLast(SmartspacePluginContract.MAX_CARDS)
            }
        }
    }

    /** Keeps a plugin icon small enough that a hostile sender cannot exhaust memory. */
    private fun boundedIcon(bitmap: Bitmap): Bitmap {
        val max = SmartspacePluginContract.MAX_ICON_PX
        if (bitmap.width <= max && bitmap.height <= max) return bitmap
        val scale = max.toFloat() / maxOf(bitmap.width, bitmap.height)
        return Bitmap.createScaledBitmap(
            bitmap,
            (bitmap.width * scale).toInt().coerceAtLeast(1),
            (bitmap.height * scale).toInt().coerceAtLeast(1),
            true,
        )
    }

    @Suppress("DEPRECATION")
    private inline fun <reified T : Parcelable> Intent.parcelableExtra(key: String): T? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelableExtra(key, T::class.java)
        } else {
            getParcelableExtra(key) as? T
        }
}
