// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.util

import kotlin.math.floor

fun Double.round() = floor(x = this).let {
    if (this - it >= 0.5) it + 1 else it
}
