// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright 2026, Unbolt Inc.

package com.unbolt.home.smartspace

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Typeface
import android.text.style.ReplacementSpan
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Draws text as a dot matrix: the text is rendered once into a coverage
 * bitmap, sampled on a square grid and redrawn as dots. The mask is cached, so
 * a redraw is a single bitmap blit - cheap enough for the R1's MT6765. The
 * underlying characters stay in the text, so screen readers still read them.
 */
class DotMatrixSpan(private val label: CharSequence) : ReplacementSpan() {

    private var mask: Bitmap? = null
    private var maskTextSize = 0f

    override fun getSize(
        paint: Paint,
        text: CharSequence,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int {
        ensureMask(paint)
        val dots = mask ?: return 0
        if (fm != null) {
            fm.ascent = -dots.height
            fm.descent = 0
            fm.top = fm.ascent
            fm.bottom = 0
        }
        return dots.width
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        ensureMask(paint)
        val dots = mask ?: return
        val tint = Paint().apply {
            colorFilter = PorterDuffColorFilter(paint.color, PorterDuff.Mode.SRC_IN)
        }
        canvas.drawBitmap(dots, x, (y - dots.height).toFloat(), tint)
    }

    private fun ensureMask(paint: Paint) {
        if (mask != null && maskTextSize == paint.textSize) return
        maskTextSize = paint.textSize
        val textPaint = Paint(paint).apply {
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
            color = Color.WHITE
        }
        val metrics = textPaint.fontMetrics
        val textWidth = textPaint.measureText(label, 0, label.length)
        val textHeight = metrics.descent - metrics.ascent
        val pitch = (paint.textSize / ROWS_PER_EM).coerceAtLeast(1f)
        val columns = ceil(textWidth / pitch).toInt().coerceAtLeast(1)
        val rows = ceil(textHeight / pitch).toInt().coerceAtLeast(1)

        val coverage = Bitmap.createBitmap(
            columns * SUPERSAMPLE,
            rows * SUPERSAMPLE,
            Bitmap.Config.ARGB_8888,
        )
        Canvas(coverage).apply {
            scale(SUPERSAMPLE / pitch, SUPERSAMPLE / pitch)
            drawText(label, 0, label.length, 0f, -metrics.ascent, textPaint)
        }
        val pixels = IntArray(coverage.width * coverage.height)
        coverage.getPixels(pixels, 0, coverage.width, 0, 0, coverage.width, coverage.height)

        val cell = pitch.roundToInt().coerceAtLeast(2)
        val dots = Bitmap.createBitmap(columns * cell, rows * cell, Bitmap.Config.ARGB_8888)
        val dotCanvas = Canvas(dots)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val radius = cell * DOT_RADIUS
        val samples = SUPERSAMPLE * SUPERSAMPLE
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                var alpha = 0
                for (sy in 0 until SUPERSAMPLE) {
                    val line = (row * SUPERSAMPLE + sy) * coverage.width + column * SUPERSAMPLE
                    for (sx in 0 until SUPERSAMPLE) {
                        alpha += pixels[line + sx] ushr 24
                    }
                }
                if (alpha / (samples * 255f) >= COVERAGE_THRESHOLD) {
                    dotCanvas.drawCircle(
                        column * cell + cell / 2f,
                        row * cell + cell / 2f,
                        radius,
                        dotPaint,
                    )
                }
            }
        }
        coverage.recycle()
        mask = dots
    }

    private companion object {
        const val ROWS_PER_EM = 7f
        const val SUPERSAMPLE = 4
        const val DOT_RADIUS = 0.30f
        const val COVERAGE_THRESHOLD = 0.22f
    }
}
