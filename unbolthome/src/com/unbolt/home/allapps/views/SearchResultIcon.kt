// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.allapps.views

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.os.UserHandle
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import com.unbolt.home.launcher
import com.unbolt.home.search.adapter.SearchTargetCompat
import com.unbolt.home.util.runOnMainThread
import com.unbolt.home.launcher.BubbleTextView
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.LauncherSettings
import com.unbolt.home.launcher.R
import com.unbolt.home.launcher.icons.BaseIconFactory
import com.unbolt.home.launcher.icons.BitmapInfo
import com.unbolt.home.launcher.icons.IconProvider
import com.unbolt.home.launcher.icons.LauncherIcons
import com.unbolt.home.launcher.icons.cache.CacheLookupFlag.Companion.DEFAULT_LOOKUP_FLAG
import com.unbolt.home.launcher.model.data.ItemInfoWithIcon
import com.unbolt.home.launcher.model.data.PackageItemInfo
import com.unbolt.home.launcher.model.data.SearchActionItemInfo
import com.unbolt.home.launcher.model.data.WorkspaceItemInfo
import com.unbolt.home.launcher.touch.ItemClickHandler
import com.unbolt.home.launcher.touch.ItemLongClickListener
import com.unbolt.home.launcher.util.ComponentKey
import com.unbolt.home.launcher.util.Executors
import com.android.systemui.util.dpToPx

class SearchResultIcon(context: Context, attrs: AttributeSet?) :
    BubbleTextView(context, attrs),
    SearchResultView,
    View.OnClickListener,
    View.OnLongClickListener {

    private val launcher = context.launcher
    private var boundId = ""
    private var flags = 0
    private var allowLongClick = false
    private var callback: ((info: ItemInfoWithIcon) -> Unit)? = null

    private val searchResultMargin = resources.getDimensionPixelSize(R.dimen.search_result_margin)
    private var defaultPaddingLeft = -1
    private var defaultPaddingRight = -1

    override fun onFinishInflate() {
        super.onFinishInflate()
        setLongPressTimeoutFactor(1f)
        onFocusChangeListener = launcher.focusHandler
        setOnClickListener(this)
        setOnLongClickListener(this)
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            launcher.deviceProfile.allAppsProfile.cellHeightPx,
        )
        defaultPaddingLeft = paddingLeft
        defaultPaddingRight = paddingRight
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        if (defaultPaddingLeft == -1) {
            defaultPaddingLeft = paddingLeft
            defaultPaddingRight = paddingRight
        }
        val isLayoutHorizontal = compoundDrawablesRelative[0] != null || compoundDrawablesRelative[2] != null
        if (isLayoutHorizontal) {
            if (paddingLeft != defaultPaddingLeft || paddingRight != defaultPaddingRight) {
                setPadding(defaultPaddingLeft, paddingTop, defaultPaddingRight, paddingBottom)
            }
        } else if (width > 0) {
            val desiredWidth = iconSize + 48.dpToPx(resources)
            if (desiredWidth < width) {
                val inset = ((width - desiredWidth) / 2).toInt()
                if (paddingLeft != inset || paddingRight != inset) {
                    setPadding(inset, paddingTop, inset, paddingBottom)
                }
            } else {
                if (paddingLeft != defaultPaddingLeft || paddingRight != defaultPaddingRight) {
                    setPadding(defaultPaddingLeft, paddingTop, defaultPaddingRight, paddingBottom)
                }
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    override val isQuickLaunch get() = hasFlag(flags, SearchResultView.FLAG_QUICK_LAUNCH)
    override val titleText: CharSequence? get() = text

    override fun launch(): Boolean {
        ItemClickHandler.INSTANCE.onClick(this)
        return true
    }

    override fun bind(target: SearchTargetCompat, shortcuts: List<SearchTargetCompat>) {
        boundId = target.id
        flags = getFlags(target.extras)
        reset()
        setForceHideDot(true)

        val extras = target.extras
        val iconComponentKey = extras.getString(SearchResultView.EXTRA_ICON_COMPONENT_KEY)
            ?.let { ComponentKey.fromString(it) }
        when {
            target.searchAction != null -> {
                allowLongClick = false
                bindFromAction(target, iconComponentKey == null)
            }

            target.shortcutInfo != null -> {
                allowLongClick = true
                bindFromShortcutInfo(target.id, target.shortcutInfo)
            }

            else -> {
                allowLongClick = true
                val className = extras.getString("class").orEmpty()
                val componentName = ComponentName(target.packageName, className)
                bindFromApp(componentName, target.userHandle)
            }
        }
        if (iconComponentKey != null) {
            bindIconComponentKey(iconComponentKey)
        }
    }

    fun bind(target: SearchTargetCompat, callback: (info: ItemInfoWithIcon) -> Unit) {
        this.callback = callback
        bind(target, emptyList())
        if (!hasFlag(flags, SearchResultView.FLAG_HIDE_ICON)) {
            isVisible = true
            val lp = layoutParams as ViewGroup.MarginLayoutParams
            val size = iconSize + compoundDrawablePadding
            lp.width = size
            lp.height = size
            lp.marginStart = searchResultMargin
        } else {
            isInvisible = true
            val lp = layoutParams as ViewGroup.MarginLayoutParams
            lp.width = 0
            lp.marginStart = 0
        }
    }

    private fun bindFromAction(target: SearchTargetCompat, bindIcon: Boolean) {
        val action = target.searchAction ?: return
        val info = SearchActionItemInfo(
            action.icon,
            target.packageName,
            target.userHandle,
            action.title,
            true,
        )
        if (action.intent != null) {
            info.intent = action.intent
        }
        if (action.pendingIntent != null) {
            info.pendingIntent = action.pendingIntent
        }
        val extras = action.extras
        if (extras != null) {
            if (extras.getBoolean("should_start_for_result") || target.resultType == 16) {
                info.setFlags(SearchActionItemInfo.FLAG_SHOULD_START_FOR_RESULT)
            } else if (extras.getBoolean("should_start")) {
                info.setFlags(SearchActionItemInfo.FLAG_SHOULD_START)
            }
            if (extras.getBoolean("badge_with_package")) {
                info.setFlags(SearchActionItemInfo.FLAG_BADGE_WITH_PACKAGE)
            }
            if (extras.getBoolean("badge_with_component_name")) {
                info.setFlags(SearchActionItemInfo.FLAG_BADGE_WITH_COMPONENT_NAME)
            }
            if (extras.getBoolean("primary_icon_from_title")) {
                info.setFlags(SearchActionItemInfo.FLAG_PRIMARY_ICON_FROM_TITLE)
            }
        }
        notifyApplied(info)
        if (bindIcon) {
            val targetId = boundId
            Executors.MODEL_EXECUTOR.handler.postAtFrontOfQueue {
                populateSearchActionItemInfo(target, info)
                runOnMainThread {
                    if (boundId == targetId) {
                        applyFromItemInfoWithIcon(info)
                    }
                }
            }
        }
    }

    private fun bindIconComponentKey(iconComponentKey: ComponentKey) {
        val appInfo = launcher.appsView.appsStore.getApp(iconComponentKey)
        if (appInfo == null) {
            isVisible = false
            return
        }
        icon = appInfo.newIcon(context, 0)
    }

    private fun bindFromApp(componentName: ComponentName, user: UserHandle) {
        val appInfo = launcher.appsView.appsStore.getApp(ComponentKey(componentName, user))
        if (appInfo == null) {
            isVisible = false
            return
        }
        applyFromApplicationInfo(appInfo)
        notifyApplied(appInfo)
    }

    private fun bindFromShortcutInfo(targetId: String, shortcutInfo: ShortcutInfo) {
        val si = WorkspaceItemInfo(shortcutInfo, launcher)
        si.container = LauncherSettings.Favorites.CONTAINER_ALL_APPS
        applyFromWorkspaceItem(si)
        notifyApplied(si)
        val cache = LauncherAppState.getInstance(launcher).iconCache
        Executors.MODEL_EXECUTOR.handler.postAtFrontOfQueue {
            cache.getShortcutIcon(si, shortcutInfo)
            runOnMainThread {
                if (boundId == targetId) {
                    applyFromWorkspaceItem(si)
                }
            }
        }
    }

    private fun notifyApplied(info: ItemInfoWithIcon) {
        callback?.invoke(info)
        callback = null
    }

    override fun onClick(v: View) {
        ItemClickHandler.INSTANCE.onClick(v)
    }

    private fun populateSearchActionItemInfo(
        target: SearchTargetCompat,
        info: SearchActionItemInfo,
    ) {
        val action = target.searchAction!!
        LauncherIcons.obtain(context).use { li ->
            val icon = action.icon

            val packageIcon = getPackageIcon(target.packageName, target.userHandle)

            info.bitmap = when {
                info.hasFlags(SearchActionItemInfo.FLAG_PRIMARY_ICON_FROM_TITLE) ->
                    li.createIconBitmap("${info.title}", packageIcon.color)

                icon == null -> packageIcon

                else -> icon.loadDrawable(context)?.let { li.createBadgedIconBitmap(it, BaseIconFactory.IconOptions().setUser(info.user)) } ?: packageIcon
            }
            if (info.hasFlags(SearchActionItemInfo.FLAG_BADGE_WITH_COMPONENT_NAME) && target.extras.containsKey("class")) {
                try {
                    val iconProvider = IconProvider(context)
                    val componentName =
                        ComponentName(target.packageName, target.extras.getString("class")!!)
                    val activityInfo = context.packageManager.getActivityInfo(componentName, 0)
                    val activityIcon = iconProvider.getIcon(activityInfo)
                    val bitmap = li.createIconBitmap(activityIcon, 1f)
                    val bitmapInfo = BitmapInfo.of(bitmap, packageIcon.color)
                } catch (_: PackageManager.NameNotFoundException) {
                }
            }
        }
    }

    private fun getPackageIcon(packageName: String, user: UserHandle): BitmapInfo {
        val las = LauncherAppState.getInstance(context)
        val info = PackageItemInfo(packageName, user)
        info.user = user
        las.iconCache.getTitleAndIcon(info, DEFAULT_LOOKUP_FLAG)
        return info.bitmap
    }

    override fun onLongClick(v: View): Boolean {
        if (!allowLongClick) {
            return false
        }
        return ItemLongClickListener.INSTANCE_ALL_APPS.onLongClick(v)
    }

    fun hasFlag(flag: Int) = hasFlag(flags, flag)
}
