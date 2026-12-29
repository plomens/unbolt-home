// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.preferences

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class PrefLifecycleObserver<T>(
    private val prefEntry: PrefEntry<T>,
    private val onChange: Runnable,
) : DefaultLifecycleObserver,
    PreferenceChangeListener {

    fun connectListener() {
        prefEntry.addListener(this)
    }

    fun disconnectListener() {
        prefEntry.removeListener(this)
    }

    override fun onCreate {
        super.onCreate
        connectListener()
    }

    override fun onDestroy {
        super.onDestroy
        disconnectListener()
    }

    override fun onPreferenceChange() {
        onChange.run()
    }
}
