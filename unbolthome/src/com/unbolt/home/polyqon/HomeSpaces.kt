// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import com.unbolt.home.launcher.R
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.util.decodeSampledBitmapFromFile
import com.patrykmichalik.opto.core.setBlocking
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Spaces are named layout presets. A Space stores the home grid, dock, page
 * dots, search-bar position, icon labels, rounded-widget setting, icon pack and
 * a downscaled copy of the current wallpaper.
 *
 * It deliberately does not store app positions, widgets, folders, gestures or
 * PolyQon state.
 */
object HomeSpaces {
    private const val PREFS = "home_spaces"
    private const val ACTIVE_SLOT = "active_slot"
    private const val ACTIVE_AT = "active_at"
    private const val UNDO_JSON = "undo_json"
    private const val UNDO_ACTIVE_SLOT = "undo_active_slot"
    private const val UNDO_AT = "undo_at"
    private const val MAX_WALLPAPER_EDGE = 1440

    const val SLOT_COUNT = 3
    val names = listOf("Work", "Evening", "Minimal")

    data class SpaceInfo(
        val slot: Int,
        val name: String,
        val savedAt: Long,
        val wallpaper: Boolean,
        val layout: Layout?,
    )

    sealed interface SaveResult {
        data class Success(
            val name: String,
            val wallpaperSaved: Boolean,
            val wallpaperError: String?,
        ) : SaveResult

        data class Failure(val message: String) : SaveResult
    }

    sealed interface ApplyResult {
        data class Success(
            val name: String,
            val wallpaperApplied: Boolean,
            val wallpaperError: String?,
            val undoAvailable: Boolean,
            val undoWallpaperStored: Boolean,
        ) : ApplyResult

        data class Empty(val name: String) : ApplyResult
        data class Invalid(val name: String, val message: String) : ApplyResult
        data class Failure(val message: String) : ApplyResult
    }

    sealed interface UndoResult {
        data class Success(
            val wallpaperRestored: Boolean,
            val wallpaperError: String?,
        ) : UndoResult

        data object NoSnapshot : UndoResult
        data class Failure(val message: String) : UndoResult
    }

    data class Layout(
        val workspaceColumns: Int,
        val workspaceRows: Int,
        val hotseatColumns: Int,
        val hotseatRows: Int,
        val dockPages: Int,
        val alwaysShowPageIndicator: Boolean,
        val oneUiPageIndicator: Boolean,
        val pageIndicatorHeightFactor: Float,
        val searchBarAtBottom: Boolean,
        val roundedWidgets: Boolean,
        val showIconLabelsOnHomeScreen: Boolean,
        val iconPackPackage: String,
    ) {
        fun toJson(name: String, savedAt: Long, wallpaper: Boolean): JSONObject = JSONObject().apply {
            put("name", name)
            put("savedAt", savedAt)
            put("workspaceColumns", workspaceColumns)
            put("workspaceRows", workspaceRows)
            put("hotseatColumns", hotseatColumns)
            put("hotseatRows", hotseatRows)
            put("dockPages", dockPages)
            put("alwaysShowPageIndicator", alwaysShowPageIndicator)
            put("oneUiPageIndicator", oneUiPageIndicator)
            put("pageIndicatorHeightFactor", pageIndicatorHeightFactor.toDouble())
            put("searchBarAtBottom", searchBarAtBottom)
            put("roundedWidgets", roundedWidgets)
            put("showIconLabelsOnHomeScreen", showIconLabelsOnHomeScreen)
            put("iconPackPackage", iconPackPackage)
            put("wallpaper", wallpaper)
        }

        companion object {
            /**
             * Strict parser. A slot that is missing a field or has a bad range
             * is rejected rather than silently filled with defaults.
             */
            fun fromJson(json: JSONObject): Layout = Layout(
                workspaceColumns = json.readInt("workspaceColumns", 1, 20),
                workspaceRows = json.readInt("workspaceRows", 1, 20),
                hotseatColumns = json.readInt("hotseatColumns", 1, 20),
                hotseatRows = json.readInt("hotseatRows", 1, 2),
                dockPages = json.readInt("dockPages", 1, 10),
                alwaysShowPageIndicator = json.readBoolean("alwaysShowPageIndicator"),
                oneUiPageIndicator = json.readBoolean("oneUiPageIndicator"),
                pageIndicatorHeightFactor = json.readFloat("pageIndicatorHeightFactor", 0.4f, 1.5f),
                searchBarAtBottom = json.readBoolean("searchBarAtBottom"),
                roundedWidgets = json.readBoolean("roundedWidgets"),
                showIconLabelsOnHomeScreen = json.readBoolean("showIconLabelsOnHomeScreen"),
                iconPackPackage = json.readString("iconPackPackage", maxLength = 255),
            )
        }
    }

    fun has(context: Context, slot: Int): Boolean = slotJson(context, slot) != null

    fun activeSlot(context: Context): Int = prefs(context).getInt(ACTIVE_SLOT, -1).takeIf { it in 0 until SLOT_COUNT } ?: -1

    fun activeAt(context: Context): Long = prefs(context).getLong(ACTIVE_AT, 0L)

    fun canUndo(context: Context): Boolean = prefs(context).contains(UNDO_JSON)

    fun undoAt(context: Context): Long = prefs(context).getLong(UNDO_AT, 0L)

    fun info(context: Context, slot: Int): SpaceInfo? {
        val json = slotJson(context, slot) ?: return null
        val name = json.optString("name").takeIf { it.isNotBlank() } ?: names[slot]
        return SpaceInfo(
            slot = slot,
            name = name,
            savedAt = json.optLong("savedAt", 0L),
            wallpaper = json.optBoolean("wallpaper", false) && wallpaperFile(context, slot).exists(),
            layout = runCatching { Layout.fromJson(json) }.getOrNull(),
        )
    }

    fun all(context: Context): List<SpaceInfo> = (0 until SLOT_COUNT).mapNotNull { info(context, it) }

    fun name(context: Context, slot: Int): String = info(context, slot)?.name ?: names[slot]

    fun currentLayout(context: Context): Layout {
        val prefs = PreferenceManager.getInstance(context)
        val p2 = PreferenceManager2.getInstance(context)
        return Layout(
            workspaceColumns = prefs.workspaceColumns.get(),
            workspaceRows = prefs.workspaceRows.get(),
            hotseatColumns = prefs.hotseatColumns.get(),
            hotseatRows = prefs.hotseatRows.get(),
            dockPages = prefs.dockPages.get(),
            alwaysShowPageIndicator = p2.alwaysShowPageIndicator.firstCached(),
            oneUiPageIndicator = p2.oneUiPageIndicator.firstCached(),
            pageIndicatorHeightFactor = p2.pageIndicatorHeightFactor.firstCached(),
            searchBarAtBottom = p2.searchBarAtBottom.firstCached(),
            roundedWidgets = p2.roundedWidgets.firstCached(),
            showIconLabelsOnHomeScreen = p2.showIconLabelsOnHomeScreen.firstCached(),
            iconPackPackage = prefs.iconPackPackage.get(),
        )
    }

    suspend fun save(context: Context, slot: Int): SaveResult = withContext(Dispatchers.IO) {
        if (slot !in 0 until SLOT_COUNT) return@withContext SaveResult.Failure("Unknown Space")
        try {
            val previous = slotJson(context, slot)
            val name = previous?.optString("name")?.takeIf { it.isNotBlank() } ?: names[slot]
            val layout = currentLayout(context)
            val wallpaperFile = wallpaperFile(context, slot)
            val wallpaper = captureCurrentWallpaper(context, wallpaperFile)
            if (!wallpaper.saved) wallpaperFile.delete()
            val json = layout.toJson(
                name = name,
                savedAt = System.currentTimeMillis(),
                wallpaper = wallpaper.saved,
            )
            prefs(context).edit().putString("slot_$slot", json.toString()).commit()
            if (activeSlot(context) == slot) {
                prefs(context).edit().putLong(ACTIVE_AT, System.currentTimeMillis()).commit()
            }
            SaveResult.Success(
                name = name,
                wallpaperSaved = wallpaper.saved,
                wallpaperError = wallpaper.error,
            )
        } catch (t: Throwable) {
            SaveResult.Failure(context.getString(R.string.spaces_error_save))
        }
    }

    suspend fun apply(context: Context, slot: Int): ApplyResult = withContext(Dispatchers.IO) {
        if (slot !in 0 until SLOT_COUNT) return@withContext ApplyResult.Empty(names[slot])
        val raw = prefs(context).getString("slot_$slot", null)
            ?: return@withContext ApplyResult.Empty(names[slot])
        val json = runCatching { JSONObject(raw) }.getOrElse {
            return@withContext ApplyResult.Invalid(names[slot], context.getString(R.string.spaces_error_invalid_json))
        }
        val name = json.optString("name").takeIf { it.isNotBlank() } ?: names[slot]
        val layout = try {
            Layout.fromJson(json)
        } catch (t: Throwable) {
            return@withContext ApplyResult.Invalid(name, context.getString(R.string.spaces_error_incomplete))
        }

        try {
            val hasWallpaper = json.optBoolean("wallpaper", false) && wallpaperFile(context, slot).exists()
            val undoWallpaper = if (hasWallpaper) {
                captureCurrentWallpaper(context, undoWallpaperFile(context)).saved
            } else {
                undoWallpaperFile(context).delete()
                false
            }
            val snapshot = currentLayout(context).toJson(
                name = "",
                savedAt = System.currentTimeMillis(),
                wallpaper = hasWallpaper && undoWallpaper,
            )
            prefs(context).edit()
                .putString(UNDO_JSON, snapshot.toString())
                .putInt(UNDO_ACTIVE_SLOT, activeSlot(context))
                .putLong(UNDO_AT, System.currentTimeMillis())
                .commit()

            applyLayout(context, layout)

            var wallpaperApplied = false
            var wallpaperError: String? = null
            if (hasWallpaper) {
                try {
                    val bitmap = decodeWallpaperForSet(context, wallpaperFile(context, slot))
                    if (bitmap == null) {
                        wallpaperError = context.getString(R.string.spaces_error_wallpaper_read)
                    } else {
                        try {
                            WallpaperManager.getInstance(context)
                                .setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                            wallpaperApplied = true
                        } finally {
                            bitmap.recycle()
                        }
                    }
                } catch (t: Throwable) {
                    wallpaperError = context.getString(R.string.spaces_error_wallpaper)
                }
            }
            prefs(context).edit()
                .putInt(ACTIVE_SLOT, slot)
                .putLong(ACTIVE_AT, System.currentTimeMillis())
                .commit()
            PolyQonBridge.recreateOnMain()
            ApplyResult.Success(
                name = name,
                wallpaperApplied = wallpaperApplied,
                wallpaperError = wallpaperError,
                undoAvailable = true,
                undoWallpaperStored = undoWallpaper,
            )
        } catch (t: Throwable) {
            ApplyResult.Failure(context.getString(R.string.spaces_error_apply))
        }
    }

    suspend fun undo(context: Context): UndoResult = withContext(Dispatchers.IO) {
        val raw = prefs(context).getString(UNDO_JSON, null)
            ?: return@withContext UndoResult.NoSnapshot
        val json = runCatching { JSONObject(raw) }.getOrElse {
            clearUndo(context)
            return@withContext UndoResult.Failure(context.getString(R.string.spaces_error_undo_invalid_json))
        }
        val layout = try {
            Layout.fromJson(json)
        } catch (t: Throwable) {
            clearUndo(context)
            return@withContext UndoResult.Failure(context.getString(R.string.spaces_error_undo_incomplete))
        }

        try {
            applyLayout(context, layout)
            var wallpaperRestored = false
            var wallpaperError: String? = null
            if (json.optBoolean("wallpaper", false)) {
                val file = undoWallpaperFile(context)
                try {
                    val bitmap = decodeWallpaperForSet(context, file)
                    if (bitmap == null) {
                        wallpaperError = context.getString(R.string.spaces_error_undo_wallpaper_read)
                    } else {
                        try {
                            WallpaperManager.getInstance(context)
                                .setBitmap(bitmap, null, true, WallpaperManager.FLAG_SYSTEM)
                            wallpaperRestored = true
                        } finally {
                            bitmap.recycle()
                        }
                    }
                } catch (t: Throwable) {
                    wallpaperError = context.getString(R.string.spaces_error_undo_wallpaper_restore)
                }
            }
            val previousActive = prefs(context).getInt(UNDO_ACTIVE_SLOT, -1)
                .takeIf { it in 0 until SLOT_COUNT } ?: -1
            prefs(context).edit()
                .putInt(ACTIVE_SLOT, previousActive)
                .putLong(ACTIVE_AT, if (previousActive >= 0) System.currentTimeMillis() else 0L)
                .commit()
            clearUndo(context)
            PolyQonBridge.recreateOnMain()
            UndoResult.Success(wallpaperRestored, wallpaperError)
        } catch (t: Throwable) {
            UndoResult.Failure(context.getString(R.string.spaces_error_undo))
        }
    }

    fun rename(context: Context, slot: Int, newName: String): Boolean {
        if (slot !in 0 until SLOT_COUNT) return false
        val trimmed = newName.trim().take(40)
        if (trimmed.isEmpty()) return false
        val json = slotJson(context, slot) ?: return false
        json.put("name", trimmed)
        return prefs(context).edit().putString("slot_$slot", json.toString()).commit()
    }

    fun delete(context: Context, slot: Int): Boolean {
        if (slot !in 0 until SLOT_COUNT) return false
        wallpaperFile(context, slot).delete()
        val editor = prefs(context).edit().remove("slot_$slot")
        if (activeSlot(context) == slot) {
            editor.putInt(ACTIVE_SLOT, -1).putLong(ACTIVE_AT, 0L)
        }
        return editor.commit()
    }

    /** Raw slot JSON, used by the settings-profile exporter and the undo snapshot. */
    fun readSlots(context: Context): JSONObject = JSONObject().apply {
        for (slot in 0 until SLOT_COUNT) {
            slotJson(context, slot)?.let { put("slot_$slot", it.toString()) }
        }
    }

    /**
     * Replace the saved slots from an imported profile. External profiles do
     * not carry the wallpaper PNGs, so [stripWallpapers] removes that claim.
     * Wallpaper files are intentionally left on disk so an undo can bring a
     * previous Space's wallpaper back.
     */
    fun importSlots(context: Context, spaces: JSONObject, stripWallpapers: Boolean) {
        val editor = prefs(context).edit()
        val active = activeSlot(context)
        for (slot in 0 until SLOT_COUNT) {
            val key = "slot_$slot"
            if (!spaces.has(key) || spaces.isNull(key)) {
                editor.remove(key)
                continue
            }
            val value = spaces.get(key)
            val json = when (value) {
                is String -> if (value.isBlank()) null else JSONObject(value)
                is JSONObject -> value
                else -> throw IllegalArgumentException("$key must be a JSON object or string")
            }
            if (json == null) {
                editor.remove(key)
                continue
            }
            Layout.fromJson(json)
            val copy = JSONObject(json.toString())
            if (stripWallpapers) copy.put("wallpaper", false)
            if (!copy.has("name") || copy.optString("name").isBlank()) {
                copy.put("name", names[slot])
            }
            if (!copy.has("savedAt")) copy.put("savedAt", System.currentTimeMillis())
            editor.putString(key, copy.toString())
        }
        if (!spaces.has("slot_$active")) {
            editor.putInt(ACTIVE_SLOT, -1).putLong(ACTIVE_AT, 0L)
        }
        if (!editor.commit()) throw IllegalStateException("Could not save the imported Spaces")
    }

    fun validateSlot(slotJson: String): String? = runCatching {
        Layout.fromJson(JSONObject(slotJson))
    }.exceptionOrNull()?.message

    /**
     * Preference writes must happen on the main thread. Callers may be on IO
     * because they have just parsed a Space or decoded a wallpaper; this
     * switches for the settings write and then returns to the caller's thread.
     */
    internal suspend fun applyLayout(context: Context, layout: Layout) = withContext(Dispatchers.Main) {
        val prefs = PreferenceManager.getInstance(context)
        val p2 = PreferenceManager2.getInstance(context)
        prefs.workspaceColumns.set(layout.workspaceColumns)
        prefs.workspaceRows.set(layout.workspaceRows)
        prefs.hotseatColumns.set(layout.hotseatColumns)
        prefs.hotseatRows.set(layout.hotseatRows)
        prefs.dockPages.set(layout.dockPages)
        p2.alwaysShowPageIndicator.setBlocking(layout.alwaysShowPageIndicator)
        p2.oneUiPageIndicator.setBlocking(layout.oneUiPageIndicator)
        p2.pageIndicatorHeightFactor.setBlocking(layout.pageIndicatorHeightFactor)
        p2.searchBarAtBottom.setBlocking(layout.searchBarAtBottom)
        p2.roundedWidgets.setBlocking(layout.roundedWidgets)
        p2.showIconLabelsOnHomeScreen.setBlocking(layout.showIconLabelsOnHomeScreen)
        prefs.iconPackPackage.set(layout.iconPackPackage)
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun slotJson(context: Context, slot: Int): JSONObject? {
        if (slot !in 0 until SLOT_COUNT) return null
        val raw = prefs(context).getString("slot_$slot", null) ?: return null
        return runCatching { JSONObject(raw) }.getOrNull()
    }

    private fun wallpaperFile(context: Context, slot: Int): File = File(context.filesDir, "spaces/wallpaper_$slot.png").apply { parentFile?.mkdirs() }

    private fun undoWallpaperFile(context: Context): File = File(context.filesDir, "spaces/undo_wallpaper.png").apply { parentFile?.mkdirs() }

    /**
     * A Space wallpaper is stored full-resolution (1856 x 2160 and up = 16 MB as ARGB_8888).
     * Decode it sampled to the display size and without alpha, so applying or undoing a Space
     * never allocates the source size for an image the system immediately crops to the screen.
     * Always called from a coroutine on [Dispatchers.IO].
     */
    private fun decodeWallpaperForSet(context: Context, file: File): Bitmap? {
        if (!file.exists()) return null
        val dm = context.resources.displayMetrics
        return decodeSampledBitmapFromFile(
            file.absolutePath,
            dm.widthPixels.coerceAtLeast(1),
            dm.heightPixels.coerceAtLeast(1),
            opaque = true,
        )
    }

    private fun clearUndo(context: Context) {
        undoWallpaperFile(context).delete()
        prefs(context).edit()
            .remove(UNDO_JSON)
            .remove(UNDO_ACTIVE_SLOT)
            .remove(UNDO_AT)
            .commit()
    }

    private data class WallpaperCapture(val saved: Boolean, val error: String? = null)

    @SuppressLint("MissingPermission")
    private fun captureCurrentWallpaper(context: Context, target: File): WallpaperCapture {
        // The manifest declares wallpaper access; the system may still return
        // null or throw when media permission has not been granted. Both are
        // reported to the caller instead of being treated as success.
        var bitmap: Bitmap? = null
        return try {
            val manager = WallpaperManager.getInstance(context)
            val drawable = runCatching { manager.drawable }.getOrNull()
            bitmap = when {
                drawable != null &&
                    drawable.intrinsicWidth > 0 &&
                    drawable.intrinsicHeight > 0 -> drawScaled(drawable)

                else -> runCatching { manager.getBitmap() }.getOrNull()?.let(::scaleDown)
            }
            if (bitmap == null) {
                target.delete()
                WallpaperCapture(false, "The system wallpaper could not be read")
            } else {
                target.parentFile?.mkdirs()
                FileOutputStream(target).use { out ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                        throw IllegalStateException("The wallpaper could not be compressed")
                    }
                }
                WallpaperCapture(true)
            }
        } catch (t: Throwable) {
            target.delete()
            WallpaperCapture(false, context.getString(R.string.spaces_error_wallpaper_capture))
        } finally {
            bitmap?.recycle()
        }
    }

    private fun drawScaled(drawable: Drawable): Bitmap {
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        val scale = min(1f, MAX_WALLPAPER_EDGE.toFloat() / max(width, height).toFloat())
        val targetWidth = max(1, (width * scale).roundToInt())
        val targetHeight = max(1, (height * scale).roundToInt())
        val bitmap = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, targetWidth, targetHeight)
        drawable.draw(canvas)
        return bitmap
    }

    private fun scaleDown(bitmap: Bitmap): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        if (largest <= MAX_WALLPAPER_EDGE) return bitmap
        val scale = MAX_WALLPAPER_EDGE.toFloat() / largest.toFloat()
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            max(1, (bitmap.width * scale).roundToInt()),
            max(1, (bitmap.height * scale).roundToInt()),
            true,
        )
        if (scaled !== bitmap) bitmap.recycle()
        return scaled
    }
}

private fun JSONObject.requireKey(key: String): Any {
    if (!has(key) || isNull(key)) throw IllegalArgumentException("Missing $key")
    return get(key)
}

internal fun JSONObject.readInt(key: String, min: Int, max: Int): Int {
    val value = requireKey(key)
    if (value !is Number) throw IllegalArgumentException("$key must be a whole number")
    val number = value.toDouble()
    if (number % 1.0 != 0.0 || number < min || number > max) {
        throw IllegalArgumentException("$key must be a whole number from $min to $max")
    }
    return number.toInt()
}

internal fun JSONObject.readFloat(key: String, min: Float, max: Float): Float {
    val value = requireKey(key)
    if (value !is Number) throw IllegalArgumentException("$key must be a number")
    val number = value.toFloat()
    if (number < min || number > max) {
        throw IllegalArgumentException("$key must be a number from $min to $max")
    }
    return number
}

internal fun JSONObject.readBoolean(key: String): Boolean {
    val value = requireKey(key)
    if (value !is Boolean) throw IllegalArgumentException("$key must be true or false")
    return value
}

internal fun JSONObject.readString(key: String, maxLength: Int): String {
    val value = requireKey(key)
    if (value !is String) throw IllegalArgumentException("$key must be text")
    if (value.length > maxLength) throw IllegalArgumentException("$key is too long")
    return value
}
