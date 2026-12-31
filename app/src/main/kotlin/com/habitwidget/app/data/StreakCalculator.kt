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

        for ((rawDate, _) in habit.dailyLogs) {
            val parsed = try {
                LocalDate.parse(rawDate)
            } catch (_: DateTimeParseException) {
                continue
            }
            if (parsed.isAfter(today)) continue

            when (habit.statusOn(rawDate)) {
                DayStatus.COMPLETED -> completedDates.add(parsed)
                DayStatus.SLIPPED -> {
                    if (YearMonth.from(parsed) == displayMonth) {
                        slippedInMonth++
                    }
                }
                else -> Unit
            }
        }

        val todayIso = today.toString()
        val currentStreak = computeCurrentStreak(completedDates, today)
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
            todayStatus = habit.statusOn(todayIso),
        )
    }

    private fun computeCurrentStreak(dates: Set<LocalDate>, today: LocalDate): Int {
        if (dates.isEmpty()) return 0

        val startDay = when {
            today in dates -> today
            today.minusDays(1) in dates -> today.minusDays(1)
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
