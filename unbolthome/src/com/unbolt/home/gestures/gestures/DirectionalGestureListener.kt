// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.gestures

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import android.view.GestureDetector
import android.view.GestureDetector.SimpleOnGestureListener
import android.view.MotionEvent
import android.view.View
import android.view.View.OnTouchListener
import kotlin.math.abs
import com.unbolt.home.launcher.BuildConfig

abstract class DirectionalGestureListener(ctx: Context?) : OnTouchListener {
    private val mGestureDetector = GestureDetector(ctx, GestureListener())
    private var handledGesture = false

    // The thresholds are distances/speeds, so they are defined in dp and scaled here. Raw pixels
    // made a swipe three times longer on a 3x screen than on a 1x one; on the 320dpi Rabbit R1
    // (240x320dp) a 100px threshold was 50dp, a sixth of the screen height.
    private val density = ctx?.resources?.displayMetrics?.density ?: 1f
    private val swipeThreshold = SWIPE_THRESHOLD_DP * density
    private val swipeVelocityThreshold = SWIPE_VELOCITY_THRESHOLD_DP * density

    fun onTouchEvent(event: MotionEvent): Boolean {
        handledGesture = false
        mGestureDetector.onTouchEvent(event)

        val action = event.actionMasked
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            onActionUp(handledGesture)
        }

        return handledGesture
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouch(v: View, event: MotionEvent): Boolean {
        return onTouchEvent(event)
    }

    inner class GestureListener : SimpleOnGestureListener() {

        private fun shouldReactToSwipe(diff: Float, velocity: Float): Boolean = abs(diff) > swipeThreshold && abs(velocity) > swipeVelocityThreshold

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float,
        ): Boolean {
            val diffX = e2.x - (e1?.x ?: 0f)
            val diffY = e2.y - (e1?.y ?: 0f)
            onScroll(diffX, diffY)
            return false
        }

        override fun onDown(e: MotionEvent): Boolean {
            return true
        }

        override fun onFling(
            e1: MotionEvent?,
            e2: MotionEvent,
            velocityX: Float,
            velocityY: Float,
        ): Boolean {
            val diffY = e2.y - (e1?.y ?: 0f)
            val diffX = e2.x - (e1?.x ?: 0f)

            if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "onFling: y " + shouldReactToSwipe(diffY, velocityY))
            if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "onFling: X " + shouldReactToSwipe(diffX, velocityX))

            handledGesture = when {
                shouldReactToSwipe(diffY, velocityY) -> {
                    if (diffY < 0) {
                        if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "Swipe Up Detected")
                        onSwipeTop(velocityY)
                    } else {
                        if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "Swipe Down Detected")
                        onSwipeDown(velocityY)
                    }
                }

                shouldReactToSwipe(diffX, velocityX) -> {
                    if (diffX > 0) {
                        if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "Swipe Right Detected")
                        onSwipeRight(velocityX)
                    } else {
                        if (BuildConfig.DEBUG) Log.d("GESTURE_DETECTION", "Swipe Left Detected")
                        onSwipeLeft(velocityX)
                    }
                }

                else -> false
            }
            return handledGesture
        }
    }

    abstract fun onSwipeRight(velocity: Float): Boolean
    abstract fun onSwipeLeft(velocity: Float): Boolean
    abstract fun onSwipeTop(velocity: Float): Boolean
    abstract fun onSwipeDown(velocity: Float): Boolean

    open fun onScroll(diffX: Float, diffY: Float) {}
    open fun onActionUp(handled: Boolean) {}

    companion object {
        /**  We dampen the velocity slightly so the icon doesn't fly off-screen */
        const val VELOCITY_FACTOR = 0.5f

        const val TRANSLATION_FACTOR = 0.05f

        /** Minimum travel for a swipe, in dp. 32dp keeps short swipes usable on a 320dp screen. */
        private const val SWIPE_THRESHOLD_DP = 32f

        /** Minimum speed for a swipe, in dp per second. */
        private const val SWIPE_VELOCITY_THRESHOLD_DP = 50f
    }
}
