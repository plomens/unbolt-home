// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.animations

import android.content.Context
import com.unbolt.home.preferences2.PreferenceManager2
import com.patrykmichalik.opto.core.firstBlocking

/** Small bridge so the Java core can read the Compose/DataStore preferences. */
object HomeAnimationPrefs {
    @Volatile private var cachedProfile: String? = null
    @Volatile private var cachedTier: String? = null
    @Volatile private var cachedPage: String? = null
    @Volatile private var cachedOpen: String? = null
    @Volatile private var cachedClose: String? = null
    @Volatile private var cachedRefreshCap: Int? = null

    @JvmStatic
    fun refresh(context: Context) {
        cachedProfile = readProfile(context)
        cachedTier = DeviceCapability.tier(context)
        cachedPage = resolvePage(context)
        cachedOpen = resolveOpen(context)
        cachedClose = resolveClose(context)
        cachedRefreshCap = readRefreshCap(context)
    }

    @JvmStatic
    fun pageStyle(context: Context): String = cachedPage ?: resolvePage(context).also { cachedPage = it }

    @JvmStatic
    fun appOpenStyle(context: Context): String = cachedOpen ?: resolveOpen(context).also { cachedOpen = it }

    @JvmStatic
    fun appCloseStyle(context: Context): String = cachedClose ?: resolveClose(context).also { cachedClose = it }

    @JvmStatic
    fun resolvedProfile(context: Context): String {
        val raw = profile(context)
        if (raw != "auto") return raw
        return when (tier(context)) {
            "high" -> "full"
            "mid" -> "balanced"
            else -> "reduced"
        }
    }

    @JvmStatic
    fun allowHighRefresh(context: Context): Boolean =
        (cachedProfile ?: readProfile(context).also { cachedProfile = it }) != "reduced" &&
            (cachedTier ?: DeviceCapability.tier(context).also { cachedTier = it }) != "low" &&
            DeviceCapability.highRefresh(context)

    /**
     * Explicit home-surface refresh cap in Hz, or 0 when the display decides.
     * An explicit cap is honoured even under the reduced motion profile: it
     * lowers the frame rate, it never adds motion.
     */
    @JvmStatic
    fun refreshRateCap(context: Context): Int =
        cachedRefreshCap ?: readRefreshCap(context).also { cachedRefreshCap = it }

    private fun profile(context: Context): String = cachedProfile ?: readProfile(context).also { cachedProfile = it }

    private fun tier(context: Context): String = cachedTier ?: DeviceCapability.tier(context).also { cachedTier = it }

    private fun resolvePage(context: Context): String {
        val profile = profile(context)
        if (profile == "reduced") return "none"
        val raw = readPage(context)
        var chosen = if (raw == "auto") {
            when (tier(context)) {
                "high" -> "stack"
                "mid" -> "fade"
                else -> "none"
            }
        } else raw
        if (profile == "balanced" && (chosen == "cube" || chosen == "flip")) chosen = "stack"
        return chosen
    }

    private fun resolveOpen(context: Context): String {
        val profile = profile(context)
        if (profile == "reduced") return "none"
        val raw = readOpen(context)
        if (raw != "auto") return if (profile == "balanced" && raw == "slide") "fade" else raw
        return when (tier(context)) {
            "high" -> "zoom"
            "mid" -> "fade"
            else -> "none"
        }
    }

    private fun resolveClose(context: Context): String {
        val profile = profile(context)
        if (profile == "reduced") return "none"
        val raw = readClose(context)
        if (raw != "auto") return if (profile == "balanced" && raw == "slide") "fade" else raw
        return when (tier(context)) {
            "high" -> "zoom"
            "mid" -> "fade"
            else -> "none"
        }
    }

    private fun readProfile(context: Context): String =
        runCatching { PreferenceManager2.getInstance(context).motionProfile.firstBlocking() }.getOrDefault("auto")

    private fun readPage(context: Context): String =
        runCatching { PreferenceManager2.getInstance(context).pageTransitionStyle.firstBlocking() }.getOrDefault("auto")

    private fun readOpen(context: Context): String =
        runCatching { PreferenceManager2.getInstance(context).appOpenAnimation.firstBlocking() }.getOrDefault("auto")

    private fun readClose(context: Context): String =
        runCatching { PreferenceManager2.getInstance(context).appCloseAnimation.firstBlocking() }.getOrDefault("auto")

    private fun readRefreshCap(context: Context): Int =
        runCatching { PreferenceManager2.getInstance(context).homeRefreshRateCap.firstBlocking() }.getOrDefault(0)
}
