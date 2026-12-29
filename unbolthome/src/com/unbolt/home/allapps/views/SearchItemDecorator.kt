// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps.views

import android.graphics.Canvas
import android.graphics.Rect
import android.view.View
import androidx.core.view.children
import androidx.recyclerview.widget.RecyclerView
import com.unbolt.home.search.adapter.SearchAdapterItem
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.allapps.ActivityAllAppsContainerView

class SearchItemDecorator(private val appsView: ActivityAllAppsContainerView<*>) : RecyclerView.ItemDecoration() {
    private val context = appsView.context
    private val resources = context.resources

    private val searchDecorationPadding = resources.getDimensionPixelSize(R.dimen.search_decoration_padding)

    override fun getItemOffsets(
        outRect: Rect,
        view: View,
        parent: RecyclerView,
        state: RecyclerView.State,
    ) {
        outRect.inset(0, searchDecorationPadding)
    }

    override fun onDraw(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        val adapterItems = appsView.mSearchRecyclerView.mApps.adapterItems
        if (adapterItems.isEmpty() || parent.childCount == 0) return
        val searchAdapterProvider = appsView.mainAdapterProvider
        val highlightedItem = searchAdapterProvider.highlightedItem
        val inputHasFocus = appsView.searchUiManager.editText?.hasFocus() == true
        parent.children.forEach { child ->
            val adapterPosition = parent.getChildAdapterPosition(child)
            if (adapterPosition >= 0 && adapterPosition < adapterItems.size) {
                val adapterItem = adapterItems[adapterPosition]
                val background = (adapterItem as? SearchAdapterItem)?.background
                if (background != null) {
                    val isFocused = child == highlightedItem && inputHasFocus
                    background.draw(c, child, isFocused)
                }
            }
        }
    }
}
