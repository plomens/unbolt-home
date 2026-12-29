// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.data

import androidx.room.TypeConverter
import com.unbolt.home.data.folder.FolderItemEntity
import com.unbolt.home.launcher.model.data.AppInfo
import com.unbolt.home.launcher.util.ComponentKey

class Converters {

    @TypeConverter
    fun fromComponentKey(value: ComponentKey?) = value?.toString()

    @TypeConverter
    fun toComponentKey(value: String?) = value?.let { ComponentKey.fromString(it) }
}

fun AppInfo.toEntity(folderId: Int): FolderItemEntity {
    return FolderItemEntity(
        folderId = folderId,
        componentKey = Converters().fromComponentKey(this.toComponentKey()),
    )
}
