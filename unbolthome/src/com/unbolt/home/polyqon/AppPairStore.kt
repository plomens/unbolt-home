// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.polyqon

import android.content.Context
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import org.json.JSONArray
import org.json.JSONObject

data class AppPair(
    val id: String,
    val first: String,
    val second: String,
    val label: String,
)

/** Local list of app-pair shortcuts so a pair can be renamed or removed. */
object AppPairStore {
    private const val PREFS = "app_pairs"
    private const val KEY = "pairs"

    fun list(context: Context): List<AppPair> {
        val raw = prefs(context).getString(KEY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val json = array.optJSONObject(index) ?: continue
                    val first = json.optString("first")
                    val second = json.optString("second")
                    if (first.isBlank() || second.isBlank()) continue
                    add(
                        AppPair(
                            id = json.optString("id", UUID.randomUUID().toString()),
                            first = first,
                            second = second,
                            label = json.optString("label").takeIf { it.isNotBlank() }
                                ?: "$first + $second",
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun observe(context: Context): Flow<List<AppPair>> = callbackFlow {
        val prefs = prefs(context)
        fun send() {
            trySend(list(context))
        }
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == null || key == KEY) send()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        send()
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun add(context: Context, pair: AppPair) {
        val updated = list(context).filterNot { it.id == pair.id } + pair
        write(context, updated)
    }

    fun update(context: Context, pair: AppPair) {
        val updated = list(context).map { if (it.id == pair.id) pair else it }
        write(context, updated)
    }

    fun remove(context: Context, id: String) {
        write(context, list(context).filterNot { it.id == id })
    }

    private fun write(context: Context, pairs: List<AppPair>) {
        val array = JSONArray()
        pairs.forEach { pair ->
            array.put(
                JSONObject().apply {
                    put("id", pair.id)
                    put("first", pair.first)
                    put("second", pair.second)
                    put("label", pair.label)
                },
            )
        }
        prefs(context).edit().putString(KEY, array.toString()).commit()
    }

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}

/**
 * Exactly-two selection used by both the dialog and the unit tests. Keeping the
 * limit in one place avoids the "third item stays checked" bug.
 */
class AppPairSelection(private val limit: Int = 2) {
    private val selected = linkedSetOf<Int>()

    val indices: Set<Int> get() = selected.toSet()
    val count: Int get() = selected.size
    val isValid: Boolean get() = selected.size == limit

    sealed interface Toggle {
        data object Added : Toggle
        data object Removed : Toggle
        data class Rejected(val limit: Int) : Toggle
    }

    fun toggle(index: Int, checked: Boolean): Toggle {
        if (!checked) {
            selected.remove(index)
            return Toggle.Removed
        }
        if (index in selected) return Toggle.Added
        if (selected.size >= limit) return Toggle.Rejected(limit)
        selected.add(index)
        return Toggle.Added
    }

    fun clear() = selected.clear()
}
