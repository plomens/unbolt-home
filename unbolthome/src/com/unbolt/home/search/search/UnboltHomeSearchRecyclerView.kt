// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.search

import android.content.Context
import android.util.AttributeSet
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.allapps.SearchRecyclerView

class UnboltHomeSearchRecyclerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
    defStyleRes: Int = 0,
) : SearchRecyclerView(context, attrs, defStyleAttr, defStyleRes) {

    override fun setPadding(left: Int, top: Int, right: Int, bottom: Int) {
        val extraPadding = resources.getDimensionPixelSize(R.dimen.search_result_recycler_view_padding)
        super.setPadding(left + extraPadding, top, right + extraPadding, bottom)
    }
}
