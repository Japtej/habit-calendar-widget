package com.habitwidget.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.habitwidget.app.data.HabitRepository

class HabitCalendarWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = HabitCalendarWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        MidnightRefreshScheduler.scheduleNextMidnight(context)
    }

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        MidnightRefreshScheduler.scheduleNextMidnight(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        val repo = HabitRepository(context)
        appWidgetIds.forEach { repo.clearWidgetState(it) }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        MidnightRefreshScheduler.cancel(context)
    }
}
