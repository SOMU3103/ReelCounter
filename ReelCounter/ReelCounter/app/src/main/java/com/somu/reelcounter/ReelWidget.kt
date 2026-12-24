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
            v.setTextViewText(R.id.widget_text, "${s.count()} / ${s.dailyLimit + s.extra} reels\n" +
                "${(s.dailyLimit + s.extra - s.count()).coerceAtLeast(0)} left  •  ${s.seconds() / 60} min")
            v.setOnClickPendingIntent(R.id.widget_text, PendingIntent.getActivity(c, 0,
                Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            AppWidgetManager.getInstance(c).updateAppWidget(ComponentName(c, ReelWidget::class.java), v)
        }
    }
}
