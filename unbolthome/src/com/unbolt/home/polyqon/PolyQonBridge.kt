// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.unbolt.home.UnboltHomeLauncher
import com.unbolt.home.icons.shape.IconShape
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.theme.color.ColorOption
import com.unbolt.home.theme.color.Content
import com.patrykmichalik.opto.core.setBlocking
import com.unbolt.home.launcher.BuildConfig

/**
 * Optional bridge to PolyQon.
 *
 * No method in this object may throw into the launcher. Every external
 * interaction is guarded; if PolyQon is absent the launcher behaves exactly
 * as before.
 */
object PolyQonBridge {
    const val POLYQON_PACKAGE = "com.polyqon.app"
    const val AUTHORITY = "com.polyqon.app.theme"
    const val ACTION_THEME_CHANGED = "com.polyqon.app.action.THEME_CHANGED"
    const val PREFS = "polyqon_bridge"
    const val KEY_PALETTE = "palette_json"
    const val KEY_VERSION = "palette_version"
    const val KEY_APPLIED_VERSION = "applied_version"
    private const val TAG = "PolyQonBridge"

    private val main = Handler(Looper.getMainLooper())
    private var observer: ContentObserver? = null
    private var observerContext: Context? = null
    private var pending: Runnable? = null
    private var lastAppliedVersion: Int = -1

    fun isInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(POLYQON_PACKAGE, 0)
        true
    } catch (_: Throwable) {
        false
    }

    fun start(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        lastAppliedVersion = prefs.getInt(KEY_APPLIED_VERSION, -1)
        if (BuildConfig.DEBUG) Log.d(TAG, "start installed=${isInstalled(context)} applied=$lastAppliedVersion")
        if (!isInstalled(context)) return
        restoreLast(context)?.let {
            if (it.version > lastAppliedVersion) {
                if (BuildConfig.DEBUG) Log.d(TAG, "restoring palette v${it.version} primary=${it.primary}")
                apply(context, it, reload = false)
            }
        }
        registerObserver(context)
        refresh(context)
    }

    fun stop(context: Context) {
        pending?.let { main.removeCallbacks(it) }
        pending = null
        val registered = observer
        val registeredContext = observerContext ?: context.applicationContext
        if (registered != null) {
            runCatching { registeredContext.contentResolver.unregisterContentObserver(registered) }
        }
        observer = null
        observerContext = null
    }

    /** Recreate the launcher on the main thread from any caller thread. */
    fun recreateOnMain() {
        main.post {
            runCatching {
                val launcher = UnboltHomeLauncher.instance
                if (launcher != null && !launcher.isDestroyed) {
                    launcher.recreateIfNotScheduled()
                }
            }
        }
    }

    fun refresh(context: Context): Boolean {
        val palette = readFromProvider(context)
        if (BuildConfig.DEBUG) Log.d(TAG, "refresh palette=${palette?.version} last=$lastAppliedVersion")
        if (palette == null) return false
        if (palette.version <= lastAppliedVersion) return false
        apply(context, palette, reload = true)
        return true
    }

    fun apply(context: Context, palette: PolyQonPalette, reload: Boolean = true) {
        if (BuildConfig.DEBUG) Log.d(TAG, "apply v${palette.version} primary=${palette.primary} shape=${palette.iconShape}")
        lastAppliedVersion = palette.version
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PALETTE, palette.toJson())
            .putInt(KEY_VERSION, palette.version)
            .putInt(KEY_APPLIED_VERSION, palette.version)
            .apply()

        val prefs2 = PreferenceManager2.getInstance(context)
        prefs2.accentColor.setBlocking(ColorOption.CustomColor(palette.primary))
        prefs2.colorStyle.setBlocking(Content)
        palette.iconShape?.let { shape ->
            IconShape.fromString(shape, context)?.let { prefs2.iconShape.setBlocking(it) }
        }

        if (reload) {
            recreateOnMain()
        }
    }

    fun restoreLast(context: Context): PolyQonPalette? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return PolyQonPalette.fromJson(prefs.getString(KEY_PALETTE, null))
    }

    fun readFromProvider(context: Context): PolyQonPalette? {
        if (!isInstalled(context)) return null
        return try {
            context.contentResolver.query(
                Uri.parse("content://$AUTHORITY/theme"),
                null,
                null,
                null,
                null,
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                fun int(name: String): Int = cursor.getColumnIndex(name).takeIf { it >= 0 }
                    ?.let { cursor.getInt(it) } ?: 0
                fun long(name: String): Long = cursor.getColumnIndex(name).takeIf { it >= 0 }
                    ?.let { cursor.getLong(it) } ?: 0L
                fun str(name: String): String? = cursor.getColumnIndex(name).takeIf { it >= 0 }
                    ?.let { cursor.getString(it) }
                PolyQonPalette(
                    version = int("version").coerceAtLeast(1),
                    seed = int("seed"),
                    primary = int("primary"),
                    secondary = int("secondary"),
                    tertiary = int("tertiary"),
                    neutral = int("neutral"),
                    neutralVariant = int("neutral_variant"),
                    background = int("background"),
                    surface = int("surface"),
                    onSurface = int("on_surface"),
                    iconShape = str("icon_shape"),
                    fontFamily = str("font_family"),
                    source = str("source") ?: "polyqon",
                    updatedAt = long("updated_at"),
                )
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun registerObserver(context: Context) {
        if (observer != null) return
        val appContext = context.applicationContext
        val obs = object : ContentObserver(main) {
            override fun onChange(selfChange: Boolean, uri: Uri?) {
                pending?.let { main.removeCallbacks(it) }
                val run = Runnable { runCatching { refresh(appContext) } }
                pending = run
                main.postDelayed(run, 300L)
            }
        }
        val registered = runCatching {
            appContext.contentResolver.registerContentObserver(
                Uri.parse("content://$AUTHORITY/theme"),
                true,
                obs,
            )
        }.isSuccess
        if (registered) {
            observer = obs
            observerContext = appContext
        } else {
            Log.w(TAG, "could not register PolyQon theme observer")
        }
    }
}
