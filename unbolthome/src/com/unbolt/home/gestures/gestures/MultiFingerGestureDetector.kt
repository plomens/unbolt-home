/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.gestures

import android.content.Context
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import kotlin.math.abs

/**
 * Watches two-finger touches on the workspace and turns them into the launcher's
 * own actions: pinch in, pinch out, rotate clockwise and rotate anticlockwise.
 *
 * Design notes:
 *  - it never consumes the event stream, so paging, icon drags and the swipe
 *    controller behave exactly as before;
 *  - the gesture is resolved once, when the last finger lifts, so a pinch that
 *    is really a two-finger swipe does not also fire an action;
 *  - rotation wins over scale when both moved, because a rotated two-finger
 *    gesture almost always has some incidental scale change.
 */
class MultiFingerGestureDetector(
    context: Context,
    private val callback: Callback,
) {
    interface Callback {
        fun onPinchIn()
        fun onPinchOut()
        fun onRotateClockwise()
        fun onRotateCounterClockwise()
    }

    private var accumulatedScale = 1f
    private var accumulatedRotation = 0f
    private var lastAngle = Float.NaN
    private var tracking = false

    private val scaleDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScale(detector: ScaleGestureDetector): Boolean {
                if (detector.previousSpan > 0f) {
                    accumulatedScale *= detector.currentSpan / detector.previousSpan
                }
                return true
            }
        },
    )

    fun onTouch(event: MotionEvent) {
        scaleDetector.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.pointerCount == 2) {
                    tracking = true
                    accumulatedScale = 1f
                    accumulatedRotation = 0f
                    lastAngle = angleOf(event)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (tracking && event.pointerCount == 2) {
                    val angle = angleOf(event)
                    if (!lastAngle.isNaN()) {
                        accumulatedRotation += normalise(angle - lastAngle)
                    }
                    lastAngle = angle
                }
            }

            MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_UP -> {
                if (tracking && event.pointerCount <= 2) {
                    tracking = false
                    lastAngle = Float.NaN
                    resolve()
                }
            }

            MotionEvent.ACTION_CANCEL -> {
                tracking = false
                lastAngle = Float.NaN
                accumulatedScale = 1f
                accumulatedRotation = 0f
            }
        }
    }

    private fun resolve() {
        if (abs(accumulatedRotation) >= ROTATION_THRESHOLD_DEGREES) {
            if (accumulatedRotation > 0f) {
                callback.onRotateClockwise()
            } else {
                callback.onRotateCounterClockwise()
            }
        } else if (accumulatedScale <= PINCH_IN_RATIO) {
            callback.onPinchIn()
        } else if (accumulatedScale >= PINCH_OUT_RATIO) {
            callback.onPinchOut()
        }
        accumulatedScale = 1f
        accumulatedRotation = 0f
    }

    private fun angleOf(event: MotionEvent): Float {
        if (event.pointerCount < 2) return Float.NaN
        val dx = event.getX(1) - event.getX(0)
        val dy = event.getY(1) - event.getY(0)
        return Math.toDegrees(kotlin.math.atan2(dy.toDouble(), dx.toDouble())).toFloat()
    }

    /** Keeps the accumulated rotation inside -180..180 so a wrap does not flip the sign. */
    private fun normalise(delta: Float): Float {
        var d = delta
        while (d > 180f) d -= 360f
        while (d < -180f) d += 360f
        return d
    }

    private companion object {
        const val PINCH_IN_RATIO = 0.80f
        const val PINCH_OUT_RATIO = 1.25f
        const val ROTATION_THRESHOLD_DEGREES = 30f
    }
}
