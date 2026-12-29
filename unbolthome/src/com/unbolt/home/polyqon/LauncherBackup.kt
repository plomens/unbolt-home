// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Portable JSON settings profile.
 *
 * The profile carries layout settings and the saved Spaces *layout* metadata.
 * Space wallpaper PNGs live in `files/spaces/wallpaper_*.png` and are not part
 * of a JSON file; the UI says so and the exporter removes the wallpaper claim.
 */
object LauncherBackup {
    const val SCHEMA = 1
    const val MAX_PROFILE_BYTES = 512 * 1024

    sealed interface ProfileError {
        data object Empty : ProfileError
        data object TooLarge : ProfileError
        data object InvalidJson : ProfileError
        data object MissingSchema : ProfileError
        data class UnsupportedSchema(val schema: Int) : ProfileError
        data class MissingKey(val key: String) : ProfileError
        data class WrongType(val key: String) : ProfileError
        data class OutOfRange(val key: String, val range: String) : ProfileError
        data class InvalidSpace(val slot: Int, val detail: String) : ProfileError
        data class Io(val message: String?) : ProfileError
    }

    data class SettingsProfile(
        val layout: HomeSpaces.Layout,
        val spaces: JSONObject,
    )

    sealed interface ImportResult {
        data class Success(val spaceCount: Int) : ImportResult
        data class Failure(val error: ProfileError) : ImportResult
    }

    sealed interface ReadResult {
        data class Success(val text: String) : ReadResult
        data class Failure(val error: ProfileError) : ReadResult
    }

    fun exportFileName(date: Date = Date()): String = "unbolt-home-settings-${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)}.json"

    fun export(context: Context): String = buildProfile(context, keepWallpaperClaims = false)

    /** Internal safety snapshot. Keeps wallpaper claims so Undo can restore them. */
    fun capture(context: Context): String = buildProfile(context, keepWallpaperClaims = true)

    private fun buildProfile(context: Context, keepWallpaperClaims: Boolean): String {
        val layout = HomeSpaces.currentLayout(context)
        val root = layout.toJson(name = "", savedAt = 0L, wallpaper = false).apply {
            remove("name")
            remove("savedAt")
            remove("wallpaper")
            put("schema", SCHEMA)
        }
        val spaces = JSONObject()
        val raw = HomeSpaces.readSlots(context)
        val keys = raw.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val slot = raw.optJSONObject(key) ?: run {
                val text = raw.optString(key, null) ?: continue
                runCatching { JSONObject(text) }.getOrNull()
            } ?: continue
            val copy = JSONObject(slot.toString())
            if (!keepWallpaperClaims) copy.put("wallpaper", false)
            spaces.put(key, copy.toString())
        }
        root.put("spaces", spaces)
        return root.toString(2)
    }

    suspend fun importProfile(context: Context, text: String): ImportResult = withContext(Dispatchers.IO) {
        val profile = when (val result = validateProfile(text, stripWallpapers = true)) {
            is ProfileValidation.Success -> result.profile
            is ProfileValidation.Failure -> return@withContext ImportResult.Failure(result.error)
        }
        try {
            SettingsUndoStore.save(context, capture(context))
            HomeSpaces.applyLayout(context, profile.layout)
            HomeSpaces.importSlots(context, profile.spaces, stripWallpapers = true)
            PolyQonBridge.recreateOnMain()
            ImportResult.Success(profile.spaces.length())
        } catch (t: Throwable) {
            ImportResult.Failure(ProfileError.Io(t.message))
        }
    }

    suspend fun undoLastImport(context: Context): ImportResult = withContext(Dispatchers.IO) {
        val text = SettingsUndoStore.read(context)
            ?: return@withContext ImportResult.Failure(ProfileError.MissingKey("undo"))
        val profile = when (val result = validateProfile(text, stripWallpapers = false)) {
            is ProfileValidation.Success -> result.profile

            is ProfileValidation.Failure -> {
                SettingsUndoStore.clear(context)
                return@withContext ImportResult.Failure(result.error)
            }
        }
        try {
            HomeSpaces.applyLayout(context, profile.layout)
            HomeSpaces.importSlots(context, profile.spaces, stripWallpapers = false)
            SettingsUndoStore.clear(context)
            PolyQonBridge.recreateOnMain()
            ImportResult.Success(profile.spaces.length())
        } catch (t: Throwable) {
            ImportResult.Failure(ProfileError.Io(t.message))
        }
    }

    /**
     * Read at most [MAX_PROFILE_BYTES] from a document. The size cap is applied
     * to the bytes actually read, not to metadata the provider may lie about.
     */
    suspend fun readProfileText(
        context: Context,
        uri: Uri,
        maxBytes: Int = MAX_PROFILE_BYTES,
    ): ReadResult = withContext(Dispatchers.IO) {
        var stream: InputStream? = null
        try {
            stream = context.contentResolver.openInputStream(uri)
                ?: return@withContext ReadResult.Failure(ProfileError.Io("The file could not be opened"))
            stream.buffered().use { input ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext ReadResult.Failure(ProfileError.TooLarge)
                    }
                    output.write(buffer, 0, read)
                }
                val text = output.toString(Charsets.UTF_8.name())
                if (text.isBlank()) {
                    ReadResult.Failure(ProfileError.Empty)
                } else {
                    ReadResult.Success(text)
                }
            }
        } catch (t: Throwable) {
            ReadResult.Failure(ProfileError.Io(t.message))
        } finally {
            runCatching { stream?.close() }
        }
    }

    sealed interface ProfileValidation {
        data class Success(val profile: SettingsProfile) : ProfileValidation
        data class Failure(val error: ProfileError) : ProfileValidation
    }

    fun validateProfile(text: String, stripWallpapers: Boolean = true): ProfileValidation {
        if (text.isBlank()) return ProfileValidation.Failure(ProfileError.Empty)
        val root = try {
            JSONObject(text)
        } catch (t: Throwable) {
            return ProfileValidation.Failure(ProfileError.InvalidJson)
        }

        if (!root.has("schema") || root.isNull("schema")) {
            return ProfileValidation.Failure(ProfileError.MissingSchema)
        }
        val schemaValue = root.get("schema")
        if (schemaValue !is Number || schemaValue.toDouble() % 1.0 != 0.0) {
            return ProfileValidation.Failure(ProfileError.WrongType("schema"))
        }
        val schema = schemaValue.toInt()
        if (schema != SCHEMA) {
            return ProfileValidation.Failure(ProfileError.UnsupportedSchema(schema))
        }

        val layout = try {
            HomeSpaces.Layout.fromJson(root)
        } catch (t: Throwable) {
            return ProfileValidation.Failure(toProfileError(t))
        }

        if (!root.has("spaces") || root.isNull("spaces")) {
            return ProfileValidation.Failure(ProfileError.MissingKey("spaces"))
        }
        val spaces = root.get("spaces")
        if (spaces !is JSONObject) {
            return ProfileValidation.Failure(ProfileError.WrongType("spaces"))
        }

        val cleaned = JSONObject()
        for (slot in 0 until HomeSpaces.SLOT_COUNT) {
            val key = "slot_$slot"
            if (!spaces.has(key) || spaces.isNull(key)) continue
            val value = spaces.get(key)
            val slotObject = when (value) {
                is JSONObject -> value

                is String -> {
                    if (value.isBlank()) continue
                    try {
                        JSONObject(value)
                    } catch (t: Throwable) {
                        return ProfileValidation.Failure(
                            ProfileError.InvalidSpace(slot, "The Space is not valid JSON"),
                        )
                    }
                }

                else -> return ProfileValidation.Failure(ProfileError.WrongType("spaces.$key"))
            }
            try {
                HomeSpaces.Layout.fromJson(slotObject)
            } catch (t: Throwable) {
                return ProfileValidation.Failure(
                    ProfileError.InvalidSpace(slot, t.message ?: "The Space is incomplete"),
                )
            }
            val copy = JSONObject(slotObject.toString())
            if (stripWallpapers) copy.put("wallpaper", false)
            if (!copy.has("name") || copy.isNull("name")) {
                copy.put("name", HomeSpaces.names[slot])
            } else if (copy.get("name") !is String) {
                return ProfileValidation.Failure(ProfileError.WrongType("spaces.$key.name"))
            }
            if (copy.has("savedAt") && copy.get("savedAt") !is Number) {
                return ProfileValidation.Failure(ProfileError.WrongType("spaces.$key.savedAt"))
            }
            cleaned.put(key, copy.toString())
        }

        return ProfileValidation.Success(SettingsProfile(layout, cleaned))
    }

    private fun toProfileError(t: Throwable): ProfileError {
        val message = t.message ?: return ProfileError.InvalidJson
        val key = message.removePrefix("Missing ").substringBefore(' ').trim()
        return when {
            message.startsWith("Missing ") -> ProfileError.MissingKey(key)

            message.contains("whole number from") || message.contains("number from") -> {
                val range = message.substringAfterLast("from ").trim()
                ProfileError.OutOfRange(key, range)
            }

            message.contains("must be") -> ProfileError.WrongType(key)

            else -> ProfileError.InvalidJson
        }
    }
}

/**
 * Persistent safety copy for the last JSON import. Stored outside SharedPrefs
 * so it survives the launcher recreate that follows an import.
 */
object SettingsUndoStore {
    private const val FILE = "settings_profile_undo.json"

    fun save(context: Context, text: String) {
        val file = file(context)
        file.parentFile?.mkdirs()
        file.writeText(text)
    }

    fun read(context: Context): String? = file(context)
        .takeIf { it.exists() }
        ?.readText()
        ?.takeIf { it.isNotBlank() }

    fun savedAt(context: Context): Long = file(context)
        .takeIf { it.exists() }
        ?.lastModified()
        ?: 0L

    fun canUndo(context: Context): Boolean = file(context).exists()

    fun clear(context: Context) {
        file(context).delete()
    }

    private fun file(context: Context): File = File(context.filesDir, "undo/$FILE")
}
