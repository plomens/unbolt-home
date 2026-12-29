// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.plugin

/**
 * Broadcast contract for At a Glance plugins.
 *
 * Any app can contribute one card to the home screen's At a Glance pager:
 *
 * ```
 * adb shell am broadcast -p com.unbolt.home \
 *   -a com.unbolt.home.action.SMARTSPACE_PLUGIN \
 *   --es id demo --es title "Coffee is ready" --es subtitle "Kitchen" \
 *   --el ttl_ms 300000
 * # remove the card again
 * adb shell am broadcast -p com.unbolt.home \
 *   -a com.unbolt.home.action.SMARTSPACE_PLUGIN --es id demo --ez clear true
 * ```
 *
 * Cards are keyed by [EXTRA_ID]: a later card with the same id replaces the
 * earlier one, and [EXTRA_CLEAR] removes it (any sender can clear an id - the
 * payload is bounded, display-only, and the feature is off by default). They
 * expire after [EXTRA_TTL_MS] (default [DEFAULT_TTL_MS], capped at
 * [MAX_TTL_MS]) and at most [MAX_CARDS] are kept. [EXTRA_ICON] is an optional
 * [android.graphics.Bitmap] and [EXTRA_ACTION] an optional [android.app.PendingIntent] fired
 * with the sender's own identity when the card is tapped, so a plugin can
 * never borrow the launcher's.
 *
 * The feature is off by default; the user turns it on under At a Glance
 * settings. Nothing here is privileged - the receiver is registered by the
 * launcher at runtime, so no manifest entry exists.
 */
object SmartspacePluginContract {
    const val ACTION = "com.unbolt.home.action.SMARTSPACE_PLUGIN"

    const val EXTRA_ID = "id"
    const val EXTRA_TITLE = "title"
    const val EXTRA_SUBTITLE = "subtitle"
    const val EXTRA_ICON = "icon"
    const val EXTRA_ACTION = "action"
    const val EXTRA_PRIORITY = "priority"
    const val EXTRA_TTL_MS = "ttl_ms"
    const val EXTRA_CLEAR = "clear"

    const val MAX_CARDS = 5
    const val DEFAULT_TTL_MS = 5 * 60_000L
    const val MIN_TTL_MS = 5_000L
    const val MAX_TTL_MS = 60 * 60_000L
    const val MAX_ID_LENGTH = 64
    const val MAX_TITLE_LENGTH = 80
    const val MAX_SUBTITLE_LENGTH = 120
    const val MAX_ICON_PX = 96
    const val MAX_PRIORITY = 100
    const val EXPIRY_TICK_MS = 15_000L

    /** One validated card description, independent of Android types. */
    data class CardData(
        val id: String,
        val title: String,
        val subtitle: String?,
        val priority: Int,
        val ttlMs: Long,
    )

    /**
     * Bounds one card to what the launcher is willing to display. Returns null
     * when the card has no usable id or title, which is the only way to drop it.
     */
    fun sanitize(
        id: String?,
        title: String?,
        subtitle: String?,
        priority: Int,
        ttlMs: Long,
    ): CardData? {
        val cleanId = id?.trim()?.take(MAX_ID_LENGTH)?.takeIf { it.isNotEmpty() } ?: return null
        val cleanTitle = title?.trim()?.take(MAX_TITLE_LENGTH)?.takeIf { it.isNotEmpty() } ?: return null
        val cleanSubtitle = subtitle?.trim()?.take(MAX_SUBTITLE_LENGTH)?.takeIf { it.isNotEmpty() }
        return CardData(
            id = cleanId,
            title = cleanTitle,
            subtitle = cleanSubtitle,
            priority = priority.coerceIn(-MAX_PRIORITY, MAX_PRIORITY),
            ttlMs = ttlMs.coerceIn(MIN_TTL_MS, MAX_TTL_MS),
        )
    }
}
