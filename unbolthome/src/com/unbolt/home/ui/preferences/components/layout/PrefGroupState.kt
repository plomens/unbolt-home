/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.preferences.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import android.content.Context
import android.widget.Toast
import com.unbolt.home.preferences.PrefEntry
import com.unbolt.home.util.restartLauncher

/**
 * The preferences a single settings card is showing.
 *
 * <p>Every control reaches its value through {@code PrefEntry.getAdapter()}, so
 * registering there means one wire covers every switch, slider, dropdown and
 * colour picker in the app — nothing can be left unplugged.
 *
 * <p>On the first frame of a card the current value of each preference is kept.
 * Reset writes those values back; Apply restarts the launcher so the launcher
 * itself re-reads them (a write that only lands in DataStore is why a button
 * could look like it did nothing).
 */
class PrefGroupState {

    private val snapshot = LinkedHashMap<PrefEntry<*>, Any?>()

    /** Called from the adapter funnel; captures the value the card opened with. */
    fun register(pref: PrefEntry<*>) {
        if (!snapshot.containsKey(pref)) {
            snapshot[pref] = runCatching { pref.get() }.getOrNull()
        }
    }

    val isEmpty: Boolean get() = snapshot.isEmpty()

    /** Puts every preference this card touches back to how it was opened. */
    fun reset() {
        snapshot.forEach { (pref, value) -> setAny(pref, value) }
    }

    @Suppress("UNCHECKED_CAST")
    private fun setAny(pref: PrefEntry<*>, value: Any?) {
        runCatching { (pref as PrefEntry<Any?>).set(value) }
    }
}

val LocalPrefGroup = compositionLocalOf<PrefGroupState?> { null }

/**
 * Counts the cards on a page so the accent can walk the family ramp in order —
 * blue, purple, cyan, green, gold — from the top of the page down, instead of
 * picking a colour from the heading text.
 */
val LocalGroupRamp = compositionLocalOf<IntArray?> { null }

/** Restarts the launcher so every written preference is actually in force. */
fun applyPreferences(context: Context) {
    runCatching { restartLauncher(context) }
    Toast.makeText(context, "Applied", Toast.LENGTH_SHORT).show()
}

/** The Apply / Reset pair a card shows under its rows. */
@Composable
fun rememberPrefGroupState(): PrefGroupState = remember { PrefGroupState() }
