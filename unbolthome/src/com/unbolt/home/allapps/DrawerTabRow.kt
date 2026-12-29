// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.RippleDrawable
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.allapps.ActivityAllAppsContainerView
import com.unbolt.home.launcher.allapps.AllAppsRecyclerView
import com.unbolt.home.launcher.allapps.FloatingHeaderRow
import com.unbolt.home.launcher.allapps.FloatingHeaderView
import com.unbolt.home.data.folder.FolderEntry
import com.unbolt.home.data.folder.service.FolderService
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.theme.preset.ThemePaletteRole
import com.unbolt.home.ui.surface.UnboltSurfaces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Named tab strip for the app drawer. Each drawer folder becomes a tab; a leading "All" tab shows
 * the unfiltered drawer. Off by default (`pref_drawerTabs`).
 *
 * This is a real [FloatingHeaderRow] inside [FloatingHeaderView], so the drawer's top padding and
 * scroll/snap behaviour account for it instead of the strip floating over the first row.
 */
class DrawerTabRow @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : HorizontalScrollView(context, attrs, defStyleAttr), FloatingHeaderRow {

    private val prefs = PreferenceManager.getInstance(context)
    private val chipStrip = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private val chipHeight = resources.getDimensionPixelSize(R.dimen.all_apps_header_pill_height)
    private val chipGap = resources.getDimensionPixelSize(R.dimen.all_apps_tabs_margin_top)
    private val stripPadding = (chipGap / 2)

    private var folders: List<FolderEntry> = emptyList()
    private var selectedFolderId: Int? = null
    private var headerParent: FloatingHeaderView? = null
    private var folderJob: Job? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val prefListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == PREF_DRAWER_TABS) applyVisibility()
    }

    init {
        isHorizontalScrollBarEnabled = false
        isFillViewport = false
        overScrollMode = OVER_SCROLL_NEVER
        clipToPadding = false
        setPadding(stripPadding, stripPadding, stripPadding, stripPadding)
        addView(
            chipStrip,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
            ),
        )
        applyVisibility()
    }

    private fun tabsEnabled() = prefs.drawerTabs.get()

    /** True while FloatingHeaderView.setup() is walking its rows. */
    private var settingUp = false

    private fun applyVisibility() {
        val next = if (tabsEnabled() && folders.isNotEmpty()) VISIBLE else GONE
        val changed = visibility != next
        visibility = next
        // Never notify the header while it is setting its rows up: setup already
        // measures afterwards, and doing it here recursed setup -> onHeightUpdated
        // -> setup until the stack overflowed. Outside setup, post the update so
        // it lands after the current layout pass.
        if (changed && !settingUp) {
            post { headerParent?.onHeightUpdated() }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        prefs.sp.registerOnSharedPreferenceChangeListener(prefListener)
        startFolderObserver()
    }

    override fun onDetachedFromWindow() {
        prefs.sp.unregisterOnSharedPreferenceChangeListener(prefListener)
        folderJob?.cancel()
        folderJob = null
        super.onDetachedFromWindow()
    }

    private fun startFolderObserver() {
        if (folderJob != null) return
        val service = FolderService.INSTANCE.get(context.applicationContext)
        folderJob = scope.launch {
            service.getFoldersFlow().collect { entries ->
                folders = entries
                if (selectedFolderId != null && entries.none { it.id == selectedFolderId }) {
                    selectedFolderId = null
                }
                rebuildChips()
                applyVisibility()
                publishSelection()
            }
        }
    }

    private fun rebuildChips() {
        chipStrip.removeAllViews()
        chipStrip.addView(makeChip(context.getString(R.string.drawer_tab_all), null))
        folders.forEach { folder ->
            chipStrip.addView(makeChip(folder.title, folder.id))
        }
    }

    private fun makeChip(label: String, folderId: Int?): TextView {
        val selected = selectedFolderId == folderId
        // One chip surface, built from the preset: surfaceHigh when idle,
        // primary when selected, with the same hairline border and a corner
        // clamped to half the chip so it stays a pill.
        val fill = if (selected) ThemePaletteRole.Primary else ThemePaletteRole.SurfaceHigh
        val stroke = if (selected) ThemePaletteRole.Primary else ThemePaletteRole.Line
        val chipBackground = UnboltSurfaces.card(
            context, fill, stroke, radiusScale = 0.66f, maxRadiusPx = chipHeight / 2,
        )
        val rippleColor = ColorUtils.setAlphaComponent(
            UnboltSurfaces.color(context, ThemePaletteRole.Primary), 60,
        )
        return TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            maxWidth = (resources.displayMetrics.widthPixels * 0.45f).toInt()
            minHeight = chipHeight
            setPadding(chipGap * 2, 0, chipGap * 2, 0)
            background = RippleDrawable(ColorStateList.valueOf(rippleColor), chipBackground, null)
            setTextColor(
                UnboltSurfaces.color(
                    context,
                    if (selected) ThemePaletteRole.OnPrimary else ThemePaletteRole.Text,
                ),
            )
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            textSize = 13f
            isSelected = selected
            contentDescription = context.getString(R.string.drawer_tab_content_description, label)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                chipHeight,
            ).apply { marginEnd = chipGap }
            setOnClickListener {
                if (selectedFolderId == folderId) return@setOnClickListener
                selectedFolderId = folderId
                rebuildChips()
                publishSelection()
                selectedFolderId?.let { id ->
                    val index = folders.indexOfFirst { it.id == id }
                    if (index >= 0) smoothScrollToChip(index)
                }
                scrollAppListToTop()
            }
        }
    }

    private fun smoothScrollToChip(index: Int) {
        val chip = chipStrip.getChildAt(index + 1) ?: return
        smoothScrollTo(maxOf(0, chip.left - chipGap), 0)
    }

    private fun publishSelection() {
        val keys = selectedFolderId
            ?.let { id -> folders.firstOrNull { it.id == id }?.itemComponentKeys }
            ?.toSet()
        (findContainer()?.personalAppList as? UnboltHomeAlphabeticalAppsList<*>)
            ?.setDrawerTab(keys)
    }

    private fun scrollAppListToTop() {
        findContainer()
            ?.findViewById<AllAppsRecyclerView>(R.id.apps_list_view)
            ?.scrollToTop()
    }

    private fun findContainer(): ActivityAllAppsContainerView<*>? {
        var view: View? = this
        while (view != null) {
            if (view is ActivityAllAppsContainerView<*>) return view
            view = view.parent as? View
        }
        return null
    }

    // FloatingHeaderRow

    override fun setup(parent: FloatingHeaderView, allRows: Array<FloatingHeaderRow>, tabsHidden: Boolean) {
        headerParent = parent
        settingUp = true
        try {
            applyVisibility()
        } finally {
            settingUp = false
        }
    }

    override fun getExpectedHeight(): Int {
        if (visibility != VISIBLE) return 0
        val measured = measuredHeight
        return if (measured > 0) measured else chipHeight + stripPadding * 2
    }

    override fun shouldDraw() = visibility == VISIBLE

    override fun hasVisibleContent() = visibility == VISIBLE

    override fun setVerticalScroll(scroll: Int, isScrolledOut: Boolean) {
        translationY = scroll.toFloat()
        alpha = if (isScrolledOut) 0f else 1f
    }

    override fun getTypeClass(): Class<out FloatingHeaderRow> = DrawerTabRow::class.java

    override fun getFocusedChild(): View? = null

    private companion object {
        const val PREF_DRAWER_TABS = "pref_drawerTabs"
    }
}
