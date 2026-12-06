package com.chronoflip.app.phase2

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.chronoflip.app.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Battery-conscious home-screen clock: update on system widget broadcasts, not a per-second loop. */
class ChronoFlipWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        updateWidgets(context, manager, ids)
    }

    companion object {
        /** Refresh all placed widgets immediately after a clock-format preference changes. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(android.content.ComponentName(context, ChronoFlipWidget::class.java))
            if (ids.isNotEmpty()) updateWidgets(context, manager, ids)
        }

        private fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
            val prefs = context.getSharedPreferences("chronoflip", Context.MODE_PRIVATE)
            val is24 = prefs.getBoolean("hour24", true)
            val now = Date()
            val timePattern = if (is24) "HH:mm" else "h:mm a"
            val time = SimpleDateFormat(timePattern, Locale.getDefault()).format(now)
            val date = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(now)
            ids.forEach { id ->
                val views = RemoteViews(context.packageName, R.layout.widget_clock)
                views.setTextViewText(R.id.widget_time, time)
                views.setTextViewText(R.id.widget_date, date)
                manager.updateAppWidget(id, views)
            }
        }
    }
}
