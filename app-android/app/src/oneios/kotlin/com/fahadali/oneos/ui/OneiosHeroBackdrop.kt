package com.fahadali.oneos.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.LinearGradient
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
    private var lightSweep: LinearGradient? = null
    private var frameQueued = false
    private val nextFrame = Runnable {
        frameQueued = false
        if (isShown && windowVisibility == VISIBLE) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        radii = floatArrayOf(w * 0.66f, w * 0.59f, w * 0.50f)
        blooms = arrayOf(
            bloom(radii[0], 0xB0FF83C5.toInt()),
            bloom(radii[1], 0x9B7FDFFF.toInt()),
            bloom(radii[2], 0x7EAB8BFF.toInt()),
        )
        lightSweep = LinearGradient(
            -w * 0.42f, 0f, w * 0.42f, h.toFloat(),
            intArrayOf(Color.TRANSPARENT, 0x44FFFFFF, Color.TRANSPARENT),
            floatArrayOf(0f, 0.50f, 1f), Shader.TileMode.CLAMP,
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
        val elapsed = SystemClock.uptimeMillis() - startedAt
        val phase = elapsed * (Math.PI * 2.0 / 9000.0)
        drawBloom(canvas, 0, width * (0.05f + 0.28f * sin(phase).toFloat()), height * (0.20f + 0.25f * sin(phase * 0.8).toFloat()))
        drawBloom(canvas, 1, width * (0.85f + 0.23f * sin(phase * 0.9 + 1.7).toFloat()), height * (0.72f + 0.20f * sin(phase + 2.2).toFloat()))
        drawBloom(canvas, 2, width * (0.50f + 0.25f * sin(phase * 0.7 + 3.0).toFloat()), height * (0.17f + 0.23f * sin(phase + 3.8).toFloat()))
        lightSweep?.let { sweep ->
            val travel = (elapsed % 6500L) / 6500f
            shaderMatrix.setTranslate(width * (-0.75f + travel * 2.5f), 0f)
            sweep.setLocalMatrix(shaderMatrix)
            paint.shader = sweep
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
        paint.shader = null
        if (isShown && windowVisibility == VISIBLE && !frameQueued) {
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
