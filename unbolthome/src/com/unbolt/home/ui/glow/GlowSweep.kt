/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.glow

import android.animation.ValueAnimator
import android.os.Looper
import android.view.View
import android.view.animation.LinearInterpolator
import java.lang.ref.WeakReference
import java.util.WeakHashMap
import kotlin.math.cos

/**
 * One travelling light sweep and one breathing halo per window.
 *
 * Every glowing surface in a window subscribes here instead of running its own
 * animator: the sweep and the breath are properties of the screen, not of the
 * card, so two cards that appear together travel together and the launcher
 * never pays for N clocks. A single animator drives both: the beam position is
 * its own fraction, and the breath is accumulated from the same frames over a
 * ~9 s cycle, so adding breathing to a card costs nothing extra. The animator
 * runs on the window's root view and stops whenever that root is detached or
 * its window is not visible, then restarts when the window comes back.
 *
 * Subscribe with [attach] from the main thread; targets are held weakly so a
 * dismissed popup cannot leak. [Target.onGlowFrame] is delivered per frame,
 * no allocation per frame.
 */
object GlowSweep {

    /** Full travel of one beam, in ms. */
    const val PERIOD_MS = 6200L

    /** One full breath (swell in and out), in ms. */
    const val BREATH_PERIOD_MS = 9000L

    /** Resting size of the halo relative to its full strength. */
    const val BREATH_MIN = 0.78f

    /**
     * Receives one frame of the shared clock.
     *
     * @param beam 0f (left of the surface) to 1f for surfaces that draw the beam.
     * @param breath halo multiplier between [BREATH_MIN] and 1f.
     */
    interface Target {
        fun onGlowFrame(beam: Float, breath: Float)
    }

    private val drivers = WeakHashMap<View, GlowSweepDriver>()

    /**
     * Subscribes [target] to the sweep of the window [anchor] lives in. If the
     * anchor is not attached yet (a view inflated but not added), the
     * subscription is deferred until it is.
     */
    @JvmStatic
    fun attach(anchor: View, target: Target) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            return
        }
        if (anchor.isAttachedToWindow) {
            register(anchor.rootView, target)
        } else {
            anchor.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    v.removeOnAttachStateChangeListener(this)
                    register(v.rootView, target)
                }

                override fun onViewDetachedFromWindow(v: View) = Unit
            })
        }
    }

    /** Removes a subscription made with [attach]. Safe to call when absent. */
    @JvmStatic
    fun detach(anchor: View, target: Target) {
        drivers[anchor.rootView]?.remove(target)
    }

    /** Current beam position of the window [anchor] lives in, or 0 when idle. */
    @JvmStatic
    fun progress(anchor: View): Float = drivers[anchor.rootView]?.beam ?: 0f

    /** Current breath multiplier of the window [anchor] lives in, 1 when idle. */
    @JvmStatic
    fun breath(anchor: View): Float = drivers[anchor.rootView]?.breath ?: 1f

    private fun register(root: View, target: Target) {
        val driver = drivers.getOrPut(root) { GlowSweepDriver(root) }
        driver.add(target)
    }
}

internal class GlowSweepDriver(rootView: View) {

    // Weak on purpose: the driver is the map value, so a strong root reference
    // would keep the weak key (and the whole window) alive forever.
    private val root = WeakReference(rootView)
    private val targets = ArrayList<WeakReference<GlowSweep.Target>>()

    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = GlowSweep.PERIOD_MS
        interpolator = LinearInterpolator()
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.RESTART
        addUpdateListener { onFrame(it.animatedFraction) }
    }

    private var running = false

    /** Beam position, 0..1. */
    internal var beam: Float = 0f
        private set

    /** Halo multiplier, [GlowSweep.BREATH_MIN]..1. */
    internal var breath: Float = 1f
        private set

    // Breathing is accumulated from the same animator frames as the beam, so
    // one clock covers both without a second animator.
    private var elapsedMs = 0f
    private var lastFraction = 0f

    private val attachListener = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = updateRunningState()

        override fun onViewDetachedFromWindow(v: View) = updateRunningState()
    }

    // API 34+ uses the platform window-visibility callback; older releases fall back to
    // attach state + the window owner's lifecycle. Never touch the API 34 listener
    // itself here, or the driver cannot even be loaded below 34.
    @Suppress("unused")
    private val windowWatcher = rootView.watchWindowVisibility(null) { updateRunningState() }

    init {
        rootView.addOnAttachStateChangeListener(attachListener)
        updateRunningState()
    }

    fun add(target: GlowSweep.Target) {
        var i = 0
        while (i < targets.size) {
            if (targets[i].get() === target) {
                updateRunningState()
                return
            }
            i++
        }
        targets.add(WeakReference(target))
        updateRunningState()
    }

    fun remove(target: GlowSweep.Target) {
        var i = 0
        while (i < targets.size) {
            if (targets[i].get() === target) {
                targets.removeAt(i)
            } else {
                i++
            }
        }
        updateRunningState()
    }

    private fun onFrame(fraction: Float) {
        beam = fraction

        // Frames of a repeating animator wrap 1 -> 0; unwrap that into elapsed
        // time and fold it into the (slower) breath cycle.
        var delta = fraction - lastFraction
        if (delta < 0f) {
            delta += 1f
        }
        lastFraction = fraction
        elapsedMs += delta * GlowSweep.PERIOD_MS
        if (elapsedMs >= GlowSweep.BREATH_PERIOD_MS) {
            elapsedMs -= GlowSweep.BREATH_PERIOD_MS
        }
        // Cosine swell: 0 at both ends, 1 in the middle — ease-in-out with no
        // lookup table and no allocation.
        val swell = (1f - cos(Math.PI * 2.0 * elapsedMs / GlowSweep.BREATH_PERIOD_MS).toFloat()) * 0.5f
        breath = GlowSweep.BREATH_MIN + (1f - GlowSweep.BREATH_MIN) * swell

        dispatch()
    }

    /** Index loop on purpose: an Iterator would allocate on every frame. */
    private fun dispatch() {
        var i = 0
        while (i < targets.size) {
            val target = targets[i].get()
            if (target == null) {
                targets.removeAt(i)
            } else {
                target.onGlowFrame(beam, breath)
                i++
            }
        }
        if (targets.isEmpty() && running) {
            // Every surface went away (popup dismissed): park the clock instead
            // of animating an empty window.
            running = false
            animator.cancel()
            beam = 0f
            breath = 1f
        }
    }

    private fun updateRunningState() {
        if (targets.isEmpty()) {
            stop()
            return
        }
        val view = root.get()
        val shouldRun = view != null &&
            view.isAttachedToWindow &&
            view.windowVisibility == View.VISIBLE &&
            ValueAnimator.areAnimatorsEnabled()
        if (shouldRun && !running) {
            running = true
            animator.start()
        } else if (!shouldRun && running) {
            stop()
        }
    }

    private fun stop() {
        running = false
        animator.cancel()
        if (beam != 0f || breath != 1f) {
            beam = 0f
            breath = 1f
            dispatch()
        }
    }
}
