// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPairSelectionTest {
    @Test
    fun exactlyTwoSelectionsAreRequired() {
        val selection = AppPairSelection()
        selection.toggle(1, true)
        assertFalse(selection.isValid)
        selection.toggle(2, true)
        assertTrue(selection.isValid)
        assertEquals(setOf(1, 2), selection.indices)
    }

    @Test
    fun thirdSelectionIsRejectedAndDoesNotStaySelected() {
        val selection = AppPairSelection()
        selection.toggle(1, true)
        selection.toggle(2, true)
        val result = selection.toggle(3, true)
        assertEquals(AppPairSelection.Toggle.Rejected(2), result)
        assertEquals(setOf(1, 2), selection.indices)
        assertFalse(3 in selection.indices)
    }

    @Test
    fun uncheckingAllowsAReplacement() {
        val selection = AppPairSelection()
        selection.toggle(1, true)
        selection.toggle(2, true)
        selection.toggle(1, false)
        assertEquals(AppPairSelection.Toggle.Added, selection.toggle(3, true))
        assertEquals(setOf(2, 3), selection.indices)
        assertTrue(selection.isValid)
    }
}
