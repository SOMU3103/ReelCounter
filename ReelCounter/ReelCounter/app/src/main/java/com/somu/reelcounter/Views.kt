package com.somu.reelcounter

import android.content.Context
import android.graphics.*
import android.view.View

class RingView(c: Context, private val progress: Float) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shown = 0f
    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) - 40f
        val x = (width - s) / 2
        p.style = Paint.Style.STROKE; p.strokeWidth = 28f; p.strokeCap = Paint.Cap.ROUND
        p.color = 0xFF2A2550.toInt()
        c.drawArc(x, 20f, x + s, 20f + s, 0f, 360f, false, p)
        p.color = if (progress < 0.8f) 0xFF4ADE80.toInt() else 0xFFFF6B6B.toInt()
        c.drawArc(x, 20f, x + s, 20f + s, -90f, 360f * shown, false, p)
        // loading animation up to the real value
        if (shown < progress) { shown = minOf(progress, shown + 0.02f); postInvalidateOnAnimation() }
    }
}

class ChartView(c: Context, private val days: List<Pair<String, Int>>, private val limit: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c: Canvas) {
        val max = maxOf(limit, days.maxOf { it.second }, 1)
        val w = width / days.size.toFloat()
        p.textAlign = Paint.Align.CENTER; p.textSize = w / 4
        days.forEachIndexed { i, (name, n) ->
            val mid = w * i + w / 2
            val top = height - 60f - (height - 120f) * n / max
            p.color = if (n <= limit) 0xFF8B5CFF.toInt() else 0xFFFF6B6B.toInt()
            c.drawRoundRect(mid - w / 4, top, mid + w / 4, height - 60f, 16f, 16f, p)
            p.color = Color.WHITE
            c.drawText(n.toString(), mid, top - 12f, p)
            c.drawText(name, mid, height - 15f, p)
        }
    }
}
