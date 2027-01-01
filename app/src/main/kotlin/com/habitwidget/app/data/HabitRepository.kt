package com.habitwidget.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

class HabitRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getHabits(): List<Habit> {
        ensureSeeded()
        val raw = prefs.getString(KEY_HABITS, null) ?: return emptyList()
        return parseHabits(raw)
    }

    fun getHabit(habitId: String): Habit? = getHabits().firstOrNull { it.id == habitId }

    fun addHabit(
        name: String,
        emoji: String,
        colorHex: Long,
        type: HabitType = HabitType.BUILD,
        dailyTarget: Int = 1,
        unit: String = "",
    ): Habit {
        val trimmed = name.trim().ifEmpty { "New Habit" }
        val sanitizedTarget = if (type == HabitType.AVOID) 1 else dailyTarget.coerceIn(1, 50)
        val newHabit = Habit(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            emoji = emoji.trim(),
            colorHex = colorHex,
            type = type,
            dailyTarget = sanitizedTarget,
            unit = if (type == HabitType.AVOID) "" else unit.trim(),
            dailyLogs = emptyMap(),
        )
        val updated = getHabits() + newHabit
        saveHabits(updated)
        return newHabit
    }

    fun updateHabit(
        id: String,
        name: String,
        emoji: String,
        colorHex: Long,
        type: HabitType,
        dailyTarget: Int,
        unit: String,
    ) {
        val trimmed = name.trim().ifEmpty { "Habit" }
        val sanitizedTarget = if (type == HabitType.AVOID) 1 else dailyTarget.coerceIn(1, 50)
        val updated = getHabits().map { habit ->
            if (habit.id == id) {
                habit.copy(
                    name = trimmed,
                    emoji = emoji.trim(),
                    colorHex = colorHex,
                    type = type,
                    dailyTarget = sanitizedTarget,
                    unit = if (type == HabitType.AVOID) "" else unit.trim(),
                )
            } else {
                habit
            }
        }
        saveHabits(updated)
    }

    fun deleteHabit(id: String) {
        val updated = getHabits().filterNot { it.id == id }
        saveHabits(updated)
    }

    /**
     * Advances a day's log state on tap:
     * - BUILD (target == 1): toggles 0 <-> 1
     * - BUILD (target > 1): increments 0 -> 1 -> ... -> target, then wraps back to 0
     * - AVOID (auto-clean): toggles auto-clean (0) <-> slipped (-1)
     */
    fun stepDate(habitId: String, date: LocalDate): Habit? {
        if (date.isAfter(LocalDate.now())) return getHabit(habitId)
        val iso = date.toString()
        var target: Habit? = null
        val updated = getHabits().map { habit ->
            if (habit.id == habitId) {
                val current = habit.countOn(iso)
                val nextValue = when (habit.type) {
                    HabitType.BUILD -> {
                        val goal = habit.effectiveTarget
                        if (current >= goal) 0 else current + 1
                    }
                    HabitType.AVOID -> if (current < 0) 0 else -1
                }
                val nextLogs = habit.dailyLogs.toMutableMap().apply {
                    if (nextValue == 0) remove(iso) else put(iso, nextValue)
                }
                habit.copy(dailyLogs = nextLogs).also { target = it }
            } else {
                habit
            }
        }
        saveHabits(updated)
        return target
    }

    /**
     * Decrements a BUILD habit's count on a given day by 1 (minimum 0).
     */
    fun decrementDate(habitId: String, date: LocalDate): Habit? {
        if (date.isAfter(LocalDate.now())) return getHabit(habitId)
        val iso = date.toString()
        var target: Habit? = null
        val updated = getHabits().map { habit ->
            if (habit.id == habitId && habit.type == HabitType.BUILD) {
                val nextValue = (habit.countOn(iso) - 1).coerceAtLeast(0)
                val nextLogs = habit.dailyLogs.toMutableMap().apply {
                    if (nextValue == 0) remove(iso) else put(iso, nextValue)
                }
                habit.copy(dailyLogs = nextLogs).also { target = it }
            } else {
                habit
            }
        }
        saveHabits(updated)
        return target
    }

    fun getWidgetHabitId(appWidgetId: Int): String? {
        val habits = getHabits()
        if (habits.isEmpty()) return null
        val storedId = prefs.getString(widgetHabitKey(appWidgetId), FILTER_ALL)
        if (storedId == FILTER_ALL || storedId == null) return null
        return if (habits.any { it.id == storedId }) storedId else null
    }

    fun setWidgetHabitId(appWidgetId: Int, habitId: String?) {
        prefs.edit().putString(widgetHabitKey(appWidgetId), habitId ?: FILTER_ALL).apply()
    }

    fun cycleWidgetHabit(appWidgetId: Int, delta: Int): String? {
        val habits = getHabits()
        if (habits.isEmpty()) return null
        // Cycle: null (ALL) -> habit[0] -> habit[1] -> ... -> null (ALL)
        val options: List<String?> = listOf(null) + habits.map { it.id }
        val currentId = getWidgetHabitId(appWidgetId)
        val currentIndex = options.indexOf(currentId).coerceAtLeast(0)
        val nextIndex = ((currentIndex + delta) % options.size + options.size) % options.size
        val nextId = options[nextIndex]
        setWidgetHabitId(appWidgetId, nextId)
        return nextId
    }

    fun getWidgetDisplayMonth(appWidgetId: Int): YearMonth {
        val raw = prefs.getString(widgetMonthKey(appWidgetId), null)
        return if (raw != null) {
            try {
                YearMonth.parse(raw)
            } catch (_: Exception) {
                YearMonth.now()
            }
        } else {
            YearMonth.now()
        }
    }

    fun shiftWidgetDisplayMonth(appWidgetId: Int, deltaMonths: Long): YearMonth {
        val next = getWidgetDisplayMonth(appWidgetId).plusMonths(deltaMonths)
        prefs.edit().putString(widgetMonthKey(appWidgetId), next.toString()).apply()
        return next
    }

    fun resetWidgetDisplayMonth(appWidgetId: Int): YearMonth {
        val current = YearMonth.now()
        prefs.edit().putString(widgetMonthKey(appWidgetId), current.toString()).apply()
        return current
    }

    fun getWidgetWeekOffset(appWidgetId: Int): Int {
        return prefs.getInt(widgetWeekOffsetKey(appWidgetId), 0).coerceAtMost(0)
    }

    fun shiftWidgetWeekOffset(appWidgetId: Int, deltaWeeks: Int): Int {
        val next = (getWidgetWeekOffset(appWidgetId) + deltaWeeks).coerceAtMost(0)
        prefs.edit().putInt(widgetWeekOffsetKey(appWidgetId), next).apply()
        return next
    }

    fun resetWidgetWeekOffset(appWidgetId: Int): Int {
        prefs.edit().putInt(widgetWeekOffsetKey(appWidgetId), 0).apply()
        return 0
    }

    fun getWidgetViewMode(appWidgetId: Int): WidgetViewMode {
        return when (prefs.getString(widgetViewModeKey(appWidgetId), null)) {
            WidgetViewMode.TODAY_TILES.name, "SUMMARY" -> WidgetViewMode.TODAY_TILES
            WidgetViewMode.WEEK_MATRIX.name -> WidgetViewMode.WEEK_MATRIX
            WidgetViewMode.MONTH_CALENDAR.name, "CALENDAR" -> WidgetViewMode.MONTH_CALENDAR
            else -> WidgetViewMode.TODAY_TILES
        }
    }

    fun setWidgetViewMode(appWidgetId: Int, mode: WidgetViewMode) {
        prefs.edit().putString(widgetViewModeKey(appWidgetId), mode.name).apply()
    }

    fun toggleWidgetViewMode(appWidgetId: Int): WidgetViewMode {
        val next = when (getWidgetViewMode(appWidgetId)) {
            WidgetViewMode.TODAY_TILES -> WidgetViewMode.WEEK_MATRIX
            WidgetViewMode.WEEK_MATRIX -> WidgetViewMode.MONTH_CALENDAR
            WidgetViewMode.MONTH_CALENDAR -> WidgetViewMode.TODAY_TILES
        }
        setWidgetViewMode(appWidgetId, next)
        return next
    }

    fun getCalendarMarkerStyle(): CalendarMarkerStyle {
        return when (prefs.getString(KEY_CALENDAR_MARKER_STYLE, null)) {
            CalendarMarkerStyle.DOTS.name -> CalendarMarkerStyle.DOTS
            else -> CalendarMarkerStyle.EMOJI
        }
    }

    fun setCalendarMarkerStyle(style: CalendarMarkerStyle) {
        prefs.edit().putString(KEY_CALENDAR_MARKER_STYLE, style.name).apply()
    }

    fun clearWidgetState(appWidgetId: Int) {
        prefs.edit()
            .remove(widgetHabitKey(appWidgetId))
            .remove(widgetMonthKey(appWidgetId))
            .remove(widgetWeekOffsetKey(appWidgetId))
            .remove(widgetViewModeKey(appWidgetId))
            .apply()
    }

    private fun ensureSeeded() {
        if (prefs.getBoolean(KEY_INITIALIZED, false)) return
        val defaults = listOf(
            Habit(
                id = "habit-water",
                name = "Drink Water",
                emoji = "💧",
                colorHex = 0xFF3B82F6,
                type = HabitType.BUILD,
                dailyTarget = 8,
                unit = "glasses",
            ),
            Habit(
                id = "habit-exercise",
                name = "Workout",
                emoji = "🏃",
                colorHex = 0xFF10B981,
                type = HabitType.BUILD,
                dailyTarget = 1,
            ),
            Habit(
                id = "habit-no-sugar",
                name = "No Junk Food",
                emoji = "🍭",
                colorHex = 0xFF8B5CF6,
                type = HabitType.AVOID,
                dailyTarget = 1,
            ),
        )
        saveHabits(defaults)
        prefs.edit().putBoolean(KEY_INITIALIZED, true).apply()
    }

    private fun saveHabits(habits: List<Habit>) {
        val array = JSONArray()
        for (habit in habits) {
            val obj = JSONObject().apply {
                put("id", habit.id)
                put("name", habit.name)
                put("emoji", habit.emoji)
                put("colorHex", habit.colorHex)
                put("type", habit.type.name)
                put("dailyTarget", habit.effectiveTarget)
                put("unit", habit.unit)
                put("createdDate", habit.createdDate)
                val logsObj = JSONObject()
                habit.dailyLogs.toSortedMap().forEach { (dateIso, count) ->
                    if (count != 0) logsObj.put(dateIso, count)
                }
                put("dailyLogs", logsObj)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_HABITS, array.toString()).commit()
    }

    private fun parseHabits(raw: String): List<Habit> {
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val type = try {
                        HabitType.valueOf(obj.optString("type", HabitType.BUILD.name))
                    } catch (_: Exception) {
                        HabitType.BUILD
                    }
                    val dailyTarget = obj.optInt("dailyTarget", 1).coerceAtLeast(1)
                    val unit = obj.optString("unit", "")

                    val logsMap = mutableMapOf<String, Int>()
                    val logsObj = obj.optJSONObject("dailyLogs")
                    if (logsObj != null) {
                        val keys = logsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val v = logsObj.optInt(k, 0)
                            if (v != 0) logsMap[k] = v
                        }
                    } else {
                        // Migrate legacy completedDates array
                        val legacyDates = obj.optJSONArray("completedDates")
                        if (legacyDates != null) {
                            for (j in 0 until legacyDates.length()) {
                                logsMap[legacyDates.getString(j)] = dailyTarget
                            }
                        }
                    }

                    val inferredCreated = logsMap.keys.minOrNull() ?: LocalDate.now().toString()
                    val createdDate = obj.optString("createdDate", "").ifBlank { inferredCreated }

                    add(
                        Habit(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            emoji = obj.optString("emoji", ""),
                            colorHex = obj.optLong("colorHex", 0xFF10B981),
                            type = type,
                            dailyTarget = dailyTarget,
                            unit = unit,
                            createdDate = createdDate,
                            dailyLogs = logsMap,
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun widgetHabitKey(appWidgetId: Int) = "widget_${appWidgetId}_habit_id"
    private fun widgetMonthKey(appWidgetId: Int) = "widget_${appWidgetId}_month"
    private fun widgetWeekOffsetKey(appWidgetId: Int) = "widget_${appWidgetId}_week_offset"
    private fun widgetViewModeKey(appWidgetId: Int) = "widget_${appWidgetId}_view_mode"

    companion object {
        const val FILTER_ALL = "__ALL__"
        private const val PREFS_NAME = "habit_widget_prefs"
        private const val KEY_HABITS = "habits_json"
        private const val KEY_INITIALIZED = "habits_initialized"
        private const val KEY_CALENDAR_MARKER_STYLE = "calendar_marker_style"
    }
}
