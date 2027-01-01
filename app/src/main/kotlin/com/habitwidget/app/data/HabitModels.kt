package com.habitwidget.app.data

import java.time.LocalDate

enum class HabitType {
    /** Positive habit you want to build (count >= dailyTarget = completed). */
    BUILD,

    /** Negative habit you want to avoid (1 = clean day, -1 = slipped). */
    AVOID,
}

enum class DayStatus {
    EMPTY,
    PARTIAL,
    COMPLETED,
    SLIPPED,
}

enum class WidgetViewMode {
    TODAY_TILES,
    WEEK_MATRIX,
    MONTH_CALENDAR,
}

enum class CalendarMarkerStyle {
    DOTS,
    EMOJI,
}

data class Habit(
    val id: String,
    val name: String,
    val emoji: String,
    val colorHex: Long,
    val type: HabitType = HabitType.BUILD,
    val dailyTarget: Int = 1,
    val unit: String = "",
    /**
     * ISO date ("yyyy-MM-dd") -> integer log value:
     * - For BUILD habits: count completed that day (e.g. 0..8 glasses).
     * - For AVOID habits: 1 = clean day (avoided), -1 = slipped.
     */
    val dailyLogs: Map<String, Int> = emptyMap(),
) {
    val effectiveTarget: Int
        get() = if (type == HabitType.AVOID) 1 else dailyTarget.coerceAtLeast(1)

    fun countOn(dateIso: String): Int = dailyLogs[dateIso] ?: 0

    fun statusOn(dateIso: String): DayStatus {
        val value = dailyLogs[dateIso] ?: 0
        return when (type) {
            HabitType.BUILD -> when {
                value >= effectiveTarget -> DayStatus.COMPLETED
                value > 0 -> DayStatus.PARTIAL
                else -> DayStatus.EMPTY
            }
            HabitType.AVOID -> when {
                value > 0 -> DayStatus.COMPLETED // Clean day
                value < 0 -> DayStatus.SLIPPED
                else -> DayStatus.EMPTY
            }
        }
    }

    fun isCompletedOn(dateIso: String): Boolean = statusOn(dateIso) == DayStatus.COMPLETED
}

data class HabitStats(
    val currentStreak: Int,
    val bestStreak: Int,
    val completedInMonth: Int,
    val slippedInMonth: Int,
    val totalDaysInMonth: Int,
    val todayCount: Int,
    val dailyTarget: Int,
    val todayStatus: DayStatus,
)

data class CalendarDayCell(
    val date: LocalDate,
    val dayOfMonth: Int,
    val status: DayStatus,
    val count: Int,
    val target: Int,
    val isToday: Boolean,
    val isFuture: Boolean,
)

data class HabitColorPreset(
    val name: String,
    val colorHex: Long,
)

object HabitPresets {
    const val SLIP_COLOR_HEX: Long = 0xFFEF4444

    val colors: List<HabitColorPreset> = listOf(
        HabitColorPreset("Emerald", 0xFF10B981),
        HabitColorPreset("Ocean", 0xFF3B82F6),
        HabitColorPreset("Coral", 0xFFF43F5E),
        HabitColorPreset("Amber", 0xFFF59E0B),
        HabitColorPreset("Violet", 0xFF8B5CF6),
        HabitColorPreset("Teal", 0xFF14B8A6),
        HabitColorPreset("Indigo", 0xFF6366F1),
        HabitColorPreset("Orange", 0xFFF97316),
    )
}
