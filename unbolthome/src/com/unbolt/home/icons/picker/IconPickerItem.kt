// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.icons.picker

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

@Parcelize
data class IconPickerItem(
    val packPackageName: String,
    val drawableName: String,
    val label: String,
    val type: IconType,
) : Parcelable {
    fun toIconEntry() = IconEntry(
        packPackageName = packPackageName,
        name = drawableName,
        type = type,
    )
}
