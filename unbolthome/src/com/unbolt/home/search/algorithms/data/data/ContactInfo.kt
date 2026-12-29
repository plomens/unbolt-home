// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search.algorithms.data

data class ContactInfo(
    val contactId: String,
    val name: String,
    var number: String,
    val uri: String,
    var packages: String,
)
