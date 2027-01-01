package com.habitwidget.app.widget

import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import com.habitwidget.app.HabitManagerActivity
import com.habitwidget.app.data.HabitRepository
import com.habitwidget.app.data.WidgetViewMode
import java.time.LocalDate

object HabitWidgetKeys {
    val REFRESH_NONCE = longPreferencesKey("refresh_nonce")

    val PARAM_HABIT_ID = ActionParameters.Key<String>("habit_id")
    val PARAM_DATE_ISO = ActionParameters.Key<String>("date_iso")
    val PARAM_DELTA = ActionParameters.Key<Int>("delta")
    val PARAM_VIEW_MODE = ActionParameters.Key<String>("view_mode")
}

object HabitWidgetUpdater {
    suspend fun updateWidget(context: Context, glanceId: GlanceId) {
        val widget = HabitCalendarWidget()
        updateAppWidgetState(context, glanceId) { prefs ->
            prefs[HabitWidgetKeys.REFRESH_NONCE] = System.nanoTime()
        }
        widget.update(context, glanceId)
    }

    suspend fun updateAllWidgets(context: Context) {
        MidnightRefreshScheduler.scheduleNextMidnight(context)
        val manager = GlanceAppWidgetManager(context)
        val widget = HabitCalendarWidget()
        val ids = manager.getGlanceIds(HabitCalendarWidget::class.java)
        val nonce = System.nanoTime()
        for (glanceId in ids) {
            updateAppWidgetState(context, glanceId) { prefs ->
                prefs[HabitWidgetKeys.REFRESH_NONCE] = nonce
            }
            widget.update(context, glanceId)
        }
    }
}

class ToggleDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val habitId = parameters[HabitWidgetKeys.PARAM_HABIT_ID] ?: return
        val dateIso = parameters[HabitWidgetKeys.PARAM_DATE_ISO] ?: return
        val date = try {
            LocalDate.parse(dateIso)
        } catch (_: Exception) {
            return
        }
        HabitRepository(context).stepDate(habitId, date)
        HabitWidgetUpdater.updateAllWidgets(context)
    }
}

class DecrementDayAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val habitId = parameters[HabitWidgetKeys.PARAM_HABIT_ID] ?: return
        val dateIso = parameters[HabitWidgetKeys.PARAM_DATE_ISO] ?: return
        val date = try {
            LocalDate.parse(dateIso)
        } catch (_: Exception) {
            return
        }
        HabitRepository(context).decrementDate(habitId, date)
        HabitWidgetUpdater.updateAllWidgets(context)
    }
}

class SwitchHabitAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val delta = parameters[HabitWidgetKeys.PARAM_DELTA] ?: 1
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        HabitRepository(context).cycleWidgetHabit(appWidgetId, delta)
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class SetCalendarFilterAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val rawId = parameters[HabitWidgetKeys.PARAM_HABIT_ID] ?: HabitRepository.FILTER_ALL
        val habitId = if (rawId == HabitRepository.FILTER_ALL) null else rawId
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        HabitRepository(context).setWidgetHabitId(appWidgetId, habitId)
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class ShiftMonthAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val delta = parameters[HabitWidgetKeys.PARAM_DELTA] ?: 0
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val repo = HabitRepository(context)
        if (delta == 0) {
            repo.resetWidgetDisplayMonth(appWidgetId)
        } else {
            repo.shiftWidgetDisplayMonth(appWidgetId, delta.toLong())
        }
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class ShiftWeekAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val delta = parameters[HabitWidgetKeys.PARAM_DELTA] ?: 0
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val repo = HabitRepository(context)
        if (delta == 0) {
            repo.resetWidgetWeekOffset(appWidgetId)
        } else {
            repo.shiftWidgetWeekOffset(appWidgetId, delta)
        }
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class OpenHabitManagerAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val intent = Intent(context, HabitManagerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(HabitManagerActivity.EXTRA_WIDGET_ID, appWidgetId)
        }
        context.startActivity(intent)
    }
}

class ToggleViewModeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        HabitRepository(context).toggleWidgetViewMode(appWidgetId)
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class SetViewModeAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val raw = parameters[HabitWidgetKeys.PARAM_VIEW_MODE] ?: return
        val mode = try {
            WidgetViewMode.valueOf(raw)
        } catch (_: Exception) {
            return
        }
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        HabitRepository(context).setWidgetViewMode(appWidgetId, mode)
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}

class OpenHabitCalendarAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        val habitId = parameters[HabitWidgetKeys.PARAM_HABIT_ID]
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(glanceId)
        val repo = HabitRepository(context)
        repo.setWidgetHabitId(appWidgetId, habitId)
        repo.setWidgetViewMode(appWidgetId, WidgetViewMode.MONTH_CALENDAR)
        HabitWidgetUpdater.updateWidget(context, glanceId)
    }
}
