package com.fahadali.oneos.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

/** Slow, soft color behind the home title. No bitmap blur or continuously running animator. */
class OneiosHeroBackdrop @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val shaderMatrix = Matrix()
    private val startedAt = SystemClock.uptimeMillis()
    private var radii = floatArrayOf()
    private var blooms = emptyArray<RadialGradient>()
    private var frameQueued = false
    private val nextFrame = Runnable {
        frameQueued = false
        if (isShown && windowVisibility == VISIBLE && ValueAnimator.areAnimatorsEnabled()) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        radii = floatArrayOf(w * 0.70f, w * 0.61f, w * 0.56f)
        blooms = arrayOf(
            bloom(radii[0], 0x7AFF91C8.toInt()),
            bloom(radii[1], 0x7197DFFF.toInt()),
            bloom(radii[2], 0x568C80FF.toInt()),
        )
    }

    private fun bloom(radius: Float, color: Int) = RadialGradient(
        0f, 0f, radius,
        intArrayOf(color, Color.argb(Color.alpha(color) / 3, Color.red(color), Color.green(color), Color.blue(color)), Color.TRANSPARENT),
        floatArrayOf(0f, 0.53f, 1f), Shader.TileMode.CLAMP,
    )

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (blooms.isEmpty()) return
        val motion = ValueAnimator.areAnimatorsEnabled()
        val phase = if (motion) (SystemClock.uptimeMillis() - startedAt) * (Math.PI * 2.0 / 18000.0) else 0.0
        drawBloom(canvas, 0, width * (0.12f + 0.13f * sin(phase).toFloat()), height * (0.23f + 0.13f * sin(phase * 0.7).toFloat()))
        drawBloom(canvas, 1, width * (0.86f + 0.10f * sin(phase * 0.8 + 1.7).toFloat()), height * (0.80f + 0.13f * sin(phase + 2.2).toFloat()))
        drawBloom(canvas, 2, width * (0.50f + 0.13f * sin(phase * 0.65 + 3.0).toFloat()), height * (0.15f + 0.10f * sin(phase + 3.8).toFloat()))
        paint.shader = null
        if (motion && isShown && windowVisibility == VISIBLE && !frameQueued) {
            frameQueued = true
            postDelayed(nextFrame, 50L)
        }
    }

    private fun drawBloom(canvas: Canvas, index: Int, x: Float, y: Float) {
        shaderMatrix.setTranslate(x, y)
        blooms[index].setLocalMatrix(shaderMatrix)
        paint.shader = blooms[index]
        canvas.drawCircle(x, y, radii[index], paint)
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) invalidate() else stopFrames()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) invalidate() else stopFrames()
    }

    override fun onDetachedFromWindow() {
        stopFrames()
        super.onDetachedFromWindow()
    }

    private fun stopFrames() {
        removeCallbacks(nextFrame)
        frameQueued = false
    }
}
