package com.somu.reelcounter

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class ReelWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = refresh(c)

    companion object {
        fun refresh(c: Context) {
            val s = Store(c)
            val v = RemoteViews(c.packageName, R.layout.widget)
            val limit = s.dailyLimit + s.extra
            val now = System.currentTimeMillis()
            v.setTextViewText(R.id.widget_count, "${s.count()} / $limit reels")
            v.setProgressBar(R.id.widget_bar, 100, (s.rot() * 100).toInt(), false)
            v.setTextViewText(R.id.widget_time,
                "${(limit - s.count()).coerceAtLeast(0)} left  •  ${s.seconds() / 60} min  •  Brain ${100 - (s.rot() * 100).toInt()}%")
            v.setTextViewText(R.id.widget_insta,
                "Opens ${s.opens()}  •  Instagram ${s.igSeconds() / 60} min  •  Streak ${s.streak()}")
            v.setTextViewText(R.id.widget_status, when {
                !s.enabled -> "Limits are off"
                now < s.focusUntil -> "Focus: ${(s.focusUntil - now) / 60_000 + 1} min left"
                s.inSchedule() -> "Focus until ${s.clock(s.schedTo)}"
                s.strict -> "Strict mode on"
                else -> s.mood()
            })
            v.setOnClickPendingIntent(R.id.widget_root, PendingIntent.getActivity(c, 0,
                Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, ReelWidget::class.java), v)
        }
    }
}
