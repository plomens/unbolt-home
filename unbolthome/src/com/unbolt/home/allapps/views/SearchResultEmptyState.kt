// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps.views

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.unbolt.home.font.FontManager
import com.unbolt.home.search.adapter.SearchTargetCompat
import com.unbolt.home.theme.color.tokens.ColorTokens
import com.unbolt.home.launcher.R

class SearchResultEmptyState(context: Context, attrs: AttributeSet?) :
    LinearLayout(context, attrs),
    SearchResultView {

    private lateinit var icon: ImageView
    private lateinit var title: TextView
    private lateinit var subtitle: TextView

    override fun onFinishInflate() {
        super.onFinishInflate()
        title = ViewCompat.requireViewById(this, R.id.empty_state_title)
        subtitle = ViewCompat.requireViewById(this, R.id.empty_state_subtitle)
        icon = ViewCompat.requireViewById(this, R.id.empty_state_icon)

        FontManager.INSTANCE.get(context).setCustomFont(title, R.id.font_heading)
        FontManager.INSTANCE.get(context).setCustomFont(subtitle, R.id.font_body)

        subtitle.setTextColor(ColorTokens.TextColorSecondary.resolveColor(context))
        icon.setColorFilter(ColorTokens.ColorAccent.resolveColor(context))
    }

    override val isQuickLaunch: Boolean = false
    override fun launch(): Boolean = false

    override fun bind(
        target: SearchTargetCompat,
        shortcuts: List<SearchTargetCompat>,
    ) {
        val extras = target.extras
        val titleRes = extras.getInt("titleRes")
        val subtitleRes = extras.getInt("subtitleRes")

        if (titleRes != 0) title.setText(titleRes)
        if (subtitleRes != 0) subtitle.setText(subtitleRes)
    }
}
