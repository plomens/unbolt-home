// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace.plugin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Bounds of the At a Glance plugin contract: nothing unbounded reaches the pager. */
class SmartspacePluginContractTest {

    @Test
    fun dropsCardsWithoutIdOrTitle() {
        assertNull(SmartspacePluginContract.sanitize(null, "Title", null, 0, 1000L))
        assertNull(SmartspacePluginContract.sanitize("  ", "Title", null, 0, 1000L))
        assertNull(SmartspacePluginContract.sanitize("id", null, null, 0, 1000L))
        assertNull(SmartspacePluginContract.sanitize("id", "   ", null, 0, 1000L))
    }

    @Test
    fun trimsAndKeepsAValidCard() {
        val card = SmartspacePluginContract.sanitize(" id ", " Title ", " Sub ", 3, 60_000L)
        assertEquals("id", card?.id)
        assertEquals("Title", card?.title)
        assertEquals("Sub", card?.subtitle)
        assertEquals(3, card?.priority)
        assertEquals(60_000L, card?.ttlMs)
    }

    @Test
    fun blankSubtitleBecomesNull() {
        assertNull(SmartspacePluginContract.sanitize("id", "Title", "  ", 0, 1000L)?.subtitle)
    }

    @Test
    fun boundsTextLengths() {
        val card = SmartspacePluginContract.sanitize(
            "i".repeat(500),
            "t".repeat(500),
            "s".repeat(500),
            0,
            1000L,
        )
        assertEquals(SmartspacePluginContract.MAX_ID_LENGTH, card?.id?.length)
        assertEquals(SmartspacePluginContract.MAX_TITLE_LENGTH, card?.title?.length)
        assertEquals(SmartspacePluginContract.MAX_SUBTITLE_LENGTH, card?.subtitle?.length)
    }

    @Test
    fun clampsTtlAndPriority() {
        val long = SmartspacePluginContract.sanitize("id", "Title", null, 9_999, Long.MAX_VALUE)
        assertEquals(SmartspacePluginContract.MAX_PRIORITY, long?.priority)
        assertEquals(SmartspacePluginContract.MAX_TTL_MS, long?.ttlMs)

        val short = SmartspacePluginContract.sanitize("id", "Title", null, -9_999, 1L)
        assertEquals(-SmartspacePluginContract.MAX_PRIORITY, short?.priority)
        assertEquals(SmartspacePluginContract.MIN_TTL_MS, short?.ttlMs)
    }
}
