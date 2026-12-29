/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home.preferences

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.unbolt.home.font.FontCache
import com.unbolt.home.launcher.InvariantDeviceProfile
import com.unbolt.home.launcher.LauncherPrefs
import java.util.concurrent.CopyOnWriteArraySet
import org.json.JSONObject

// NOTE (2026-11-06): the preference classes below are *nested*, not `inner`. They used to be
// `inner`, which made them non-static JVM classes; the Compose compiler cannot add its
// generated `$stable` field to an inner class, yet it still emits reads of that field at
// composable call sites, so the whole launcher died with
// `NoSuchFieldError: No field $stable ... BasePreferenceManager$StringPref` on the first
// Compose composition. Taking an explicit `manager` keeps the same semantics and gives the
// classes a real static `$stable` field. Do not turn them back into `inner` classes.
sealed class BasePreferenceManager(private val context: Context) : SharedPreferences.OnSharedPreferenceChangeListener {
    val sp: SharedPreferences = LauncherPrefs.getPrefs(context)
    val prefsMap = mutableMapOf<String, BasePref<*>>()

    private var changedPrefs: MutableSet<BasePref<*>>? = null
    private var editor: SharedPreferences.Editor? = null
    private var inBatchMode = false
        set(value) {
            if (field != value) {
                if (field) {
                    editor!!.apply()
                    editor = null
                    val tmp = changedPrefs?.let { HashSet(it) }
                    changedPrefs = null
                    if (tmp != null) {
                        tmp.forEach { it.invalidate() }
                        tmp.forEach { it.onSharedPreferenceChange() }
                    }
                }
                field = value
                if (field) {
                    editor = sp.edit()
                    changedPrefs = mutableSetOf()
                }
            }
        }
    private var activeBatchCount = 0
        set(value) {
            field = value
            inBatchMode = value > 0
        }

    fun migratePrefs(currentVersion: Int, block: (oldVersion: Int) -> Unit) {
        val oldVersion = sp.getInt("version", 9999)
        block(oldVersion)
        sp.edit {
            putInt("version", currentVersion)
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        val pref = prefsMap[key] ?: return
        val changedSet = changedPrefs
        if (changedSet != null) {
            changedSet.add(pref)
        } else {
            pref.invalidate()
            pref.onSharedPreferenceChange()
        }
    }

    fun batchEdit(block: () -> Unit) {
        try {
            activeBatchCount++
            block()
        } finally {
            activeBatchCount--
        }
    }

    // Not inline: the pref classes are nested (not inner), and the JVM inliner crashes
    // (FastAnalyzer) when a private inline member of the outer class is inlined into a
    // nested class. The lambda allocation is irrelevant next to a SharedPreferences write.
    private fun editSp(block: SharedPreferences.Editor.() -> Unit) {
        if (inBatchMode) {
            block(editor!!)
        } else {
            sp.edit { block(this) }
        }
    }

    abstract class BasePref<T>(
        protected val manager: BasePreferenceManager,
        override val key: String,
        private val primaryListener: ChangeListener?,
    ) : PrefEntry<T> {
        protected var loaded = false
        private val listeners = CopyOnWriteArraySet<PreferenceChangeListener>()

        fun invalidate() {
            loaded = false
        }

        fun onSharedPreferenceChange() {
            loaded = false
            primaryListener?.invoke()
            listeners.forEach { listener ->
                listener.onPreferenceChange()
            }
        }

        override fun addListener(listener: PreferenceChangeListener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: PreferenceChangeListener) {
            listeners.remove(listener)
        }
    }

    abstract class StringBasedPref<T>(
        manager: BasePreferenceManager,
        key: String,
        override val defaultValue: T,
        primaryListener: ChangeListener? = null,
    ) : BasePref<T>(manager, key, primaryListener) {
        private var currentValue: T? = null

        init {
            @Suppress("LeakingThis")
            manager.prefsMap[key] = this
        }

        @Suppress("UNCHECKED_CAST")
        override fun get(): T {
            if (!loaded) {
                currentValue = if (manager.sp.contains(key)) {
                    parse(manager.sp.getString(key, null)!!)
                } else {
                    defaultValue
                }
                loaded = true
            }
            return currentValue as T
        }

        override fun set(newValue: T) {
            currentValue = newValue
            manager.editSp { putString(key, stringify(newValue)) }
        }

        protected abstract fun parse(stringValue: String): T
        protected abstract fun stringify(value: T): String
    }

    class StringPref(
        manager: BasePreferenceManager,
        key: String,
        defaultValue: String,
        primaryListener: ChangeListener? = null,
    ) : StringBasedPref<String>(manager, key, defaultValue, primaryListener) {
        override fun parse(stringValue: String) = stringValue
        override fun stringify(value: String) = value
    }

    class BoolPref(
        manager: BasePreferenceManager,
        key: String,
        override val defaultValue: Boolean,
        primaryListener: ChangeListener? = null,
    ) : BasePref<Boolean>(manager, key, primaryListener) {
        private var currentValue = false

        init {
            manager.prefsMap[key] = this
        }

        override fun get(): Boolean {
            if (!loaded) {
                currentValue = manager.sp.getBoolean(key, defaultValue)
                loaded = true
            }
            return currentValue
        }

        override fun set(newValue: Boolean) {
            currentValue = newValue
            manager.editSp { putBoolean(key, newValue) }
        }
    }

    open class IntPref(
        manager: BasePreferenceManager,
        key: String,
        private val defaultValueInternal: Int,
        primaryListener: ChangeListener? = null,
    ) : BasePref<Int>(manager, key, primaryListener) {
        override val defaultValue = defaultValueInternal
        private var currentValue = 0

        init {
            @Suppress("LeakingThis")
            manager.prefsMap[key] = this
        }

        override fun get(): Int {
            if (!loaded) {
                currentValue = try {
                    manager.sp.getInt(key, defaultValueInternal)
                } catch (_: ClassCastException) {
                    manager.sp.getFloat(key, defaultValueInternal.toFloat()).toInt()
                }
                loaded = true
            }
            return currentValue
        }

        override fun set(newValue: Int) {
            currentValue = newValue
            manager.editSp { putInt(key, newValue) }
        }
    }

    class IdpIntPref(
        manager: BasePreferenceManager,
        key: String,
        private val selectDefaultValue: InvariantDeviceProfile.GridOption.() -> Int,
        primaryListener: ChangeListener? = null,
    ) : IntPref(manager, key, -1, primaryListener) {
        override val defaultValue: Int
            get() = error("unsupported")

        override fun get(): Int {
            error("unsupported")
        }

        override fun set(newValue: Int) {
            error("unsupported")
        }

        fun defaultValue(defaultGrid: InvariantDeviceProfile.GridOption): Int {
            return selectDefaultValue(defaultGrid)
        }

        fun get(defaultGrid: InvariantDeviceProfile.GridOption): Int {
            val value = super.get()
            return if (value == -1) {
                selectDefaultValue(defaultGrid)
            } else {
                value
            }
        }

        fun set(newValue: Int, defaultGrid: InvariantDeviceProfile.GridOption) {
            if (newValue == selectDefaultValue(defaultGrid)) {
                super.set(-1)
            } else {
                super.set(newValue)
            }
        }
    }

    class FloatPref(
        manager: BasePreferenceManager,
        key: String,
        override val defaultValue: Float,
        primaryListener: ChangeListener? = null,
    ) : BasePref<Float>(manager, key, primaryListener) {
        private var currentValue = 0f

        init {
            manager.prefsMap[key] = this
        }

        override fun get(): Float {
            if (!loaded) {
                currentValue = manager.sp.getFloat(key, defaultValue)
                loaded = true
            }
            return currentValue
        }

        override fun set(newValue: Float) {
            currentValue = newValue
            manager.editSp { putFloat(key, newValue) }
        }
    }

    class StringSetPref(
        manager: BasePreferenceManager,
        key: String,
        override val defaultValue: Set<String>,
        primaryListener: ChangeListener? = null,
    ) : BasePref<Set<String>>(manager, key, primaryListener) {
        private var currentValue = setOf<String>()

        init {
            manager.prefsMap[key] = this
        }

        override fun get(): Set<String> {
            if (!loaded) {
                currentValue = manager.sp.getStringSet(key, defaultValue)!!
                loaded = true
            }
            return currentValue
        }

        override fun set(newValue: Set<String>) {
            currentValue = newValue
            manager.editSp { putStringSet(key, newValue) }
        }
    }

    class FontPref(
        manager: BasePreferenceManager,
        key: String,
        defaultValue: FontCache.Font,
        primaryListener: ChangeListener? = null,
    ) : StringBasedPref<FontCache.Font>(manager, key, defaultValue, primaryListener) {

        override fun parse(stringValue: String): FontCache.Font = runCatching {
            FontCache.Font.fromJsonString(manager.context, stringValue)
        }.getOrDefault(defaultValue)

        override fun stringify(value: FontCache.Font) = value.toJsonString()
    }

    class ObjectPref<T>(
        manager: BasePreferenceManager,
        key: String,
        defaultValue: T,
        private val parseFunc: (stringValue: String) -> T,
        private val stringifyFunc: (value: T) -> String,
        primaryListener: ChangeListener? = null,
    ) : StringBasedPref<T>(manager, key, defaultValue, primaryListener) {

        override fun parse(stringValue: String) = parseFunc(stringValue)

        override fun stringify(value: T) = stringifyFunc(value)
    }

    abstract class MutableMapPref<K, V>(
        manager: BasePreferenceManager,
        key: String,
        primaryListener: ChangeListener? = null,
    ) : BasePref<Map<K, V>>(manager, key, primaryListener) {

        override val defaultValue = mapOf<K, V>()
        private val valueMap = mutableMapOf<K, V>()

        init {
            val obj = JSONObject(manager.sp.getString(key, "{}")!!)
            obj.keys().forEach {
                valueMap[unflattenKey(it)] = unflattenValue(obj.getString(it))
            }
            @Suppress("LeakingThis")
            manager.prefsMap[key] = this
        }

        override fun get() = HashMap(valueMap)

        override fun set(newValue: Map<K, V>) {
            throw NotImplementedError()
        }

        open fun flattenKey(key: K) = key.toString()
        abstract fun unflattenKey(key: String): K

        open fun flattenValue(value: V) = value.toString()
        abstract fun unflattenValue(value: String): V

        operator fun set(key: K, value: V?) {
            if (value != null) {
                valueMap[key] = value
            } else {
                valueMap.remove(key)
            }
            saveChanges()
        }

        private fun saveChanges() {
            val obj = JSONObject()
            valueMap.entries.forEach { obj.put(flattenKey(it.key), flattenValue(it.value)) }
            manager.editSp { putString(key, obj.toString()) }
        }

        operator fun get(key: K): V? {
            return valueMap[key]
        }

        fun clear() {
            valueMap.clear()
            saveChanges()
        }
    }
}
