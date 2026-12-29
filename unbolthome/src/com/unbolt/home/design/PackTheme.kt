// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.design

import android.content.Context
import android.graphics.Color
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

/**
 * Design pack tokens, as Home understands them.
 *
 * Home is not a WebView: it generates its palette from a seed colour through monet, so a pack does
 * not paint views directly. The honest mapping is the one the launcher already exposes to users —
 * the pack's `primary` becomes Home's accent (the monet seed), and `radius` scales the corners.
 * Surface/text tokens stay with Home's own preset; pretending a launcher can adopt a whole web
 * palette verbatim would produce a pack that looks different from every claim about it.
 *
 * Storage is the suite convention: `<filesDir>/design/active.ubpack`, active only while
 * `design/devmode.on` exists. One pack file therefore means the same thing in all four hosts.
 */
object PackTheme {

    data class Tokens(
        val name: String,
        val primary: Int?,
        val radius: Int?,
    )

    private fun dir(ctx: Context) = java.io.File(ctx.filesDir, "design")

    fun devMode(ctx: Context): Boolean = java.io.File(dir(ctx), "devmode.on").isFile

    /** The family pack flag. Returns the state after the write, never an assumed one. */
    fun setDevMode(ctx: Context, on: Boolean): Boolean = runCatching {
        val d = dir(ctx)
        val flag = java.io.File(d, "devmode.on")
        if (on) {
            d.mkdirs()
            flag.writeBytes(ByteArray(0))
        } else {
            flag.delete()
        }
        devMode(ctx)
    }.getOrDefault(devMode(ctx))

    /** Reads the installed pack without keeping bytes in memory after the call. */
    fun tokens(ctx: Context): Tokens? {
        val file = java.io.File(dir(ctx), "active.ubpack")
        if (!file.isFile || file.length() > 16L * 1024 * 1024 || !devMode(ctx)) return null

        var manifest: JSONObject? = null
        var colors: JSONObject? = null
        try {
            ZipInputStream(file.inputStream()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    when (entry.name) {
                        "manifest.json" -> manifest = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                        "tokens.json" -> colors = JSONObject(zis.readBytes().toString(Charsets.UTF_8))
                    }
                }
            }
        } catch (e: Exception) {
            return null
        }
        val m = manifest ?: return null
        if (m.optString("schema") != "ubpack/1") return null

        val raw = colors?.optString("primary")?.takeIf { it.startsWith("#") }
        val primary = raw?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        val radius = colors?.opt("radius") as? Number
        return Tokens(
            name = m.optString("name", "Design pack"),
            primary = primary,
            radius = radius?.toInt(),
        )
    }

    /**
     * Applies the pack to Home's own preferences. Returns false when there is no active pack, so
     * the caller never claims an install succeeded when nothing was applied.
     */
    fun apply(ctx: Context): Boolean {
        val t = tokens(ctx) ?: return false
        val prefs = com.unbolt.home.preferences2.PreferenceManager2.getInstance(ctx)
        // Preference writes suspend on DataStore. This runs once, from the import activity, and
        // must finish before we tell the user the pack is active — hence runBlocking here.
        kotlinx.coroutines.runBlocking {
            t.primary?.let { color ->
                prefs.accentColor.set(com.unbolt.home.theme.color.ColorOption.CustomColor(color))
            }
            // Home's presets use a nominal 24 dp corner; scale within the range its UI supports.
            t.radius?.let { dp ->
                prefs.cornerScale.set((dp / 24f).coerceIn(0.6f, 1.6f))
            }
        }
        return true
    }
}
