// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.icons.picker

data class IconPickerCategory(
    val title: String,
    val items: List<IconPickerItem>,
)

fun IconPickerCategory.filter(searchQuery: String): IconPickerCategory {
    return IconPickerCategory(
        title = title,
        items = items
            .filter { it.label.lowercase().contains(searchQuery.lowercase()) },
    )
}
