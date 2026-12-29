// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search.algorithms.data.calculator.internal

internal class Token(
    val type: TokenType,
    val lexeme: String,
    val literal: Any?,
) {

    override fun toString(): String {
        return "$type $lexeme $literal"
    }
}
