package com.habitwidget.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class HabitLogicTest {

    @Test
    fun buildHabit_countsCurrentAndBestStreakAcrossMonths() {
        val today = LocalDate.of(2026, 3, 2)
        val habit = Habit(
            id = "workout",
            name = "Workout",
            emoji = "🏃",
            colorHex = 0xFF10B981,
            type = HabitType.BUILD,
            dailyTarget = 1,
            dailyLogs = mapOf(
                // Earlier 5-day streak in Jan
                "2026-01-10" to 1, "2026-01-11" to 1, "2026-01-12" to 1,
                "2026-01-13" to 1, "2026-01-14" to 1,
                // Active 4-day streak crossing Feb -> Mar
                "2026-02-27" to 1, "2026-02-28" to 1, "2026-03-01" to 1, "2026-03-02" to 1,
            ),
        )

        val stats = StreakCalculator.calculateStats(
            habit = habit,
            displayMonth = YearMonth.of(2026, 3),
            today = today,
        )

        assertEquals(4, stats.currentStreak)
        assertEquals(5, stats.bestStreak)
        assertEquals(2, stats.completedInMonth)
        assertEquals(31, stats.totalDaysInMonth)
        assertEquals(DayStatus.COMPLETED, stats.todayStatus)
    }

    @Test
    fun multiCountHabit_requiresReachingDailyTargetForStreakAndMarksPartialDays() {
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "water",
            name = "Drink Water",
            emoji = "💧",
            colorHex = 0xFF3B82F6,
            type = HabitType.BUILD,
            dailyTarget = 8,
            unit = "glasses",
            dailyLogs = mapOf(
                "2026-12-12" to 8, // completed
                "2026-12-13" to 8, // completed
                "2026-12-14" to 8, // completed (yesterday -> keeps 3-day streak active)
                "2026-12-15" to 5, // partial today (5/8)
            ),
        )

        val stats = StreakCalculator.calculateStats(habit, YearMonth.of(2026, 12), today)
        assertEquals(3, stats.currentStreak)
        assertEquals(3, stats.bestStreak)
        assertEquals(3, stats.completedInMonth)
        assertEquals(5, stats.todayCount)
        assertEquals(8, stats.dailyTarget)
        assertEquals(DayStatus.PARTIAL, stats.todayStatus)

        val weeks = CalendarMonthBuilder.buildMonthWeeks(YearMonth.of(2026, 12), habit, today)
        val dec15 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 15 }
        assertEquals(DayStatus.PARTIAL, dec15.status)
        assertEquals(5, dec15.count)
    }

    @Test
    fun avoidHabit_tracksCleanStreaksAndCountsSlipsSeparately() {
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "no-sugar",
            name = "No Junk Food",
            emoji = "🍭",
            colorHex = 0xFF8B5CF6,
            type = HabitType.AVOID,
            dailyLogs = mapOf(
                "2026-12-10" to 1,  // clean
                "2026-12-11" to 1,  // clean
                "2026-12-12" to 1,  // clean (best = 3)
                "2026-12-13" to -1, // slipped (breaks streak)
                "2026-12-14" to 1,  // clean
                "2026-12-15" to 1,  // clean (current = 2)
            ),
        )

        val stats = StreakCalculator.calculateStats(habit, YearMonth.of(2026, 12), today)
        assertEquals(2, stats.currentStreak)
        assertEquals(3, stats.bestStreak)
        assertEquals(5, stats.completedInMonth)
        assertEquals(1, stats.slippedInMonth)
        assertEquals(DayStatus.COMPLETED, stats.todayStatus)

        val weeks = CalendarMonthBuilder.buildMonthWeeks(YearMonth.of(2026, 12), habit, today)
        val dec13 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 13 }
        assertEquals(DayStatus.SLIPPED, dec13.status)
    }

    @Test
    fun calendarMonthBuilder_alignsSundayFirstGridAndMarksFutureDates() {
        // December 2026 starts on Tuesday (index 2)
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "read",
            name = "Read",
            emoji = "📚",
            colorHex = 0xFF8B5CF6,
            dailyLogs = mapOf("2026-12-01" to 1),
        )

        val weeks = CalendarMonthBuilder.buildMonthWeeks(month, habit, today)

        assertEquals(5, weeks.size)
        weeks.forEach { assertEquals(7, it.size) }
        assertNull(weeks[0][0])
        assertNull(weeks[0][1])

        val dec1 = weeks[0][2]!!
        assertEquals(1, dec1.dayOfMonth)
        assertEquals(DayStatus.COMPLETED, dec1.status)
        assertFalse(dec1.isFuture)

        val dec16 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 16 }
        assertTrue(dec16.isFuture)
    }
}
