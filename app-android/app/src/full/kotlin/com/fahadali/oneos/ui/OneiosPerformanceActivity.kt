package com.fahadali.oneos.ui

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.core.widget.NestedScrollView
import com.fahadali.oneos.R
import com.fahadali.oneos.core.model.OneiosLogs
import com.fahadali.oneos.core.model.OneiosPerformance
import com.fahadali.oneos.session.OneiosLogsJob
import dev.oneuiproject.oneui.layout.ToolbarLayout
import java.util.Locale

/** Local, read-only view of bounded measurements in the latest session log. */
class OneiosPerformanceActivity : EdgeToEdgeActivity() {
    private var unsubscribe: (() -> Unit)? = null
    private var shownLines = -1
    private var parseGeneration = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_oneios_performance)
        val toolbar = findViewById<ToolbarLayout>(R.id.oneios_performance_toolbar)
        toolbar.setTitle(getString(R.string.oneios_performance_title))
        toolbar.showNavigationButtonAsBack = true
        toolbar.setNavigationButtonOnClickListener { onBackPressedDispatcher.onBackPressed() }
        toolbar.setAdaptiveMarginProvider(dev.oneuiproject.oneui.widget.AdaptiveCoordinatorLayout.MARGIN_PROVIDER_ZERO)
        toolbar.setEdgeInsetHorizontal(0f)
        val scroll = findViewById<NestedScrollView>(R.id.oneios_performance_scroll)
        applyEdgeToEdgeInsets(toolbar) { bottom -> scroll.setPadding(0, 0, 0, bottom) }
        toolbar.findViewById<dev.oneuiproject.oneui.widget.RoundedFrameLayout>(dev.oneuiproject.oneui.design.R.id.tbl_main_content).apply {
            roundedCorners = 0
            fillHorizontalPadding = false
        }
        toolbar.findViewById<View>(dev.oneuiproject.oneui.design.R.id.tbl_bottom_corners).visibility = View.GONE
    }

    override fun onStart() {
        super.onStart()
        unsubscribe = OneiosLogsJob.observe { render() }
        OneiosLogsJob.open(this, OneiosLogs.SESSION)
        render()
    }

    override fun onStop() {
        unsubscribe?.invoke()
        unsubscribe = null
        OneiosLogsJob.close(OneiosLogs.SESSION)
        shownLines = -1
        parseGeneration++
        super.onStop()
    }

    private fun render() {
        val open = OneiosLogsJob.state.open?.takeIf { it.id == OneiosLogs.SESSION }
        if (open?.loading == true && open.lines.isNotEmpty()) return
        if (open != null && !open.loading && open.lines.size == shownLines) return
        shownLines = if (open?.loading == true) -1 else open?.lines?.size ?: -1
        val list = findViewById<LinearLayout>(R.id.oneios_performance_list)
        list.removeAllViews()
        if (open == null || open.loading) {
            PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_performance_reading))
            return
        }
        if (open.lines.isEmpty()) {
            PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_performance_no_data), open.problem)
            return
        }
        PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_performance_analyzing))
        val generation = ++parseGeneration
        Thread({
            val report = OneiosPerformance.fromLines(open.lines)
            runOnUiThread {
                if (generation == parseGeneration && !isDestroyed && OneiosLogsJob.state.open?.id == OneiosLogs.SESSION) {
                    showReport(open, report)
                }
            }
        }, "oneios-performance-parse").start()
    }

    private fun showReport(open: OneiosLogsJob.Open, report: OneiosPerformance.Report) {
        val list = findViewById<LinearLayout>(R.id.oneios_performance_list)
        list.removeAllViews()
        if (!report.hasReadings) {
            PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_performance_no_data), getString(R.string.oneios_performance_no_samples))
        } else {
            val display = PrebootCards.section(list, getString(R.string.oneios_performance_display))
            PrebootCards.row(display, getString(R.string.oneios_performance_average), report.displayAverage?.let { format(it, "/s") } ?: "—")
            PrebootCards.row(display, getString(R.string.oneios_performance_samples), report.display.size.toString())
            if (report.display.isNotEmpty()) display.addView(Trend(this, report.display, 0xFF007AFF.toInt()), LinearLayout.LayoutParams(-1, dp(135)))
            PrebootCards.row(display, getString(R.string.oneios_performance_display_note))

            val thermal = PrebootCards.section(list, getString(R.string.oneios_performance_thermal))
            fun sensor(title: String, samples: List<OneiosPerformance.Sample>, color: Int) {
                if (samples.isEmpty()) return
                PrebootCards.row(thermal, title, getString(R.string.oneios_performance_peak, format(samples.maxOf { it.value }, "°C")))
                thermal.addView(Trend(this, samples, color), LinearLayout.LayoutParams(-1, dp(100)))
            }
            sensor(getString(R.string.oneios_performance_case), report.case, 0xFFFF9500.toInt())
            sensor(getString(R.string.oneios_performance_battery), report.battery, 0xFF34C759.toInt())
            sensor(getString(R.string.oneios_performance_soc), report.soc, 0xFFFF3B30.toInt())
        }
        if (open.start > 0) PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_performance_recent_only))
        open.problem?.let { PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_checks_problem), it) }
        PrebootCards.row(PrebootCards.section(list), getString(R.string.oneios_logs), getString(R.string.oneios_performance_logs), chevron = true) {
            startActivity(OneiosLogsActivity.intent(this))
        }
    }

    private fun format(value: Double, unit: String) = String.format(Locale.getDefault(), "%.1f %s", value, unit)
    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()

    private class Trend(ctx: Context, samples: List<OneiosPerformance.Sample>, color: Int) : View(ctx) {
        private val points = samples.filter { it.second.isFinite() && it.value.isFinite() }.let { valid ->
            if (valid.size <= 120) valid else (0 until 120).map { valid[it * (valid.size - 1) / 119] }
        }
        private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.STROKE
            strokeWidth = resources.displayMetrics.density * 2.5f
            strokeJoin = Paint.Join.ROUND
        }
        private val grid = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = 0x44888888
            strokeWidth = resources.displayMetrics.density
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            if (points.isEmpty()) return
            val pad = resources.displayMetrics.density * 16f
            val left = pad
            val right = width - pad
            val top = pad
            val bottom = height - pad
            canvas.drawLine(left, bottom, right, bottom, grid)
            val start = points.first().second
            val span = (points.last().second - start).coerceAtLeast(1.0)
            val min = points.minOf { it.value }
            val range = (points.maxOf { it.value } - min).coerceAtLeast(1.0)
            val path = Path()
            points.forEachIndexed { index, point ->
                val x = left + ((point.second - start) / span * (right - left)).toFloat()
                val y = bottom - ((point.value - min) / range * (bottom - top)).toFloat()
                if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (points.size == 1) canvas.drawCircle(left, bottom - (bottom - top) / 2f, stroke.strokeWidth * 1.5f, stroke)
            else canvas.drawPath(path, stroke)
        }
    }

    companion object {
        fun intent(ctx: Context) = Intent(ctx, OneiosPerformanceActivity::class.java)
    }
}
