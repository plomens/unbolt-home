/*
 * Copyright 2026, Unbolt Inc.
 *
 * Licensed under the GPL-3.0-or-later
 */

package com.unbolt.home.ui.glow

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import androidx.core.graphics.ColorUtils

/**
 * The View-layer half of the card glow.
 *
 * It is drawn in a view's overlay so it never touches padding, hit areas or
 * layout: the accent halo hugs the inside of the edge and slowly breathes with
 * the window's shared clock, the 1 dp accent rim sits on it, and — only for the
 * one or two feature surfaces per screen — the travelling beam crosses it.
 * The accent-tinted elevation shadow is set on the view by
 * [LauncherGlowCard.apply].
 *
 * Everything it needs is allocated once in the constructor; [draw] only reuses
 * its own paint/path/rect fields.
 */
class GlowCardDrawable(
    private val accent: Int,
    private val radiusPx: Float,
    private val density: Float,
    private val beamEnabled: Boolean,
) : Drawable(), GlowSweep.Target {

    private val path = Path()
    private val rect = RectF()
    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamCorePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val beamSparkPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var beam = 0f
    private var breath = 1f

    init {
        haloPaint.style = Paint.Style.STROKE
        rimPaint.style = Paint.Style.STROKE
        rimPaint.strokeWidth = density
        rimPaint.color = ColorUtils.setAlphaComponent(
            accent,
            (LauncherGlowCard.BORDER_ALPHA * 255f).toInt(),
        )
        beamGlowPaint.style = Paint.Style.STROKE
        beamGlowPaint.strokeCap = Paint.Cap.ROUND
        beamGlowPaint.color =
            ColorUtils.setAlphaComponent(accent, (LauncherGlowCard.BEAM_GLOW_ALPHA * 255f).toInt())
        beamCorePaint.style = Paint.Style.STROKE
        beamCorePaint.strokeCap = Paint.Cap.ROUND
        beamCorePaint.color =
            ColorUtils.setAlphaComponent(accent, (LauncherGlowCard.BEAM_CORE_ALPHA * 255f).toInt())
        beamSparkPaint.style = Paint.Style.STROKE
        beamSparkPaint.strokeCap = Paint.Cap.ROUND
        beamSparkPaint.color =
            ColorUtils.setAlphaComponent(0xFFFFFFFF.toInt(), (LauncherGlowCard.BEAM_SPARK_ALPHA * 255f).toInt())
    }

    /** Starts following this surface's window clock. */
    fun attachTo(view: View) {
        GlowSweep.attach(view, this)
    }

    fun detachFrom(view: View) {
        GlowSweep.detach(view, this)
    }

    override fun onGlowFrame(beamPosition: Float, breathScale: Float) {
        if (beamPosition == beam && breathScale == breath) {
            return
        }
        beam = beamPosition
        breath = breathScale
        invalidateSelf()
    }

    override fun draw(canvas: Canvas) {
        val area = bounds
        if (area.width() <= 0 || area.height() <= 0) {
            return
        }
        rect.set(area)
        path.reset()
        path.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW)

        drawHalo(canvas)
        canvas.drawPath(path, rimPaint)

        if (beamEnabled && beam > 0f) {
            drawBeam(canvas, area)
        }
    }

    /** Soft accent edge, widest and faintest first, so it reads as light not a line. */
    private fun drawHalo(canvas: Canvas) {
        val base = LauncherGlowCard.HALO_ALPHA * breath
        for (layer in HALO_LAYERS downTo 1) {
            val spread = layer / HALO_LAYERS.toFloat()
            haloPaint.strokeWidth = density * (2f + layer * 1.6f)
            haloPaint.color = ColorUtils.setAlphaComponent(
                accent,
                (base * 0.16f * (1f - spread * 0.55f) * 255f).toInt(),
            )
            canvas.drawPath(path, haloPaint)
        }
    }

    private fun drawBeam(canvas: Canvas, area: Rect) {
        val width = area.width().toFloat()
        val height = area.height().toFloat()
        val slope = height * 0.28f
        val margin = density * 18f
        val x = -slope - margin + (width + slope + margin * 2f) * beam

        beamGlowPaint.strokeWidth = density * LauncherGlowCard.BEAM_GLOW_WIDTH_DP
        beamCorePaint.strokeWidth = density * LauncherGlowCard.BEAM_CORE_WIDTH_DP
        beamSparkPaint.strokeWidth = density * LauncherGlowCard.BEAM_SPARK_WIDTH_DP

        val save = canvas.save()
        canvas.clipPath(path)
        canvas.drawLine(x, 0f, x + slope, height, beamGlowPaint)
        canvas.drawLine(x, 0f, x + slope, height, beamCorePaint)
        canvas.drawLine(x, 0f, x + slope, height, beamSparkPaint)
        canvas.restoreToCount(save)
    }

    override fun setAlpha(alpha: Int) {
        rimPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        rimPaint.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        const val HALO_LAYERS = 4
    }
}
