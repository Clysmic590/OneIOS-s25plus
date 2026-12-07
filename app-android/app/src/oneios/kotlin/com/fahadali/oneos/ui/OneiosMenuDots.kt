package com.fahadali.oneos.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import com.fahadali.oneos.R

/** Draw the menu dots around the view's true center, independent of font baselines. */
class OneiosMenuDots @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.oneios_check_title)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val cx = width / 2f
        val cy = height / 2f
        val spacing = 6f * density
        val radius = 1.8f * density
        canvas.drawCircle(cx - spacing, cy, radius, paint)
        canvas.drawCircle(cx, cy, radius, paint)
        canvas.drawCircle(cx + spacing, cy, radius, paint)
    }
}
