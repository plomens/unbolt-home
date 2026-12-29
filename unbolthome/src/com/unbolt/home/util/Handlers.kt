// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.util

import android.os.Handler
import android.os.Looper
import com.unbolt.home.launcher.util.Executors

val mainHandler = Handler(Looper.getMainLooper())
val uiHelperHandler: Handler = Executors.UI_HELPER_EXECUTOR.handler

fun runOnMainThread(r: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) r() else mainHandler.post(r)
}
