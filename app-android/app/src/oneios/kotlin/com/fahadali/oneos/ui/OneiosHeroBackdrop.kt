package com.fahadali.oneos.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.LinearGradient
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

/** A moving card gradient with soft color behind the home title. */
class OneiosHeroBackdrop @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    init {
        // Blur this artwork layer only; the iOS 27 title and status are separate, sharp views.
        val radius = 14f * resources.displayMetrics.density
        setRenderEffect(RenderEffect.createBlurEffect(radius, radius, Shader.TileMode.CLAMP))
    }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
    private val shaderMatrix = Matrix()
    private val startedAt = SystemClock.uptimeMillis()
    private var cardGradient: LinearGradient? = null
    private var radii = floatArrayOf()
    private var blooms = emptyArray<RadialGradient>()
    private var lightSweep: LinearGradient? = null
    private var frameQueued = false
    private val nextFrame = Runnable {
        frameQueued = false
        if (isShown && windowVisibility == VISIBLE) {
            invalidate()
            scheduleFrame()
        }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (w == 0 || h == 0) return
        cardGradient = LinearGradient(
            -w * 0.3f, 0f, w * 1.3f, h.toFloat(),
            intArrayOf(0xFFAE56AE.toInt(), 0xFF4F4FAF.toInt(), 0xFF17377F.toInt(), 0xFF477DC0.toInt(), 0xFF9056A5.toInt()),
            floatArrayOf(0f, 0.24f, 0.50f, 0.77f, 1f), Shader.TileMode.CLAMP,
        )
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
        val phase = elapsed * (Math.PI * 2.0 / 8000.0)
        cardGradient?.let { gradient ->
            shaderMatrix.setTranslate(width * 0.43f * sin(phase).toFloat(), height * 0.18f * sin(phase + 1.5).toFloat())
            gradient.setLocalMatrix(shaderMatrix)
            paint.shader = gradient
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        }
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
    }

    private fun drawBloom(canvas: Canvas, index: Int, x: Float, y: Float) {
        shaderMatrix.setTranslate(x, y)
        blooms[index].setLocalMatrix(shaderMatrix)
        paint.shader = blooms[index]
        canvas.drawCircle(x, y, radii[index], paint)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        scheduleFrame()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) { invalidate(); scheduleFrame() } else stopFrames()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) { invalidate(); scheduleFrame() } else stopFrames()
    }

    override fun onDetachedFromWindow() {
        stopFrames()
        super.onDetachedFromWindow()
    }

    private fun stopFrames() {
        removeCallbacks(nextFrame)
        frameQueued = false
    }

    private fun scheduleFrame() {
        if (!frameQueued && isAttachedToWindow && isShown && windowVisibility == VISIBLE) {
            frameQueued = true
            postDelayed(nextFrame, 50L)
        }
    }
}
