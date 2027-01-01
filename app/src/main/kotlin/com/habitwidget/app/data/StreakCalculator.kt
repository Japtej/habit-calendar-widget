package com.habitwidget.app.data

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException

object StreakCalculator {

    fun calculateStats(
        habit: Habit,
        displayMonth: YearMonth,
        today: LocalDate = LocalDate.now(),
    ): HabitStats {
        val completedDates = mutableSetOf<LocalDate>()
        var slippedInMonth = 0

        if (habit.type == HabitType.AVOID) {
            val start = try {
                LocalDate.parse(habit.createdDate)
            } catch (_: DateTimeParseException) {
                today
            }
            val earliestLog = habit.dailyLogs.keys
                .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
                .minOrNull()
            val scanStart = if (earliestLog != null && earliestLog.isBefore(start)) earliestLog else start

            var cursor = scanStart
            while (!cursor.isAfter(today)) {
                val iso = cursor.toString()
                when (habit.statusOn(iso, today)) {
                    DayStatus.COMPLETED -> completedDates.add(cursor)
                    DayStatus.SLIPPED -> {
                        if (YearMonth.from(cursor) == displayMonth) {
                            slippedInMonth++
                        }
                    }
                    else -> Unit
                }
                cursor = cursor.plusDays(1)
            }
        } else {
            for ((rawDate, _) in habit.dailyLogs) {
                val parsed = try {
                    LocalDate.parse(rawDate)
                } catch (_: DateTimeParseException) {
                    continue
                }
                if (parsed.isAfter(today)) continue

                if (habit.statusOn(rawDate, today) == DayStatus.COMPLETED) {
                    completedDates.add(parsed)
                }
            }
        }

        val todayIso = today.toString()
        val currentStreak = computeCurrentStreak(completedDates, today, habit.type)
        val bestStreak = computeBestStreak(completedDates)
        val completedInMonth = completedDates.count { YearMonth.from(it) == displayMonth }

        return HabitStats(
            currentStreak = currentStreak,
            bestStreak = bestStreak,
            completedInMonth = completedInMonth,
            slippedInMonth = slippedInMonth,
            totalDaysInMonth = displayMonth.lengthOfMonth(),
            todayCount = habit.countOn(todayIso),
            dailyTarget = habit.effectiveTarget,
            todayStatus = habit.statusOn(todayIso, today),
        )
    }

    private fun computeCurrentStreak(
        dates: Set<LocalDate>,
        today: LocalDate,
        type: HabitType,
    ): Int {
        if (dates.isEmpty()) return 0

        val startDay = when {
            today in dates -> today
            // For BUILD habits, keep yesterday's streak alive until the day ends;
            // for auto-clean AVOID habits, today not in dates means the user slipped today -> streak is 0.
            type == HabitType.BUILD && today.minusDays(1) in dates -> today.minusDays(1)
            else -> return 0
        }

        var streak = 0
        var cursor = startDay
        while (cursor in dates) {
            streak++
            cursor = cursor.minusDays(1)
        }
        return streak
    }

    private fun computeBestStreak(dates: Set<LocalDate>): Int {
        if (dates.isEmpty()) return 0

        val sorted = dates.sorted()
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1].plusDays(1)) {
                run++
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return best
    }
}
