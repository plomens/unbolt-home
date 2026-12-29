// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search.algorithms.data.calculator.internal

import java.math.BigDecimal

fun interface Function {

    fun call(arguments: List<BigDecimal>): BigDecimal
}
