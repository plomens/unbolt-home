/*
 * Copyright 2022, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.unbolt.home

import android.animation.AnimatorSet
import android.app.ActivityOptions
import android.os.Build
import android.view.WindowManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver
import android.window.SplashScreen
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.unbolt.home.UnboltHomeApp.Companion.showQuickstepWarningIfNecessary
import com.unbolt.home.compat.UnboltHomeQuickstepCompat
import com.unbolt.home.data.AppDatabase
import com.unbolt.home.data.wallpaper.service.WallpaperService
import com.unbolt.home.gestures.GestureController
import com.unbolt.home.gestures.MultiFingerGestureDetector
import com.unbolt.home.gestures.VerticalSwipeTouchController
import com.unbolt.home.gestures.config.GestureHandlerConfig
import com.unbolt.home.gestures.ui.UnboltHomeShortcutActivity
import com.unbolt.home.nexuslauncher.OverlayCallbackImpl
import com.unbolt.home.preferences.PreferenceManager
import com.unbolt.home.preferences2.PreferenceManager2
import com.unbolt.home.preferences2.firstCached
import com.unbolt.home.root.RootHelperManager
import com.unbolt.home.root.RootNotAvailableException
import com.unbolt.home.theme.ThemeProvider
import com.unbolt.home.ui.popup.LauncherOptionsPopup
import com.unbolt.home.ui.popup.UnboltHomeShortcut
import com.unbolt.home.util.getThemedIconPacksInstalled
import com.unbolt.home.util.unsafeLazy
import com.unbolt.home.views.UnboltHomeFloatingSurfaceView
import com.unbolt.home.launcher.AbstractFloatingView
import com.unbolt.home.launcher.BaseActivity
import com.unbolt.home.launcher.BubbleTextView
import com.unbolt.home.launcher.GestureNavContract
import com.unbolt.home.launcher.LauncherAppState
import com.unbolt.home.launcher.LauncherSettings.Favorites.CONTAINER_ALL_APPS_PREDICTION
import com.unbolt.home.launcher.LauncherSettings.Favorites.CONTAINER_HOTSEAT_PREDICTION
import com.unbolt.home.launcher.LauncherSettings.Favorites.CONTAINER_WIDGETS_PREDICTION
import com.unbolt.home.launcher.LauncherState
import com.unbolt.home.launcher.R
import com.unbolt.home.animations.BoltSplashView
import com.unbolt.home.animations.HomeAnimationPrefs
import com.unbolt.home.animations.DeviceCapability
import com.unbolt.home.animations.LaunchHandover
import com.unbolt.home.launcher.Utilities
import com.unbolt.home.launcher.folder.FolderIcon
import com.unbolt.home.launcher.model.data.ItemInfo
import com.unbolt.home.launcher.model.data.PredictedContainerInfo
import com.unbolt.home.launcher.popup.SystemShortcut
import com.unbolt.home.launcher.shortcuts.DeepShortcutView
import com.unbolt.home.launcher.statemanager.StateManager
import com.unbolt.home.launcher.statemanager.StateManager.StateHandler
import com.unbolt.home.launcher.uioverrides.QuickstepLauncher
import com.unbolt.home.launcher.uioverrides.states.AllAppsState
import com.unbolt.home.launcher.uioverrides.states.BackgroundAppState
import com.unbolt.home.launcher.uioverrides.states.OverviewState
import com.unbolt.home.launcher.util.ActivityOptionsWrapper
import com.unbolt.home.launcher.util.Executors
import com.unbolt.home.launcher.util.RunnableList
import com.unbolt.home.launcher.util.SystemUiController.UI_STATE_BASE_WINDOW
import com.unbolt.home.launcher.util.Themes
import com.unbolt.home.launcher.util.TouchController
import com.unbolt.home.launcher.views.ActivityContext
import com.unbolt.home.launcher.views.OptionsPopupView
import com.unbolt.home.launcher.views.OptionsPopupView.OptionItem
import com.unbolt.home.launcher.widget.LauncherWidgetHolder
import com.unbolt.home.launcher.widget.RoundedCornerEnforcement
import com.android.systemui.plugins.shared.LauncherOverlayManager
import com.android.systemui.shared.system.QuickStepContract
import com.kieronquinn.app.smartspacer.sdk.client.SmartspacerClient
import com.patrykmichalik.opto.core.onEach
import dev.kdrag0n.monet.theme.ColorScheme
import java.util.stream.Stream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class UnboltHomeLauncher : QuickstepLauncher() {
    private var wasPausedForReturn = false

    private val defaultOverlay by unsafeLazy { OverlayCallbackImpl(this) }
    private val prefs by unsafeLazy { PreferenceManager.getInstance(this) }
    private val preferenceManager2 by unsafeLazy { PreferenceManager2.getInstance(this) }
    private val insetsController: WindowInsetsControllerCompat by lazy {
        val window = launcher.window
            ?: throw Exception("WindowInsetsControllerCompat not available.")
        WindowInsetsControllerCompat(window, rootView)
    }
    private val themeProvider by unsafeLazy { ThemeProvider.INSTANCE.get(this) }
    private val noStatusBarStateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            if (toState is OverviewState) {
                insetsController.show(WindowInsetsCompat.Type.statusBars())
            }
        }
        override fun onStateTransitionComplete(finalState: LauncherState) {
            if (finalState !is OverviewState) {
                insetsController.hide(WindowInsetsCompat.Type.statusBars())
            }
        }
    }
    private val rememberPositionStateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            if (toState is AllAppsState) {
                mAppsView.activeRecyclerView.restoreScrollPosition()
            }
        }
        override fun onStateTransitionComplete(finalState: LauncherState) {}
    }
    private val statusBarClockListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionStart(toState: LauncherState) {
            when (toState) {
                is BackgroundAppState,
                is OverviewState,
                is AllAppsState,
                -> {
                    UnboltHomeApp.instance.restoreClockInStatusBar()
                }

                else -> {
                    workspace.updateStatusbarClock()
                }
            }
        }
        override fun onStateTransitionComplete(finalState: LauncherState) {}
    }
    private val clearSearchStateListener = object : StateManager.StateListener<LauncherState> {
        override fun onStateTransitionComplete(finalState: LauncherState) {
            if (finalState == LauncherState.NORMAL && mAppsView != null && mAppsView.isSearching) {
                mAppsView?.post {
                    mAppsView.reset(false, true)
                }
            }
        }
    }

    private lateinit var colorScheme: ColorScheme
    private var hasBackGesture = false

    /** Android 12+ system splash handle, kept only for the one cold-start hand-over. */
    private var launchSplash: androidx.core.splashscreen.SplashScreen? = null

    /** The bolt intro currently on screen, if any (a config change must not restart it). */
    private var boltIntro: BoltSplashView? = null

    /** Guards the one grid rebuild allowed per stale-profile episode. */
    private var profileRefreshAttempted = false

    val gestureController by unsafeLazy { GestureController(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        window?.let { com.unbolt.home.core.HighRefresh.apply(it) }
        // Must run before any view work: on API 31+ this is the handle that decides when the
        // system splash window leaves (see LaunchHandover).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            launchSplash = installSplashScreen()
            // The condition must be attached before the content view exists: the platform's
            // Impl31 dereferences the splash view from the decor, and calling this later (after
            // setContentView) crashed with a null ViewTreeObserver on this fork.
            runCatching {
                launchSplash?.setKeepOnScreenCondition { !LaunchHandover.firstFrameReady }
            }
        }
        layoutInflater.factory2 = UnboltHomeLayoutFactory(this)
        super.onCreate(savedInstanceState)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { com.unbolt.home.polyqon.OneUiPreset.applyIfNeeded(this@UnboltHomeLauncher) }
        }
        runCatching { com.unbolt.home.polyqon.PolyQonBridge.start(this) }

        prefs.launcherTheme.subscribeChanges(this, ::updateTheme)
        prefs.feedProvider.subscribeChanges(this, defaultOverlay::reconnect)
        preferenceManager2.enableFeed.get().distinctUntilChanged().onEach { enable ->
            defaultOverlay.setEnableFeed(enable)
        }.launchIn(scope = lifecycleScope)
        launcher.stateManager.addStateListener(clearSearchStateListener)

        // Drawer blur: the wallpaper is the window background, so the only
        // correct blur is the window's own background blur radius.
        launcher.stateManager.addStateListener(object : StateManager.StateListener<LauncherState> {
            override fun onStateTransitionStart(toState: LauncherState) {
                updateDrawerBlur(toState == LauncherState.ALL_APPS)
            }
        })

        if (prefs.autoLaunchRoot.get()) {
            lifecycleScope.launch {
                try {
                    RootHelperManager.INSTANCE.get(this@UnboltHomeLauncher)
                } catch (_: RootNotAvailableException) {
                }
            }
        }

        preferenceManager2.showStatusBar.get().distinctUntilChanged().onEach {
            with(insetsController) {
                if (it) {
                    show(WindowInsetsCompat.Type.statusBars())
                } else {
                    hide(WindowInsetsCompat.Type.statusBars())
                }
            }
            with(launcher.stateManager) {
                if (it) {
                    removeStateListener(noStatusBarStateListener)
                } else {
                    addStateListener(noStatusBarStateListener)
                }
            }
        }.launchIn(scope = lifecycleScope)

        preferenceManager2.statusBarClock.get().distinctUntilChanged().onEach {
            with(launcher.stateManager) {
                if (it) {
                    addStateListener(statusBarClockListener)
                } else {
                    removeStateListener(statusBarClockListener)
                    // Make sure status bar clock is restored when the preference is toggled off
                    UnboltHomeApp.instance.restoreClockInStatusBar()
                }
            }
        }.launchIn(scope = lifecycleScope)
        preferenceManager2.rememberPosition.get().onEach {
            with(launcher.stateManager) {
                if (it) {
                    addStateListener(rememberPositionStateListener)
                } else {
                    removeStateListener(rememberPositionStateListener)
                }
            }
        }.launchIn(scope = lifecycleScope)

        prefs.overrideWindowCornerRadius.subscribeValues(this) {
            QuickStepContract.sHasCustomCornerRadius = it
        }
        prefs.windowCornerRadius.subscribeValues(this) {
            QuickStepContract.sCustomCornerRadius = it.toFloat()
        }
        preferenceManager2.roundedWidgets.onEach(launchIn = lifecycleScope) {
            RoundedCornerEnforcement.sRoundedCornerEnabled = it
        }
        val isWorkspaceDarkText = Themes.getAttrBoolean(this, R.attr.isWorkspaceDarkText)
        preferenceManager2.darkStatusBar.onEach(launchIn = lifecycleScope) { darkStatusBar ->
            systemUiController?.updateUiState(UI_STATE_BASE_WINDOW, isWorkspaceDarkText || darkStatusBar)
        }
        preferenceManager2.backPressGestureHandler.onEach(launchIn = lifecycleScope) { handler ->
            hasBackGesture = handler !is GestureHandlerConfig.NoOp
        }

        // Both are one-time DataStore migrations: firstCached() blocks on the
        // first disk read and setBlocking() writes, so keep them off the main
        // thread instead of stalling the first frame.
        lifecycleScope.launch(Dispatchers.IO) {
            LauncherOptionsPopup.restoreMissingPopupOptions(launcher)
            LauncherOptionsPopup.migrateLegacyPreferences(launcher)
        }

        // Handle update from version 12 Alpha 4 to version 12 Alpha 5.
        // The package-manager query is a binder round trip plus a scan: never run
        // it on the main thread during startup. The pref write stays on main so
        // its listeners keep the same thread they had before.
        if (prefs.themedIcons.get()) {
            lifecycleScope.launch(Dispatchers.IO) {
                val installed = runCatching {
                    packageManager.getThemedIconPacksInstalled(this@UnboltHomeLauncher)
                }.getOrDefault(emptyList())
                launch(Dispatchers.Main) {
                    if (installed.isEmpty()) {
                        prefs.themedIcons.set(newValue = false)
                    }
                }
            }
        }

        colorScheme = themeProvider.colorScheme

        showQuickstepWarningIfNecessary()

        reloadIconsIfNeeded()

        // A WAL checkpoint is three synchronous disk writes; it must never block
        // the first frame. Same work, off the main thread.
        lifecycleScope.launch(Dispatchers.IO) {
            AppDatabase.INSTANCE.get(this@UnboltHomeLauncher).checkpoint()
        }

        // Hand the Android 12+ system splash over to the intro instead of letting the two
        // veil windows stack or flash. The condition is evaluated on the pre-draw of the first
        // frame; it flips as soon as the intro view has geometry, so that very frame is the
        // intro at t = 0. Warm starts (no intro) release it immediately.
        maybePlayBoltIntro()
        maybeShowFirstRunTutorial()
        // One launcher entry: the stored icon variant wins over whatever is enabled.
        // Component enable state is PackageManager state, not UI state: reapply it
        // off the main thread instead of paying four binder writes at startup.
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching { com.unbolt.home.AppIconSwitcher.reapply(this@UnboltHomeLauncher) }
        }
        // Watchdog: a stuck condition would leave a blank window. 1 s is well past any cold
        // start on this tree (intro starts in <150 ms), so this only ever fires on a fault.
        window?.decorView?.postDelayed({ LaunchHandover.markFirstFrameReadyIfPending() }, 1000L)
        launchSplash = null
    }

    override fun onNewIntent(intent: Intent?) {
        if (intent != null && intent.action == UnboltHomeShortcutActivity.START_ACTION) {
            val handlerString = intent.getStringExtra(UnboltHomeShortcutActivity.EXTRA_HANDLER)
            val config = handlerString?.let { GestureHandlerConfig.fromString(it) }
            if (config != null && config.isExternallyInvokable()) {
                gestureController.handle(config)
            }
        }

        super.onNewIntent(intent)
    }

    override fun collectStateHandlers(out: MutableList<StateHandler<LauncherState>>) {
        super.collectStateHandlers(out)
        out.add(SearchBarStateHandler(this))
    }

    override fun getAllAppsItemLongClickListener(): View.OnLongClickListener {
        return View.OnLongClickListener { view ->
            if (view is FolderIcon && view.mInfo.id != ItemInfo.NO_ID) {
                UnboltHomeShortcut.showAppDrawerFolderPopup(this, view)
            } else {
                super.getAllAppsItemLongClickListener().onLongClick(view)
            }
        }
    }

    override fun getSupportedShortcuts(container: Int): Stream<SystemShortcut.Factory<*>> = Stream.concat(
        super.getSupportedShortcuts(container),
        Stream.concat(
            Stream.of(UnboltHomeShortcut.UNINSTALL, UnboltHomeShortcut.CUSTOMIZE, UnboltHomeShortcut.OPEN_IN_STORE),
            if (UnboltHomeApp.isRecentsEnabled) Stream.of(UnboltHomeShortcut.PAUSE_APPS) else Stream.empty(),
        ),
    )


    /**
     * Applies or clears the window blur used behind the app drawer.
     *
     * The launcher's wallpaper is drawn by the system as the window background,
     * so view-level RenderEffect cannot touch it — the window's
     * backgroundBlurRadius can. Radius comes from the existing wallpaper-blur
     * amount so there is one blur strength to tune, not two.
     */
    private fun updateDrawerBlur(open: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        // Blur is a per-frame GPU readback. On constrained hardware (R1: 4 GB,
        // MT6765 / PowerVR GE8320) it costs more than the effect is worth, and the
        // tier check is memory-based, so it also covers devices that do not set
        // ro.config.low_ram. Depth, wallpaper zoom and all motion are untouched.
        val enabled = prefs.drawerBlur.get() && !DeviceCapability.isConstrained(this)
        val radius = if (open && enabled) {
            // One strength for both blurs: the wallpaper-blur amount scaled by the
            // user's blur factor, clamped to the range the platform blur supports.
            val amount = prefs.wallpaperBlur.get()
            val factor = prefs.wallpaperBlurFactorThreshold.get().coerceAtLeast(1f)
            (amount * factor).toInt().coerceIn(1, 150)
        } else {
            0
        }
        val w = window ?: return
        val attrs = w.attributes
        if (attrs.blurBehindRadius == radius) return
        attrs.blurBehindRadius = radius
        if (radius > 0) {
            w.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        } else {
            w.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
        }
        w.attributes = attrs
    }

    fun updateTheme() {
        if (themeProvider.colorScheme != colorScheme) {
            recreate()
        } else {
            mWallpaperThemeManager.updateTheme()
        }
    }

    override fun onStateBack() {
        val searchInput = mAppsView?.searchUiManager?.editText
        val isSearching = mAppsView?.isSearching == true || searchInput?.hasFocus() == true
        if (isSearching) {
            mAppsView?.searchUiManager?.resetSearch()
            allAppsController.animateAllAppsToNoScale()
        } else {
            super.onStateBack()
        }
    }

    private val multiFingerGestures by unsafeLazy {
        MultiFingerGestureDetector(this, object : MultiFingerGestureDetector.Callback {
            override fun onPinchIn() = gestureController.onPinchIn()
            override fun onPinchOut() = gestureController.onPinchOut()
            override fun onRotateClockwise() = gestureController.onRotateClockwise()
            override fun onRotateCounterClockwise() = gestureController.onRotateCounterClockwise()
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        // Observe-only: the detector never consumes the event stream, so paging,
        // drags and the swipe controllers are untouched.
        multiFingerGestures.onTouch(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun createTouchControllers(): Array<TouchController> {
        val verticalSwipeController = VerticalSwipeTouchController(this, gestureController)
        return arrayOf<TouchController>(verticalSwipeController) + super.createTouchControllers()
    }

    override fun handleHomeTap() {
        gestureController.onHomePressed()
    }

    fun bindItems(items: List<ItemInfo>, forceAnimateIcons: Boolean) {
        // pE-TODO(QPR1): Note: null is modelWriter + bindItems override something
        val inflatedItems = items.map { i ->
            android.util.Pair(
                i,
                itemInflater?.inflateItem(
                    i,
                    null,
                ),
            )
        }.toList()
        bindInflatedItems(inflatedItems, if (forceAnimateIcons) AnimatorSet() else null)
    }

    override fun handleGestureContract(intent: Intent) {
        if (!UnboltHomeApp.isRecentsEnabled && prefs.enableGnc.get()) {
            val gnc = GestureNavContract.fromIntent(intent)
            if (gnc != null) {
                AbstractFloatingView.closeOpenViews(
                    this,
                    false,
                    AbstractFloatingView.TYPE_ICON_SURFACE,
                )
                UnboltHomeFloatingSurfaceView.show(this, gnc)
            }
        }
    }

    override fun onUiChangedWhileSleeping() {
        if (Utilities.ATLEAST_S) {
            super.onUiChangedWhileSleeping()
        }
    }

    override fun showDefaultOptions(x: Float, y: Float) {
        val showWallpaperCarousel = "+carousel" in preferenceManager2.launcherPopupOrder.firstCached()

        if (showWallpaperCarousel) {
            show<UnboltHomeLauncher>(
                this,
                getPopupTarget(x, y),
                OptionsPopupView.getOptions(this),
            )
        } else {
            super.showDefaultOptions(x, y)
        }
    }

    private fun <T> show(
        activityContext: ActivityContext?,
        targetRect: RectF,
        items: List<OptionItem>,
        shouldAddArrow: Boolean = false,
        width: Int = 0,
    ): OptionsPopupView<T>? where T : Context?, T : ActivityContext? {
        if (activityContext == null) return null

        val isEmpty = WallpaperService.INSTANCE.get(this).getTopWallpapers().isEmpty()
        val layout = if (isEmpty) R.layout.longpress_options_menu else R.layout.wallpaper_options_popup

        val popup = activityContext.layoutInflater.inflate(layout, activityContext.dragLayer, false) as OptionsPopupView<T>
        popup.setTargetRect(targetRect)
        popup.setShouldAddArrow(shouldAddArrow)

        items.forEachIndexed { index, item ->
            val deepLayout = if (isEmpty) R.layout.system_shortcut else R.layout.wallpaper_options_popup_item
            val view = popup.inflateAndAdd<DeepShortcutView>(deepLayout, popup)
            if (width > 0) view.layoutParams.width = width
            view.iconView.setBackgroundDrawable(item.icon)
            view.bubbleText.text = item.label
            OptionsPopupView.styleOptionRow(view, item, index)
            view.setOnClickListener(popup)
            view.setOnLongClickListener(popup)
            popup.mItemMap[view] = item
        }

        popup.show()
        return popup
    }

    fun createAppWidgetHolder(): LauncherWidgetHolder {
        val holder = LauncherWidgetHolder.newInstance(this)
        holder.setAppWidgetRemovedCallback { appWidgetId ->
            workspace.removeWidget(appWidgetId)
        }
        return holder
    }

    override fun makeDefaultActivityOptions(splashScreenStyle: Int): ActivityOptionsWrapper {
        val callbacks = RunnableList()
        val openStyle = HomeAnimationPrefs.appOpenStyle(this)
        val options = if (openStyle != "system" && openStyle != "none") {
            ActivityOptions.makeCustomAnimation(this, appOpenAnim(openStyle), 0)
        } else if (Utilities.ATLEAST_Q) {
            UnboltHomeQuickstepCompat.activityOptionsCompat.makeCustomAnimation(
                this,
                0,
                0,
                Executors.MAIN_EXECUTOR.handler,
                null,
            ) {
                callbacks.executeAllAndDestroy()
            }
        } else {
            ActivityOptions.makeBasic()
        }
        if (Utilities.ATLEAST_T) {
            options.splashScreenStyle = splashScreenStyle
        }
        Utilities.allowBGLaunch(options)
        return ActivityOptionsWrapper(options, callbacks)
    }

    override fun getActivityLaunchOptions(v: View?, item: ItemInfo?): ActivityOptionsWrapper {
        return runCatching {
            super.getActivityLaunchOptions(v, item)
        }.getOrElse {
            getActivityLaunchOptionsDefault(v)
        }
    }

    private fun getActivityLaunchOptionsDefault(v: View?): ActivityOptionsWrapper {
        val openStyle = HomeAnimationPrefs.appOpenStyle(this)
        if (v != null && openStyle != "system" && openStyle != "none") {
            val options = Utilities.allowBGLaunch(
                ActivityOptions.makeCustomAnimation(this, appOpenAnim(openStyle), 0),
            )
            if (Utilities.ATLEAST_T) {
                options.splashScreenStyle = SplashScreen.SPLASH_SCREEN_STYLE_ICON
            }
            options.launchDisplayId = if (v.display != null) v.display.displayId else Display.DEFAULT_DISPLAY
            return ActivityOptionsWrapper(options, RunnableList())
        }
        var left = 0
        var top = 0
        var width = v!!.measuredWidth
        var height = v.measuredHeight
        if (v is BubbleTextView) {
            // Launch from center of icon, not entire view
            val icon: Drawable? = v.icon
            if (icon != null) {
                val bounds = icon.bounds
                left = (width - bounds.width()) / 2
                top = v.paddingTop
                width = bounds.width()
                height = bounds.height()
            }
        }
        val options = Utilities.allowBGLaunch(
            ActivityOptions.makeClipRevealAnimation(
                v,
                left,
                top,
                width,
                height,
            ),
        )
        if (Utilities.ATLEAST_T) {
            options.splashScreenStyle = SplashScreen.SPLASH_SCREEN_STYLE_ICON
        }
        options.launchDisplayId = if (v.display != null) v.display.displayId else Display.DEFAULT_DISPLAY
        val callback = RunnableList()
        return ActivityOptionsWrapper(options, callback)
    }


    private fun appOpenAnim(style: String): Int = when (style) {
        "fade" -> R.anim.app_open_fade
        "zoom" -> R.anim.app_open_zoom
        "slide" -> R.anim.app_open_slide
        else -> R.anim.app_none
    }

    private fun appCloseAnim(style: String): Int = when (style) {
        "fade" -> R.anim.app_close_fade
        "zoom" -> R.anim.app_close_zoom
        "slide" -> R.anim.app_close_slide
        else -> R.anim.app_none
    }

    private fun animateReturnHome() {
        val style = HomeAnimationPrefs.appCloseStyle(this)
        if (style == "system" || style == "none") return
        val target = findViewById<View>(android.R.id.content) ?: return
        target.animate().cancel()
        when (style) {
            "fade" -> {
                target.alpha = 0.78f
                target.animate().alpha(1f).setDuration(180L).start()
            }
            "zoom" -> {
                target.alpha = 0.85f
                target.scaleX = 0.98f
                target.scaleY = 0.98f
                target.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(180L).start()
            }
            "slide" -> {
                target.alpha = 0.85f
                target.translationY = 18f * resources.displayMetrics.density
                target.animate().alpha(1f).translationY(0f).setDuration(190L).start()
            }
        }
    }

    override fun onPause() {
        wasPausedForReturn = true
        super.onPause()
    }

    private fun applyPreferredRefreshRate() {
        // An explicit cap always applies; the fastest mode is only requested
        // when the motion profile and the hardware allow it.
        if (!HomeAnimationPrefs.allowHighRefresh(this) && HomeAnimationPrefs.refreshRateCap(this) <= 0) return
        window?.let { com.unbolt.home.core.HighRefresh.apply(it) }
    }

    /**
     * First-run tour. Settings already opened the shared sheet when the flag was
     * clear; the launcher is what a user actually lands on after installing, so the
     * check happens here too, on the first process start after install. The delay
     * lets the bolt intro (600 ms) finish instead of stacking two overlays.
     */
    private fun maybeShowFirstRunTutorial() {
        if (tutorialTriggeredInProcess) return
        tutorialTriggeredInProcess = true
        if (!com.unbolt.home.ui.preferences.TutorialLauncher.shouldShow(this)) return
        window?.decorView?.postDelayed({
            if (!isFinishing && !isDestroyed) {
                com.unbolt.home.ui.preferences.TutorialLauncher.show(this)
            }
        }, 700L)
    }

    /** Bolt launch animation: once per launcher process, on a cold start only.
     *
     *  The flag is process-scoped on purpose — a config change, a warm activity
     *  recreation or returning Home from an app must never replay it. The timeline
     *  starts on the first drawn frame, so the system splash (Android 12+) hands over
     *  to a frame already painted with the same veil colour. Tap skips; the overlay
     *  is gone after 600 ms no matter what. */
    private fun maybePlayBoltIntro() {
        if (introPlayedInProcess) {
            // Warm start / activity recreation: nothing to hand over, nothing to replay.
            LaunchHandover.markFirstFrameReady()
            return
        }
        introPlayedInProcess = true
        // The decor, not android.R.id.content: this launcher draws its workspace above
        // the content frame, so a child of content is never seen (verified on the Fold 6,
        // 2026-11-19 — the same reason the retired UnboltSplash overlay used the decor).
        // The decor also keeps the entry above the workspace on every posture.
        val decor = window?.decorView as? android.view.ViewGroup
        val parent = decor ?: findViewById<android.view.ViewGroup>(android.R.id.content)
        if (parent == null) {
            Log.w("BoltSplash", "intro skipped: no decor view")
            LaunchHandover.markFirstFrameReady()
            return
        }
        val splash = BoltSplashView(this) { LaunchHandover.markFirstFrameReady() }
        boltIntro = splash
        parent.addView(
            splash,
            android.view.ViewGroup.LayoutParams(
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                android.view.ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        Log.i(
            "BoltSplash",
            "intro added to ${parent.javaClass.simpleName} (${parent.childCount} children)",
        )
        splash.play {
            parent.removeView(splash)
            if (boltIntro === splash) boltIntro = null
        }
    }

    /**
     * Fold/unfold and rotation land here (the manifest consumes orientation/screenSize/
     * screenLayout/smallestScreenSize, so the activity — and a running intro — is never
     * recreated). The intro is given the new size from [WindowMetrics] so its geometry is
     * rebuilt in place; its timeline keeps running from the original start stamp.
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateIntroWindowMetrics()
        // The window can settle one frame after the callback; these calls are idempotent.
        window?.decorView?.post {
            updateIntroWindowMetrics()
            reinitProfileIfStale()
        }
        // Rotation can publish the new bounds a beat later than the config callback on this
        // device; one delayed re-check costs nothing when the profile already matches.
        window?.decorView?.postDelayed({ reinitProfileIfStale() }, 96L)
    }

    /**
     * Rotation / fold defect: this activity consumes orientation|screenSize (manifest), so Android
     * never recreates it. Launcher3 re-inits the DeviceProfile from the current window bounds in
     * `onHandleConfigurationChanged`, but that callback can land before WindowManager publishes the
     * new bounds — `initDeviceProfile` then returns the still-rotated profile, and the workspace
     * keeps the old cell geometry (oversized icons, truncated labels, collapsed dock) until the app
     * is restarted. Re-check on the next frames, when the bounds are settled, and only act when the
     * profile genuinely disagrees with the window.
     */
    private fun reinitProfileIfStale() {
        if (isFinishing || isDestroyed) return
        val dp = deviceProfile ?: return
        val (w, h) = currentWindowSize()
        if (w <= 0 || h <= 0) return
        val props = dp.deviceProperties
        if (props.widthPx == w && props.heightPx == h) return
        val before = "${props.widthPx}x${props.heightPx}"
        if (initDeviceProfile(dp.inv)) {
            applyNewProfile(before, w, h)
            return
        }
        // The supported profile list is built from the display options captured at the last
        // IDP config change. After a fold or a rotation it can still describe the old bounds,
        // in which case getBestMatch() only ever returns the stale profile and initDeviceProfile
        // bails out. Rebuild the grid for the new bounds, then try once more.
        if (profileRefreshAttempted) {
            Log.w(
                "UnboltProfile",
                "profile still stale after grid refresh: window ${w}x$h, profile $before",
            )
            return
        }
        profileRefreshAttempted = true
        dp.inv.onConfigChanged(this)
        val refreshed = deviceProfile
        if (refreshed != null && initDeviceProfile(refreshed.inv)) {
            applyNewProfile(before, w, h)
            window?.decorView?.postDelayed({ profileRefreshAttempted = false }, 1_000L)
            return
        }
        // The grid still resolves to the old profile. Rather than leave a half-laid-out
        // workspace, do what the platform would have done had this activity not consumed
        // orientation|screenSize: rebuild the activity against the new configuration.
        Log.w("UnboltProfile", "profile unresolvable for ${w}x$h — recreating the activity")
        recreate()
        window?.decorView?.postDelayed({ profileRefreshAttempted = false }, 1_000L)
    }

    private fun applyNewProfile(before: String, w: Int, h: Int) {
        dispatchDeviceProfileChanged()
        reapplyUi()
        dragLayer?.recreateControllers()
        model?.rebindCallbacks()
        Log.i("UnboltProfile", "re-init after config change: $before -> ${w}x$h")
    }

    private fun updateIntroWindowMetrics() {
        val intro = boltIntro ?: return
        val (w, h) = currentWindowSize()
        intro.onWindowMetricsChanged(w, h)
    }

    private fun currentWindowSize(): kotlin.Pair<Int, Int> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                return bounds.width() to bounds.height()
            }
        }
        val dm = resources.displayMetrics
        return dm.widthPixels to dm.heightPixels
    }

    override fun onResume() {
        super.onResume()
        HomeAnimationPrefs.refresh(this)
        applyPreferredRefreshRate()
        if (wasPausedForReturn) {
            wasPausedForReturn = false
            animateReturnHome()
        }
        restartIfPending()
        refreshPredictionContainersFromModel()

        // dragLayer can be absent during a cold start if the content view has not been
        // attached yet (the splash hand-over runs first). The listener is an optimisation,
        // so skip it rather than crash the launch.
        val layer = dragLayer ?: return
        layer.viewTreeObserver.addOnDrawListener(
            object : ViewTreeObserver.OnDrawListener {
                private var handled = false

                override fun onDraw() {
                    if (handled) {
                        return
                    }
                    handled = true

                    layer.post {
                        layer.viewTreeObserver.removeOnDrawListener(this)
                        // Drop stuck All Apps RenderEffect on icons after returning home.
                        depthController.clearStuckBlurOnResumeIfHome()
                    }
                }
            },
        )
    }

    override fun onStateSetEnd(state: LauncherState) {
        super.onStateSetEnd(state)
        refreshPredictionContainersFromModel()
    }

    override fun onDestroy() {
        runCatching { com.unbolt.home.polyqon.PolyQonBridge.stop(this) }
        super.onDestroy()
        // Only actually closes if required, safe to call if not enabled
        SmartspacerClient.close()
    }

    override fun getDefaultOverlay(): LauncherOverlayManager = defaultOverlay

    // A burst of preference writes (theme preset, accent, corner scale, backdrop, …) used
    // to recreate the activity synchronously on every single write — that is the "changing
    // a preset lags" report: N writes meant N full recreates. Coalesce the burst into one
    // recreate on the next main-loop turn; onResume still drains anything left pending.
    private var recreatePosted = false

    fun recreateIfNotScheduled() {
        if (sRestartFlags != 0 || recreatePosted) return
        recreatePosted = true
        sRestartFlags = sRestartFlags or FLAG_RECREATE
        android.os.Handler(android.os.Looper.getMainLooper()).post {
            recreatePosted = false
            restartIfPending()
        }
    }

    private fun restartIfPending() {
        when {
            sRestartFlags and FLAG_RESTART != 0 -> unboltHomeApp.restart(false)

            sRestartFlags and FLAG_RECREATE != 0 -> {
                sRestartFlags = 0
                recreate()
            }
        }
    }

    private fun refreshPredictionContainersFromModel() {
        LauncherAppState.getInstance(this).model.loadAsync { dataModel ->
            if (dataModel == null || isDestroyed) return@loadAsync

            val predictedContainers = synchronized(dataModel) {
                listOf(
                    dataModel.itemsIdMap[CONTAINER_ALL_APPS_PREDICTION] as? PredictedContainerInfo,
                    dataModel.itemsIdMap[CONTAINER_HOTSEAT_PREDICTION] as? PredictedContainerInfo,
                    dataModel.itemsIdMap[CONTAINER_WIDGETS_PREDICTION] as? PredictedContainerInfo,
                ).filterNotNull()
            }

            Executors.MAIN_EXECUTOR.execute {
                if (isDestroyed) return@execute
                predictedContainers.forEach(::bindPredictedContainerInfo)
            }
        }
    }

    /**
     * Reloads app icons if there is an active icon pack & [PreferenceManager2.alwaysReloadIcons] is enabled.
     */
    private fun reloadIconsIfNeeded() {
        if (
            preferenceManager2.alwaysReloadIcons.firstCached()
        ) {
            LauncherAppState.getInstance(this).model.reloadIfActive()
        }
    }

    companion object {
        private const val FLAG_RECREATE = 1 shl 0
        private const val FLAG_RESTART = 1 shl 1

        var sRestartFlags = 0

        /** One launch animation per launcher process — never per activity, config change or resume. */
        @Volatile private var introPlayedInProcess = false

        /** One first-run tour check per launcher process; the flag itself lives in prefs2. */
        @Volatile private var tutorialTriggeredInProcess = false

        val instance get() = if (UnboltHomeApp.isInitialized) UnboltHomeApp.launcher else null
    }
}

val Context.launcher: UnboltHomeLauncher
    get() = BaseActivity.fromContext(this)

val Context.launcherNullable: UnboltHomeLauncher? get() = try {
    launcher
} catch (_: IllegalArgumentException) {
    null
}
