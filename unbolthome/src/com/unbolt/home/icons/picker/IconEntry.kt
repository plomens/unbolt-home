// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.icons.picker

data class IconEntry(
    val packPackageName: String,
    val name: String,
    val type: IconType,
) {
    fun resolveDynamicCalendar(day: Int): IconEntry {
        check(type == IconType.Calendar) { "type is not calendar" }
        return IconEntry(packPackageName, "$name${day + 1}", IconType.Normal)
    }
}

enum class IconType {
    Normal,
    Calendar,
}
