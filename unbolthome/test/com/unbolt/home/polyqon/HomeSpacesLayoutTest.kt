// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeSpacesLayoutTest {
    private fun layoutJson(): JSONObject = JSONObject().apply {
        put("name", "Work")
        put("savedAt", 123L)
        put("workspaceColumns", 4)
        put("workspaceRows", 6)
        put("hotseatColumns", 4)
        put("hotseatRows", 1)
        put("dockPages", 1)
        put("alwaysShowPageIndicator", true)
        put("oneUiPageIndicator", true)
        put("pageIndicatorHeightFactor", 0.6)
        put("searchBarAtBottom", true)
        put("roundedWidgets", true)
        put("showIconLabelsOnHomeScreen", true)
        put("iconPackPackage", "com.example.icons")
        put("wallpaper", true)
    }

    @Test
    fun spaceSnapshotRoundTripsEverySavedField() {
        val original = JSONObject(layoutJson().toString())
        val layout = HomeSpaces.Layout.fromJson(original)
        val snapshot = layout.toJson(
            name = original.getString("name"),
            savedAt = original.getLong("savedAt"),
            wallpaper = original.getBoolean("wallpaper"),
        )
        assertEquals(layout, HomeSpaces.Layout.fromJson(snapshot))
        assertEquals("Work", snapshot.getString("name"))
        assertEquals(123L, snapshot.getLong("savedAt"))
        assertEquals(true, snapshot.getBoolean("wallpaper"))
    }

    @Test
    fun missingFieldIsRejectedInsteadOfDefaulted() {
        val json = layoutJson().apply { remove("roundedWidgets") }
        val error = runCatching { HomeSpaces.Layout.fromJson(json) }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error!!.message!!.contains("roundedWidgets"))
    }

    @Test
    fun outOfRangeFieldIsRejected() {
        val json = layoutJson().apply { put("pageIndicatorHeightFactor", 3.0) }
        val error = runCatching { HomeSpaces.Layout.fromJson(json) }.exceptionOrNull()
        assertNotNull(error)
        assertTrue(error!!.message!!.contains("pageIndicatorHeightFactor"))
    }

    @Test
    fun wallpaperFailureIsReportedSeparatelyFromLayoutSuccess() {
        val result = HomeSpaces.ApplyResult.Success(
            name = "Work",
            wallpaperApplied = false,
            wallpaperError = "permission denied",
            undoAvailable = true,
            undoWallpaperStored = false,
        )
        assertEquals(false, result.wallpaperApplied)
        assertEquals("permission denied", result.wallpaperError)
        assertTrue(result.undoAvailable)
    }
}
