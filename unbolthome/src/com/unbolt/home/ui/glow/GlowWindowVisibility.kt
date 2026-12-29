/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.glow

import android.os.Build
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Follows whether a view's window is currently visible.
 *
 * [ViewTreeObserver.OnWindowVisibilityChangeListener] only exists on API 34+, so this
 * factory keeps every caller off that class below 34 and still delivers the same
 * "visible / not visible" signal there.
 */
internal interface WindowVisibilityWatcher {
    fun start()
    fun stop()
}

/**
 * Returns a started watcher for [view]; call [WindowVisibilityWatcher.stop] to release
 * it. [onChange] is only invoked when the state actually changes.
 *
 * On API 34+ the platform callback does the work. Below that, the fallback combines the
 * classic attach-state listener with the window owner's lifecycle: STARTED means the
 * window can be seen (a stopped/backgrounded screen must not animate), and
 * [View.isShown] / [View.getWindowVisibility] cover the ".isShown" edge cases such as a
 * view inside a hidden ancestor. An `OnPreDrawListener` re-evaluates the state on every
 * frame the window actually draws, so the animation starts again when the window comes
 * back without any polling timer.
 *
 * [owner] may be null; then only attach state, [View.isShown] and the pre-draw frames
 * are used (enough for drawables that live inside the launcher's always-visible window).
 */
internal fun View.watchWindowVisibility(
    owner: LifecycleOwner?,
    onChange: (Boolean) -> Unit,
): WindowVisibilityWatcher {
    val watcher: WindowVisibilityWatcher =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            Api34WindowVisibility(this, onChange)
        } else {
            LegacyWindowVisibility(this, owner, onChange)
        }
    watcher.start()
    return watcher
}

/** The real thing: exists only on API 34+, never loaded on older releases. */
@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
private class Api34WindowVisibility(
    private val view: View,
    private val onChange: (Boolean) -> Unit,
) : WindowVisibilityWatcher {

    private val listener =
        ViewTreeObserver.OnWindowVisibilityChangeListener { visibility ->
            onChange(visibility == View.VISIBLE)
        }

    override fun start() {
        view.viewTreeObserver.addOnWindowVisibilityChangeListener(listener)
        onChange(view.windowVisibility == View.VISIBLE)
    }

    override fun stop() {
        view.viewTreeObserver.removeOnWindowVisibilityChangeListener(listener)
    }
}

/**
 * API 26-33 fallback. Nothing here references the API 34 callback, so the class loads and
 * runs on every supported release.
 */
private class LegacyWindowVisibility(
    private val view: View,
    private val owner: LifecycleOwner?,
    private val onChange: (Boolean) -> Unit,
) : WindowVisibilityWatcher {

    private var started = false
    private var lastVisible: Boolean? = null

    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = publish()

        override fun onViewDetachedFromWindow(v: View) = publish()
    }

    private val preDrawListener = ViewTreeObserver.OnPreDrawListener {
        publish()
        true
    }

    private val lifecycleObserver =
        LifecycleEventObserver { _, _ -> publish() }

    override fun start() {
        if (started) {
            return
        }
        started = true
        view.addOnAttachStateChangeListener(attachListener)
        view.viewTreeObserver.addOnPreDrawListener(preDrawListener)
        owner?.lifecycle?.addObserver(lifecycleObserver)
        publish()
    }

    override fun stop() {
        if (!started) {
            return
        }
        started = false
        view.removeOnAttachStateChangeListener(attachListener)
        view.viewTreeObserver.removeOnPreDrawListener(preDrawListener)
        owner?.lifecycle?.removeObserver(lifecycleObserver)
    }

    private fun publish() {
        val visible = view.isAttachedToWindow &&
            view.isShown &&
            view.windowVisibility == View.VISIBLE &&
)
        if (visible != lastVisible) {
            lastVisible = visible
            onChange(visible)
        }
    }
}
