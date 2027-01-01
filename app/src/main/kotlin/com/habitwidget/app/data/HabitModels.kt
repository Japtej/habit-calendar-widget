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
    val createdDate: String = LocalDate.now().toString(),
    /**
     * ISO date ("yyyy-MM-dd") -> integer log value:
     * - For BUILD habits: count completed that day (e.g. 0..8 glasses).
     * - For AVOID habits: -1 = slipped; any day in createdDate..today without -1 is auto-clean.
     */
    val dailyLogs: Map<String, Int> = emptyMap(),
) {
    val effectiveTarget: Int
        get() = if (type == HabitType.AVOID) 1 else dailyTarget.coerceAtLeast(1)

    fun countOn(dateIso: String): Int = dailyLogs[dateIso] ?: 0

    fun statusOn(dateIso: String, today: LocalDate = LocalDate.now()): DayStatus {
        val value = dailyLogs[dateIso] ?: 0
        return when (type) {
            HabitType.BUILD -> when {
                value >= effectiveTarget -> DayStatus.COMPLETED
                value > 0 -> DayStatus.PARTIAL
                else -> DayStatus.EMPTY
            }
            HabitType.AVOID -> when {
                value < 0 -> DayStatus.SLIPPED
                value > 0 -> DayStatus.COMPLETED
                else -> {
                    val date = try {
                        LocalDate.parse(dateIso)
                    } catch (_: Exception) {
                        return DayStatus.EMPTY
                    }
                    val start = try {
                        LocalDate.parse(createdDate)
                    } catch (_: Exception) {
                        today
                    }
                    if (!date.isBefore(start) && !date.isAfter(today)) {
                        DayStatus.COMPLETED
                    } else {
                        DayStatus.EMPTY
                    }
                }
            }
        }
    }

    fun isCompletedOn(dateIso: String, today: LocalDate = LocalDate.now()): Boolean =
        statusOn(dateIso, today) == DayStatus.COMPLETED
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
        HabitColorPreset("Royal Blue", 0xFF2563EB),
        HabitColorPreset("Hot Pink", 0xFFEC4899),
        HabitColorPreset("Sunflower", 0xFFEAB308),
        HabitColorPreset("Purple", 0xFF7C3AED),
        HabitColorPreset("Cyan", 0xFF06B6D4),
        HabitColorPreset("Tangerine", 0xFFF97316),
        HabitColorPreset("Crimson", 0xFFE11D48),
        HabitColorPreset("Lime", 0xFF84CC16),
        HabitColorPreset("Fuchsia", 0xFFD946EF),
        HabitColorPreset("Bronze", 0xFFB45309),
        HabitColorPreset("Slate", 0xFF64748B),
        HabitColorPreset("Mint", 0xFF2DD4BF),
        HabitColorPreset("Indigo", 0xFF6366F1),
        HabitColorPreset("Coral", 0xFFFB7185),
        HabitColorPreset("Amber", 0xFFD97706),
    )
}
