// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.unbolt.home.launcher.R

/**
 * The Now Bar capsule: a thin rounded strip whose fill follows a live
 * notification's progress. Hand-drawn instead of a ProgressBar so the R1 pays
 * for one view and two draw calls - no layers, no animators.
 */
class NowBarCapsuleView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val capsuleHeight = resources.getDimensionPixelSize(R.dimen.now_bar_capsule_height)

    private var progress = -1f
    private var indeterminate = false

    init {
        visibility = GONE
        trackPaint.style = Paint.Style.FILL
        fillPaint.style = Paint.Style.FILL
    }

    /** [progress] is 0..1; -1 hides the capsule unless [indeterminate]. */
    fun setProgress(progress: Float, indeterminate: Boolean) {
        this.progress = progress
        this.indeterminate = indeterminate
        val show = indeterminate || progress >= 0f
        visibility = if (show) VISIBLE else GONE
        if (show) invalidate()
    }

    fun setColors(trackColor: Int, fillColor: Int) {
        trackPaint.color = trackColor
        fillPaint.color = fillColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(capsuleHeight, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val h = height.toFloat()
        if (h <= 0f) return
        val radius = h / 2f
        canvas.drawRoundRect(0f, 0f, width.toFloat(), h, radius, radius, trackPaint)
        val fraction = if (indeterminate) INDETERMINATE_FRACTION else progress.coerceIn(0f, 1f)
        if (fraction > 0f) {
            canvas.drawRoundRect(0f, 0f, width * fraction, h, radius, radius, fillPaint)
        }
    }

    private companion object {
        const val INDETERMINATE_FRACTION = 0.33f
    }
}
