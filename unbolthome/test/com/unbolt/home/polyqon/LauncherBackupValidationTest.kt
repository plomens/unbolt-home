// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import java.util.Calendar
import java.util.GregorianCalendar
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherBackupValidationTest {
    private fun profile(overrides: JSONObject.() -> Unit = {}): String = JSONObject().apply {
        put("schema", 1)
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
        put("iconPackPackage", "")
        put("spaces", JSONObject())
        overrides()
    }.toString()

    private fun failure(text: String): LauncherBackup.ProfileError =
        (LauncherBackup.validateProfile(text) as LauncherBackup.ProfileValidation.Failure).error

    @Test
    fun acceptsCompleteSchemaOneProfile() {
        val result = LauncherBackup.validateProfile(profile())
        assertTrue(result is LauncherBackup.ProfileValidation.Success)
        val success = result as LauncherBackup.ProfileValidation.Success
        assertEquals(4, success.profile.layout.workspaceColumns)
        assertEquals(0.6f, success.profile.layout.pageIndicatorHeightFactor, 0.0001f)
    }

    @Test
    fun rejectsMissingSchema() {
        val text = profile().let { JSONObject(it).apply { remove("schema") }.toString() }
        assertEquals(LauncherBackup.ProfileError.MissingSchema, failure(text))
    }

    @Test
    fun rejectsUnsupportedSchema() {
        val text = profile { put("schema", 2) }
        assertEquals(LauncherBackup.ProfileError.UnsupportedSchema(2), failure(text))
    }

    @Test
    fun rejectsMissingRequiredKey() {
        val text = profile().let { JSONObject(it).apply { remove("workspaceColumns") }.toString() }
        assertEquals(LauncherBackup.ProfileError.MissingKey("workspaceColumns"), failure(text))
    }

    @Test
    fun rejectsWrongKeyType() {
        val text = profile { put("workspaceColumns", "four") }
        assertEquals(LauncherBackup.ProfileError.WrongType("workspaceColumns"), failure(text))
    }

    @Test
    fun rejectsOutOfRangeValue() {
        val text = profile { put("hotseatRows", 9) }
        val error = failure(text)
        assertTrue(error is LauncherBackup.ProfileError.OutOfRange)
        assertEquals("hotseatRows", (error as LauncherBackup.ProfileError.OutOfRange).key)
    }

    @Test
    fun rejectsNullSpaceSlotWithoutCrashing() {
        val text = profile {
            put(
                "spaces",
                JSONObject().apply {
                    put("slot_0", JSONObject.NULL)
                    put("slot_1", "")
                    put("slot_2", JSONObject.NULL)
                },
            )
        }
        val result = LauncherBackup.validateProfile(text)
        assertTrue(result is LauncherBackup.ProfileValidation.Success)
        assertEquals(0, (result as LauncherBackup.ProfileValidation.Success).profile.spaces.length())
    }

    @Test
    fun stripsWallpaperClaimsFromImportedSpaces() {
        val slot = JSONObject().apply {
            put("name", "Work")
            put("savedAt", 1L)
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
            put("iconPackPackage", "")
            put("wallpaper", true)
        }
        val text = profile { put("spaces", JSONObject().put("slot_0", slot.toString())) }
        val result = LauncherBackup.validateProfile(text)
        assertTrue(result is LauncherBackup.ProfileValidation.Success)
        val spaces = (result as LauncherBackup.ProfileValidation.Success).profile.spaces
        val imported = JSONObject(spaces.getString("slot_0"))
        assertEquals(false, imported.getBoolean("wallpaper"))
        assertEquals("Work", imported.getString("name"))
    }

    @Test
    fun undoValidationKeepsWallpaperClaimWhenRequested() {
        val slot = JSONObject().apply {
            put("name", "Evening")
            put("savedAt", 1L)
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
            put("iconPackPackage", "")
            put("wallpaper", true)
        }
        val text = profile { put("spaces", JSONObject().put("slot_1", slot.toString())) }
        val result = LauncherBackup.validateProfile(text, stripWallpapers = false)
        assertTrue(result is LauncherBackup.ProfileValidation.Success)
        val spaces = (result as LauncherBackup.ProfileValidation.Success).profile.spaces
        val imported = JSONObject(spaces.getString("slot_1"))
        assertEquals(true, imported.getBoolean("wallpaper"))
    }

    @Test
    fun datedExportNameUsesIsoDate() {
        val date = GregorianCalendar(2026, Calendar.NOVEMBER, 1).time
        assertEquals("unbolt-home-settings-2026-11-01.json", LauncherBackup.exportFileName(date))
    }
}
