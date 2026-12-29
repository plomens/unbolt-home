// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.util

import com.unbolt.home.launcher.util.SafeCloseable

class MultiSafeCloseable : SafeCloseable {

    private val closeables = mutableListOf<SafeCloseable>()

    fun add(safeCloseable: SafeCloseable) {
        closeables.add(safeCloseable)
    }

    override fun close() {
        closeables.forEach { it.close() }
    }
}
