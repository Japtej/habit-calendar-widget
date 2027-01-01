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
            createdDate = "2026-01-01",
            dailyLogs = mapOf(
                "2026-01-10" to 1, "2026-01-11" to 1, "2026-01-12" to 1,
                "2026-01-13" to 1, "2026-01-14" to 1,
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
            colorHex = 0xFF2563EB,
            type = HabitType.BUILD,
            dailyTarget = 8,
            unit = "glasses",
            createdDate = "2026-12-01",
            dailyLogs = mapOf(
                "2026-12-12" to 8,
                "2026-12-13" to 8,
                "2026-12-14" to 8,
                "2026-12-15" to 5,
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
    fun avoidHabit_autoCleanFromCreatedDateUnlessSlipped() {
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "no-sugar",
            name = "No Junk Food",
            emoji = "🍭",
            colorHex = 0xFF7C3AED,
            type = HabitType.AVOID,
            createdDate = "2026-12-10",
            dailyLogs = mapOf(
                "2026-12-13" to -1, // Only the slip is logged; Dec 10,11,12,14,15 are auto-clean!
            ),
        )

        val stats = StreakCalculator.calculateStats(habit, YearMonth.of(2026, 12), today)
        assertEquals(2, stats.currentStreak) // Dec 14, 15
        assertEquals(3, stats.bestStreak)    // Dec 10, 11, 12
        assertEquals(5, stats.completedInMonth)
        assertEquals(1, stats.slippedInMonth)
        assertEquals(DayStatus.COMPLETED, stats.todayStatus)

        val weeks = CalendarMonthBuilder.buildMonthWeeks(YearMonth.of(2026, 12), habit, today)
        val dec9 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 9 }
        val dec10 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 10 }
        val dec13 = weeks.flatten().filterNotNull().first { it.dayOfMonth == 13 }
        assertEquals(DayStatus.EMPTY, dec9.status)       // Before createdDate
        assertEquals(DayStatus.COMPLETED, dec10.status)  // Auto-clean
        assertEquals(DayStatus.SLIPPED, dec13.status)    // Slipped
    }

    @Test
    fun avoidHabit_slippingTodayResetsCurrentStreakToZero() {
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "no-smoking",
            name = "No Smoking",
            emoji = "🚭",
            colorHex = 0xFFEC4899,
            type = HabitType.AVOID,
            createdDate = "2026-12-10",
            dailyLogs = mapOf("2026-12-15" to -1),
        )

        val stats = StreakCalculator.calculateStats(habit, YearMonth.of(2026, 12), today)
        assertEquals(0, stats.currentStreak)
        assertEquals(5, stats.bestStreak) // Dec 10..14
        assertEquals(DayStatus.SLIPPED, stats.todayStatus)
    }

    @Test
    fun calendarMonthBuilder_alignsSundayFirstGridAndMarksFutureDates() {
        val month = YearMonth.of(2026, 12)
        val today = LocalDate.of(2026, 12, 15)
        val habit = Habit(
            id = "read",
            name = "Read",
            emoji = "📚",
            colorHex = 0xFF7C3AED,
            createdDate = "2026-12-01",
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
