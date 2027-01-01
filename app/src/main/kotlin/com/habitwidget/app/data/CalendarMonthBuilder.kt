package com.habitwidget.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

object CalendarMonthBuilder {

    val weekdayHeaders: List<String> = listOf("S", "M", "T", "W", "T", "F", "S")

    /**
     * Builds a Sunday-first monthly calendar matrix (5 or 6 rows of 7 cells).
     * Leading and trailing padding slots are null.
     */
    fun buildMonthWeeks(
        month: YearMonth,
        habit: Habit,
        today: LocalDate = LocalDate.now(),
    ): List<List<CalendarDayCell?>> {
        val firstOfMonth = month.atDay(1)
        val leadingEmptyDays = when (firstOfMonth.dayOfWeek) {
            DayOfWeek.SUNDAY -> 0
            DayOfWeek.MONDAY -> 1
            DayOfWeek.TUESDAY -> 2
            DayOfWeek.WEDNESDAY -> 3
            DayOfWeek.THURSDAY -> 4
            DayOfWeek.FRIDAY -> 5
            DayOfWeek.SATURDAY -> 6
        }

        val cells = mutableListOf<CalendarDayCell?>()
        repeat(leadingEmptyDays) { cells.add(null) }

        val daysInMonth = month.lengthOfMonth()
        val target = habit.effectiveTarget
        for (day in 1..daysInMonth) {
            val date = month.atDay(day)
            val iso = date.toString()
            cells.add(
                CalendarDayCell(
                    date = date,
                    dayOfMonth = day,
                    status = habit.statusOn(iso, today),
                    count = habit.countOn(iso),
                    target = target,
                    isToday = date == today,
                    isFuture = date.isAfter(today),
                )
            )
        }

        while (cells.size % 7 != 0) {
            cells.add(null)
        }

        return cells.chunked(7)
    }
}
