package com.somu.reelcounter

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.View
import kotlin.math.sin

class BrainView(c: Context) : View(c) {
    var level = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun mix(a: Int, b: Int): Int {
        fun m(x: Int, y: Int) = (x + (y - x) * level).toInt()
        return Color.rgb(m(Color.red(a), Color.red(b)), m(Color.green(a), Color.green(b)), m(Color.blue(a), Color.blue(b)))
    }
    private fun line(color: Int, w: Float) {
        p.style = Paint.Style.STROKE; p.color = color; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND
    }
    private fun fill(color: Int) { p.style = Paint.Style.FILL; p.color = color }

    override fun onDraw(c: Canvas) {
        val t = SystemClock.uptimeMillis() / (250f + 700f * level)
        val s = minOf(width, height) / 100f
        c.save()
        c.scale(s, s)
        c.translate(0f, sin(t) * (3f - 2f * level))
        c.save()
        c.scale(1f + 0.12f * level, 1f - 0.18f * level, 50f, 75f)
        fill(mix(0xFFFF8FB1.toInt(), 0xFF8E9B7A.toInt()))
        for ((x, y, r) in listOf(Triple(33f, 37f, 19f), Triple(52f, 30f, 20f), Triple(69f, 39f, 18f),
            Triple(27f, 54f, 17f), Triple(73f, 56f, 17f), Triple(50f, 55f, 26f))) c.drawCircle(x, y, r, p)
        line(0x55000000, 2f)
        c.drawArc(28f, 22f, 52f, 44f, 180f, 160f, false, p)
        c.drawArc(52f, 25f, 74f, 45f, 200f, 150f, false, p)
        c.drawArc(16f, 45f, 36f, 63f, 90f, 160f, false, p)
        c.drawArc(64f, 46f, 84f, 66f, 290f, 160f, false, p)

        val dark = 0xFF2B1B2E.toInt()
        if (level >= 1f) {
            line(dark, 2.5f)
            for (x in listOf(39f, 61f)) {
                c.drawLine(x - 4, 50f, x + 4, 58f, p); c.drawLine(x + 4, 50f, x - 4, 58f, p)
            }
        } else {
            val blink = if (sin(t * 0.7f) > 0.97f) 0.1f else 1f - 0.75f * level
            fill(dark)
            for (x in listOf(39f, 61f)) c.drawOval(x - 4, 54f - 5 * blink, x + 4, 54f + 5 * blink, p)
        }
        line(dark, 2.5f)
        if (level < 0.5f) c.drawArc(42f, 58f, 58f, 70f, 20f, 140f, false, p)
        else c.drawArc(42f, 66f, 58f, 76f, 200f, 140f, false, p)
        c.restore()

        if (level >= 0.8f) {
            fill(0xFF8E9B7A.toInt())
            val d = (t * 8) % 16
            c.drawCircle(32f, 78f + d, 3.5f, p)
            c.drawCircle(66f, 80f + (d + 8) % 16, 2.5f, p)
        }
        if (level >= 0.5f) {
            fill(Color.WHITE); p.textSize = 11f
            val d = (t * 4) % 14
            c.drawText("z", 80f, 28f - d, p)
            c.drawText("Z", 87f, 18f - d / 2, p)
        }
        c.restore()
        postInvalidateDelayed(40)
    }
}
